package edenmod.mods.minecrafthud;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

/**
 * The game's shared 2D batch, replaced by this subclass while the theme is on. It behaves exactly like a normal
 * SpriteBatch, except in the normal HUD (the status panel drawn tilted 2 degrees): there it skips the game's own
 * status panel, bar and thermometer pieces, and at the end of that batch run paints the Minecraft-style rows.
 * The inventory screen draws the same panel without tilt, so it is left alone there.
 */
final class HudBatch extends SpriteBatch {
    interface Painter { void paint(SpriteBatch b); }

    volatile TextureRegion panel;           // u.cC
    volatile TextureRegion[] hidden = new TextureRegion[0]; // pieces skipped inside the HUD panel run
    volatile Painter painter;
    volatile boolean active = true;
    private boolean inHud;
    private boolean painting;

    @Override
    public void begin() {
        inHud = false;
        super.begin();
    }

    @Override
    public void draw(TextureRegion region, float x, float y, float originX, float originY, float width, float height,
                     float scaleX, float scaleY, float rotation) {
        if (active && !painting && region != null) {
            if (region == panel) {
                inHud = rotation > 1.5f && rotation < 2.5f;      // normal HUD: tilted panel (camera E)
                if (inHud) return;
            } else if (inHud) {
                for (TextureRegion h : hidden) if (h == region) return;
            }
        }
        super.draw(region, x, y, originX, originY, width, height, scaleX, scaleY, rotation);
    }

    @Override
    public void end() {
        if (inHud) {
            inHud = false;
            Painter p = painter;
            if (p != null && active) {
                painting = true;
                try { p.paint(this); }
                catch (Throwable t) { active = false; MinecraftHudMod.paintFailed(t); }
                finally { painting = false; }
            }
        }
        super.end();
    }
}
