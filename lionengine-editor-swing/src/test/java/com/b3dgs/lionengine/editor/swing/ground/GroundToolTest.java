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
package com.b3dgs.lionengine.editor.swing.ground;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.plaf.basic.BasicArrowButton;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.swing.GameToolPress;
import com.b3dgs.lionengine.editor.swing.GroundSurface;
import com.b3dgs.lionengine.editor.swing.ToolBench;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test the ground brush on the small world of {@link GroundWorld}, without a window.
 */
final class GroundToolTest
{
    /** An empty cell. */
    private static final int NONE = GroundWorld.NONE;
    /** A row where nothing is. */
    private static final int ROW = 5;

    /** The grounds. */
    private final GroundLibrary library = new GroundLibrary();
    /** The data folder. */
    @TempDir
    private Path folder;
    /** The tab. */
    private ToolBench bench;
    /** The tool. */
    private GroundTool tool;

    /**
     * Open the level, its grounds learnt.
     * 
     * @throws IOException If it cannot be read.
     */
    @BeforeEach
    void open() throws IOException
    {
        GroundWorld.write(folder);
        bench = GroundWorld.open(folder, GroundWorld.LEVEL);
        GroundWorld.learn(library, bench, GroundWorld.GROUNDS);
        tool = new GroundTool(bench, library);
        bench.show(tool);
    }

    /**
     * Get cells of the level.
     * 
     * @param x The first column.
     * @param y The row.
     * @param count The columns.
     * @return The tiles.
     */
    private int[] getRow(int x, int y, int count)
    {
        return GroundWorld.getRow(bench, x, y, count);
    }

    /**
     * Test what is learnt: one ground with its floors and its slopes.
     */
    @Test
    void testLearnt()
    {
        final GroundSet set = library.get(GroundWorld.GROUNDS);

        assertEquals(1, set.examples().size());
        assertEquals(List.of(-2, -1, 1, 2), List.copyOf(set.examples().get(0).styles().getFirst().getSlopes()));
        assertEquals("floors, slopes 2x y, x y", set.examples().get(0).describe());
        assertNull(set.skyline());
        assertEquals("Ground brush", tool.getName());
        assertNotNull(tool.getIcon());
        assertFalse(tool.getUse().isEmpty());
        assertNull(tool.getProperties());
    }

    /**
     * Test that a floor has its borders all around and nothing that stands on it, whatever its look, and that it is
     * undone.
     */
    @Test
    void testFloor()
    {
        bench.drag(false, 24.0, ROW + 1.0, 28.0, ROW + 1.0, 32.0, ROW + 1.2);

        for (int i = 0; i < 6; i++)
        {
            assertArrayEquals(new int[]
            {
                NONE, 1, 0, 0, 0, 0, 0, 0, 2, NONE
            }, getRow(23, ROW, 10));
            final int left = getRow(24, ROW - 1, 1)[0];
            assertTrue(left == GroundWorld.LEFT || left == GroundWorld.BOTTOM_LEFT, "Left border " + left);
            final int right = getRow(31, ROW - 1, 1)[0];
            assertTrue(right == GroundWorld.RIGHT || right == GroundWorld.BOTTOM_RIGHT, "Right border " + right);
            tool.redraw();
        }
        while (bench.getChanges() > 0)
        {
            bench.undo();
        }
        assertEquals(NONE, getRow(24, ROW, 1)[0]);
    }

    /**
     * Test that a ground goes on over a slope, joined as in the maps.
     */
    @Test
    void testSlope()
    {
        bench.drag(false, 22.0, ROW + 1.0, 26.0, ROW + 1.0);
        bench.drag(false, 26.0, ROW + 1.0, 28.0, ROW + 3.0);
        bench.drag(false, 28.0, ROW + 3.0, 32.0, ROW + 3.0);

        assertEquals(3, bench.getChanges(), bench.getMessage());
        assertEquals(GroundWorld.UP, getRow(26, ROW + 1, 1)[0]);
        assertEquals(GroundWorld.UP, getRow(27, ROW + 2, 1)[0]);
        assertEquals(GroundWorld.TOP, getRow(28, ROW + 2, 1)[0]);
        assertEquals(GroundWorld.TOP_RIGHT, getRow(31, ROW + 2, 1)[0]);
    }

