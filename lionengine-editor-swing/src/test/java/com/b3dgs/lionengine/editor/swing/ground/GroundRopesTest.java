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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.swing.GameToolPress;
import com.b3dgs.lionengine.editor.swing.ToolBench;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * Test the ropes, drawn level or not with a single choice, and the objects a part of which is in a tile of the ground.
 */
final class GroundRopesTest
{
    /** An empty cell. */
    private static final int NONE = GroundWorld.NONE;

    /** The grounds. */
    private final GroundLibrary library = new GroundLibrary();
    /** The data folder. */
    @TempDir
    private Path folder;
    /** The tab. */
    private ToolBench bench;
    /** What is learnt. */
    private GroundSet set;
    /** The map of the level. */
    private GroundMap map;

    /**
     * Open the level, its grounds learnt.
     * 
     * @throws IOException If it cannot be read.
     */
    @BeforeEach
    void open() throws IOException
    {
        GroundWorld.write(folder);
        bench = GroundWorld.open(folder, GroundWorld.ROPES_LEVEL);
        set = GroundWorld.learn(library, bench, GroundWorld.ROPES);
        map = new GroundMap((TileLayer) bench.getLevel().layers().get(0), set.pairs().getTiles().getNone());
    }

    /**
     * Find the decoration that holds a tile.
     * 
     * @param value The tile.
     * @return The decoration, the only one.
     */
    private GroundThing find(int value)
    {
        final List<GroundThing> things = set.things()
                                            .stream()
                                            .filter(one -> one.cells().stream().anyMatch(cell -> cell.value() == value))
                                            .toList();
        assertEquals(1, things.size(), things::toString);
        return things.get(0);
    }

    /**
     * Get the cells that differ between two maps.
     * 
     * @param first The first one.
     * @param second The second one.
     * @return Their columns and rows.
     */
    private static List<List<Integer>> compare(GroundMap first, GroundMap second)
    {
        final List<List<Integer>> changed = new ArrayList<>();
        for (int y = 0; y < first.getHeight(); y++)
        {
            for (int x = 0; x < first.getWidth(); x++)
            {
                if (first.get(x, y) != second.get(x, y))
                {
                    changed.add(List.of(x, y));
                }
            }
        }
        return changed;
    }

    /**
     * Test that a rope that hangs level and one that goes up are a single ground, and that the drag tells which is
     * drawn, one after the other too.
     */
    @Test
    void testSingle()
    {
        assertEquals(List.of("floors, slopes x y", "floors, slopes x y (up to the right)"),
                     set.examples().stream().map(GroundSet.Example::describe).toList());
        final GroundTool tool = new GroundTool(bench, library);
        bench.show(tool);
        tool.getControls().choose(1);

        bench.drag(false, 20.0, 15.0, 26.0, 15.1);
        bench.drag(false, 26.0, 15.0, 29.0, 18.1);
        bench.drag(false, 50.0, 10.0, 54.0, 6.0);

        assertEquals(2, bench.getChanges());
        assertArrayEquals(new int[]
        {
            NONE,
            GroundWorld.ROPE,
            GroundWorld.ROPE,
            GroundWorld.ROPE,
            GroundWorld.ROPE,
            GroundWorld.ROPE,
            GroundWorld.ROPE,
            NONE
        }, GroundWorld.getRow(bench, 19, 14, 8));
        assertArrayEquals(new int[]
        {
            GroundWorld.ROPE_UP, GroundWorld.ROPE_UP, GroundWorld.ROPE_UP
        }, IntStream.range(0, 3).map(i -> GroundWorld.getRow(bench, 26 + i, 15 + i, 1)[0]).toArray());
        assertEquals("This ground does not go that way. It has: floors, slopes x y (up to the right)",
                     bench.getMessage());

        bench.drag(true, 20.0, 15.0, 26.0, 15.0);
        assertEquals(NONE, GroundWorld.getRow(bench, 22, 14, 1)[0]);
        assertEquals(GroundWorld.ROPE_UP, GroundWorld.getRow(bench, 27, 16, 1)[0]);
    }

