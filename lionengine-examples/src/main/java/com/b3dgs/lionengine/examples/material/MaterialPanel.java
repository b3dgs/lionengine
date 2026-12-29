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
package com.b3dgs.lionengine.examples.material;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.Resources;

/**
 * {@link DissolveExample}, {@link FlagExample} and {@link MinimapExample} side by side, {@link GroundExample} below,
 * and the check of the pixels a renderer drew: the verification applications run it on the graphics driver of each
 * platform (ADR-0581, ADR-0582, ADR-0583, ADR-0618).
 *
 * @since 11.0.0
 */
public final class MaterialPanel
{
    /** Width of the panel in pixels. */
    public static final int WIDTH = 168;
    /** Height of the panel in pixels. */
    public static final int HEIGHT = 48;

    /** Left side of the flag in the panel. */
    private static final int FLAG_X = 80;
    /** Top of the pole in the panel. */
    private static final int FLAG_Y = 8;
    /** Left side of the minimap in the panel. */
    private static final int MAP_X = 132;
    /** Top side of the minimap in the panel. */
    private static final int MAP_Y = 8;
    /** Top side of the ground in the panel, whose left side it shares. */
    private static final int GROUND_Y = 34;
    /** Column of the player in the minimap. */
    private static final int COLUMN = 6;
    /** Row of the player in the minimap. */
    private static final int ROW = 5;
    /** Row of the centers of the orbs in the panel. */
    private static final int ORBS_Y = 20;
    /** Column of the center of the orb that stays. */
    private static final int WHOLE_X = 20;
    /** Left side of the orb that dissolves. */
    private static final int HIT_X = 48;
    /** Color of the center of the orb that stays. */
    private static final int WHOLE = 0x90C0FF;
    /** Color of a burning pixel. */
    private static final int FIRE = 0xFF9933;
    /** Color of the flag at the pole: its first band under the mean light of the folds. */
    private static final int POLE = 0x1B51A2;
    /** Color of a wall of the minimap. */
    private static final int WALL = 0x806040;
    /** Color of the player. */
    private static final int PLAYER = 0xFFFF40;
    /** Color of the ground of the minimap over the black frame. */
    private static final int GROUND = 0x081018;
    /** Color of a light tile of the ground on its first line, the haze. */
    private static final int HAZE = 0x90A0C0;
    /** Column of a light tile on the last line of the tiles. */
    private static final int LIGHT_X = 50;
    /** Color of this tile. */
    private static final int LIGHT = 0xCBAE76;
    /** Column of a dark tile on the last line of the tiles. */
    private static final int DARK_X = 30;
    /** Color of this tile. */
    private static final int DARK = 0x73472C;
    /** Least number of burning pixels at the middle of the effect. */
    private static final int BURNING = 10;
    /** Largest difference of a channel. */
    private static final int TOLERANCE = 2;
    /** Bits of a channel. */
    private static final int CHANNEL_BITS = 8;
    /** Bits of a color. */
    private static final int COLOR_BITS = 24;
    /** Mask of a channel. */
    private static final int CHANNEL = 0xFF;

    /** Orbs. */
    private final DissolveExample orbs;
    /** Flag. */
    private final FlagExample flag;
    /** Minimap. */
    private final MinimapExample map;
    /** Texture store of the backend. */
    private final TextureStore textures;
    /** Tiled ground, {@code null} before the first frame, which gives its lines. */
    private GroundExample tiles;

    /**
     * Creates the panel.
     *
     * @param backend The render backend, which has not the {@link DissolveShader} yet.
     */
    public MaterialPanel(RenderBackend backend)
    {
        super();
        textures = backend.getTextureStore();
        orbs = new DissolveExample(backend, new ImageCache(new Resources(), textures));
        flag = new FlagExample(textures);
        map = new MinimapExample(backend);
        orbs.update(DissolveExample.DURATION / 2.0);
        flag.update(1.0);
    }

