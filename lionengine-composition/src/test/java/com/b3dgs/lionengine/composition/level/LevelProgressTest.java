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
package com.b3dgs.lionengine.composition.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of {@link LevelProgress}: the farthest checkpoint kept while walking back, the restart point before and after a
 * checkpoint, an exit entered, the order restored, the refusals and no allocation per update (REQ-EDIT-014,
 * ADR-0428).
 */
final class LevelProgressTest
{
    /** Tolerance of a position. */
    private static final double EPSILON = 1.0E-12;
    /** The entry at the start. */
    private static final LevelEntry START = new LevelEntry("start", 1.0, 1.0);
    /** The entry at the door. */
    private static final LevelEntry DOOR = new LevelEntry("door", 15.0, 1.0);
    /** The first checkpoint, at 10 m. */
    private static final LevelCheckpoint TEN = new LevelCheckpoint("ten", area(10.0), 10.0, 1.0, 1);
    /** The second checkpoint, at 20 m. */
    private static final LevelCheckpoint TWENTY = new LevelCheckpoint("twenty", area(20.0), 20.0, 1.0, 2);
    /** A checkpoint of order 0, at 5 m. */
    private static final LevelCheckpoint FIVE = new LevelCheckpoint("five", area(5.0), 5.0, 1.0, 0);
    /** The exit at 28 m. */
    private static final LevelExit OUT = new LevelExit("out",
                                                       area(28.0),
                                                       new ResourceKey("levels/cave.json"),
                                                       "start",
                                                       Transition.CUT);
    /** An exit overlapping the first, after it. */
    private static final LevelExit OTHER = new LevelExit("other",
                                                         new LevelArea(28.5, 0.0, 2.0, 3.0),
                                                         new ResourceKey("levels/sky.json"),
                                                         "start",
                                                         Transition.FADE);
    /** The level: the entries and the checkpoints in one layer, the exits in another. */
    private static final Level LEVEL = new Level(32,
                                                 4,
                                                 1.0,
                                                 List.of(new ObjectLayer("places",
                                                                         List.of(),
                                                                         List.of(),
                                                                         List.of(START, DOOR),
                                                                         List.of(TWENTY, TEN, FIVE),
                                                                         List.of()),
                                                         new ObjectLayer("exits",
                                                                         List.of(),
                                                                         List.of(),
                                                                         List.of(),
                                                                         List.of(),
                                                                         List.of(OUT, OTHER))),
                                                 null,
                                                 null);

    /**
     * Returns an area of 1 m by 3 m from the ground.
     *
     * @param x The left side.
     * @return The area.
     */
    private static LevelArea area(double x)
    {
        return new LevelArea(x, 0.0, 1.0, 3.0);
    }

    /**
     * Returns the box of a character of 0.5 m by 1 m standing at a position.
     *
     * @param box The box set.
     * @param x The middle of its bottom.
     * @return The box.
     */
    private static Box at(Box box, double x)
    {
        box.set(x, 1.5, 0.5, 1.0);
        return box;
    }

    /**
     * Walking forward keeps each checkpoint crossed; walking back over a nearer one keeps the farthest; the restart
     * point follows the checkpoint kept.
     */
    @Test
    void testWalkBack()
    {
        final LevelProgress progress = new LevelProgress(LEVEL, "start");
        final Box box = new Box();
        assertEquals(LevelProgress.NO_ORDER, progress.getOrder());
        assertNull(progress.getCheckpoint());
        assertEquals(1.0, progress.getRestartX(), EPSILON);
        assertSame(START, progress.getEntry());

        progress.update(at(box, 5.5));
        assertSame(FIVE, progress.getReached());
        progress.update(at(box, 7.0));
        assertNull(progress.getReached());
        progress.update(at(box, 10.5));
        assertSame(TEN, progress.getReached());
        progress.update(at(box, 20.5));
        assertSame(TWENTY, progress.getReached());
        assertEquals(20.0, progress.getRestartX(), EPSILON);

        progress.update(at(box, 10.5));
        assertNull(progress.getReached());
        progress.update(at(box, 5.5));
        assertNull(progress.getReached());
        assertSame(TWENTY, progress.getCheckpoint());
        assertEquals(2, progress.getOrder());
        assertEquals(20.0, progress.getRestartX(), EPSILON);
        assertEquals(1.0, progress.getRestartY(), EPSILON);
    }