    /**
     * Test that the line shown for a floor is level, also when the drag starts at a height no floor has.
     */
    @Test
    void testLevel()
    {
        final GroundTool tool = new GroundTool(bench, library);
        bench.show(tool);
        tool.press(new GameToolPress(20.0, 15.5, 0.1, 1, false));
        tool.drag(new GameToolPress(28.0, 15.4, 0.1, 1, false));
        final List<double[]> lines = new ArrayList<>();
        final LevelPen pen = (LevelPen) Proxy.newProxyInstance(LevelPen.class.getClassLoader(), new Class<?>[]
        {
            LevelPen.class
        }, (proxy, method, arguments) ->
        {
            if ("line".equals(method.getName()))
            {
                lines.add(Arrays.stream(arguments).mapToDouble(one -> ((Number) one).doubleValue()).toArray());
            }
            return null;
        });

        tool.draw(null, pen);

        final double[] line = lines.get(lines.size() - 1);
        assertArrayEquals(new double[]
        {
            20.0, 15.0, 28.0, 15.0
        }, line);
    }

    /**
     * Test that a stump whose side is in a tile of its slope is one object with this tile, put anywhere on a slope
     * without another change, found whole by any of its tiles, and taken away with a clean slope left.
     */
    @Test
    void testStump()
    {
        final GroundThing stump = find(GroundWorld.STUMP);
        assertEquals(stump, find(GroundWorld.STUMP_ROOT));
        assertEquals(2, stump.cells().size());

        final GroundStand stand = new GroundStand(set, map);
        final GroundThings.Placed placed = stand.find(9, 4);
        assertNotNull(placed);
        assertEquals(placed, stand.find(8, 4));
        final GroundMap clean = stand.remove(placed);
        assertEquals(List.of(List.of(8, 4), List.of(9, 4)), compare(map, clean));
        assertEquals(NONE, toTile(clean.get(8, 4)));
        assertEquals(GroundWorld.UP, clean.get(9, 4));

        final Spot spot = new GroundStand(set, clean).put(stump, 9, 4);
        assertNotNull(spot);
        assertEquals(List.of(List.of(9, 5), List.of(10, 5)), compare(clean, spot.after()));
    }

    /**
     * Test that the same drawing seen on both slopes is an object for each.
     */
    @Test
    void testSlopes()
    {
        final List<String> grounds = set.things()
                                        .stream()
                                        .filter(one -> one.cells().get(0).value() == GroundWorld.SPIKE)
                                        .map(GroundThing::describeGround)
                                        .sorted()
                                        .toList();

        assertEquals(List.of("a slope down to the right", "a slope up to the right"), grounds);
    }

    /**
     * Get the tile of a cell of a map.
     * 
     * @param value The value.
     * @return The tile, -1 for none.
     */
    private int toTile(int value)
    {
        return value == set.pairs().getTiles().getNone() ? NONE : value;
    }

    /**
     * Test that a decoration goes anywhere on a floor but at its ends, never on a rope, and changes no other tile.
     */
    @Test
    void testAnywhere()
    {
        final GroundThing flower = find(GroundWorld.FLOWER);
        final GroundStand stand = new GroundStand(set, map);
        for (int x = 13; x <= 16; x++)
        {
            final GroundMap after = stand.place(flower, x, 6);
            assertNotNull(after, "Column " + x);
            assertEquals(List.of(List.of(x, 7)), compare(map, after));
        }
        assertNull(stand.place(flower, 1, 1));
        assertNull(stand.place(flower, 18, 6));
        assertNull(stand.place(flower, 35, 6));
        assertFalse(stand.getSurfaces(35).isEmpty());
        assertTrue(set.getStyles().stream().anyMatch(GroundStyle::isRope));
    }
}
