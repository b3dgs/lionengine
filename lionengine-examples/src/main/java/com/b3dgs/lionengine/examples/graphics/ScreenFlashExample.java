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
package com.b3dgs.lionengine.examples.graphics;

import com.b3dgs.lionengine.graphics.FlashCurve;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * A red flash on a hit, then a fade to black between two scenes (REQ-SPRITE-013, ADR-0142).
 *
 * <p>
 * The frame is {@value #WIDTH} by {@value #HEIGHT} pixels. The flash starts at an opacity of 0.8 and falls to nothing
 * in half a second; a quarter of a second later it is at 0.4. Then the screen fades to black in a second, and stays
 * black at the end, while the game changes scene. The effect is advanced by the unscaled frame time, so that a pause
 * or a slow motion does not stop it, and drawn above the game, on its own layer. Headless; the commands of the two
 * frames are returned for reading.
 * </p>
 *
 * @since 11.0.0
 */
public final class ScreenFlashExample
{
    /** Width of the frame. */
    public static final int WIDTH = 320;
    /** Height of the frame. */
    public static final int HEIGHT = 180;
    /** Layer of the effect, above the game. */
    public static final int LAYER = 10;
    /** Capacity of the commands. */
    private static final int CAPACITY = 4;
    /** Color of the flash. */
    private static final int RED = 0xFF0000;
    /** Opacity at the start of the flash. */
    private static final double PEAK = 0.8;
    /** Duration of the flash, in seconds. */
    private static final double FLASH_SECONDS = 0.5;
    /** Time after the start of the flash, in seconds. */
    private static final double LATER = 0.25;
    /** Duration of the fade, in seconds. */
    private static final double FADE_SECONDS = 1.0;

    /**
     * Private constructor.
     */
    private ScreenFlashExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example.
     *
     * @param textures The textures of the render backend.
     * @return The commands of the frame a quarter of a second into the flash, then those of the frame once the screen
     *         is black.
     */
    public static CommandBuffer[] run(TextureStore textures)
    {
        final CommandBuffer flashed = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        final CommandBuffer faded = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        try (ScreenFlash flash = new ScreenFlash(textures))
        {
            flash.start(RED, FLASH_SECONDS, PEAK, 0.0, FlashCurve.LINEAR);
            flash.update(LATER);
            flash.render(flashed, WIDTH, HEIGHT, LAYER);
            flash.start(0, FADE_SECONDS, 0.0, 1.0, FlashCurve.EASE_IN);
            flash.update(FADE_SECONDS);
            flash.render(faded, WIDTH, HEIGHT, LAYER);
        }
        return new CommandBuffer[]
        {
            flashed, faded
        };
    }
}
