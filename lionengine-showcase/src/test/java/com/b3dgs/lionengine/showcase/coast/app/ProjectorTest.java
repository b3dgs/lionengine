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
package com.b3dgs.lionengine.showcase.coast.app;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.IntPredicate;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.showcase.coast.Course;
import com.b3dgs.lionengine.showcase.coast.Tuning;

/**
 * Tests the view of the road of Copper Coast: the line table it writes on the flat, in a bend, over a hill and at a
 * line, and the points it places (REQ-DOC-001, ADR-0455, ADR-0256).
 */
final class ProjectorTest
{
    /** Index of the middle of the frame in the pixels of a row, between its two middle pixels. */
    private static final double MIDDLE = Game.WIDTH / 2.0 - 0.5;
    /** Column of the road texture on the axis of the road. */
    private static final double AXIS = 128.0;
    /** Tolerance of a column, from the rounding of a step over half the frame, in texels. */
    private static final double COLUMN = 0.1;
    /** Row of a block of the road texture that shows the mean colors. */
    private static final int FAR_ROW = 40;
    /** First row of a block of the road texture that shows a painted line. */
    private static final int LINE_ROW = 32;

    /** The road. */
    private final Course course = new Course();
    /** The view. */
    private final Projector projector = new Projector(course, Game.WIDTH, Game.HEIGHT);
    /** The line table of the view. */
    private final LineTable table = projector.getTable();

    /**
     * Creates the test.
     */
    ProjectorTest()
    {
        super();
    }

    /**
     * Returns a place on the straight flat road after the goal, longer than the distance drawn.
     *
     * @return The distance along the road.
     */
    private double flat()
    {
        return course.getGoal() + 20.0 * Tuning.SEGMENT;
    }

    /**
     * Returns the first place of the road that fits.
     *
     * @param fits Tells whether a segment fits.
     * @return The distance of the start of the segment.
     */
    private double find(IntPredicate fits)
    {
        return IntStream.range(2, course.getSegmentCount() - Projector.DRAW).filter(fits).findFirst().orElseThrow()
               * Tuning.SEGMENT;
    }

    /**
     * Tells whether the road bends to the right on the flat over the next segments.
     *
     * @param segment The segment.
     * @return {@code true} if it does.
     */
    private boolean isFlatRightBend(int segment)
    {
        return IntStream.range(segment, segment + 30)
                        .allMatch(i -> course.getBend(i) > 0.02 && course.getHeight(i) == course.getHeight(segment));
    }

    /**
     * Returns the column of the road texture a row shows in the middle of the frame.
     *
     * @param row The row of the frame.
     * @return The column, with its fraction.
     */
    private double getColumn(int row)
    {
        return (table.getStart(row) + table.getStep(row) * MIDDLE) / LineTable.ONE;
    }

    /**
     * On the straight and flat road every row from the top of the road to the bottom of the frame shows a row of the
     * stretch, the rows above show nothing, a nearer row is never narrower, and each row is centered on the axis.
     */
    @Test
    void testStraight()
    {
        projector.project(flat(), 0.0);

        final int top = projector.getTop();
        assertEquals(Projector.HORIZON, top, 4.0);
        assertEquals(Game.HEIGHT, table.getLineCount());
        assertTrue(IntStream.range(0, top).allMatch(row -> table.getSourceRow(row) == -1));
        final int block = (Course.STAGES - 1) * Projector.BLOCK;
        assertTrue(IntStream.range(top, Game.HEIGHT)
                            .map(table::getSourceRow)
                            .allMatch(row -> row >= block && row < block + Projector.BLOCK));
        assertTrue(IntStream.range(top + 1, Game.HEIGHT)
                            .allMatch(row -> table.getStep(row) < table.getStep(row - 1)));
        assertTrue(IntStream.range(top, Game.HEIGHT)
                            .allMatch(row -> Math.abs(getColumn(row) - AXIS) < COLUMN));
    }

    /**
     * The far rows, which cover much road each, show the mean colors; the near rows show the period of the road.
     */
    @Test
    void testFarRows()
    {
        projector.project(flat(), 0.0);

        assertEquals(FAR_ROW, table.getSourceRow(projector.getTop()) % Projector.BLOCK);
        assertTrue(IntStream.range(Projector.HORIZON + 50, Game.HEIGHT)
                            .allMatch(row -> table.getSourceRow(row) % Projector.BLOCK < LINE_ROW));
        final long shown = IntStream.range(Projector.HORIZON + 50, Game.HEIGHT)
                                    .map(table::getSourceRow)
                                    .distinct()
                                    .count();
        assertTrue(shown > 4L, "Rows shown: " + shown);
    }

    /**
     * The roadster on the right of the axis sees the axis on its left: the middle of the frame shows the texture to the
     * right of its axis, by the same distance on every row.
     */
    @Test
    void testSide()
    {
        projector.project(flat(), 0.0);
        final int start = table.getStart(Game.HEIGHT - 1);
        projector.project(flat(), 2.0);

        assertTrue(table.getStart(Game.HEIGHT - 1) > start);
        assertTrue(IntStream.range(projector.getTop(), Game.HEIGHT)
                            .allMatch(row -> Math.abs(getColumn(row) - AXIS - 2.0 * Projector.TEXELS) < COLUMN));
    }

