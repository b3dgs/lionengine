/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.showcase.fell.app.hud;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.DuelEvent;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.FeatKind;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Tuning;

/**
 * The heads-up display of a match, as the scenes use it: the health and the endurance of each soldier, the rounds
 * won, the clock, the names, a notice in the middle of the frame and a shout beside a soldier (REQ-DOC-001, ADR-0504).
 *
 * <p>
 * Every text is given by the caller, in the language of the player: the display reads no strings file. A match:
 * {@link #start(Duel)}. A step: {@link #update(Duel, double)} after the step of the rules. A frame:
 * {@link #render(CommandBuffer, GameText, Duel, double, int)}. The images are loaded by the constructor, on the thread
 * that creates the game, and released by {@link #release()}. Runtime thread only; a step and a frame allocate nothing.
 * </p>
 *
 * <p>
 * Everything stands in the top of the frame, of 640 by 360 pixels: the two soldiers down to the line 74, a shout down
 * to the line 102, a notice from the line 97 to the line 143. Only the flash of a special attack covers the frame,
 * under the display. The texts are on the layer of the {@link GameText} given, which must be above the
 * {@value #LAYERS} layers of the display.
 * </p>
 *
 * @since 11.0.0
 */
public final class Hud
{
    /** Layers drawn on, counted from the layer given to the render. */
    public static final int LAYERS = 4;

    /** Width of the frame of the game, in pixels. */
    static final int WIDTH = 640;
    /** Height of the frame of the game, in pixels. */
    static final int HEIGHT = 360;
    /** Color of the clock. */
    static final int CLOCK = 0xFFFFF0D0;
    /** Color of the clock in its last seconds. */
    static final int CLOCK_LOW = 0xFFFF5A44;

    /** Scale of the clock. */
    private static final int CLOCK_SCALE = 3;
    /** Middle of the board of the clock, in pixels from the top. */
    private static final int CLOCK_Y = 25;
    /** Twice the distance from the top of a line of text to the middle of its glyphs, at scale {@code 1}. */
    private static final int GLYPH = 9;
    /** Time the clock is larger at each of its last seconds, in seconds. */
    private static final double PULSE = 0.25;
    /** Rounding of the clock, a sum of steps, in seconds. */
    private static final double ROUNDING = 1.0e-5;
    /** Capacity of the buffer of the clock. */
    private static final int CAPACITY = 4;
    /** Layer of the board of the clock, from the first one. */
    private static final int PLAQUE_LAYER = 2;
    /** Highest opacity of the veil of a flash: the soldiers stay seen through it. */
    static final double FLASH_ALPHA = 0.5;
    /** Time the veil of a flash takes to go away, in seconds: ten frames of a screen of 60 images a second. */
    private static final double FLASH_TIME = 0.16;
    /** Colors of the veil of a flash, by side: a pale tint of the color of the army that strikes. */
    private static final int[] VEILS =
    {
        0xFFFFE6DC, 0xFFDEECFF
    };

    /** The pictures. */
    private final HudArt art;
    /** The display of the left soldier. */
    private final Panel left;
    /** The display of the right soldier. */
    private final Panel right;
    /** The notice in the middle. */
    private final Notice notice = new Notice();
    /** The flash of a special attack (ADR-0516). */
    private final ScreenFlash veil;
    /** The seconds of the clock. */
    private final StringBuilder digits = new StringBuilder(CAPACITY);

    /**
     * Returns the place of something of the display of a soldier, laid out from the outer edge of its side.
     *
     * @param side The side.
     * @param x Its distance from the outer edge of the frame.
     * @param width Its width.
     * @return Its left edge.
     */
    static int mirror(Side side, int x, int width)
    {
        return side == Side.LEFT ? x : WIDTH - x - width;
    }

    /**
     * Returns the color of the veil of the flash of an army.
     *
     * @param army The side.
     * @return The color.
     */
    static int getFlashColor(Side army)
    {
        return VEILS[army.ordinal()];
    }

    /**
     * Creates the display and loads its files.
     *
     * @param resources The resources of the game, serving the files of the display under {@code hud/}.
     * @param textures The texture store of the render backend.
     */
    public Hud(Resources resources, TextureStore textures)
    {
        art = new HudArt(resources, textures);
        left = new Panel(Side.LEFT, art);
        right = new Panel(Side.RIGHT, art);
        veil = new ScreenFlash(textures);
    }

    /**
     * Sets the name shown over the bars of a soldier.
     *
     * @param side The side.
     * @param name The name, in the language of the player; it is read at each frame, so the caller may reuse it.
     */
    public void setName(Side side, CharSequence name)
    {
        getPanel(side).setName(name);
    }

    /**
     * Starts a match: the bars are full, nothing is announced.
     *
     * @param duel The duel, started.
     */
    public void start(Duel duel)
    {
        left.start(duel.getSoldier(Side.LEFT));
        right.start(duel.getSoldier(Side.RIGHT));
        notice.clear();
        veil.clear();
    }

