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
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.swing.GameToolPress;
import com.b3dgs.lionengine.editor.swing.ToolBench;

/**
 * Test the decorations and the tool that moves a whole ground on the small world of {@link GroundWorld}, without a
 * window.
 */
final class GroundPartsTest
{
    /** An empty cell. */
    private static final int NONE = GroundWorld.NONE;
    /** The row of the grounds of the level. */
    private static final int ROW = 10;

    /** The grounds. */
    private final GroundLibrary library = new GroundLibrary();
    /** The data folder. */
    @TempDir
    private Path folder;
    /** The tab. */
    private ToolBench bench;
    /** The decorations. */
    private DecorationTool decorations;
    /** The tool that moves. */
    private GroundMoveTool mover;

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
        decorations = new DecorationTool(bench, library);
        mover = new GroundMoveTool(bench, library);
        bench.show(decorations);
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
     * Choose a decoration.
     * 
     * @param value A tile of it.
     */
    private void choose(int value)
    {
        final List<GroundThing> things = library.get(GroundWorld.GROUNDS).things();
        for (int i = 0; i < things.size(); i++)
        {
            if (things.get(i).cells().stream().anyMatch(cell -> cell.value() == value))
            {
                decorations.getControls().choose(i);
            }
        }
    }

    /**
     * Test that the decorations of the maps are found, each once, with the ground they stand on.
     */
    @Test
    void testFound()
    {
        final List<GroundThing> things = library.get(GroundWorld.GROUNDS).things();

        assertEquals(2, things.size());
        assertEquals(List.of(2, 1), things.stream().map(GroundThing::width).toList());
        assertEquals("a floor", things.get(0).describeGround());
        assertEquals("Decorations", decorations.getName());
        assertNotNull(decorations.getIcon());
        assertFalse(decorations.getUse().isEmpty());
        assertNotNull(decorations.getPalette());
    }

    /**
     * Test that a decoration goes to the ground near the pointer, its foot with it, and that it is taken away with a
     * clean ground left.
     */
    @Test
    void testDecorate()
    {
        choose(GroundWorld.FLOWER);
        bench.click(45.5, 11.5);
        assertEquals(1, bench.getChanges(), bench.getMessage());
        assertEquals(GroundWorld.FLOWER, getRow(45, ROW + 1, 1)[0]);
        assertEquals(GroundWorld.FLOWER_FOOT, getRow(45, ROW, 1)[0]);
        choose(GroundWorld.BUSH);
        bench.click(42.5, 11.5);
        assertArrayEquals(new int[]
        {
            GroundWorld.BUSH, GroundWorld.BUSH + 1
        }, java.util.Arrays.stream(getRow(40, ROW + 1, 5)).filter(one -> one != NONE).toArray());

        bench.drag(true, 45.5, 11.5);
        assertEquals(NONE, getRow(45, ROW + 1, 1)[0]);
        assertEquals(GroundWorld.TOP, getRow(45, ROW, 1)[0]);
        bench.drag(true, 30.5, 5.5);
        assertEquals("No decoration to take away here", bench.getMessage());
    }

    /**
     * Test that a decoration is refused, in red, where no ground takes it, and that nothing changes.
     */
    @Test
    void testRefused()
    {
        choose(GroundWorld.FLOWER);
        bench.click(30.5, 3.5);

        assertEquals(0, bench.getChanges());
        assertTrue(bench.getMessage().startsWith("It fits no ground near the pointer"));
        assertFalse(bench.draw().isEmpty());
        decorations.cancel();
        assertTrue(bench.draw().isEmpty());
    }

    /**
     * Test that a whole ground is taken from border to border with the flower that stands on it, moved, then refused
     * over another one, and that it stays taken.
     */
    @Test
    void testMove()
    {
        bench.show(mover);
        bench.drag(false, 12.5, 10.5, 15.5, 7.5, 17.5, 5.5);

        assertEquals(1, bench.getChanges(), bench.getMessage());
        assertArrayEquals(new int[]
        {
            NONE, 1, 0, 0, 0, 15, 0, 0, 0, 0, 2, NONE
        }, getRow(14, 5, 12));
        assertEquals(GroundWorld.FLOWER, getRow(19, 6, 1)[0]);
        for (int y = ROW - 2; y <= ROW + 1; y++)
        {
            assertArrayEquals(new int[]
            {
                NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE
            }, getRow(10, y, 10));
        }

        bench.drag(false, 17.5, 5.5, 45.5, 9.5);
        assertEquals(1, bench.getChanges());
        assertEquals("It does not fit there. Drag it where its border is green", bench.getMessage());

        mover.remove();
        assertArrayEquals(new int[]
        {
            NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE
        }, getRow(15, 5, 10));
        assertEquals(GroundWorld.TOP, getRow(45, ROW, 1)[0]);
    }

    /**
     * Test that a ground that stands on the bottom of the map goes lower, but never out of the map.
     * 
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testUnder() throws IOException
    {
        bench = GroundWorld.open(folder, "levels/hills.json");
        mover = new GroundMoveTool(bench, library);
        bench.show(mover);

        bench.drag(false, 1.5, 1.5, 1.5, -28.5);
        assertEquals(0, bench.getChanges());
        assertEquals("It does not fit there. Drag it where its border is green", bench.getMessage());

        bench.drag(false, 1.5, 1.5, 1.5, 0.5);
        assertEquals(1, bench.getChanges(), bench.getMessage());
        assertEquals(GroundWorld.TOP_LEFT, getRow(1, 1, 1)[0]);
    }

    /**
     * Test that a flower is moved alone to another ground, or its ground under it with the control key.
     */
    @Test
    void testFlower()
    {
        bench.show(mover);
        bench.drag(false, 14.5, 11.5, 44.5, 11.5);

        assertEquals(1, bench.getChanges(), bench.getMessage());
        assertEquals(GroundWorld.TOP, getRow(14, ROW, 1)[0]);
        assertEquals(GroundWorld.FLOWER, getRow(44, ROW + 1, 1)[0]);

        bench.drag(true, 44.5, 10.5, 44.5, 6.5);
        assertEquals(2, bench.getChanges(), bench.getMessage());
        assertEquals(GroundWorld.FLOWER, getRow(44, ROW - 3, 1)[0]);
    }

    /**
     * Test the drawing of what is under the pointer, of what is taken and of a drag, then that nothing is taken in the
     * sky.
     */
    @Test
    void testDraw()
    {
        bench.show(mover);
        mover.move(new GameToolPress(12.5, 10.5, 0.1, 0, false));
        assertFalse(bench.draw().isEmpty());
        mover.press(new GameToolPress(12.5, 10.5, 0.1, 1, false));
        mover.drag(new GameToolPress(42.5, 9.5, 0.1, 1, false));
        assertTrue(bench.draw().contains("tile"));
        mover.drag(new GameToolPress(13.5, 6.5, 0.1, 1, false));
        assertTrue(bench.draw().contains("tile"));
        mover.cancel();
        assertTrue(bench.draw().isEmpty());

        bench.click(30.5, 4.5);
        mover.remove();
        assertEquals(0, bench.getChanges());
        assertEquals("Move", mover.getName());
        assertNotNull(mover.getIcon());
        assertFalse(mover.getUse().isEmpty());
        assertNotNull(mover.getPalette());
        assertNull(mover.getProperties());
    }
}
