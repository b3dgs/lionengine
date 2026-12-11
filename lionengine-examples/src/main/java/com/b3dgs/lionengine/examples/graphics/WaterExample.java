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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.Water;
import com.b3dgs.lionengine.graphics.WaterDefinition;
import com.b3dgs.lionengine.graphics.WaterLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A water read from its definition file, placed in a line program and drawn through the render commands, then given a
 * new definition that raises its surface while it runs (REQ-EDIT-002, REQ-DEF-002, REQ-RASTER-003, REQ-RASTER-004,
 * REQ-DOC-001, ADR-0357).
 *
 * <p>
 * The file {@code graphics/water/pond.json} is of format {@code lionengine.water}, version 1, every member written:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.water",
 *   "version": 1,
 *   "line": 400,
 *   "band": 6,
 *   "tide": { "lines": 3, "seconds": 4.0 },
 *   "ripple": { "amplitude": 2.0, "length": 12.0, "speed": 16.0, "strip": 2 },
 *   "tint": { "color": "#2C7FD0", "opacity": 0.25 },
 *   "surface": { "color": "#E8F6FF", "opacity": 0.8 },
 *   "layer": 1
 * }
 * </pre>
 *
 * <p>
 * The level is {@value #LEVEL_LINES} lines high and the camera shows its bottom, the level line
 * {@value #CAMERA_LINE} at the top of the {@value #WIDTH} by {@value #HEIGHT} frame: the surface at rest, the level
 * line {@code 400}, is the frame line {@code 280}, and the tide moves it by {@code 3} lines every {@code 4} seconds. A
 * step is {@link #update(double)}: the time of the water goes on. A frame is {@link #render(CommandBuffer)}: the water
 * is resolved at the camera line and the time, written into the line program of the frame, {@value #BANDS} bands of
 * the rows {@value #FIRST_ROW} to {@value #DEEP_ROW} from the surface and the row {@value #DEEP_ROW} under them, then
 * drawn after the layer {@code 1} of the game: the stage of the ripple, the tint over the frame from the surface down
 * and the surface line, from a white image of one pixel. A game gives the program to the line palettes of its tiles
 * and of its sprites, as {@code RasterEffectsExample} does; here the test reads its rows.
 * </p>
 *
 * <p>
 * {@link #raise()} reads {@code graphics/water/pond-raised.json}, the same water at rest on the level line
 * {@code 360}, and gives it to the water, as the live reloader of a file changed in the editor does: the next frame
 * draws the surface {@code 40} lines higher. Headless: the caller owns the resources and the image cache, and gives the
 * command buffer; {@link #close()} releases the white image and closes the water.
 * </p>
 *
 * @since 11.0.0
 */
public final class WaterExample implements AutoCloseable
{
    /** Key of the water file. */
    public static final ResourceKey POND = new ResourceKey("graphics/water/pond.json");
    /** Key of the water file with a higher surface. */
    public static final ResourceKey RAISED = new ResourceKey("graphics/water/pond-raised.json");
    /** Width of the logical frame, in pixels: the size of the showcase games. */
    public static final int WIDTH = 640;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 360;
    /** Height of the level, in lines. */
    public static final int LEVEL_LINES = 480;
    /** Level line at the top of the frame: the camera shows the bottom of the level. */
    public static final int CAMERA_LINE = LEVEL_LINES - HEIGHT;
    /** Row of the palette of the first band of the water. */
    public static final int FIRST_ROW = 1;
    /** Number of bands of the water. */
    public static final int BANDS = 4;
    /** Row of the palette of the deepest water, under the last band: the row of the last band. */
    public static final int DEEP_ROW = FIRST_ROW + BANDS - 1;
    /** Discriminator of the white image, derived from the key of the water file. */
    private static final String DISCRIMINATOR = "white";
    /** Color of the white image. */
    private static final int WHITE_COLOR = 0xFFFFFFFF;

    /**
     * Creates the white image of one pixel.
     *
     * @return The pixels.
     */
    private static PixelBuffer white()
    {
        final PixelBuffer pixels = new PixelBuffer(1, 1);
        pixels.setPixel(0, 0, WHITE_COLOR);
        return pixels;
    }

    /** The resources of the files. */
    private final Resources resources;
    /** The white image, tinted by the water. */
    private final Image white;
    /** The line program of the frame. */
    private final LineProgram program = new LineProgram(HEIGHT);
    /** The water. */
    private final Water water;
    /** Time of the water, in seconds. */
    private double time;

    /**
     * Creates the example: reads the water file, builds the water and its white image.
     *
     * @param resources The resources of the files, the folder of the examples (never {@code null}).
     * @param cache The image cache of the game, on the thread that owns it (never {@code null}).
     * @throws com.b3dgs.lionengine.DefinitionException If the file is invalid.
     */
    public WaterExample(Resources resources, ImageCache cache)
    {
        super();

        this.resources = resources;
        // #region water-load
        final WaterDefinition pond = WaterLoader.load(resources, POND);
        water = new Water(pond, HEIGHT);
        // #endregion water-load
        white = cache.add(POND, DISCRIMINATOR, white());
    }

    /**
     * Plays a step: the time of the water goes on.
     *
     * @param seconds The step, in seconds.
     */
    public void update(double seconds)
    {
        time += seconds;
    }

    /**
     * Draws a frame at the time of the last step: the water resolved, written into the line program, then drawn.
     *
     * @param commands The render commands of the frame (never {@code null}).
     */
    public void render(CommandBuffer commands)
    {
        // #region water-frame
        water.resolve(CAMERA_LINE, time);
        program.clear();
        program.setCameraY(CAMERA_LINE);
        water.apply(program, DEEP_ROW, FIRST_ROW, BANDS);
        water.render(commands, white, WIDTH);
        // #endregion water-frame
    }

    /**
     * Gives the water the file with a higher surface: the next frame draws it.
     *
     * @throws com.b3dgs.lionengine.DefinitionException If the file is invalid.
     */
    public void raise()
    {
        // #region water-definition
        final WaterDefinition raised = WaterLoader.load(resources, RAISED);
        water.setDefinition(raised);
        // #endregion water-definition
    }

    /**
     * Returns the water.
     *
     * @return The water, for its surface and the shifts of its lines.
     */
    public Water getWater()
    {
        return water;
    }

    /**
     * Returns the line program of the last frame.
     *
     * @return The program, for its rows.
     */
    public LineProgram getProgram()
    {
        return program;
    }

    /**
     * Returns the time of the water.
     *
     * @return The time of the last step, in seconds.
     */
    public double getTime()
    {
        return time;
    }

    /**
     * Closes the water and releases the white image. Idempotent.
     */
    @Override
    public void close()
    {
        if (!water.isClosed())
        {
            water.close();
            white.release();
        }
    }
}
