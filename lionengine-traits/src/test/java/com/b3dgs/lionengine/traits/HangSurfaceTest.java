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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * Integration tests of the lines that follow the surface of their cells ({@link HangKind#surface()}) with the standard
 * pipeline: the hands on the slopes from row to row, the joints and the ends, the gradient, the grip, the catch while
 * moving, the climbs, the marks and the shapes that change (REQ-STD-024, ADR-0517).
 */
final class HangSurfaceTest
{
    /** The tolerance on a position, in meters. */
    private static final double EPSILON = 1.0E-9;
    /** The mark of the rope. */
    private static final int MARK = 1;
    /** The rope that follows its cells: moved along and climbed. */
    private static final HangKind ROPE = HangKind.surface(MARK, true, true);
    /** The step of the moves, in seconds: exact in binary. */
    private static final double EIGHTH = 0.125;
    /** The most steps of a catch from just over a line. */
    private static final int MOST = 10;
    /** Columns of the grids. */
    private static final int COLUMNS = 20;
    /** Rows of the grids. */
    private static final int ROWS = 14;

    /**
     * Creates a scene with one kind, the rope.
     *
     * @return The scene, empty.
     */
    private static HangScene createEmpty()
    {
        return new HangScene(COLUMNS, ROWS, ROPE);
    }

    /**
     * Adds a cell of the rope with a slope.
     *
     * @param scene The scene.
     * @param column The column.
     * @param row The row.
     * @param left The height at its left edge.
     * @param right The height at its right edge.
     */
    private static void slope(HangScene scene, int column, int row, double left, double right)
    {
        scene.marks.set(column, row, 1, MARK);
        scene.slopes.set(column, row, left, right);
    }

    /**
     * Creates a rope flat at 9 m from 4 to 5 m, down to the right at 45 degrees to 6 m at 8 m, then flat to 9 m.
     *
     * @return The scene.
     */
    private static HangScene createDescent()
    {
        final HangScene scene = createEmpty();
        scene.marks.set(4, 8, 1, MARK);
        slope(scene, 5, 8, 1.0, 0.0);
        slope(scene, 6, 7, 1.0, 0.0);
        slope(scene, 7, 6, 1.0, 0.0);
        scene.marks.set(8, 5, 1, MARK);
        return scene;
    }

    /**
     * Returns the height of the rope of {@link #createDescent()}.
     *
     * @param x The horizontal place, in meters.
     * @return The height, in meters.
     */
    private static double descent(double x)
    {
        return Math.clamp(14.0 - x, 6.0, 9.0);
    }

    /**
     * Adds a box just over a line and plays the steps until it hangs from it.
     *
     * @param scene The scene.
     * @param x The horizontal center of the box, in meters.
     * @param y The height of the line there, in meters.
     * @return The ID of the box, hanging.
     */
    private static long hang(HangScene scene, double x, double y)
    {
        final long id = scene.add(x, y + 0.001);
        assertTrue(scene.stepUntilHanging(id, MOST) < MOST);
        assertHeld(scene, id, x, y);
        return id;
    }

    /**
     * Checks that a box hangs at a place.
     *
     * @param scene The scene.
     * @param id The box.
     * @param x The horizontal center of the box, in meters.
     * @param y The height of its hands and of its line, in meters.
     */
    private static void assertHeld(HangScene scene, long id, double x, double y)
    {
        assertTrue(scene.hanger(id).isHanging());
        assertEquals(x, scene.getX(id), EPSILON);
        assertEquals(y, scene.getTop(id), EPSILON);
        assertEquals(y, scene.hanger(id).getLineY(), EPSILON);
        assertFalse(scene.jumpables.get(id).isGrounded());
    }

    /**
     * Checks the ends of the line held.
     *
     * @param hanger The hanger.
     * @param minX The left end, in meters.
     * @param maxX The right end, in meters.
     */
    private static void assertSpan(Hanger hanger, double minX, double maxX)
    {
        assertEquals(minX, hanger.getLineMinX(), EPSILON);
        assertEquals(maxX, hanger.getLineMaxX(), EPSILON);
    }

    /**
     * Along a rope of 45 degrees joined to flat parts, the hands follow the cells from row to row, down then up; the
     * line spans every cell, its gradient is read under the hands, and its ends stop the box.
     */
    @Test
    void testFollow()
    {
        final HangScene scene = createDescent();
        final long id = hang(scene, 4.5, 9.0);
        final Hanger hanger = scene.hanger(id);
        assertSpan(hanger, 4.0, 9.0);
        assertEquals(0.0, hanger.getLineGradient());
        assertEquals(List.of(id + " CATCH 0 4.0 9.0 9.0"), scene.events);

        scene.setVelocity(id, 1.0, 0.0);
        for (int i = 1; i <= 36; i++)
        {
            scene.world.update(EIGHTH);

            final double x = 4.5 + i * EIGHTH;
            assertHeld(scene, id, x, descent(x));
            assertSpan(hanger, 4.0, 9.0);
            assertEquals(x < 5.0 || x > 8.0 ? 0.0 : -1.0, hanger.getLineGradient(), EPSILON);
            assertEquals(1.0, scene.movables.get(id).getVelocityX());
        }

        scene.world.update(EIGHTH);

        assertHeld(scene, id, 9.0, 6.0);
        assertEquals(0.0, scene.movables.get(id).getVelocityX());

        scene.setVelocity(id, -1.0, 0.0);
        for (int i = 1; i <= 40; i++)
        {
            scene.world.update(EIGHTH);

            final double x = 9.0 - i * EIGHTH;
            assertHeld(scene, id, x, descent(x));
        }

        scene.world.update(EIGHTH);

        assertHeld(scene, id, 4.0, 9.0);
        assertEquals(0.0, scene.movables.get(id).getVelocityX());
        assertEquals(1, scene.events.size());
    }

    /**
     * A box faster than a cell a step follows the line over the cells it skipped, no push-out under its feet.
     */
    @Test
    void testFollowSeveralCells()
    {
        final HangScene scene = createDescent();
        scene.collision.setTiles(null);
        final long id = hang(scene, 4.5, 9.0);
        scene.setVelocity(id, 3.25, 0.0);

        scene.world.update(1.0);

        assertHeld(scene, id, 7.75, 6.25);

        scene.setVelocity(id, -3.0, 0.0);
        scene.world.update(1.0);

        assertHeld(scene, id, 4.75, 9.0);
    }

    /**
     * Slopes of half a cell follow one another in one row, then the hands go down to the flat top of the row under.
     */
    @Test
    void testHalfSlopes()
    {
        final HangScene scene = createEmpty();
        scene.collision.setTiles(null);
        slope(scene, 5, 5, 1.0, 0.5);
        slope(scene, 6, 5, 0.5, 0.0);
        scene.marks.set(7, 4, 1, MARK);
        final long id = hang(scene, 5.5, 5.75);
        assertSpan(scene.hanger(id), 5.0, 8.0);
        assertEquals(-0.5, scene.hanger(id).getLineGradient(), EPSILON);

        scene.setVelocity(id, 1.0, 0.0);
        scene.world.update(1.0);

        assertHeld(scene, id, 6.5, 5.25);

        scene.world.update(1.0);

        assertHeld(scene, id, 7.5, 5.0);
        assertEquals(0.0, scene.hanger(id).getLineGradient());
    }

    /**
     * Where two cells meet the gradient is the steeper one, the one rising to the right if they are as steep; the grip
     * holds the box at the middle of the heights under both hands.
     */
    @Test
    void testJoint()
    {
        final HangScene scene = createEmpty();
        slope(scene, 5, 5, 1.0, 0.0);
        slope(scene, 6, 5, 0.0, 1.0);
        slope(scene, 7, 6, 0.0, 0.5);
        final long id = hang(scene, 6.0, 5.0);
        final Hanger hanger = scene.hanger(id);
        assertSpan(hanger, 5.0, 8.0);
        assertEquals(1.0, hanger.getLineGradient(), EPSILON);

        hanger.setGrip(0.5);
        scene.step(1);

        assertHeld(scene, id, 6.0, 5.25);
        assertEquals(1.0, hanger.getLineGradient(), EPSILON);

        scene.setVelocity(id, 1.0, 0.0);
        scene.world.update(1.0);

        assertHeld(scene, id, 7.0, (5.75 + 6.125) / 2.0);
        assertEquals(1.0, hanger.getLineGradient(), EPSILON);

        hanger.setGrip(0.0);
        scene.setVelocity(id, 0.0, 0.0);
        scene.step(1);

        assertHeld(scene, id, 7.0, 6.0);
        assertEquals(1.0, hanger.getLineGradient(), EPSILON);
    }

    /**
     * A hand past an end of the line is left out; both hands past the ends hold the box at the middle of the ends.
     */
    @Test
    void testGripAtEnds()
    {
        final HangScene scene = createEmpty();
        scene.collision.setTiles(null);
        slope(scene, 5, 6, 1.0, 0.0);
        slope(scene, 6, 5, 1.0, 0.5);
        final long id = hang(scene, 5.125, 6.875);
        final Hanger hanger = scene.hanger(id);
        hanger.setGrip(0.5);
        scene.step(1);

        assertHeld(scene, id, 5.125, 7.0 - 0.375);
        assertEquals(-1.0, hanger.getLineGradient(), EPSILON);

        scene.setVelocity(id, 1.75, 0.0);
        scene.world.update(1.0);

        assertHeld(scene, id, 6.875, 6.0 - 0.625 / 2.0);
        assertEquals(-0.5, hanger.getLineGradient(), EPSILON);

        hanger.setGrip(4.0);
        scene.setVelocity(id, 0.0, 0.0);
        scene.step(1);

        assertHeld(scene, id, 6.875, (7.0 + 5.5) / 2.0);
        assertEquals(-1.0, hanger.getLineGradient(), EPSILON);
    }

    /**
     * Cells are one line when their surfaces meet at their common edge, within one millionth of a meter.
     *
     * @param right The height of the first cell at the common edge, the second cell flat at the bottom of the first.
     * @param end The right end of the line, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 7.0", "5.0E-7, 7.0", "2.0E-6, 6.0", "0.5, 6.0"
    })
    void testMeeting(double right, double end)
    {
        final HangScene scene = createEmpty();
        slope(scene, 5, 5, 1.0, right);
        scene.marks.set(6, 4, 1, MARK);
        final long id = hang(scene, 5.5, 5.5 + right / 2.0);

        assertSpan(scene.hanger(id), 5.0, end);
    }

    /**
     * Two cells of one row whose surfaces do not meet are two lines, and the first one stops the box at its end; the
     * second is caught at its own height at the common edge.
     */
    @Test
    void testTwoLines()
    {
        final HangScene scene = createEmpty();
        slope(scene, 5, 5, 1.0, 0.0);
        scene.marks.set(6, 5, 1, MARK);
        final long id = hang(scene, 5.5, 5.5);
        scene.setVelocity(id, 1.0, 0.0);

        scene.world.update(1.0);

        assertHeld(scene, id, 6.0, 5.0);
        assertSpan(scene.hanger(id), 5.0, 6.0);

        final long other = hang(scene, 6.0, 6.0);

        assertSpan(scene.hanger(other), 6.0, 7.0);
        assertEquals(0.0, scene.hanger(other).getLineGradient());
    }

    /**
     * Where the cell of the row and the one of the row above both meet the line, the line goes on in the row.
     */
    @Test
    void testRowFirst()
    {
        final HangScene scene = createEmpty();
        scene.marks.set(5, 5, 2, MARK);
        slope(scene, 6, 6, 0.0, 1.0);
        final long id = hang(scene, 5.5, 6.0);
        scene.setVelocity(id, 1.0, 0.0);

        scene.world.update(1.0);

        assertHeld(scene, id, 6.5, 6.0);
        assertSpan(scene.hanger(id), 5.0, 7.0);
    }

    /**
     * A slope with a height outside its cell has no line: it is not caught, and it ends the line beside it.
     *
     * @param left The height at its left edge.
     * @param right The height at its right edge.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1.0, -1.0", "0.0, 2.0", "2.0, 0.0"
    })
    void testSteep(double left, double right)
    {
        final HangScene scene = createEmpty();
        scene.marks.set(5, 5, 1, MARK);
        slope(scene, 6, 5, left, right);
        final long id = hang(scene, 5.5, 6.0);

        assertSpan(scene.hanger(id), 5.0, 6.0);

        final long over = scene.add(6.25, 6.01);
        scene.step(60);

        assertFalse(scene.hanger(over).isHanging());
        assertTrue(scene.getTop(over) < 5.0);
    }

    /**
     * Hands that fall while they move towards a rising line catch it where they cross it, however little they fall:
     * those are over the line before the step and under it after.
     *
     * @param velocityX The horizontal velocity, in meters per second.
     * @param left The height of the line at the left edge of its cell.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "6.0, 0.0", "-6.0, 1.0"
    })
    void testCatchMovingTowards(double velocityX, double left)
    {
        final HangScene scene = createEmpty();
        slope(scene, 5, 5, left, 1.0 - left);
        final long id = scene.add(5.5, 5.55);
        scene.setVelocity(id, velocityX, -1.0);

        scene.step(1);

        assertHeld(scene, id, 5.5 + velocityX * HangScene.STEP, 5.6);
        assertEquals(1.0 - 2.0 * left, scene.hanger(id).getLineGradient(), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityX());
    }

    /**
     * Hands that move towards a rising line that goes on in the next cell catch it past the edge of the cells.
     */
    @Test
    void testCatchMovingOverCells()
    {
        final HangScene scene = createEmpty();
        slope(scene, 5, 5, 0.0, 1.0);
        slope(scene, 6, 6, 0.0, 1.0);
        final long id = scene.add(5.95, 6.0);
        scene.setVelocity(id, 6.0, -1.0);

        scene.step(1);

        assertHeld(scene, id, 6.05, 6.05);
    }

    /**
     * Hands that move away down a line that goes under them faster than they fall do not catch it, then catch it once
     * their fall is faster.
     *
     * @param velocityX The horizontal velocity, in meters per second.
     * @param left The height of the line at the left edge of its cell.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "1.0, 1.0", "-1.0, 0.0"
    })
    void testCatchMovingAway(double velocityX, double left)
    {
        final HangScene scene = createEmpty();
        slope(scene, 5, 5, left, 1.0 - left);
        final long id = scene.add(5.5, 5.51);
        scene.setVelocity(id, velocityX, 0.0);

        scene.step(1);

        assertFalse(scene.hanger(id).isHanging());

        final int steps = scene.stepUntilHanging(id, 20);

        assertTrue(steps > 2 && steps < 20);
        final double x = scene.getX(id) - 5.0;
        assertHeld(scene, id, 5.0 + x, 5.0 + left + x * (1.0 - 2.0 * left));
    }

    /**
     * Hands under a sloping line that move beside it catch nothing.
     */
    @Test
    void testMovingUnder()
    {
        final HangScene scene = createDescent();
        final long id = scene.add(5.5, 8.4);
        scene.setVelocity(id, -3.0, 0.0);

        scene.step(5);

        assertFalse(scene.hanger(id).isHanging());
        assertTrue(scene.events.isEmpty());
    }

    /**
     * A box climbs onto a line at the X of its hands, flat or sloping, stands on the surface, then climbs back down to
     * hang from the same place.
     *
     * @param x The place of the hands, in meters.
     * @param gradient The gradient of the line there.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "4.5, 0.0", "5.5, -1.0", "6.25, -1.0", "8.75, 0.0"
    })
    void testClimbAndDescend(double x, double gradient)
    {
        final HangScene scene = createDescent();
        scene.platforms.set(4, 8, true);
        scene.platforms.set(8, 5, true);
        final double y = descent(x);
        final long id = hang(scene, x, y);

        assertTrue(scene.system.climb(id));
        scene.step(1);

        assertEquals(HangState.FREE, scene.hanger(id).getState());
        assertEquals(x, scene.getX(id), EPSILON);
        assertEquals(y, scene.getBottom(id), EPSILON);

        scene.step(2);

        assertTrue(scene.jumpables.get(id).isGrounded());
        assertEquals(y, scene.getBottom(id), EPSILON);

        assertTrue(scene.system.descend(id));

        assertTrue(scene.hanger(id).isDescending());
        assertEquals(y, scene.hanger(id).getLineY(), EPSILON);
        assertEquals(gradient, scene.hanger(id).getLineGradient(), EPSILON);
        assertSpan(scene.hanger(id), 4.0, 9.0);

        scene.step(1);

        assertHeld(scene, id, x, y);
        assertEquals(gradient, scene.hanger(id).getLineGradient(), EPSILON);

        scene.step(10);

        assertHeld(scene, id, x, y);
    }

    /**
     * A box standing over a joint at the middle of the heights under both hands climbs down to hang there; at another
     * height it stands on no line.
     */
    @Test
    void testDescendAtJoint()
    {
        final HangScene scene = createEmpty();
        slope(scene, 5, 5, 1.0, 0.0);
        slope(scene, 6, 5, 0.0, 1.0);
        final long id = scene.add(6.0, 5.25 + HangScene.HEIGHT);
        scene.jumpables.get(id).setGrounded(true);

        assertFalse(scene.system.descend(id));

        scene.hanger(id).setGrip(0.5);

        assertTrue(scene.system.descend(id));
        assertEquals(5.25, scene.hanger(id).getLineY(), EPSILON);
        assertEquals(1.0, scene.hanger(id).getLineGradient(), EPSILON);
        assertSpan(scene.hanger(id), 5.0, 7.0);

        scene.step(1);

        assertHeld(scene, id, 6.0, 5.25);
        assertEquals(id + " CATCH 0 5.0 7.0 5.25", scene.events.get(1));
    }

    /**
     * On a kind that does not allow moving the box is held still on the slope, its gradient read.
     */
    @Test
    void testHeldStill()
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS, HangKind.surface(MARK, false, true));
        slope(scene, 5, 5, 1.0, 0.0);
        final long id = hang(scene, 5.25, 5.75);
        scene.setVelocity(id, 2.0, 0.0);

        scene.step(10);

        assertHeld(scene, id, 5.25, 5.75);
        assertEquals(-1.0, scene.hanger(id).getLineGradient(), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityX());
    }

    /**
     * The marks removed beside the hands shorten the line, those removed under them let the box go; a cell under the
     * hands that turns steep lets it go too.
     */
    @Test
    void testLineChanged()
    {
        final HangScene scene = createDescent();
        final long id = hang(scene, 5.5, 8.5);
        final long other = hang(scene, 7.5, 6.5);
        scene.marks.set(6, 7, 1, 0);

        scene.step(1);

        assertHeld(scene, id, 5.5, 8.5);
        assertSpan(scene.hanger(id), 4.0, 6.0);
        assertSpan(scene.hanger(other), 7.0, 9.0);

        scene.marks.set(5, 8, 1, 0);
        scene.slopes.set(7, 6, 2.0, 0.0);
        scene.events.clear();
        scene.step(1);

        assertFalse(scene.hanger(id).isHanging());
        assertFalse(scene.hanger(other).isHanging());
        assertEquals(Hanger.DEFAULT_DELAY, scene.hanger(id).getDelayLeft());
        assertEquals(List.of(id + " RELEASE 0 4.0 6.0 8.5", other + " RELEASE 0 7.0 9.0 6.5"), scene.events);
    }

    /**
     * Without marks any more, the box is let go at the next step.
     */
    @Test
    void testNoMarks()
    {
        final HangScene scene = createDescent();
        final long id = hang(scene, 5.5, 8.5);
        scene.system.setMarkQuery(null);

        scene.step(1);

        assertFalse(scene.hanger(id).isHanging());
    }

    /**
     * Without tiles, or with tiles that are solid shapes only, the lines are at the top of their cells.
     *
     * @param given {@code true} to give solid shapes only, {@code false} to give none.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "true", "false"
    })
    void testWithoutSlopes(boolean given)
    {
        final HangScene scene = createDescent();
        final ShapeQuery solids = scene.tiles;
        scene.system.setTiles(given ? solids : null);

        final long id = hang(scene, 6.5, 8.0);

        assertSpan(scene.hanger(id), 6.0, 7.0);
        assertEquals(0.0, scene.hanger(id).getLineGradient());
    }

    /**
     * A flat kind and a kind that follows the surface may read the same cells: the highest line under the hands is
     * caught.
     */
    @Test
    void testBesideFlatKind()
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS, ROPE, HangKind.ledge(MARK));
        slope(scene, 5, 5, 1.0, 0.0);

        final long id = hang(scene, 5.5, 6.0);
        final long low = hang(scene, 5.5, 5.5);

        assertEquals(1, scene.hanger(id).getKind());
        assertEquals(0, scene.hanger(low).getKind());
        assertFalse(scene.system.getKind(1).surface());
    }
}