    /**
     * Advances the display by one step, after the step of the rules: the bars follow the soldiers, a bar flashes when
     * its soldier lacks endurance and pulses when a counterattack gives some back, the notices run out. The times of
     * the display are those of the steps, so a slow motion slows it too.
     *
     * @param duel The duel, its step done.
     * @param stepSeconds The step, in seconds, positive.
     */
    public void update(Duel duel, double stepSeconds)
    {
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            final DuelEvent event = duel.getEvent(i);
            if (event.getKind() == EventKind.TIRED)
            {
                getPanel(event.getSide()).refuse();
            }
        }
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            if (duel.getFeat(i).getKind() == FeatKind.COUNTER_LANDED)
            {
                getPanel(duel.getFeat(i).getSide()).counter();
            }
        }
        left.update(duel.getSoldier(Side.LEFT), stepSeconds);
        right.update(duel.getSoldier(Side.RIGHT), stepSeconds);
        notice.update(stepSeconds);
    }

    /**
     * Shows a notice in the middle of the frame, in place of the one shown: a round, the signal to fight, a winner.
     *
     * @param text The notice, in the language of the player; it is read at each frame, so the caller may reuse it.
     * @param seconds The time it stays, in seconds, positive.
     * @param color The color of its letters, {@code 0xRRGGBB}.
     */
    public void announce(CharSequence text, double seconds, int color)
    {
        notice.show(text, seconds, color);
    }

    /**
     * Shows a short word beside the bars of a soldier, in place of the one shown there: a parry, a shield broken.
     *
     * @param side The side.
     * @param text The word, in the language of the player; it is read at each frame, so the caller may reuse it.
     */
    public void shout(Side side, CharSequence text)
    {
        getPanel(side).shout(text, false);
    }

    /**
     * Shows the name of a feat of a soldier where its shouts are, in place of the one shown there: larger as it lands,
     * then in gold. A special attack is named as it starts, a counterattack as it lands.
     *
     * @param side The side of the soldier that attacks.
     * @param text The name, in the language of the player; it is read at each frame, so the caller may reuse it.
     */
    public void shoutFeat(Side side, CharSequence text)
    {
        getPanel(side).shout(text, true);
    }

    /**
     * Flashes the whole frame under the display, in a pale tint of the color of an army: the strongest at the next
     * frame, gone in a sixth of a second of real time, whatever the time scale. A weaker flash than the one still seen
     * is not shown.
     *
     * @param side The side of the soldier that strikes.
     * @param strength The strength, from {@code 0} to {@code 1}, which veils half of the picture at most.
     */
    public void flash(Side side, double strength)
    {
        final double peak = FLASH_ALPHA * Math.clamp(strength, 0.0, 1.0);
        if (peak > veil.getOpacity())
        {
            // Falls fast, then slowly: the square of the time left
            veil.start(getFlashColor(side), FLASH_TIME, peak, 0.0, Easing.QUAD_OUT);
        }
    }

    /**
     * Draws the display.
     *
     * @param commands The render commands.
     * @param text The text drawer of the game.
     * @param duel The duel.
     * @param unscaledDeltaSeconds The real time since the frame before, in seconds, for the flash and for what blinks
     *            during a pause.
     * @param layer The first of the {@value #LAYERS} layers to draw on.
     */
    public void render(CommandBuffer commands, GameText text, Duel duel, double unscaledDeltaSeconds, int layer)
    {
        // First on the first layer: over the fight, under all the display
        veil.render(commands, WIDTH, HEIGHT, layer);
        veil.update(unscaledDeltaSeconds);
        left.render(commands, text, duel, unscaledDeltaSeconds, layer);
        right.render(commands, text, duel, unscaledDeltaSeconds, layer);
        art.drawPlaque(commands, WIDTH / 2, layer + PLAQUE_LAYER);
        renderClock(text, duel.getTimeLeft());
        notice.render(commands, text, art, layer);
    }

    /**
     * Releases the files of the display and the veil of the flash; calling it again does nothing.
     */
    public void release()
    {
        art.release();
        veil.close();
    }

    /**
     * Draws the seconds left: larger at the start of each of the last ones.
     *
     * @param text The text drawer.
     * @param time The time left, in seconds.
     */
    private void renderClock(GameText text, double time)
    {
        final int whole = (int) Math.ceil(time - ROUNDING);
        final boolean low = whole <= Tuning.WARNING_SECONDS;
        final boolean pulse = low && time > 0.0 && whole - time < PULSE;
        final int scale = pulse ? CLOCK_SCALE + 1 : CLOCK_SCALE;
        digits.setLength(0);
        digits.append(whole);
        final double y = Math.rint(CLOCK_Y - GLYPH * scale / 2.0);
        Lettering.drawCentered(text, digits, WIDTH / 2, y, scale, low ? CLOCK_LOW : CLOCK);
    }

    /**
     * Returns the display of a soldier.
     *
     * @param side The side.
     * @return The display.
     */
    private Panel getPanel(Side side)
    {
        return side == Side.LEFT ? left : right;
    }
}
