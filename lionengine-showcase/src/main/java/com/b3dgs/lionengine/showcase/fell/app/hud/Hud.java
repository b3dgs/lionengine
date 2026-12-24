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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Side;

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
 * @since 11.0.0
 */
public final class Hud
{
    /** Layers drawn on, counted from the layer given to the render. */
    public static final int LAYERS = 4;

    /**
     * Creates the display and loads its files.
     *
     * @param resources The resources of the game, serving the files of the display under {@code hud/}.
     * @param textures The texture store of the render backend.
     */
    public Hud(Resources resources, TextureStore textures)
    {
        super();
    }

    /**
     * Sets the name shown over the bars of a soldier.
     *
     * @param side The side.
     * @param name The name, in the language of the player; it is read at each frame, so the caller may reuse it.
     */
    public void setName(Side side, CharSequence name)
    {
        // Scaffold: the display is written by its own batch.
    }

    /**
     * Starts a match: the bars are full, nothing is announced.
     *
     * @param duel The duel, started.
     */
    public void start(Duel duel)
    {
        // Scaffold: the display is written by its own batch.
    }

    /**
     * Advances the display by one step, after the step of the rules: the bars follow the soldiers, a bar flashes when
     * its soldier lacks endurance, the notices run out.
     *
     * @param duel The duel, its step done.
     * @param stepSeconds The step, in seconds, positive.
     */
    public void update(Duel duel, double stepSeconds)
    {
        // Scaffold: the display is written by its own batch.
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
        // Scaffold: the display is written by its own batch.
    }

    /**
     * Shows a short word beside the bars of a soldier, in place of the one shown there: a parry, a shield broken.
     *
     * @param side The side.
     * @param text The word, in the language of the player; it is read at each frame, so the caller may reuse it.
     */
    public void shout(Side side, CharSequence text)
    {
        // Scaffold: the display is written by its own batch.
    }

    /**
     * Draws the display.
     *
     * @param commands The render commands.
     * @param text The text drawer of the game.
     * @param duel The duel.
     * @param unscaledDeltaSeconds The real time since the frame before, in seconds, for what blinks during a pause.
     * @param layer The first of the {@value #LAYERS} layers to draw on.
     */
    public void render(CommandBuffer commands, GameText text, Duel duel, double unscaledDeltaSeconds, int layer)
    {
        // Scaffold: the display is written by its own batch.
    }

    /**
     * Releases the files of the display; calling it again does nothing.
     */
    public void release()
    {
        // Scaffold: the display is written by its own batch.
    }
}
