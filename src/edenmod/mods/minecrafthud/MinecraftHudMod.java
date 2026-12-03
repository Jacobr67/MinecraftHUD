package edenmod.mods.minecrafthud;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.TextureData;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.FileTextureData;
import com.badlogic.gdx.graphics.glutils.PixmapTextureData;
import edenmod.api.EdenMod;
import edenmod.api.ModApi;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Minecraft-style HUD theme. The game draws its hotbar / inventory slots and the health, energy and oxygen bars
 * from one HUD sheet (data/pics/healthb.png, TextureRegion fields of the game's main class). This mod never touches
 * the game files: at runtime it loads that sheet into memory, pastes the mod's own pixel art over the slot and bar
 * rectangles and re-uploads the result into the SAME texture object, so every region the game holds stays valid.
 * Switching the mod OFF in the mod menu puts the original image back. Nothing is written to disk.
 */
public final class MinecraftHudMod implements EdenMod {
    static final String ID = "minecraft-hud";
    private static final String GAME_CLASS = "net.osaris.alchemist.u";

    private static final class Reg { String field; int x, y, w, h; }

    private boolean broken;
    private Field anchor;              // u.dk: any patched region, used to find the sheet texture
    private Texture tex;               // the game's HUD sheet texture we patched
    private TextureData original;      // its original (file) texture data, to restore
    private Pixmap patched;            // our composited image (kept: the texture is managed)
    private boolean applied;
    private boolean reloadRequested;
    private int frames;

    // 0.2.0: Minecraft-style status rows in the normal HUD
    private static volatile Throwable paintError;
    private Field gameBatchA, gameBatchCx;     // a.A and u.cx: the game's shared 2D batch (same object)
    private com.badlogic.gdx.graphics.g2d.SpriteBatch originalBatch;
    private HudBatch hudBatch;
    private HudRows rows;
    private boolean rowsBroken;

    static void paintFailed(Throwable t) { paintError = t; }

    @Override
    public void onFrame() {
        if (broken) return;
        if ((++frames & 15) != 0 && !reloadRequested) return; // check 4x a second at 60 fps; changes are rare
        try {
            if (anchor == null) {
                anchor = Class.forName(GAME_CLASS, false, MinecraftHudMod.class.getClassLoader()).getField("dk");
            }
            TextureRegion r = (TextureRegion) anchor.get(null);
            if (r == null || r.getTexture() == null) return;   // HUD not loaded yet
            Texture t = r.getTexture();
            if (t != tex) {                                     // first time, or the game recreated its HUD
                tex = t; original = t.getTextureData(); applied = false; disposePatched();
            }
            boolean on = ModApi.isOn(ID);
            if (reloadRequested) {
                reloadRequested = false;
                if (applied) { tex.load(original); applied = false; disposePatched(); }
                uninstallRows(); rowsBroken = false;
            }
            if (on && !applied) apply();
            else if (!on && applied) {
                tex.load(original);
                applied = false;
                disposePatched();
                ModApi.log(ID, "switched off: original HUD restored");
            }
            if (paintError != null) {
                Throwable pe = paintError; paintError = null; rowsBroken = true;
                ModApi.error(ID, "drawing the hearts / food / oxygen rows failed; the game's own bars are back for this session", pe);
            }
            if (on && !rowsBroken) installRows(); else uninstallRows();
        } catch (Throwable e) {
            broken = true;
            ModApi.error(ID, "HUD theme failed; the game keeps its normal HUD for this session", e);
            try { if (applied && tex != null && original != null) tex.load(original); } catch (Throwable ignored) {}
            try { uninstallRows(); } catch (Throwable ignored) {}
        }
    }

    private void apply() throws Exception {
        File dir = ModApi.modFolder(ID);
        if (dir == null) throw new IllegalStateException("mod folder not found");
        List<Reg> regs = readRegions(new File(dir, "textures/healthb-regions.txt"));
        FileHandle src = original instanceof FileTextureData ? ((FileTextureData) original).getFileHandle()
                : Gdx.files.internal("data/pics/healthb.png");
        Pixmap base = new Pixmap(src);
        Pixmap art = new Pixmap(Gdx.files.absolute(new File(dir, "textures/healthb-overlay.png").getAbsolutePath()));
        try {
            if (base.getWidth() != art.getWidth() || base.getHeight() != art.getHeight()
                    || base.getWidth() != tex.getWidth() || base.getHeight() != tex.getHeight()) {
                throw new IllegalStateException("HUD sheet is " + base.getWidth() + "x" + base.getHeight() + " (texture "
                        + tex.getWidth() + "x" + tex.getHeight() + "), the mod's art is " + art.getWidth() + "x" + art.getHeight()
                        + ": the game changed its HUD, the theme is not applied");
            }
            Pixmap out = new Pixmap(base.getWidth(), base.getHeight(), com.badlogic.gdx.graphics.Pixmap$Format.RGBA8888);
            out.setBlending(com.badlogic.gdx.graphics.Pixmap$Blending.None);
            out.drawPixmap(base, 0, 0);
            int done = 0;
            StringBuilder skipped = new StringBuilder();
            Class<?> game = anchor.getDeclaringClass();
            for (Reg g : regs) {
                TextureRegion gr = null;
                try { gr = (TextureRegion) game.getField(g.field).get(null); } catch (NoSuchFieldException ignored) {}
                if (gr == null || gr.getTexture() != tex || gr.getRegionX() != g.x || gr.getRegionY() != g.y
                        || gr.getRegionWidth() != g.w || gr.getRegionHeight() != g.h) {
                    skipped.append(' ').append(g.field);
                    continue;                                   // only patch rectangles that still match the game
                }
                out.drawPixmap(art, g.x, g.y, g.x, g.y, g.w, g.h);
                done++;
            }
            if (done == 0) { out.dispose(); throw new IllegalStateException("no HUD region matched; the game changed its HUD"); }
            boolean mips = original != null && original.useMipMaps();
            tex.load(new PixmapTextureData(out, com.badlogic.gdx.graphics.Pixmap$Format.RGBA8888, mips, false, original == null || original.isManaged()));
            patched = out;
            applied = true;
            ModApi.log(ID, "Minecraft-style HUD applied (" + done + "/" + regs.size() + " regions"
                    + (skipped.length() > 0 ? "; skipped, changed in this game build:" + skipped : "") + ")");
        } finally {
            base.dispose();
            art.dispose();
        }
    }

    /** Swaps the game's shared 2D batch (a.A and u.cx, one object) for HudBatch, at frame start (nothing drawing). */
    private void installRows() throws Exception {
        Class<?> game = anchor.getDeclaringClass();
        if (gameBatchA == null) {
            gameBatchA = Class.forName("net.osaris.alchemist.a", false, MinecraftHudMod.class.getClassLoader()).getField("A");
            gameBatchCx = game.getField("cx");
        }
        Object cur = gameBatchA.get(null);
        if (cur == null) return;
        if (cur != hudBatch) {
            if (hudBatch != null) { // the game made a new batch: drop ours, wrap the new one
                hudBatch.active = false;
                try { hudBatch.dispose(); } catch (Throwable ignored) {}
                hudBatch = null;
            }
            originalBatch = (com.badlogic.gdx.graphics.g2d.SpriteBatch) cur;
            if (rows == null) rows = new HudRows(ModApi.modFolder(ID), game);
            HudBatch hb = new HudBatch();
            hb.setProjectionMatrix(originalBatch.getProjectionMatrix());
            hb.setTransformMatrix(originalBatch.getTransformMatrix());
            hb.painter = rows;
            hudBatch = hb;
            gameBatchA.set(null, hb);
            if (gameBatchCx.get(null) == originalBatch || gameBatchCx.get(null) == null) gameBatchCx.set(null, hb);
            ModApi.log(ID, "hearts / food / oxygen rows on");
        } else if (gameBatchCx.get(null) == originalBatch) {
            gameBatchCx.set(null, hudBatch);
        }
        // refresh the pieces to hide (the game may recreate its regions)
        hudBatch.panel = (com.badlogic.gdx.graphics.g2d.TextureRegion) game.getField("cC").get(null);
        java.util.List<com.badlogic.gdx.graphics.g2d.TextureRegion> hide = new ArrayList<>();
        for (String f : new String[]{"cD", "cE", "cF", "cG", "cH", "cI", "cJ"}) {
            Object o = game.getField(f).get(null);
            if (o != null) hide.add((com.badlogic.gdx.graphics.g2d.TextureRegion) o);
        }
        hudBatch.hidden = hide.toArray(new com.badlogic.gdx.graphics.g2d.TextureRegion[0]);
        hudBatch.active = true;
    }

    /** Puts the game's own batch back (theme off, error or reload). */
    private void uninstallRows() {
        if (hudBatch == null) return;
        hudBatch.active = false;
        try {
            if (gameBatchA != null && gameBatchA.get(null) == hudBatch) gameBatchA.set(null, originalBatch);
            if (gameBatchCx != null && gameBatchCx.get(null) == hudBatch) gameBatchCx.set(null, originalBatch);
        } catch (Throwable t) {
            ModApi.error(ID, "could not put the game's batch back", t);
        }
        try { hudBatch.dispose(); } catch (Throwable ignored) {}
        hudBatch = null;
        if (rows != null) { try { rows.dispose(); } catch (Throwable ignored) {} rows = null; }
        ModApi.log(ID, "hearts / food / oxygen rows off: game bars restored");
    }

    private void disposePatched() {
        if (patched != null) { try { patched.dispose(); } catch (Throwable ignored) {} patched = null; }
    }

    private static List<Reg> readRegions(File f) throws Exception {
        List<Reg> out = new ArrayList<>();
        for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\\s+");
            if (p.length != 5) continue;
            Reg r = new Reg();
            r.field = p[0]; r.x = Integer.parseInt(p[1]); r.y = Integer.parseInt(p[2]); r.w = Integer.parseInt(p[3]); r.h = Integer.parseInt(p[4]);
            out.add(r);
        }
        return out;
    }

    /** /mchud reloads the art from the mod folder (handy while editing the PNG). */
    @Override
    public boolean onChatCommand(String cmd) {
        String c = cmd == null ? "" : cmd.trim().toLowerCase();
        if (c.equals("mchud") || c.equals("mchud reload")) {
            reloadRequested = true;
            ModApi.log(ID, "reloading the HUD art and icons");
            return true;
        }
        return false;
    }
}