    /**
     * In a bend to the right the far rows show the axis farther to the right than the near ones.
     */
    @Test
    void testBend()
    {
        projector.project(find(this::isFlatRightBend), 0.0);

        final int far = projector.getTop() + 2;
        assertEquals(AXIS, getColumn(Game.HEIGHT - 1), 1.0);
        assertTrue(getColumn(far) < getColumn(Projector.HORIZON + 40));
        assertTrue(getColumn(Projector.HORIZON + 40) < getColumn(Game.HEIGHT - 1));
        assertTrue(projector.locate(projector.getCameraZ() + 100.0, 0.0));
        assertTrue(projector.getScreenX() > Game.WIDTH / 2.0);
    }

    /**
     * Before a checkpoint the near rows show the stretch that ends, the line painted across the road, then the next
     * stretch; after it every row shows the next stretch.
     */
    @Test
    void testCheckpoint()
    {
        final double line = course.getLine(1);
        projector.project(line - 12.0, 0.0);

        assertTrue(table.getSourceRow(Game.HEIGHT - 1) < Projector.BLOCK);
        final int[] painted = IntStream.range(projector.getTop(), Game.HEIGHT)
                                       .filter(row -> table.getSourceRow(row) >= Projector.BLOCK + LINE_ROW
                                                      && table.getSourceRow(row) < Projector.BLOCK + FAR_ROW)
                                       .toArray();
        assertTrue(painted.length > 1);
        assertEquals(painted.length - 1, painted[painted.length - 1] - painted[0], "The rows of the line follow");
        assertTrue(table.getSourceRow(painted[0]) > table.getSourceRow(painted[painted.length - 1]));

        projector.project(line + 2.0 * Projector.CAR_DISTANCE, 0.0);
        assertTrue(IntStream.range(projector.getTop(), Game.HEIGHT)
                            .map(table::getSourceRow)
                            .allMatch(row -> row >= Projector.BLOCK && row < 2 * Projector.BLOCK));
    }

    /**
     * A point beside the roadster is placed at its feet, its scale the focal length over its distance; a point to its
     * right is drawn to the right, a farther one higher and smaller.
     */
    @Test
    void testLocate()
    {
        final double z = flat();
        projector.project(z, 1.0);

        assertEquals(z - Projector.CAR_DISTANCE, projector.getCameraZ());
        assertEquals((int) Math.floor(projector.getCameraZ() / Tuning.SEGMENT), projector.getBase());
        assertTrue(projector.locate(z, 1.0));
        final double feet = Projector.HORIZON + Projector.CAMERA_HEIGHT * Projector.FOCAL / Projector.CAR_DISTANCE;
        assertEquals(Game.WIDTH / 2.0, projector.getScreenX(), 1.0e-6);
        assertEquals(feet, projector.getScreenY(), 1.0e-6);
        assertEquals(Projector.FOCAL / Projector.CAR_DISTANCE, projector.getScale(), 1.0e-6);

        assertTrue(projector.locate(z, 3.0));
        assertEquals(Game.WIDTH / 2.0 + 2.0 * projector.getScale(), projector.getScreenX(), 1.0e-6);
        final double scale = projector.getScale();

        assertTrue(projector.locate(z + 50.0, 1.0));
        assertTrue(projector.getScreenY() < feet);
        assertTrue(projector.getScreenY() > Projector.HORIZON);
        assertTrue(projector.getScale() < scale);
        assertTrue(projector.getClip() >= projector.getScreenY(), "Nothing hides a point of the flat road");
    }

    /**
     * A point behind the camera or beyond the distance drawn is not placed.
     */
    @Test
    void testLocateOutside()
    {
        final double z = flat();
        projector.project(z, 0.0);

        assertFalse(projector.locate(z - 2.0 * Projector.CAR_DISTANCE, 0.0));
        assertFalse(projector.locate(projector.getCameraZ(), 0.0));
        assertFalse(projector.locate(z + (Projector.DRAW + 1) * Tuning.SEGMENT, 0.0));
        assertTrue(projector.locate(z + (Projector.DRAW - 4) * Tuning.SEGMENT, 0.0));
    }

    /**
     * A crest hides the road behind it: some place of the canyon sees a point of the road ahead under the row the
     * ground hides, and the road there stops lower than on the flat.
     */
    @Test
    void testCrest()
    {
        projector.project(flat(), 0.0);
        final int horizon = projector.getTop();
        final int from = course.getLineSegment(1);
        final int until = course.getLineSegment(2);

        assertTrue(IntStream.range(from, until).anyMatch(segment ->
        {
            projector.project(segment * Tuning.SEGMENT, 0.0);
            return projector.getTop() > horizon;
        }), "A crest cuts the road under the horizon");
        assertTrue(IntStream.range(from, until).anyMatch(segment ->
        {
            projector.project(segment * Tuning.SEGMENT, 0.0);
            return projector.locate((segment + Projector.DRAW / 2.0) * Tuning.SEGMENT, 0.0)
                   && projector.getClip() < projector.getScreenY() - 1.0;
        }), "A crest hides the feet of what stands behind it");
    }

    /**
     * Before the road the camera still sees it, and the same camera gives the same table twice.
     */
    @Test
    void testSame()
    {
        projector.project(0.0, 0.0);
        assertTrue(projector.getBase() < 0);
        assertTrue(table.getSourceRow(Game.HEIGHT - 1) >= 0);

        final double z = course.getLine(1) + 500.3;
        projector.project(z, 1.7);
        final int[] first = copy();
        projector.project(flat(), 0.0);
        projector.project(z, 1.7);
        assertArrayEquals(first, copy());
    }

    /**
     * Copies the line table.
     *
     * @return The row, the start and the step of each line.
     */
    private int[] copy()
    {
        return IntStream.range(0, table.getLineCount())
                        .flatMap(row -> IntStream.of(table.getSourceRow(row), table.getStart(row), table.getStep(row)))
                        .toArray();
    }
}
