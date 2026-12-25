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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Integration tests of {@link HangSystem#cancel(long)} with the standard pipeline: hanging, climbing up and climbing
 * down, refused when free, and the object moved elsewhere after it (REQ-STD-024, ADR-0517).
 */
final class HangCancelTest
{
    /** The tolerance on a position, in meters. */
    private static final double EPSILON = 1.0E-9;
    /** The row of the rope: from 5 to 9 m at 6 m, over one-way platforms. */
    private static final int ROPE_ROW = 5;
    /** The height of the rope, in meters. */
    private static final double ROPE_Y = 6.0;
    /** The place of the box, in meters. */
    private static final double X = 6.5;
    /** The duration of a climb, in seconds. */
    private static final double CLIMB = 0.5;
    /** The delay, in seconds. */
    private static final double DELAY = 0.1;
    /** The event reported by a cancel. */
    private static final String RELEASE = " RELEASE 0 5.0 9.0 6.0";

    /**
     * Creates a scene with a floor and the rope.
     *
     * @return The scene.
     */
    private static HangScene createRope()
    {
        final HangScene scene = new HangScene(20, 14, HangScene.LINE);
        scene.tiles.fill(0, 0, 20, 1);
        scene.marks.set(5, ROPE_ROW, 4, HangScene.LINE.marks());
        scene.platforms.fill(5, ROPE_ROW, 4, 1);
        return scene;
    }

    /**
     * Adds a box with the durations of the test.
     *
     * @param scene The scene.
     * @param top The top of the box, in meters.
     * @return The ID of the box.
     */
    private static long add(HangScene scene, double top)
    {
        final long id = scene.add(X, top);
        scene.hanger(id).setClimbDuration(CLIMB);
        scene.hanger(id).setDelay(DELAY);
        return id;
    }

    /**
     * Adds a box hanging from the rope.
     *
     * @param scene The scene.
     * @return The ID of the box.
     */
    private static long addHanging(HangScene scene)
    {
        final long id = add(scene, ROPE_Y + 0.001);
        assertTrue(scene.stepUntilHanging(id, 5) < 5);
        return id;
    }

    /**
     * Cancels, and checks the box free where it was, its delay started and the event reported once.
     *
     * @param scene The scene.
     * @param id The box.
     */
    private static void assertCancelled(HangScene scene, long id)
    {
        final double x = scene.getX(id);
        final double top = scene.getTop(id);
        final int events = scene.events.size();
        final Hanger hanger = scene.hanger(id);

        assertTrue(scene.system.cancel(id));

        assertEquals(HangState.FREE, hanger.getState());
        assertEquals(Hanger.NO_KIND, hanger.getKind());
        assertFalse(hanger.isDescending());
        assertEquals(0.0, hanger.getClimbLeft());
        assertEquals(DELAY, hanger.getDelayLeft());
        assertEquals(x, scene.getX(id));
        assertEquals(top, scene.getTop(id));
        assertEquals(events + 1, scene.events.size());
        assertEquals(id + RELEASE, scene.events.get(events));

        assertFalse(scene.system.cancel(id));
        assertEquals(events + 1, scene.events.size());
        assertEquals(DELAY, hanger.getDelayLeft());
    }

    /**
     * A hanging box is let go with its velocity, as by a release.
     */
    @Test
    void testHanging()
    {
        final HangScene scene = createRope();
        final long id = addHanging(scene);
        scene.setVelocity(id, 2.0, -1.0);

        assertCancelled(scene, id);

        assertEquals(2.0, scene.movables.get(id).getVelocityX());
        assertEquals(-1.0, scene.movables.get(id).getVelocityY());

        scene.step(240);

        assertEquals(1.0, scene.getBottom(id), EPSILON);
    }

    /**
     * A box climbing up falls from where it hung, and keeps the velocity given before the call; a release and a jump
     * are refused there.
     */
    @Test
    void testClimbing()
    {
        final HangScene scene = createRope();
        final long id = addHanging(scene);
        assertTrue(scene.system.climb(id));
        scene.step(5);
        assertFalse(scene.system.release(id));
        assertFalse(scene.system.jump(id, 0.0, 0.0));
        scene.setVelocity(id, -1.0, -2.0);

        assertCancelled(scene, id);

        assertEquals(-1.0, scene.movables.get(id).getVelocityX());
        assertEquals(-2.0, scene.movables.get(id).getVelocityY());

        scene.step(240);

        assertFalse(scene.hanger(id).isHanging());
        assertEquals(1.0, scene.getBottom(id), EPSILON);
    }

    /**
     * A box climbing down stays standing on the line, where it may climb down again.
     */
    @Test
    void testDescending()
    {
        final HangScene scene = createRope();
        final long id = add(scene, ROPE_Y + HangScene.HEIGHT);
        scene.step(3);
        assertTrue(scene.system.descend(id));
        scene.step(5);

        assertCancelled(scene, id);

        scene.step(5);

        assertEquals(ROPE_Y, scene.getBottom(id), EPSILON);
        assertTrue(scene.jumpables.get(id).isGrounded());
        assertTrue(scene.system.descend(id));
    }

    /**
     * A box moved elsewhere after a cancel is not brought back to the line.
     */
    @Test
    void testMovedElsewhere()
    {
        final HangScene scene = createRope();
        final long id = addHanging(scene);
        assertTrue(scene.system.climb(id));
        assertTrue(scene.system.cancel(id));
        scene.transformables.get(id).place(15.0, 1.5);

        scene.step(60);

        assertEquals(15.0, scene.getX(id), EPSILON);
        assertEquals(1.0, scene.getBottom(id), EPSILON);
        assertEquals(HangState.FREE, scene.hanger(id).getState());
    }

    /**
     * An object that is gone or has no hanger is refused.
     */
    @Test
    void testRefused()
    {
        final HangScene scene = createRope();
        final long id = addHanging(scene);
        final long other = scene.world.create();
        scene.world.remove(id);
        scene.world.flush();

        assertThrows(IllegalArgumentException.class, () -> scene.system.cancel(id));
        assertThrows(IllegalStateException.class, () -> scene.system.cancel(other));
    }
}