    /**
     * Test that a floor drawn over a filled ground is filled too, from a side to the other.
     * 
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testOverGround() throws IOException
    {
        bench = GroundWorld.open(folder, "levels/hills.json");
        tool = new GroundTool(bench, library);
        bench.show(tool);

        bench.drag(false, 0.0, 5.0, 4.0, 5.0);

        assertEquals(1, bench.getChanges(), bench.getMessage());
        for (int y = 0; y < 4; y++)
        {
            for (final int value : getRow(1, y, 3))
            {
                assertNotEquals(NONE, value, "Row " + y);
            }
        }
    }

    /**
     * Test that the brush refuses a way the ground has not, and says which it has.
     */
    @Test
    void testRefused()
    {
        bench.drag(false, 24.0, 4.0, 26.0, 12.0);
        assertEquals("This ground does not go that way. It has: floors, slopes 2x y, x y", bench.getMessage());
        bench.click(24.0, 4.0);
        assertEquals("Drag to draw a ground: its length and its slope follow the pointer", bench.getMessage());
        tool.redraw();
        assertEquals(0, bench.getChanges());
    }

    /**
     * Test that the middle of a ground erased leaves two grounds with their borders, and that nothing erased is told.
     */
    @Test
    void testErase()
    {
        bench.drag(true, 43.0, 11.0, 46.0, 11.0);

        assertArrayEquals(new int[]
        {
            1, 0, 2, NONE, NONE, NONE, 1, 0, 0, 2
        }, getRow(40, 10, 10));

        tool.getControls().setErasing(true);
        bench.drag(false, 24.0, 4.0, 30.0, 4.0);
        assertEquals(1, bench.getChanges());
        assertNotNull(bench.getMessage());
        tool.cancel();
        assertFalse(tool.getControls().isErasing());
    }

    /**
     * Test the drawing of the pointer and of a drag.
     */
    @Test
    void testDraw()
    {
        tool.move(new GameToolPress(24.0, 6.0, 0.1, 0, false));
        assertFalse(bench.draw().isEmpty());
        tool.press(new GameToolPress(24.0, 6.0, 0.1, 1, false));
        tool.drag(new GameToolPress(30.0, 6.0, 0.1, 1, false));
        assertTrue(bench.draw().contains("tile"));
        tool.cancel();
        assertEquals(0, bench.getChanges());
    }

    /**
     * Test that a place cut by hand teaches nothing, and that one the maps repeat does.
     * 
     */
    @Test
    void testOdd()
    {
        final GroundTiles tiles = library.get(GroundWorld.GROUNDS).pairs().getTiles();
        final int none = tiles.getNone();
        final GroundMap once = new GroundMap(12, 6, none);
        once.set(3, 3, GroundWorld.TOP, 0);
        once.set(3, 2, GroundWorld.INSIDE, 0);
        final GroundMap twice = once.copy();
        twice.set(8, 2, GroundWorld.TOP, 0);
        twice.set(8, 1, GroundWorld.INSIDE, 0);

        assertTrue(new GroundPairs(tiles, List.of(once)).getBeside(GroundWorld.TOP, none) > 0.0);
        assertEquals(0.0, new GroundPairs(tiles, List.of(twice)).getBeside(GroundWorld.TOP, none));
        assertEquals(0.0, new GroundPairs(tiles, List.of(once)).getOver(GroundWorld.INSIDE, GroundWorld.TOP));
    }

    /**
     * Test that a ground the maps cut at several places teaches no border there, when it goes on nearly everywhere
     * else, but that the top of a floor is one.
     */
    @Test
    void testCut()
    {
        final GroundTiles tiles = library.get(GroundWorld.GROUNDS).pairs().getTiles();
        final int none = tiles.getNone();
        final GroundMap map = new GroundMap(40, 20, none);
        for (int x = 4; x < 14; x++)
        {
            map.set(x, 10, GroundWorld.TOP, 0);
            for (int y = x < 7 ? 9 : 1; y < 10; y++)
            {
                map.set(x, y, GroundWorld.INSIDE, 0);
            }
        }
        final GroundPairs pairs = new GroundPairs(tiles, List.of(map));

        assertTrue(pairs.getOver(none, GroundWorld.INSIDE) > 0.0);
        assertTrue(pairs.getBeside(GroundWorld.INSIDE, none) > 0.0);
        assertEquals(0.0, pairs.getOver(GroundWorld.TOP, none));
        assertEquals(0.0, pairs.getOver(GroundWorld.INSIDE, GroundWorld.INSIDE));
    }