    /**
     * A box touching an area without overlapping it reaches nothing; a box over two checkpoints keeps the greater
     * order.
     */
    @Test
    void testOverlap()
    {
        final LevelProgress progress = new LevelProgress(LEVEL, "door");
        final Box box = new Box();
        progress.update(at(box, 9.75));
        assertNull(progress.getReached());

        box.set(15.0, 1.5, 12.0, 1.0);
        progress.update(box);
        assertSame(TWENTY, progress.getReached());
        assertEquals(15.0, new LevelProgress(LEVEL, "door").getRestartX(), EPSILON);
    }

    /**
     * An exit is entered while the box overlaps it, the first in the order of the level when two do.
     */
    @Test
    void testExit()
    {
        final LevelProgress progress = new LevelProgress(LEVEL, "start");
        final Box box = new Box();
        progress.update(at(box, 27.0));
        assertNull(progress.getExit());

        progress.update(at(box, 28.75));
        assertSame(OUT, progress.getExit());
        progress.update(at(box, 28.75));
        assertSame(OUT, progress.getExit());
        progress.update(at(box, 30.0));
        assertSame(OTHER, progress.getExit());
        progress.update(at(box, 3.0));
        assertNull(progress.getExit());
    }

    /**
     * The order set is kept, as a save restored: its checkpoint gives the restart point; a nearer checkpoint crossed
     * then changes nothing; no order keeps none.
     */
    @Test
    void testOrderRestored()
    {
        final LevelProgress progress = new LevelProgress(LEVEL, "start");
        progress.setOrder(1);
        assertSame(TEN, progress.getCheckpoint());
        assertEquals(10.0, progress.getRestartX(), EPSILON);

        final Box box = new Box();
        progress.update(at(box, 5.5));
        assertNull(progress.getReached());
        assertEquals(1, progress.getOrder());

        progress.setOrder(LevelProgress.NO_ORDER);
        assertNull(progress.getCheckpoint());
        assertEquals(1.0, progress.getRestartX(), EPSILON);
        assertThrows(IllegalArgumentException.class, () -> progress.setOrder(7));
    }

    /**
     * An entry the level does not have, a level or an entry {@code null} and a box {@code null} are refused.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new LevelProgress(LEVEL, "nowhere"));
        assertThrows(IllegalArgumentException.class, () -> new LevelProgress(null, "start"));
        assertThrows(IllegalArgumentException.class, () -> new LevelProgress(LEVEL, null));
        final List<LevelLayer> none = List.of();
        final Level empty = new Level(1, 1, 1.0, none, null, null);
        assertThrows(IllegalArgumentException.class, () -> new LevelProgress(empty, "start"));
        final LevelProgress progress = new LevelProgress(LEVEL, "start");
        assertThrows(IllegalArgumentException.class, () -> progress.update(null));
    }

    /**
     * Updates walking through the level and back allocate nothing.
     */
    @Test
    void testNoAllocation()
    {
        final LevelProgress progress = new LevelProgress(LEVEL, "start");
        final Box box = new Box();
        final Runnable round = () ->
        {
            progress.setOrder(LevelProgress.NO_ORDER);
            for (int x = 0; x < 32; x++)
            {
                progress.update(at(box, x + 0.5));
            }
            for (int x = 31; x >= 0; x--)
            {
                progress.update(at(box, x + 0.5));
            }
        };
        round.run();

        final long allocated = AllocationMeasure.steadyState(round, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        assertEquals(2, progress.getOrder());
    }
}
