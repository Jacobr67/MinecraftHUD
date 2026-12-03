package edenmod.mods.minecrafthud;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/**
 * Paints the Minecraft-style status rows above the hotbar, from the player's real values:
 * 10 hearts (health, half hearts) on the left, 10 food icons (energy, filling from the right) on the right and a thin
 * XP-style oxygen bar across the hotbar. Positions follow the game's hotbar math (u.java hotbar loop).
 */
final class HudRows implements HudBatch.Painter {
    private final Texture tex;
    private final Map<String, TextureRegion> s = new HashMap<>();
    private final Field fPlayer, fHealth, fMaxHealth, fContainer;
    private Method mEnergy, mOxygen;
    private final Color saved = new Color();
    private float lastHealth = -1;
    private long flashUntil;

    HudRows(File dir, Class<?> game) throws Exception {
        tex = new Texture(Gdx.files.absolute(new File(dir, "textures/hud-icons.png").getAbsolutePath()));
        tex.setFilter(com.badlogic.gdx.graphics.Texture$TextureFilter.Nearest, com.badlogic.gdx.graphics.Texture$TextureFilter.Nearest);
        for (String line : Files.readAllLines(new File(dir, "textures/hud-icons.txt").toPath(), StandardCharsets.UTF_8)) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\\s+");
            if (p.length == 5) s.put(p[0], new TextureRegion(tex, Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4])));
        }
        for (String need : new String[]{"heart_full", "heart_half", "heart_empty", "heart_flash", "food_full", "food_half", "food_empty", "bar_back", "bar_fill", "bar_fill_low", "bar_tick"})
            if (!s.containsKey(need)) throw new IllegalStateException("hud-icons.txt is missing " + need);
        fPlayer = game.getField("Z");
        Class<?> player = fPlayer.getType();
        fHealth = player.getField("bN");
        fMaxHealth = player.getField("cq");
        fContainer = player.getField("bY");
    }

    void dispose() { tex.dispose(); }

    @Override
    public void paint(SpriteBatch b) {
        Object pl;
        try { pl = fPlayer.get(null); } catch (Exception e) { throw new RuntimeException(e); }
        if (pl == null) return;
        float health, energy, oxygen;
        try {
            float hp = fHealth.getFloat(pl), max = fMaxHealth.getFloat(pl);
            health = max > 0 ? clamp(hp / max) : 0;
            Object c = fContainer.get(pl);
            if (c == null) return;
            if (mEnergy == null) { mEnergy = c.getClass().getMethod("getEnergyPercent"); mOxygen = c.getClass().getMethod("getOxygenPercent"); }
            energy = clamp(((Number) mEnergy.invoke(c)).floatValue());
            oxygen = clamp(((Number) mOxygen.invoke(c)).floatValue());
        } catch (Exception e) { throw new RuntimeException(e); }

        long now = System.nanoTime();
        if (lastHealth >= 0 && health < lastHealth - 0.001f) flashUntil = now + 600_000_000L;
        lastHealth = health;
        boolean flash = now < flashUntil && ((now / 100_000_000L) & 1) == 0;
        boolean blink = ((now / 250_000_000L) & 1) == 0;

        // the game's hotbar layout (u.java): unit f4, 10 slots (hand slot n=-1 .. 8)
        float W = Gdx.graphics.getWidth(), H = Gdx.graphics.getHeight();
        float f4 = Math.min(H / 1080f * 100f, W / 1920f * 100f) * 0.9f;
        float left = W * 0.5f - f4 * 9f * 0.96f * 0.5f - f4 * 0.96f + f4 * 0.05f;
        float right = W * 0.5f - f4 * 9f * 0.96f * 0.5f + f4 * 8f * 0.96f + f4 * 0.05f + f4 * 0.9f;
        float hotTop = f4 * 0.3f + f4 * 0.05f + f4 * 0.9f + f4 * 0.03f;
        float px = Math.max(1f, Math.round(0.36f * f4 / 9f));   // one art pixel on screen
        float icon = 9 * px, step = icon + px;

        b.getColor(); saved.set(b.getColor());
        b.setColor(1f, 1f, 1f, 1f);

        // oxygen: XP-style bar, 5 art pixels tall, across the hotbar
        float by = hotTop + px;
        float bw = right - left;
        b.draw(s.get("bar_back"), left, by, bw, 5 * px);
        TextureRegion fill = oxygen < 0.15f && blink ? s.get("bar_fill_low") : s.get("bar_fill");
        float fw = Math.round(bw * oxygen / px) * px;
        if (fw > 0) b.draw(fill, left, by, fw, 5 * px);
        int ticks = 18;                                          // segment marks like an XP bar
        for (int i = 1; i < ticks; i++) b.draw(s.get("bar_tick"), left + Math.round(bw * i / ticks / px) * px, by, px, 5 * px);
        b.draw(s.get("bar_tick"), left, by, px, 5 * px);
        b.draw(s.get("bar_tick"), right - px, by, px, 5 * px);
        if (oxygen < 0.995f) drawPercent(b, Math.round(oxygen * 100), (left + right) * 0.5f, by + 5 * px + px, px, oxygen < 0.15f && blink);

        // health: 10 hearts from the left, half hearts allowed
        float ry = by + 5 * px + 2 * px;
        int halves = Math.round(health * 20f);
        boolean shakeH = health <= 0.2f;
        for (int i = 0; i < 10; i++) {
            float x = left + i * step;
            float y = ry + (shakeH ? jitter(now, i) * px : 0);
            b.draw(s.get(flash ? "heart_flash" : "heart_empty"), x, y, icon, icon);
            if (halves >= 2 * i + 2) b.draw(s.get("heart_full"), x, y, icon, icon);
            else if (halves == 2 * i + 1) b.draw(s.get("heart_half"), x, y, icon, icon);
        }
        // energy: 10 food icons from the right
        int fh = Math.round(energy * 20f);
        boolean shakeE = energy <= 0.2f;
        for (int i = 0; i < 10; i++) {
            float x = right - icon - i * step;
            float y = ry + (shakeE ? jitter(now, i + 37) * px : 0);
            if (fh >= 2 * i + 2) b.draw(s.get("food_full"), x, y, icon, icon);
            else if (fh == 2 * i + 1) b.draw(s.get("food_half"), x, y, icon, icon);
            else b.draw(s.get("food_empty"), x, y, icon, icon);
        }
        b.setColor(saved);
    }

    private void drawPercent(SpriteBatch b, int pct, float cx, float y, float px, boolean low) {
        String t = pct + "%";
        float w = t.length() * 4 * px - px;
        float x = cx - w * 0.5f;
        Color c = low ? new Color(1f, 0.45f, 0.4f, 1f) : new Color(0.55f, 0.9f, 1f, 1f);
        for (int pass = 0; pass < 2; pass++) {                   // dark drop shadow, then the colour
            float o = pass == 0 ? px : 0;
            if (pass == 0) b.setColor(0.06f, 0.06f, 0.06f, 1f); else b.setColor(c);
            float xx = x;
            for (char ch : t.toCharArray()) {
                TextureRegion g = s.get("d" + ch);
                if (g != null) b.draw(g, xx + o, y - o, 3 * px, 5 * px);
                xx += 4 * px;
            }
        }
        b.setColor(1f, 1f, 1f, 1f);
    }

    private static float jitter(long now, int i) {
        long t = now / 50_000_000L;                              // changes 20x a second
        long h = (t * 31 + i) * 0x9E3779B97F4A7C15L;
        return ((h >>> 40) & 3) == 0 ? 1f : 0f;
    }

    private static float clamp(float v) { return Float.isNaN(v) ? 0f : Math.max(0f, Math.min(1f, v)); }
}
