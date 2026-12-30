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
package com.b3dgs.lionengine.examples.tilemap;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.pathfinding.GridPath;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.tilemap.TileLayout;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Runs {@link IsometricMapExample} and {@link HexagonalMapExample} on the pixels of the AWT renderer, without display
 * (REQ-DOC-001, REQ-MAP-026, REQ-MAP-029, REQ-MAP-030, REQ-SPRITE-023,
 * REQ-PATH-006).
 */
final class ShapedMapsExampleTest
{
    /** The color of the body of the walker. */
    private static final int WALKER = 0xFFD03040;
    /** The color of the way. */
    private static final int WAY = 0xFFF0D060;

    /** Horizontal place of the lamp: the middle of the cell {@code (3, 3)}. */
    private static final int LAMP_X = 112;
    /** Vertical place of the lamp: 32 pixels under the lowest corner of this cell. */
    private static final int LAMP_Y = IsometricMapExample.HEIGHT - ShapedTiles.EARTH - 56 + 32;

    /** The renderer. */
    private AwtRenderBackend backend;
    /** The sheets. */
    private SheetGroup group;

    /**
     * Creates the renderer of a frame, its images and its sheets.
     *
     * @param width The width of the frame.
     * @param height The height of the frame.
     */
    private void prepare(int width, int height)
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          Collections.emptyList());
        final HeadlessPlatform platform = new HeadlessPlatform(width, height, request, new Log().getSink());
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        group = ShapedTiles.createGroup(backend.getTextureStore());
    }

    /**
     * Releases the sheets.
     */
    @AfterEach
    void release()
    {
        group.release();
    }

    /**
     * Presents commands and reads the frame.
     *
     * @param commands The commands.
     * @return The pixels.
     */
    private int[] capture(CommandBuffer commands)
    {
        final int[] pixels = new int[commands.getLogicalWidth() * commands.getLogicalHeight()];
        backend.present(commands);
        backend.capture(FrameSource.LOGICAL, pixels);
        return pixels;
    }

    /**
     * Counts the pixels of a color.
     *
     * @param pixels The pixels.
     * @param color The color.
     * @return The number.
     */
    private static int count(int[] pixels, int color)
    {
        int count = 0;
        for (final int pixel : pixels)
        {
            if (pixel == color)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Draws the town.
     *
     * @param town The town.
     * @return The pixels.
     */
    private int[] draw(IsometricMapExample town)
    {
        final CommandBuffer commands = new CommandBuffer(IsometricMapExample.WIDTH, IsometricMapExample.HEIGHT, 128);
        town.render(commands);
        return capture(commands);
    }

    /**
     * A tower in front of the walker hides it, one behind does not, and one removed shows it again; the pointer finds
     * the cells of the flat ground and of the hill.
     */
    @Test
    void testIsometric()
    {
        prepare(IsometricMapExample.WIDTH, IsometricMapExample.HEIGHT);
        final IsometricMapExample town = new IsometricMapExample(group);
        town.setWalker(3.5, 2.5);
        final int whole = count(draw(town), WALKER);
        assertNotEquals(0, whole);

        town.build(3, 3, IsometricMapExample.TOWER);
        town.build(2, 6, IsometricMapExample.HOUSE);
        town.build(6, 6, IsometricMapExample.TOWER);
        assertEquals(whole, count(draw(town), WALKER));
        town.build(4, 1, IsometricMapExample.TOWER);
        town.build(3, 1, IsometricMapExample.TOWER);
        assertNotEquals(whole, count(draw(town), WALKER));
        town.build(3, 1, TileMap.EMPTY);
        town.build(4, 1, TileMap.EMPTY);
        assertEquals(whole, count(draw(town), WALKER));

        final TileLayout layout = town.getLayout();
        for (final int place : new int[] {2, IsometricMapExample.HILL_TOP})
        {
            final double x = layout.getCellLeft(place, place) + layout.getCellWidth() / 2.0;
            final int raised = place == IsometricMapExample.HILL_TOP ? 2 * IsometricMapExample.HILL : 0;
            final double y = IsometricMapExample.HEIGHT
                             - ShapedTiles.EARTH
                             - layout.getCellBottom(place, place)
                             - layout.getCellHeight() / 2.0
                             - raised;
            assertEquals(place, layout.getColumn(town.pick(x, y)));
            assertEquals(place, layout.getRow(town.pick(x, y)));
        }
        assertEquals(TileLayout.NONE, town.pick(0.0, 0.0));
        town.close();
    }

    /**
     * At night the face of a tower in front of the lamp is lit up to its top, the ground behind it is dark, and lit
     * again without the tower.
     */
    @Test
    void testNight()
    {
        prepare(IsometricMapExample.WIDTH, IsometricMapExample.HEIGHT);
        final IsometricMapExample town = new IsometricMapExample(group);
        final int[] open = drawNight(town);
        town.build(3, 3, IsometricMapExample.TOWER);
        town.build(1, 4, IsometricMapExample.HOUSE);
        town.build(5, 5, IsometricMapExample.HOUSE);
        final int[] built = drawNight(town);
        town.close();

        // The middle of the tower, 4 pixels under the top of its walls, then the ground behind its roof.
        final int middle = LAMP_X;
        final int foot = LAMP_Y - 32;
        final int face = red(built, middle - 4, foot - 20);
        final int behind = red(built, middle, foot - 52);
        assertTrue(face > 70, "Face: " + face);
        final int lit = red(open, middle, foot - 52);
        assertTrue(lit > 2 * behind, "Behind: " + behind + ", without the tower: " + lit);
    }

    /**
     * Draws the town at night, the lamp in front of the cell {@code (3, 3)}.
     *
     * @param town The town.
     * @return The pixels.
     */
    private int[] drawNight(IsometricMapExample town)
    {
        final CommandBuffer commands = new CommandBuffer(IsometricMapExample.WIDTH, IsometricMapExample.HEIGHT, 128);
        town.renderNight(commands, LAMP_X, LAMP_Y);
        return capture(commands);
    }

    /**
     * Returns the red of a pixel of the town.
     *
     * @param pixels The pixels.
     * @param x The horizontal place.
     * @param y The vertical place, Y down.
     * @return The red.
     */
    private static int red(int[] pixels, int x, int y)
    {
        return pixels[y * IsometricMapExample.WIDTH + x] >> 16 & 0xFF;
    }

    /**
     * A road placed joins the roads around it, and one removed is forgotten by them; the grass never joins a road.
     */
    @Test
    void testRoads()
    {
        prepare(IsometricMapExample.WIDTH, IsometricMapExample.HEIGHT);
        final IsometricMapExample town = new IsometricMapExample(group);
        final int east = 2;
        final int west = 8;
        assertEquals(east | west, town.getRoad(3, 2));
        assertEquals(-1, town.getRoad(3, 3));
        final int[] before = draw(town);

        town.placeRoad(3, 3);
        town.placeRoad(3, 4);
        assertEquals(1 | east | west, town.getRoad(3, 2));
        assertEquals(1 | 4, town.getRoad(3, 3));
        assertEquals(4, town.getRoad(3, 4));
        assertFalse(Arrays.equals(before, draw(town)));

        town.removeRoad(3, 3);
        assertEquals(east | west, town.getRoad(3, 2));
        assertEquals(0, town.getRoad(3, 4));
        town.removeRoad(3, 4);
        assertArrayEquals(before, draw(town));
        town.close();
    }

    /**
     * A hexagon is deep once water is on its six sides, and the unit goes round it.
     */
    @Test
    void testFlood()
    {
        prepare(1, 1);
        final HexagonalMapExample map = new HexagonalMapExample(group);
        for (final int[] cell : new int[][] {{1, 1}, {2, 1}, {1, 0}, {2, 0}, {0, 1}, {1, 2}})
        {
            assertFalse(map.isDeep(1, 1));
            map.flood(cell[0], cell[1]);
        }
        assertFalse(map.isDeep(1, 1));
        map.flood(2, 2);
        assertTrue(map.isDeep(1, 1));
        assertEquals(0, click(map, 1, 1).getLength());
        map.close();
    }

    /**
     * The way goes round the water by neighbors and is drawn; the water and the outside give none.
     */
    @Test
    void testHexagonal()
    {
        final int probe = 1;
        prepare(probe, probe);
        final HexagonalMapExample sizes = new HexagonalMapExample(group);
        final int width = sizes.getWidth();
        final int height = sizes.getHeight();
        sizes.close();
        group.release();
        prepare(width, height);
        final HexagonalMapExample map = new HexagonalMapExample(group);

        final GridPath path = click(map, 4, 3);
        assertEquals(4, path.getX(path.getLength() - 1));
        assertEquals(3, path.getY(path.getLength() - 1));
        final CommandBuffer commands = new CommandBuffer(width, height, 128);
        map.render(commands);
        assertEquals(HexagonalMapExample.COLUMNS * HexagonalMapExample.ROWS + path.getLength(), commands.size());
        assertNotEquals(0, count(capture(commands), WAY));

        assertEquals(0, click(map, 3, 2).getLength());
        assertEquals(0, map.click(0, 0, 0.0, 0.0).getLength());
        commands.clear();
        map.render(commands);
        assertEquals(0, count(capture(commands), WAY));
        map.close();
    }

    /**
     * Clicks the middle of a hexagon, the unit on the bottom-left one.
     *
     * @param map The map.
     * @param tx The column.
     * @param ty The row.
     * @return The way.
     */
    private static GridPath click(HexagonalMapExample map, int tx, int ty)
    {
        final TileLayout layout = map.getLayout();
        return map.click(0,
                         0,
                         layout.getCellLeft(tx, ty) + layout.getCellWidth() / 2.0,
                         map.getHeight() - layout.getCellBottom(tx, ty) - layout.getCellHeight() / 2.0);
    }
}
