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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Zoomed viewports of {@code render-opengl} on the OpenGL ES 2.0 context of a device (ADR-0351, REQ-SPRITE-018): four
 * viewports, at the zooms {@code 0.75}, {@code 1.25}, {@code 1.5} and {@code 2}, each filled with a grid of tiles
 * placed on whole positions before the zoom, and a heads-up display square added after
 * {@link CommandBuffer#resetViewport()} across their edges. Each pixel inside a viewport shows the tile whose zoomed
 * square holds its center, without gap or overlap between the tiles; the clip is the rectangle of the viewport; the
 * square is drawn at its own size. The edges of the zoomed tiles are whole pixels at these zooms, so every pixel is
 * compared exactly. The surface is read back on the GL thread right after a present, and each logical pixel is read at
 * its center. The same rules are checked on {@code render-awt} and on desktop OpenGL by {@code ZoomBackendContract}
 * of the {@code render-api} test JAR.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidZoomParityTest
{
    /** Logical frame width. */
    static final int WIDTH = 100;
    /** Logical frame height. */
    static final int HEIGHT = 72;
    /** Frames presented before a capture. */
    private static final int SETTLE = 4;
    /** Side of a tile, in texels. */
    private static final int TILE = 8;
    /** Color of the frame under the viewports, which a seam or a pixel outside a viewport shows. */
    private static final int MARK = 0xFF00FF00;
    /** First color of the tiles. */
    private static final int RED = 0xFFFF0000;
    /** Second color of the tiles. */
    private static final int BLUE = 0xFF0000FF;
    /** Color of the heads-up display square. */
    private static final int HUD = 0xFFFFFF00;
    /** Viewports: x, y, width, height of each, in logical-frame pixels. */
    private static final int[][] VIEWPORTS =
    {
        {
            2, 2, 46, 32
        },
        {
            52, 2, 46, 32
        },
        {
            2, 38, 46, 32
        },
        {
            52, 38, 46, 32
        }
    };
    /** Zoom of each viewport. */
    private static final float[] ZOOMS =
    {
        0.75F, 1.25F, 1.5F, 2.0F
    };
    /** Heads-up display square: x, y, width, height, in logical-frame pixels. */
    private static final int[] SQUARE =
    {
        40, 30, 20, 10
    };

    /**
     * Fills the commands of the frame.
     *
     * @param textures The texture store of the renderer.
     * @param commands The commands.
     */
    static void fill(TextureStore textures, CommandBuffer commands)
    {
        commands.add(textures.create(1, 1, new int[]
        {
            MARK
        }), 0, 0, 1, 1).scale((float) WIDTH, (float) HEIGHT);
        final int[] sheet = new int[2 * TILE * TILE];
        for (int i = 0; i < sheet.length; i++)
        {
            sheet[i] = i % (2 * TILE) < TILE ? RED : BLUE;
        }
        final int tiles = textures.create(2 * TILE, TILE, sheet);
        for (int v = 0; v < VIEWPORTS.length; v++)
        {
            final int[] viewport = VIEWPORTS[v];
            commands.setViewport(new Viewport(viewport[0], viewport[1], viewport[2], viewport[3], ZOOMS[v]));
            final int columns = (int) Math.ceil(viewport[2] / (TILE * ZOOMS[v])) + 1;
            final int rows = (int) Math.ceil(viewport[3] / (TILE * ZOOMS[v])) + 1;
            for (int row = 0; row < rows; row++)
            {
                for (int column = 0; column < columns; column++)
                {
                    commands.add(tiles, (column + row) % 2 * TILE, 0, TILE, TILE)
                            .position((float) (column * TILE), (float) (row * TILE));
                }
            }
        }
        commands.resetViewport();
        commands.add(textures.create(1, 1, new int[]
        {
            HUD
        }), 0, 0, 1, 1).position((float) SQUARE[0], (float) SQUARE[1]).scale((float) SQUARE[2], (float) SQUARE[3]);
    }

    /**
     * Computes the expected color of a pixel: the square, else the tile whose zoomed square holds the center of the
     * pixel in the viewport that holds the pixel, else the color under the viewports.
     *
     * @param x The column of the pixel.
     * @param y The row of the pixel.
     * @return The color.
     */
    static int expected(int x, int y)
    {
        if (x >= SQUARE[0] && x < SQUARE[0] + SQUARE[2] && y >= SQUARE[1] && y < SQUARE[1] + SQUARE[3])
        {
            return HUD;
        }
        for (int v = 0; v < VIEWPORTS.length; v++)
        {
            final int[] viewport = VIEWPORTS[v];
            if (x >= viewport[0] && x < viewport[0] + viewport[2] && y >= viewport[1] && y < viewport[1] + viewport[3])
            {
                final double side = TILE * (double) ZOOMS[v];
                final int column = (int) Math.floor((x + 0.5 - viewport[0]) / side);
                final int row = (int) Math.floor((y + 0.5 - viewport[1]) / side);
                return (column + row) % 2 == 0 ? RED : BLUE;
            }
        }
        return MARK;
    }

    /**
     * Compares a frame with the expected colors.
     *
     * @param frame The colors of the frame pixels, by row.
     * @return The first mismatches, empty if every pixel is the expected one.
     */
    static List<String> compare(int[] frame)
    {
        final List<String> mismatches = new ArrayList<>();
        for (int i = 0; i < frame.length && mismatches.size() < 10; i++)
        {
            final int wanted = expected(i % WIDTH, i / WIDTH);
            if ((frame[i] & 0xFFFFFF) != (wanted & 0xFFFFFF))
            {
                mismatches.add(i % WIDTH + "," + i / WIDTH + ": " + Integer.toHexString(frame[i]) + " not "
                               + Integer.toHexString(wanted));
            }
        }
        return mismatches;
    }

    /**
     * Creates the test.
     */
    public AndroidZoomParityTest()
    {
        super();
    }

    /**
     * Each pixel of the frame is the expected one: the tiles of each zoomed viewport meet without gap or overlap and
     * stay inside its rectangle, and the square added after the reset of the viewport is drawn at its own size
     * (REQ-SPRITE-018).
     */
    @Test
    public void testZoomParity()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of());
        final SurfaceGame game = new SurfaceGame(WIDTH, HEIGHT, request, AndroidZoomParityTest::fill);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            scenario.onActivity(game::start);
            assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= SETTLE && game.surfaceWidth > 0));
            final int[] surface = game.capture();
            assertNotNull(surface);

            final PresentationGeometry geometry = game.geometry;
            final int[] frame = new int[WIDTH * HEIGHT];
            for (int i = 0; i < frame.length; i++)
            {
                final int x = geometry.x() + (int) ((i % WIDTH + 0.5) * geometry.scaleX());
                final int y = geometry.y() + (int) ((i / WIDTH + 0.5) * geometry.scaleY());
                frame[i] = surface[y * game.surfaceWidth + x];
            }
            assertEquals(List.of(), compare(frame));
        }
    }
}