    /**
     * Test the clouds: their top follows the hand with pieces that join as in the map, another look is drawn, and the
     * eraser takes them away.
     * 
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testSkyline() throws IOException
    {
        final ToolBench sky = GroundWorld.open(folder, GroundWorld.SKY);
        final GroundSet set = GroundWorld.learn(library, sky, GroundWorld.CLOUDS);
        final GroundTool clouds = new GroundTool(sky, library);
        sky.show(clouds);

        assertNotNull(set.skyline());
        assertFalse(set.skyline().isFixed());
        assertEquals("a skyline whose height follows the hand", set.examples().get(0).describe());

        sky.drag(false, 10.0, 4.5, 20.0, 4.5, 30.0, 2.5);
        assertEquals(1, sky.getChanges(), sky.getMessage());
        assertJoined(set, sky);
        final int[] tops = GroundWorld.getRow(sky, 14, 5, 4);
        assertArrayEquals(new int[]
        {
            0, 0, 0, 0
        }, tops);
        assertNotEquals(0, GroundWorld.getRow(sky, 16, 2, 1)[0]);

        clouds.redraw();
        assertJoined(set, sky);
        sky.drag(true, 0.0, 4.0, GroundWorld.WIDTH, 4.0);
        assertArrayEquals(new int[10], GroundWorld.getRow(sky, 20, 0, 10));
        sky.drag(true, 0.0, 4.0, GroundWorld.WIDTH, 4.0);
        assertEquals("No ground to erase here", sky.getMessage());
    }

    /**
     * Check that every pair of tiles of a level is one of the maps.
     * 
     * @param set The grounds.
     * @param shown The tab.
     */
    private static void assertJoined(GroundSet set, ToolBench shown)
    {
        for (int y = 0; y < GroundWorld.HEIGHT; y++)
        {
            final int[] row = GroundWorld.getRow(shown, 0, y, GroundWorld.WIDTH);
            for (int x = 1; x < row.length; x++)
            {
                assertEquals(0.0, set.pairs().getBeside(row[x - 1], row[x]), "Join at " + x + ", " + y);
            }
        }
    }

    /**
     * Test that the grounds are learnt away from the window, and that a tileset that cannot be is told.
     * 
     * @throws Exception If a file cannot be read.
     */
    @Test
    void testLearning() throws Exception
    {
        final GroundTool early = new GroundTool(bench, new GroundLibrary());
        bench.show(early);
        bench.drag(false, 24.0, 6.0, 30.0, 6.0);
        assertEquals("The grounds of this tileset are being learnt", bench.getMessage());
        GroundWorld.waitFor(() -> early.getControls().getStyle() != null);
        bench.drag(false, 24.0, 6.0, 30.0, 6.0);
        assertEquals(1, bench.getChanges());

        Files.delete(folder.resolve("tiles/ground.png"));
        final GroundTool broken = new GroundTool(bench, new GroundLibrary());
        bench.show(broken);
        GroundWorld.waitFor(() -> ToolBench.findAll(broken.getPalette(), JLabel.class)
                                           .stream()
                                           .anyMatch(label -> label.getText() != null
                                                              && label.getText().contains("cannot be learnt")));
    }

    /**
     * Test that only the models teach when there are some, and that the buttons have a name for the screen readers.
     * 
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testModels() throws IOException
    {
        final GroundLibrary none = new GroundLibrary((tileset, tile, marks) -> null, level -> true);
        assertTrue(GroundWorld.learn(none, bench, GroundWorld.GROUNDS).getStyles().isEmpty());
        final GroundLibrary drawn = new GroundLibrary((tileset, tile, marks) -> GroundSurface
            .of(tileset, tile), level -> false);
        assertEquals(1, GroundWorld.learn(drawn, bench, GroundWorld.GROUNDS).getStyles().size());
        assertNull(drawn.get(new ResourceKey("tiles/other.json")));
        for (final JButton button : ToolBench.findAll(tool.getPalette(), JButton.class))
        {
            final boolean arrow = button instanceof BasicArrowButton;
            assertTrue(arrow || !button.getAccessibleContext().getAccessibleName().isEmpty());
        }
    }
}