    /**
     * Draws the panel, still: the orb is half gone. Its top side is the same at each frame, since the colors of the
     * ground are those of lines of the frame.
     *
     * @param commands The command buffer of the frame, whose viewport is reset.
     * @param x The left side of the panel in the frame.
     * @param y The top side of the panel in the frame.
     */
    public void render(CommandBuffer commands, int x, int y)
    {
        if (tiles == null)
        {
            tiles = new GroundExample(textures, y + GROUND_Y);
        }
        commands.setViewport(new Viewport(x, y, WIDTH, HEIGHT));
        orbs.render(commands);
        flag.render(commands, FLAG_X, FLAG_Y);
        map.render(commands, MAP_X, MAP_Y, COLUMN, ROW);
        tiles.render(commands, 0.0F, GROUND_Y);
        commands.resetViewport();
    }

    /**
     * Checks the panel in a frame drawn over black.
     *
     * @param frame The pixels of the logical frame.
     * @param width The width of the frame in pixels.
     * @param x The left side of the panel in the frame.
     * @param y The top side of the panel in the frame.
     * @return What is not as expected, empty when all is.
     */
    public static String check(int[] frame, int width, int x, int y)
    {
        final int corner = y * width + x;
        final StringBuilder errors = new StringBuilder();
        check(errors, "sprite", WHOLE, frame[corner + ORBS_Y * width + WHOLE_X]);
        int burning = 0;
        for (int row = FLAG_Y; row < FLAG_Y + DissolveExample.SIDE; row++)
        {
            for (int column = HIT_X; column < HIT_X + DissolveExample.SIDE; column++)
            {
                burning += isColor(FIRE, frame[corner + row * width + column]) ? 1 : 0;
            }
        }
        if (burning < BURNING)
        {
            errors.append("shader: ").append(burning).append(" burning pixels; ");
        }
        check(errors, "mesh", POLE, frame[corner + (FLAG_Y + FlagExample.HEIGHT / 2) * width + FLAG_X]);
        final int minimap = corner + MAP_Y * width + MAP_X;
        check(errors, "texture drawn into", WALL, frame[minimap]);
        check(errors, "its transparent part", GROUND, frame[minimap + width + 1]);
        check(errors, "its last row", WALL, frame[minimap + (MinimapExample.ROWS - 1) * width + 1]);
        check(errors, "entry over it", PLAYER, frame[minimap + ROW * width + COLUMN]);
        final int bottom = corner + (GROUND_Y + GroundExample.HEIGHT - 1) * width;
        check(errors, "palette of the first line", HAZE, frame[corner + GROUND_Y * width]);
        check(errors, "palette on a mesh", LIGHT, frame[bottom + LIGHT_X]);
        check(errors, "its other color", DARK, frame[bottom + DARK_X]);
        return errors.toString();
    }

    /**
     * Checks a pixel.
     *
     * @param errors What is not as expected, completed.
     * @param name What the pixel shows.
     * @param expected The expected color.
     * @param actual The color.
     */
    private static void check(StringBuilder errors, String name, int expected, int actual)
    {
        if (!isColor(expected, actual))
        {
            errors.append(name).append(": ").append(Integer.toHexString(actual)).append("; ");
        }
    }

    /**
     * Compares two colors.
     *
     * @param expected The expected color.
     * @param actual The color.
     * @return {@code true} if each channel is within {@value #TOLERANCE}.
     */
    private static boolean isColor(int expected, int actual)
    {
        boolean same = true;
        for (int shift = 0; shift < COLOR_BITS; shift += CHANNEL_BITS)
        {
            final int difference = (expected >> shift & CHANNEL) - (actual >> shift & CHANNEL);
            same &= Math.abs(difference) <= TOLERANCE;
        }
        return same;
    }

    /**
     * Releases the images and the textures.
     */
    public void close()
    {
        orbs.close();
        flag.close();
        map.close();
        if (tiles != null)
        {
            tiles.close();
        }
    }
}
