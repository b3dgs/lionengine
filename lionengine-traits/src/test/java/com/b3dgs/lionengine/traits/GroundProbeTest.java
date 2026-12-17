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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.MarkGridQuery;
import com.b3dgs.lionengine.physics.SideListQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeListQuery;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Tests of {@link GroundProbe} and {@link GroundContact}: the probe on a flat floor, on an edge (one foot), on a slope
 * and a steep slope, on a marked floor, over a gap, on a platform and a sided top, the window and its edges, the order
 * of the kinds on a tie, one point for a width of {@code 0}, the refused arguments, and no allocation (REQ-STD-023,
 * ADR-0424).
 */
final class GroundProbeTest
{
    /** The tolerance on a height, in meters. */
    private static final double SURFACE = 1.0E-12;
    /** The mark 3. */
    private static final int HURTS = 1 << 3;
    /** The mark 0. */
    private static final int BREAKS = 1;
    /** The columns of the marks. */
    private static final int COLUMNS = 32;
    /** Bytes tolerated by the allocation measure. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Half a size. */
    private static final double HALF = 0.5;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The solid tiles: a floor at columns 0 to 9 of row 0, a block at column 22 of row 2. */
    private final TileGrid solids = new TileGrid(COLUMNS, 8).fill(0, 0, 10, 1).fill(22, 2, 1, 1);
    /** The collision system. */
    private final CollisionSystem system = new CollisionSystem(world,
                                                               transformables,
                                                               collidables,
                                                               movables,
                                                               jumpables,
                                                               solids);
    /** The contact written. */
    private final GroundContact contact = new GroundContact();

    /**
     * Creates the test: a platform at column 6 of row 2, sided cells at columns 20 (top) 21 (left) and 22 (top, beside
     * the block) of row 2, a slope of 1 for 1 at column 14 of row 1, a fall of 2 for 1 stopping inside its cell at
     * column 16 of row 1, the cell {@code (2, 0)} marked {@code 3}, the cell {@code (14, 1)} marked {@code 0}.
     */
    GroundProbeTest()
    {
        super();
        system.setPlatformQuery(new BoxListQuery(new Box(6.5, 2.5, 1.0, 1.0)));
        system.setSideQuery(new SideListQuery(cell(20, 2, TileSides.TOP),
                                              cell(21, 2, TileSides.LEFT),
                                              cell(22, 2, TileSides.TOP)));
        system.setSlopeQuery(new SlopeListQuery(new Slope(14.5, 1.5, 1.0, 1.0, 0.0, 1.0),
                                                new Slope(16.5, 1.5, 1.0, 1.0, 1.0, -1.0)));
        final int[] marks = new int[COLUMNS * 2];
        marks[2] = HURTS;
        marks[COLUMNS + 14] = BREAKS;
        system.setMarkQuery(new MarkGridQuery(COLUMNS, 2, marks));
    }

    /**
     * Returns a sided cell of 1 m.
     *
     * @param column The column.
     * @param row The row.
     * @param solid The solid sides.
     * @return The cell.
     */
    private static SidedBox cell(int column, int row, int solid)
    {
        return new SidedBox(column + HALF, row + HALF, 1.0, 1.0, solid);
    }

    /**
     * Checks the ground of a foot.
     *
     * @param foot The foot.
     * @param kind The expected kind.
     * @param height The expected height, ignored without ground.
     * @param marks The expected marks.
     */
    private void assertFoot(int foot, GroundKind kind, double height, int marks)
    {
        assertSame(kind, contact.getKind(foot), contact::toString);
        assertEquals(kind != GroundKind.NONE, contact.isFound(foot), contact::toString);
        assertEquals(kind == GroundKind.NONE ? Double.NEGATIVE_INFINITY : height,
                     contact.getHeight(foot),
                     SURFACE,
                     contact::toString);
        assertEquals(marks, contact.getMarks(foot), contact::toString);
    }

