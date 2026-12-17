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

/**
 * Integration tests of {@link HangSystem} with the standard pipeline: catching a rope, the span and the catch distance,
 * moving along and the ends, a wall, an edge held still, the climb and its refusals, letting go, jumping, the delay
 * with two ropes two tiles apart, a hanger moving up, a line lost or grown, the kinds caught and the order of the lines
 * (REQ-STD-024, ADR-0426).
 */
final class HangSystemTest
{
    /** The tolerance on a position, in meters. */
    private static final double EPSILON = 1.0E-9;
    /** The most steps of a fall. */
    private static final int MOST = 240;
    /** Columns of the grids. */
    private static final int COLUMNS = 20;
    /** Rows of the grids. */
    private static final int ROWS = 14;
    /** The row of the rope: its line at 6 m. */
    private static final int ROPE_ROW = 5;
    /** The height of the line of the rope, in meters. */
    private static final double ROPE_Y = 6.0;
    /** The first column of the rope. */
    private static final int ROPE_COLUMN = 5;
    /** The cells of the rope: it spans from 5 to 9 m. */
    private static final int ROPE_CELLS = 4;
    /** The right end of the rope, in meters. */
    private static final double ROPE_END = 9.0;

    /**
     * Creates a scene with a floor and the rope.
     *
     * @return The scene.
     */
    private static HangScene createRope()
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS);
        scene.tiles.fill(0, 0, COLUMNS, 1);
        scene.marks.set(ROPE_COLUMN, ROPE_ROW, ROPE_CELLS, HangScene.ROPE.marks());
        return scene;
    }

    /**
     * Creates a scene with a floor and a ledge whose top cell, at the column {@code 10}, is an edge: its line at 6 m,
     * and a box hanging from it beside the ledge, its hands beyond its right side.
     *
     * @param ceiling {@code true} to put a solid cell over the edge.
     * @return The scene, its box the first object.
     */
    private static HangScene createLedge(boolean ceiling)
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS);
        scene.tiles.fill(0, 0, COLUMNS, 1);
        scene.tiles.fill(10, 0, 5, 6);
        scene.tiles.set(10, 6, ceiling);
        scene.marks.set(10, 5, 1, HangScene.EDGE.marks());
        final long id = scene.add(9.75, 7.5);
        scene.hanger(id).setHands(0.35, 0.0);
        scene.stepUntilHanging(id, MOST);
        return scene;
    }

    /**
     * A box falling onto a rope catches it: its hands on the line, its velocity {@code 0}, not grounded, the event
     * reported once, held there at the next steps.
     */
    @Test
    void testCatch()
    {
        final HangScene scene = createRope();
        final long id = scene.add(6.5, 7.5);

        assertTrue(scene.stepUntilHanging(id, MOST) < MOST);

        final Hanger hanger = scene.hanger(id);
        assertEquals(HangState.HANGING, hanger.getState());
        assertEquals(0, hanger.getKind());
        assertEquals(5.0, hanger.getLineMinX());
        assertEquals(ROPE_END, hanger.getLineMaxX());
        assertEquals(ROPE_Y, hanger.getLineY());
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityX());
        assertEquals(0.0, scene.movables.get(id).getVelocityY());
        assertFalse(scene.jumpables.get(id).isGrounded());
        assertEquals(List.of(id + " CATCH 0 5.0 9.0 6.0"), scene.events);

        scene.step(30);

        assertTrue(hanger.isHanging());
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
        assertEquals(6.5, scene.getX(id), EPSILON);
        assertFalse(scene.jumpables.get(id).isGrounded());
        assertEquals(1, scene.events.size());
    }

    /**
     * A box whose hands fall beside the span is not caught, one whose hands fall on its end is.
     */
    @Test
    void testSpan()
    {
        final HangScene scene = createRope();
        final long beside = scene.add(ROPE_END + 0.01, 7.5);
        final long end = scene.add(ROPE_END, 7.5);
        final long left = scene.add(5.0, 7.5);

        scene.step(MOST);

        assertFalse(scene.hanger(beside).isHanging());
        assertEquals(1.0, scene.getBottom(beside), EPSILON);
        assertTrue(scene.hanger(end).isHanging());
        assertTrue(scene.hanger(left).isHanging());
    }

    /**
     * Hands passing just over the end of a rope catch it with a catch distance, and miss it without.
     */
    @Test
    void testCatchDistance()
    {
        final HangScene scene = createRope();
        final long near = scene.add(8.85, ROPE_Y + 0.02);
        final long far = scene.add(8.85, ROPE_Y + 0.02);
        scene.hanger(near).setCatchDistance(0.05);
        scene.setVelocity(near, 6.0, 0.0);
        scene.setVelocity(far, 6.0, 0.0);

        scene.step(1);

        assertTrue(scene.hanger(near).isHanging());
        assertEquals(ROPE_Y, scene.getTop(near), EPSILON);
        assertFalse(scene.hanger(far).isHanging());

        scene.step(1);
        scene.setVelocity(far, 0.0, scene.movables.get(far).getVelocityY());
        scene.step(MOST);

        assertFalse(scene.hanger(far).isHanging());
        assertEquals(1.0, scene.getBottom(far), EPSILON);
    }

    /**
     * A box moving up through a rope is not caught while it rises, then caught when it falls back onto it.
     */
    @Test
    void testMovingUp()
    {
        final HangScene scene = createRope();
        final long id = scene.add(6.5, 5.5);
        scene.setVelocity(id, 0.0, 5.0);

        scene.step(10);

        assertFalse(scene.hanger(id).isHanging());
        assertTrue(scene.getTop(id) > ROPE_Y);
        assertTrue(scene.movables.get(id).getVelocityY() > 0.0);

        assertTrue(scene.stepUntilHanging(id, MOST) < MOST);
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
    }

    /**
     * A box moves along a rope with its horizontal velocity and stops with its hands at its end.
     */
    @Test
    void testMoveAlong()
    {
        final HangScene scene = createRope();
        final long id = scene.add(6.5, 7.5);
        scene.stepUntilHanging(id, MOST);
        scene.setVelocity(id, 3.0, 0.0);

        scene.step(10);

        assertEquals(7.0, scene.getX(id), EPSILON);
        assertEquals(3.0, scene.movables.get(id).getVelocityX());
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);

        scene.step(60);

        assertTrue(scene.hanger(id).isHanging());
        assertEquals(ROPE_END, scene.getX(id), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityX());
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
    }

    /**
     * A wall stops a box moving along a rope.
     */
    @Test
    void testWall()
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS);
        scene.tiles.fill(0, 0, COLUMNS, 1);
        scene.marks.set(3, 6, 7, HangScene.ROPE.marks());
        scene.tiles.set(8, 6, true);
        final long id = scene.add(4.5, 8.5);
        scene.stepUntilHanging(id, MOST);
        scene.setVelocity(id, 3.0, 0.0);

        scene.step(120);

        assertTrue(scene.hanger(id).isHanging());
        assertEquals(10.0, scene.hanger(id).getLineMaxX());
        assertEquals(8.0 - HangScene.WIDTH / 2.0, scene.getX(id), EPSILON);
        assertEquals(7.0, scene.getTop(id), EPSILON);
    }

    /**
     * A box hanging from an edge is held still: its horizontal velocity is set to {@code 0}.
     */
    @Test
    void testEdgeHeldStill()
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS);
        scene.marks.set(ROPE_COLUMN, ROPE_ROW, ROPE_CELLS, HangScene.EDGE.marks());
        final long id = scene.add(6.5, 7.5);
        scene.stepUntilHanging(id, MOST);
        assertEquals(1, scene.hanger(id).getKind());
        scene.setVelocity(id, 3.0, 0.0);

        scene.step(30);

        assertEquals(6.5, scene.getX(id), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityX());
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
    }

    /**
     * A box hanging from the edge of a ledge, its hands beyond its side, climbs up onto it: it stands on the ledge,
     * the middle of its bottom at its hands, then is grounded.
     */
    @Test
    void testClimb()
    {
        final HangScene scene = createLedge(false);
        final long id = scene.system.getQuery().getId(0);
        assertTrue(scene.hanger(id).isHanging());
        assertEquals(9.75, scene.getX(id), EPSILON);
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);

        assertTrue(scene.system.climb(id));
        assertEquals(HangState.CLIMBING, scene.hanger(id).getState());

        scene.step(1);

        assertEquals(HangState.FREE, scene.hanger(id).getState());
        assertEquals(10.1, scene.getX(id), EPSILON);
        assertEquals(ROPE_Y, scene.getBottom(id), EPSILON);
        assertEquals(id + " CLIMB 1 10.0 11.0 6.0", scene.events.get(scene.events.size() - 1));

        scene.step(10);

        assertTrue(scene.jumpables.get(id).isGrounded());
        assertEquals(ROPE_Y, scene.getBottom(id), EPSILON);
        assertFalse(scene.hanger(id).isHanging());
    }

    /**
     * A climb lasts the climb duration: the box is held where it hung until its end.
     */
    @Test
    void testClimbDuration()
    {
        final HangScene scene = createLedge(false);
        final long id = scene.system.getQuery().getId(0);
        scene.hanger(id).setClimbDuration(0.1);

        assertTrue(scene.system.climb(id));
        scene.step(5);

        assertEquals(HangState.CLIMBING, scene.hanger(id).getState());
        assertEquals(9.75, scene.getX(id), EPSILON);
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
        assertFalse(scene.system.release(id));
        assertFalse(scene.system.climb(id));

        scene.step(1);

        assertEquals(HangState.FREE, scene.hanger(id).getState());
        assertEquals(ROPE_Y, scene.getBottom(id), EPSILON);
    }

    /**
     * A climb under a ceiling is refused, and nothing changes; a rope cannot be climbed.
     */
    @Test
    void testClimbRefused()
    {
        final HangScene scene = createLedge(true);
        final long id = scene.system.getQuery().getId(0);
        final int events = scene.events.size();

        assertFalse(scene.system.climb(id));

        assertTrue(scene.hanger(id).isHanging());
        assertEquals(events, scene.events.size());

        final HangScene rope = createRope();
        final long hanging = rope.add(6.5, 7.5);
        rope.stepUntilHanging(hanging, MOST);

        assertFalse(rope.system.climb(hanging));
        assertTrue(rope.hanger(hanging).isHanging());
    }

    /**
     * Letting go: the box is free, its delay started, the event reported, and it falls.
     */
    @Test
    void testRelease()
    {
        final HangScene scene = createRope();
        final long id = scene.add(6.5, 7.5);
        scene.stepUntilHanging(id, MOST);

        assertTrue(scene.system.release(id));

        assertEquals(HangState.FREE, scene.hanger(id).getState());
        assertEquals(Hanger.DEFAULT_DELAY, scene.hanger(id).getDelayLeft());
        assertEquals(id + " RELEASE 0 5.0 9.0 6.0", scene.events.get(1));
        assertFalse(scene.system.release(id));

        scene.step(MOST);

        assertEquals(1.0, scene.getBottom(id), EPSILON);
        assertEquals(2, scene.events.size());
    }

    /**
     * Jumping: the box is free with the velocity of the jump, its delay started, the event reported.
     */
    @Test
    void testJump()
    {
        final HangScene scene = createRope();
        final long id = scene.add(6.5, 7.5);
        scene.stepUntilHanging(id, MOST);

        assertTrue(scene.system.jump(id, 2.0, 5.0));

        assertEquals(HangState.FREE, scene.hanger(id).getState());
        assertEquals(2.0, scene.movables.get(id).getVelocityX());
        assertEquals(5.0, scene.movables.get(id).getVelocityY());
        assertEquals(id + " JUMP 0 5.0 9.0 6.0", scene.events.get(1));
        assertFalse(scene.system.jump(id, 0.0, 0.0));

        scene.step(5);

        assertTrue(scene.getTop(id) > ROPE_Y);
        assertTrue(scene.getX(id) > 6.5);
    }

    /**
     * Two ropes two tiles apart: letting go of the upper one, the lower one is caught after the delay, not the upper
     * one again; with a delay longer than the fall, the lower one is passed and the box lands on the floor; with no
     * delay, the upper one is caught again at once.
     */
    @Test
    void testTwoRopes()
    {
        assertEquals(List.of("CATCH 0 4.0 9.0 8.0", "RELEASE 0 4.0 9.0 8.0", "CATCH 0 4.0 9.0 6.0"),
                     fallFromUpperRope(Hanger.DEFAULT_DELAY));
        assertEquals(List.of("CATCH 0 4.0 9.0 8.0", "RELEASE 0 4.0 9.0 8.0"), fallFromUpperRope(0.5));
        assertEquals(List.of("CATCH 0 4.0 9.0 8.0", "RELEASE 0 4.0 9.0 8.0", "CATCH 0 4.0 9.0 8.0"),
                     fallFromUpperRope(0.0));
    }

    /**
     * No catch before the delay, a catch after it: a box jumping straight up from a rope falls back past it after
     * 17 or 18 steps; with the default delay, 15 steps, it catches it again; with a delay of 30 steps, it misses it.
     */
    @Test
    void testDelay()
    {
        final HangScene scene = createRope();
        final long id = scene.add(6.5, 7.5);
        final long slow = scene.add(7.5, 7.5);
        scene.hanger(slow).setDelay(0.5);
        scene.step(MOST);
        scene.system.jump(id, 0.0, 3.0);
        scene.system.jump(slow, 0.0, 3.0);

        scene.step(14);

        assertFalse(scene.hanger(id).isHanging());
        assertTrue(scene.hanger(id).getDelayLeft() > 0.0);

        scene.step(1);

        assertEquals(0.0, scene.hanger(id).getDelayLeft());
        assertTrue(scene.getTop(id) > ROPE_Y);

        assertTrue(scene.stepUntilHanging(id, 4) < 4);
        assertTrue(scene.hanger(id).isHanging());
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
        assertFalse(scene.hanger(slow).isHanging());

        scene.step(MOST);

        assertFalse(scene.hanger(slow).isHanging());
        assertEquals(1.0, scene.getBottom(slow), EPSILON);
    }

    /**
     * The same catches and positions whatever the order of the IDs.
     */
    @Test
    void testIdsReversed()
    {
        final HangScene forward = createRope();
        final long first = forward.add(6.5, 7.5);
        final long second = forward.add(ROPE_END + 0.5, 7.5);
        final HangScene backward = createRope();
        final long last = backward.add(ROPE_END + 0.5, 7.5);
        final long other = backward.add(6.5, 7.5);
        forward.step(MOST);
        backward.step(MOST);

        assertTrue(forward.hanger(first).isHanging());
        assertTrue(backward.hanger(other).isHanging());
        assertEquals(forward.getTop(first), backward.getTop(other));
        assertFalse(forward.hanger(second).isHanging());
        assertFalse(backward.hanger(last).isHanging());
        assertEquals(forward.getBottom(second), backward.getBottom(last));
    }

    /**
     * A line that loses its marks under the hands is let go at the next step; marks added to a line extend it.
     */
    @Test
    void testLineChanged()
    {
        final HangScene scene = createRope();
        final long id = scene.add(6.5, 7.5);
        scene.stepUntilHanging(id, MOST);
        scene.marks.set(ROPE_COLUMN + ROPE_CELLS, ROPE_ROW, 2, HangScene.ROPE.marks());

        scene.step(1);

        assertEquals(11.0, scene.hanger(id).getLineMaxX());

        scene.marks.set(ROPE_COLUMN, ROPE_ROW, 6, 0);
        scene.step(1);

        assertFalse(scene.hanger(id).isHanging());
        assertEquals(id + " RELEASE 0 5.0 11.0 6.0", scene.events.get(1));
        assertEquals(Hanger.DEFAULT_DELAY, scene.hanger(id).getDelayLeft());
    }

    /**
     * Without mark query nothing is caught, and a line held is let go.
     */
    @Test
    void testNoMarks()
    {
        final HangScene scene = createRope();
        final long id = scene.add(6.5, 7.5);
        scene.stepUntilHanging(id, MOST);
        scene.system.setMarkQuery(null);

        scene.step(1);

        assertFalse(scene.hanger(id).isHanging());

        final long other = scene.add(7.5, 7.5);
        scene.step(MOST);

        assertFalse(scene.hanger(other).isHanging());
        assertEquals(1.0, scene.getBottom(other), EPSILON);
    }

    /**
     * A hanger catches only the kinds of its mask.
     */
    @Test
    void testKinds()
    {
        final HangScene scene = createRope();
        final long id = scene.add(6.5, 7.5);
        scene.hanger(id).setKinds(1 << 1);

        scene.step(MOST);

        assertFalse(scene.hanger(id).isHanging());
        assertEquals(1.0, scene.getBottom(id), EPSILON);
    }

    /**
     * Of several lines between the hands, the highest is caught, then the lowest index of kind.
     */
    @Test
    void testOrder()
    {
        final HangKind low = new HangKind(1, true, false, 0.5);
        final HangKind high = new HangKind(1, false, true);
        final HangScene heights = new HangScene(COLUMNS, ROWS, low, high);
        heights.marks.set(ROPE_COLUMN, ROPE_ROW, 1, 1);
        final long id = heights.add(5.5, ROPE_Y + 0.001);
        heights.hanger(id).setCatchDistance(1.0);

        heights.step(1);

        assertEquals(1, heights.hanger(id).getKind());
        assertEquals(ROPE_Y, heights.hanger(id).getLineY());

        final HangScene ties = new HangScene(COLUMNS, ROWS, HangScene.EDGE, high, HangScene.ROPE);
        ties.marks.set(ROPE_COLUMN, ROPE_ROW, 1, 3);
        final long tie = ties.add(5.5, ROPE_Y + 0.001);

        ties.step(1);

        assertEquals(0, ties.hanger(tie).getKind());
    }

    /**
     * Lets go of the upper of two ropes two tiles apart and returns the events.
     *
     * @param delay The delay of the box, in seconds.
     * @return The events, without the IDs.
     */
    private static List<String> fallFromUpperRope(double delay)
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS);
        scene.tiles.fill(0, 0, COLUMNS, 1);
        scene.marks.set(4, 7, 5, HangScene.ROPE.marks());
        scene.marks.set(4, 5, 5, HangScene.ROPE.marks());
        final long id = scene.add(6.5, 9.0);
        scene.hanger(id).setDelay(delay);
        scene.stepUntilHanging(id, MOST);
        scene.system.release(id);
        scene.step(MOST);
        return scene.events.stream().map(line -> line.substring(line.indexOf(' ') + 1)).toList();
    }
}
