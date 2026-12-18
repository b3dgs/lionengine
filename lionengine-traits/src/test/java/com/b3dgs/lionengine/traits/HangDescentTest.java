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
 * Integration tests of {@link HangSystem#descend(long)} with the standard pipeline: a box standing on a rope it is
 * given a one-way floor on, or on the edge of a ledge, climbs down to hang from it, then moves along, climbs up, lets
 * go and jumps; the refusals; the hands kept inside the span; a call from a system after the movement (REQ-STD-024,
 * ADR-0444).
 */
final class HangDescentTest
{
    /** The tolerance on a position, in meters. */
    private static final double EPSILON = 1.0E-9;
    /** The most steps of a fall. */
    private static final int MOST = 240;
    /** Steps to stand, grounded. */
    private static final int SETTLE = 10;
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
    /** Where the box stands, in meters. */
    private static final double STAND_X = 6.5;
    /** The index of the kind {@link HangScene#LINE} in the scenes. */
    private static final int LINE = 2;
    /** The step of the game of the issue, in seconds: 50 steps per second. */
    private static final double GAME_STEP = 1.0 / 50.0;
    /** The climb of the game of the issue: 51 steps of 1/50 s. */
    private static final double GAME_CLIMB = 51.0 / 50.0;
    /** A jump from the rope high enough to land on it, in meters per second: 1.6 m. */
    private static final double JUMP = 8.0;

    /**
     * Creates a scene whose kinds are the rope, the edge and the line climbed, with a floor, and a box standing,
     * grounded, on a line of a kind over the row {@link #ROPE_ROW}.
     *
     * @param kind The kind marked under the box.
     * @param solid {@code true} for solid tiles under the line, {@code false} for one-way platforms.
     * @return The scene, its box the first object.
     */
    private static HangScene createStanding(HangKind kind, boolean solid)
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS, HangScene.ROPE, HangScene.EDGE, HangScene.LINE);
        scene.tiles.fill(0, 0, COLUMNS, 1);
        scene.marks.set(ROPE_COLUMN, ROPE_ROW, ROPE_CELLS, kind.marks());
        if (solid)
        {
            scene.tiles.fill(ROPE_COLUMN, ROPE_ROW, ROPE_CELLS, 1);
        }
        else
        {
            scene.platforms.fill(ROPE_COLUMN, ROPE_ROW, ROPE_CELLS, 1);
        }
        final long id = scene.add(STAND_X, ROPE_Y + HangScene.HEIGHT);
        scene.step(SETTLE);
        assertTrue(scene.jumpables.get(id).isGrounded());
        return scene;
    }

    /**
     * Returns the events of a scene without the IDs.
     *
     * @param scene The scene.
     * @return The events.
     */
    private static List<String> events(HangScene scene)
    {
        return scene.events.stream().map(line -> line.substring(line.indexOf(' ') + 1)).toList();
    }

    /**
     * Checks that a climb down is refused and changes nothing.
     *
     * @param scene The scene.
     * @param id The box.
     */
    private static void assertRefused(HangScene scene, long id)
    {
        final Hanger hanger = scene.hanger(id);
        final HangState state = hanger.getState();
        final double x = scene.getX(id);
        final double bottom = scene.getBottom(id);
        final double velocityY = scene.movables.get(id).getVelocityY();
        final int events = scene.events.size();

        assertFalse(scene.system.descend(id));

        assertEquals(state, hanger.getState());
        assertFalse(hanger.isDescending());
        assertEquals(x, scene.getX(id));
        assertEquals(bottom, scene.getBottom(id));
        assertEquals(velocityY, scene.movables.get(id).getVelocityY());
        assertEquals(events, scene.events.size());
    }

    /**
     * Checks that a box hangs at the end of its climb down: hanging, not descending, no climb left, its hands on the
     * line, at an X, velocity {@code 0}, not grounded.
     *
     * @param scene The scene.
     * @param id The box.
     * @param x The horizontal center of the box expected, in meters.
     */
    private static void assertHanging(HangScene scene, long id, double x)
    {
        final Hanger hanger = scene.hanger(id);

        assertEquals(HangState.HANGING, hanger.getState());
        assertFalse(hanger.isDescending());
        assertEquals(0.0, hanger.getClimbLeft());
        assertEquals(hanger.getLineY(), scene.getTop(id), EPSILON);
        assertEquals(x, scene.getX(id), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityX());
        assertEquals(0.0, scene.movables.get(id).getVelocityY());
        assertFalse(scene.jumpables.get(id).isGrounded());
    }

    /**
     * The case of the game: a box standing on a rope climbs down in 51 steps of 1/50 s, held where it stood, then
     * hangs from the rope, its hands on the line at its X, velocity {@code 0}, not grounded, the listener told
     * {@code CLIMB} then {@code CATCH}.
     */
    @Test
    void testDescendRope()
    {
        final HangScene scene = createStanding(HangScene.LINE, false);
        final long id = scene.system.getQuery().getId(0);
        final Hanger hanger = scene.hanger(id);
        hanger.setClimbDuration(GAME_CLIMB);

        assertTrue(scene.system.descend(id));

        assertEquals(HangState.CLIMBING, hanger.getState());
        assertTrue(hanger.isDescending());
        assertEquals(GAME_CLIMB, hanger.getClimbLeft());
        assertEquals(LINE, hanger.getKind());
        assertEquals(ROPE_COLUMN, hanger.getLineMinX());
        assertEquals(ROPE_END, hanger.getLineMaxX());
        assertEquals(ROPE_Y, hanger.getLineY());
        assertEquals(0.0, scene.movables.get(id).getVelocityY());
        assertEquals(List.of("CLIMB 2 5.0 9.0 6.0"), events(scene));

        double left = hanger.getClimbLeft();
        for (int i = 0; i < 50; i++)
        {
            scene.world.update(GAME_STEP);

            assertEquals(HangState.CLIMBING, hanger.getState());
            assertTrue(hanger.isDescending());
            assertTrue(hanger.getClimbLeft() < left);
            left = hanger.getClimbLeft();
            assertEquals(ROPE_Y, scene.getBottom(id), EPSILON);
            assertEquals(STAND_X, scene.getX(id), EPSILON);
        }
        assertEquals(1, scene.events.size());

        scene.world.update(GAME_STEP);

        assertHanging(scene, id, STAND_X);
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
        assertEquals(List.of("CLIMB 2 5.0 9.0 6.0", "CATCH 2 5.0 9.0 6.0"), events(scene));

        scene.step(30);

        assertTrue(hanger.isHanging());
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
        assertFalse(scene.jumpables.get(id).isGrounded());
    }

    /**
     * After a climb down a box moves along the rope, climbs up onto it and stands, climbs down again, jumps from it
     * over the rope and lands on it, climbs down once more and lets go, falling through it to the floor.
     */
    @Test
    void testDescendThenAsBefore()
    {
        final HangScene scene = createStanding(HangScene.LINE, false);
        final long id = scene.system.getQuery().getId(0);
        final Hanger hanger = scene.hanger(id);
        assertTrue(scene.system.descend(id));
        scene.step(1);
        scene.setVelocity(id, 3.0, 0.0);

        scene.step(10);

        assertTrue(hanger.isHanging());
        assertEquals(7.0, scene.getX(id), EPSILON);
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);

        assertTrue(scene.system.climb(id));
        scene.step(SETTLE);

        assertEquals(HangState.FREE, hanger.getState());
        assertTrue(scene.jumpables.get(id).isGrounded());
        assertEquals(ROPE_Y, scene.getBottom(id), EPSILON);
        assertEquals(7.0, scene.getX(id), EPSILON);

        assertTrue(scene.system.descend(id));
        scene.step(1);
        assertTrue(scene.system.jump(id, 0.0, JUMP));
        scene.step(5);

        assertTrue(scene.getTop(id) > ROPE_Y);
        assertFalse(hanger.isHanging());

        scene.step(MOST);

        assertTrue(scene.jumpables.get(id).isGrounded());
        assertEquals(ROPE_Y, scene.getBottom(id), EPSILON);
        assertTrue(scene.system.descend(id));
        scene.step(1);
        assertTrue(scene.system.release(id));
        scene.step(MOST);

        assertEquals(1.0, scene.getBottom(id), EPSILON);
        assertEquals(List.of("CLIMB 2 5.0 9.0 6.0",
                             "CATCH 2 5.0 9.0 6.0",
                             "CLIMB 2 5.0 9.0 6.0",
                             "CLIMB 2 5.0 9.0 6.0",
                             "CATCH 2 5.0 9.0 6.0",
                             "JUMP 2 5.0 9.0 6.0",
                             "CLIMB 2 5.0 9.0 6.0",
                             "CATCH 2 5.0 9.0 6.0",
                             "RELEASE 2 5.0 9.0 6.0"),
                     events(scene));
    }

    /**
     * A box hanging from the edge of a ledge, its hands beyond its side, climbs up, then climbs back down: it hangs
     * where it hung, the hands at the X where the middle of its bottom stood; then it climbs up again.
     */
    @Test
    void testDescendLedge()
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS);
        scene.tiles.fill(0, 0, COLUMNS, 1);
        scene.tiles.fill(10, 0, 5, 6);
        scene.marks.set(10, 5, 1, HangScene.EDGE.marks());
        final long id = scene.add(9.75, 7.5);
        final Hanger hanger = scene.hanger(id);
        hanger.setHands(0.35, 0.0);
        scene.stepUntilHanging(id, MOST);
        assertTrue(scene.system.climb(id));
        scene.step(SETTLE);
        assertTrue(scene.jumpables.get(id).isGrounded());
        assertEquals(10.1, scene.getX(id), EPSILON);

        assertTrue(scene.system.descend(id));

        assertEquals(HangState.CLIMBING, hanger.getState());
        assertTrue(hanger.isDescending());
        assertEquals(1, hanger.getKind());

        scene.step(1);

        assertHanging(scene, id, 9.75);
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
        assertEquals(List.of("CATCH 1 10.0 11.0 6.0",
                             "CLIMB 1 10.0 11.0 6.0",
                             "CLIMB 1 10.0 11.0 6.0",
                             "CATCH 1 10.0 11.0 6.0"),
                     events(scene));

        scene.step(SETTLE);

        assertTrue(hanger.isHanging());
        assertEquals(9.75, scene.getX(id), EPSILON);
        assertTrue(scene.system.climb(id));
    }

    /**
     * A climb down is refused, nothing changed: in the air, on a line of a kind without climb, on a kind the hanger
     * does not catch, on a line over a solid tile (the hanging box would overlap it), on the floor away from a line,
     * without mark query, and without a {@link Jumpable}.
     */
    @Test
    void testRefused()
    {
        final HangScene air = createStanding(HangScene.LINE, false);
        final long falling = air.add(STAND_X + 1.0, ROPE_Y + 3.0);
        air.step(2);
        assertRefused(air, falling);

        final HangScene rope = createStanding(HangScene.ROPE, false);
        assertRefused(rope, rope.system.getQuery().getId(0));

        final HangScene notCaught = createStanding(HangScene.LINE, false);
        final long other = notCaught.system.getQuery().getId(0);
        notCaught.hanger(other).setKinds(0b011);
        assertRefused(notCaught, other);

        final HangScene solid = createStanding(HangScene.LINE, true);
        assertRefused(solid, solid.system.getQuery().getId(0));

        final HangScene floor = createStanding(HangScene.LINE, false);
        final long away = floor.add(15.5, 1.0 + HangScene.HEIGHT);
        floor.step(SETTLE);
        assertTrue(floor.jumpables.get(away).isGrounded());
        assertRefused(floor, away);

        final HangScene noMarks = createStanding(HangScene.LINE, false);
        noMarks.system.setMarkQuery(null);
        assertRefused(noMarks, noMarks.system.getQuery().getId(0));

        final HangScene noJump = createStanding(HangScene.LINE, false);
        final long box = noJump.system.getQuery().getId(0);
        noJump.jumpables.remove(box);
        noJump.world.flush();
        assertRefused(noJump, box);
    }

    /**
     * A box hanging, or climbing down, cannot climb down: the call is refused, nothing changed.
     */
    @Test
    void testRefusedWhileHangingOrClimbing()
    {
        final HangScene scene = createStanding(HangScene.LINE, false);
        final long id = scene.system.getQuery().getId(0);
        scene.hanger(id).setClimbDuration(0.5);
        assertTrue(scene.system.descend(id));

        assertFalse(scene.system.descend(id));
        assertFalse(scene.system.climb(id));
        assertFalse(scene.system.release(id));
        assertFalse(scene.system.jump(id, 0.0, 1.0));
        assertTrue(scene.hanger(id).isDescending());
        assertEquals(1, scene.events.size());

        scene.step(MOST);

        assertTrue(scene.hanger(id).isHanging());
        assertRefused(scene, id);
    }

    /**
     * A box standing over the end of the line, the middle of its bottom beyond it, ends with its hands at the end of the
     * line; of two kinds that allow climbing on one cell, the lowest index is taken.
     */
    @Test
    void testSpanAndOrder()
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS, HangScene.ROPE, HangScene.EDGE, HangScene.LINE);
        scene.tiles.fill(0, 0, COLUMNS, 1);
        scene.platforms.fill(ROPE_COLUMN, ROPE_ROW, ROPE_CELLS, 1);
        scene.marks.set(ROPE_COLUMN, ROPE_ROW, ROPE_CELLS - 1, HangScene.LINE.marks());
        scene.marks.set(ROPE_COLUMN + ROPE_CELLS - 1,
                        ROPE_ROW,
                        1,
                        HangScene.LINE.marks() | HangScene.EDGE.marks());
        final long id = scene.add(ROPE_END + 0.2, ROPE_Y + HangScene.HEIGHT);
        scene.step(SETTLE);
        assertTrue(scene.jumpables.get(id).isGrounded());

        assertTrue(scene.system.descend(id));
        scene.step(1);

        assertTrue(scene.hanger(id).isHanging());
        assertEquals(1, scene.hanger(id).getKind());
        assertEquals(ROPE_END - 1.0, scene.hanger(id).getLineMinX());
        assertEquals(ROPE_END, scene.hanger(id).getLineMaxX());
        assertEquals(ROPE_END, scene.getX(id), EPSILON);
        assertEquals(ROPE_Y, scene.getTop(id), EPSILON);
    }

    /**
     * A climb down called from a system between the movement and the hang, the box moved down by its gravity in the
     * step, reads the line where the box stood, and ends where a call between the steps ends.
     */
    @Test
    void testFromSystemAfterMovement()
    {
        final HangScene between = createStanding(HangScene.LINE, false);
        final long first = between.system.getQuery().getId(0);
        assertTrue(between.system.descend(first));
        between.step(2);

        final HangScene inStep = createStanding(HangScene.LINE, false);
        final long second = inStep.system.getQuery().getId(0);
        final boolean[] started = new boolean[1];
        inStep.world.addSystem(step ->
        {
            if (!started[0])
            {
                started[0] = inStep.system.descend(second);
            }
        }, MovementSystem.SLOT + 50);
        inStep.step(2);

        assertTrue(started[0]);
        assertTrue(inStep.hanger(second).isHanging());
        assertEquals(between.getX(first), inStep.getX(second), EPSILON);
        assertEquals(between.getTop(first), inStep.getTop(second), EPSILON);
        assertEquals(events(between), events(inStep));
    }
}