    /**
     * The probe finds the ground of each foot: on a flat floor and a marked one, on an edge with one foot, over a gap,
     * on a platform, on sided tops and not on a side that is not a top, on a slope with a marked cell, on a steep slope
     * where it has a floor, and on a solid top beside a sided top of the same height (the solid kept).
     *
     * @param x The center of the feet.
     * @param bottom The bottom of the box.
     * @param feet The expected feet.
     * @param left The expected kind of the left foot.
     * @param leftHeight The expected height of the left foot.
     * @param leftMarks The expected marks of the left foot.
     * @param right The expected kind of the right foot.
     * @param rightHeight The expected height of the right foot.
     * @param rightMarks The expected marks of the right foot.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "4.5, 1.0, 3, SOLID, 1.0, 0, SOLID, 1.0, 0", "2.5, 1.1, 3, SOLID, 1.0, 8, SOLID, 1.0, 8",
        "9.9, 1.0, 1, SOLID, 1.0, 0, NONE, 0.0, 0", "10.25, 1.0, 1, SOLID, 1.0, 0, NONE, 0.0, 0",
        "12.0, 1.0, 0, NONE, 0.0, 0, NONE, 0.0, 0", "6.0, 3.0, 2, NONE, 0.0, 0, PLATFORM, 3.0, 0",
        "20.5, 2.9, 3, SIDE, 3.0, 0, SIDE, 3.0, 0", "21.5, 3.0, 0, NONE, 0.0, 0, NONE, 0.0, 0",
        "14.5, 1.5, 3, SLOPE, 1.25, 1, SLOPE, 1.75, 1", "16.5, 1.25, 1, SLOPE, 1.5, 0, NONE, 0.0, 0",
        "22.0, 3.0, 2, NONE, 0.0, 0, SOLID, 3.0, 0", "22.75, 3.0, 3, SOLID, 3.0, 0, SOLID, 3.0, 0"
    })
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    void testProbe(double x,
                   double bottom,
                   int feet,
                   GroundKind left,
                   double leftHeight,
                   int leftMarks,
                   GroundKind right,
                   double rightHeight,
                   int rightMarks)
    {
        final GroundProbe probe = new GroundProbe(system);

        probe.probe(x, bottom, HALF, 0.25, 0.25, contact);

        assertEquals(feet, contact.getFeet(), contact::toString);
        assertFoot(GroundContact.LEFT, left, leftHeight, leftMarks);
        assertFoot(GroundContact.RIGHT, right, rightHeight, rightMarks);
    }

    /**
     * The window takes a floor whose top is at its edges, not beyond; a width of {@code 0} probes one point, both feet
     * the same; the queries set on the system later are used by the next probe.
     */
    @Test
    void testWindow()
    {
        final GroundProbe probe = new GroundProbe(system);

        probe.probe(4.5, 1.25, 0.0, 0.0, 0.25, contact);
        assertEquals(GroundContact.BOTH, contact.getFeet());
        probe.probe(4.5, 0.75, 1.0, 0.25, 0.0, contact);
        assertEquals(GroundContact.BOTH, contact.getFeet());
        probe.probe(4.5, 1.25 + 1e-9, 1.0, 0.25, 0.25, contact);
        assertEquals(GroundContact.NONE, contact.getFeet());
        probe.probe(4.5, 0.75 - 1e-9, 1.0, 0.25, 0.25, contact);
        assertEquals(GroundContact.NONE, contact.getFeet());
        probe.probe(10.0, 1.0, 0.0, 0.0, 0.0, contact);
        assertEquals(GroundContact.BOTH, contact.getFeet());
        assertFoot(GroundContact.LEFT, GroundKind.SOLID, 1.0, 0);

        system.setMarkQuery(null);
        system.setSlopeQuery(null);
        probe.probe(14.5, 1.5, 0.5, 0.25, 0.25, contact);
        assertEquals(GroundContact.NONE, contact.getFeet());
        probe.probe(2.5, 1.0, 0.5, 0.25, 0.25, contact);
        assertFoot(GroundContact.LEFT, GroundKind.SOLID, 1.0, 0);
    }

    /**
     * The probe refuses a position that is not finite, a width, {@code up} or {@code down} negative or not finite, a
     * {@code null} result and a {@code null} system or one without the tile storages, the result left unchanged; the
     * contact refuses a foot that is neither left nor right.
     */
    @Test
    void testRefused()
    {
        final GroundProbe probe = new GroundProbe(system);
        probe.probe(4.5, 1.0, HALF, 0.25, 0.25, contact);

        assertThrows(IllegalArgumentException.class, () -> probe.probe(Double.NaN, 1.0, 1.0, 0.0, 0.0, contact));
        assertThrows(IllegalArgumentException.class,
                     () -> probe.probe(0.0, Double.POSITIVE_INFINITY, 1.0, 0.0, 0.0, contact));
        assertEquals("Probe width, up or down negative or not finite: -1.0, 0.0, 0.0",
                     assertThrows(IllegalArgumentException.class,
                                  () -> probe.probe(0.0, 1.0, -1.0, 0.0, 0.0, contact)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> probe.probe(0.0, 1.0, 1.0, Double.NaN, 0.0, contact));
        assertThrows(IllegalArgumentException.class,
                     () -> probe.probe(0.0, 1.0, 1.0, 0.0, Double.POSITIVE_INFINITY, contact));
        assertThrows(IllegalArgumentException.class, () -> probe.probe(0.0, 1.0, 1.0, 0.0, 0.0, null));
        assertEquals(GroundContact.BOTH, contact.getFeet());
        assertThrows(IllegalArgumentException.class, () -> new GroundProbe(null));
        final CollisionSystem bare = new CollisionSystem(world, transformables, collidables);
        assertThrows(IllegalStateException.class, () -> new GroundProbe(bare));
        assertThrows(IllegalArgumentException.class, () -> contact.isFound(GroundContact.BOTH));
        assertThrows(IllegalArgumentException.class, () -> contact.getHeight(GroundContact.NONE));
        assertThrows(IllegalArgumentException.class, () -> contact.getKind(-1));
        assertThrows(IllegalArgumentException.class, () -> contact.getMarks(4));
    }

    /**
     * A new contact has no ground.
     */
    @Test
    void testNewContact()
    {
        final GroundContact fresh = new GroundContact();

        assertEquals(GroundContact.NONE, fresh.getFeet());
        assertFalse(fresh.isFound(GroundContact.LEFT));
        assertSame(GroundKind.NONE, fresh.getKind(GroundContact.RIGHT));
        assertEquals(Double.NEGATIVE_INFINITY, fresh.getHeight(GroundContact.RIGHT));
        assertEquals(0, fresh.getMarks(GroundContact.LEFT));
        assertTrue(fresh.toString().startsWith("GroundContact[feet=0"), fresh::toString);
    }

    /**
     * Probing allocates nothing once warmed up.
     */
    @Test
    void testNoAllocation()
    {
        final GroundProbe probe = new GroundProbe(system);
        final Runnable probes = () ->
        {
            for (int i = 0; i < 10_000; i++)
            {
                probe.probe(i % 24 + HALF, 1.0 + i % 3, HALF, 0.25, 0.25, contact);
            }
        };
        probes.run();

        final long allocated = AllocationMeasure.steadyState(probes, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
