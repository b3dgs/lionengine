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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The water of Fox Hop as {@code meadow.Raster} of the showcase draws it with its constants (ADR-0301 decisions 4 and
 * 5, ADR-0303), copied here by characterization, not imported: the reference a {@link Water} built from the same
 * values must match, line for line and command for command (ADR-0357).
 *
 * <p>
 * The air and the earth of the line program are the game's and stay out of the water: {@link #writeLand(LineProgram,
 * int)} writes them for the reference and for the test of the water alike. Only the render layer is a parameter: the
 * game draws its water in the layer of its effects, a file without {@code layer} in the layer {@code 0}.
 * </p>
 */
final class WaterReference
{
    /** Width of the frame of the game. */
    static final int WIDTH = 640;
    /** Height of the frame of the game. */
    static final int HEIGHT = 360;
    /** First row of the water in the palette of the tiles. */
    static final int WATER_ROW = 23;
    /** Number of bands of the water. */
    static final int WATER_BANDS = 6;
    /** World line of the first band of the air, from the top of the level. */
    private static final int AIR_LINE = 272;
    /** Height of a band of the air, in lines. */
    private static final int AIR_BAND = 8;
    /** Number of bands of the air. */
    private static final int AIR_BANDS = 18;
    /** World line of the first band of the earth. */
    private static final int EARTH_LINE = 426;
    /** Height of a band of the earth, in lines. */
    private static final int EARTH_BAND = 4;
    /** Number of bands of the earth. */
    private static final int EARTH_BANDS = 4;
    /** First row of the earth in the palette. */
    private static final int EARTH_ROW = AIR_BANDS + 1;
    /** World line of the surface of the water at rest. */
    private static final int WATER_LINE = 440;
    /** Height of a band of the water, in lines. */
    private static final int WATER_BAND = 7;
    /** Largest move of the surface of the water above and under its rest line, in lines. */
    private static final int TIDE = 2;
    /** Seconds of one tide. */
    private static final double TIDE_SECONDS = 6.0;
    /** Largest shift of a line of the water, in pixels. */
    private static final double RIPPLE = 2.0;
    /** Lines of the water that share a shift. */
    private static final int RIPPLE_STRIP = 2;
    /** Lines of one wave of the water. */
    private static final double RIPPLE_LENGTH = 14.0;
    /** Moves of the wave of the water per second, one line each. */
    private static final double RIPPLE_SPEED = 20.0;
    /** Color of the water over what it covers. */
    private static final int TINT = 0xFF3896E6;
    /** Opacity of the water over what it covers. */
    private static final float TINT_ALPHA = 0.15F;
    /** Color of the line of the surface. */
    private static final int SURFACE = 0xFFECFAFF;
    /** Opacity of the line of the surface. */
    private static final float SURFACE_ALPHA = 0.75F;

    /**
     * Writes the air and the earth of the game: the first band of the air from the top of the frame or of the level,
     * one row per band of the air down to the grass, then the bands of the earth under it.
     *
     * @param program The line program, cleared.
     * @param cameraLine The world line shown by the top line of the frame.
     */
    static void writeLand(LineProgram program, int cameraLine)
    {
        program.setCameraY(cameraLine);
        program.fill(Math.min(0, cameraLine), AIR_LINE, 1);
        program.bands(AIR_LINE, AIR_BAND, 1, AIR_BANDS);
        program.bands(EARTH_LINE, EARTH_BAND, EARTH_ROW, EARTH_BANDS);
    }

    /** The row of the palette each line of the frame takes. */
    private final LineProgram program = new LineProgram(HEIGHT);
    /** The rows of a sheet of actors. */
    private final LineProgram sheet = new LineProgram(HEIGHT);
    /** The shift of each line of the frame. */
    private final LineScroll scroll = new LineScroll(HEIGHT);
    /** Layer of the water. */
    private final int layer;
    /** Frame line of the surface of the water of the last frame resolved. */
    private int waterLine = HEIGHT;
    /** Phase of the wave of the last frame resolved, in lines. */
    private double phase;

    /**
     * Creates the reference.
     *
     * @param layer The layer of the water.
     */
    WaterReference(int layer)
    {
        this.layer = layer;
    }

    /**
     * Writes the colors of the lines of a frame, and places the water, as {@code Raster.resolve} does; the program of
     * a sheet of actors as {@code SheetRaster.resolve} does.
     *
     * @param cameraLine The world line shown by the top line of the frame, from the top of the level.
     * @param time The time of the background, in seconds.
     */
    void resolve(int cameraLine, double time)
    {
        final int surface = WATER_LINE + (int) Math.round(TIDE * Math.sin(2.0 * Math.PI * time / TIDE_SECONDS));
        waterLine = Math.clamp((long) surface - cameraLine, 0, HEIGHT);
        phase = Math.floor(time * RIPPLE_SPEED);
        program.clear();
        writeLand(program, cameraLine);
        program.split(surface, WATER_ROW + WATER_BANDS - 1);
        program.bands(surface, WATER_BAND, WATER_ROW, WATER_BANDS);
        sheet.clear();
        sheet.setCameraY(cameraLine);
        sheet.split(surface, WATER_BANDS);
        sheet.bands(surface, WATER_BAND, 1, WATER_BANDS);
    }

    /**
     * Draws the water of the last frame resolved, as {@code Raster.renderWater} does.
     *
     * @param commands The render commands of the frame.
     * @param white The white image.
     */
    void renderWater(CommandBuffer commands, Image white)
    {
        scroll.clear();
        if (waterLine < HEIGHT)
        {
            final float width = (float) ((double) WIDTH / white.getWidth());
            final int depth = HEIGHT - waterLine;
            commands.add(white.getTexture(), 0, 0, white.getWidth(), white.getHeight())
                    .position(0.0F, (float) waterLine)
                    .scale(width, (float) ((double) depth / white.getHeight()))
                    .tint(TINT)
                    .alpha(TINT_ALPHA)
                    .layer(layer);
            commands.add(white.getTexture(), 0, 0, white.getWidth(), white.getHeight())
                    .position(0.0F, (float) waterLine)
                    .scale(width, (float) (1.0 / white.getHeight()))
                    .tint(SURFACE)
                    .alpha(SURFACE_ALPHA)
                    .layer(layer);
            scroll.wave(waterLine, HEIGHT, RIPPLE, RIPPLE_LENGTH, phase, RIPPLE_STRIP);
            scroll.render(commands, layer);
        }
    }

    /**
     * Returns the frame line of the surface of the last frame resolved.
     *
     * @return The first line of the frame under water, the height of the frame when the water is under it.
     */
    int getWaterLine()
    {
        return waterLine;
    }

    /**
     * Returns the line program of the tiles.
     *
     * @return The program of the last frame resolved.
     */
    LineProgram getProgram()
    {
        return program;
    }

    /**
     * Returns the line program of a sheet of actors.
     *
     * @return The program of the last frame resolved.
     */
    LineProgram getSheet()
    {
        return sheet;
    }

    /**
     * Returns the shift of a line of the frame by the wave of the last water drawn.
     *
     * @param line The frame line.
     * @return The shift in pixels, positive to the right, {@code 0} above the water.
     */
    int getShift(int line)
    {
        return scroll.getOffset(line);
    }
}
