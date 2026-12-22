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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;

/**
 * Integration tests of {@link ProjectileSystem} with the standard systems: an aimed shot under gravity reaches a fixed
 * target, a shot ends on a wall and at its life with its effect, a mask that excludes a layer passes its objects, the
 * priority of the ends, the order of the ends of a step whatever the IDs, and the operations and their refusals
 * (REQ-STD-025, ADR-0428).
 */
final class ProjectileSystemTest
{
    /** Tolerance of a position. */
    private static final double EPSILON = 1.0E-9;
    /** The gravity, pulling down. */
    private static final double GRAVITY = -9.81;
    /** A fast speed: 10 m per step. */
    private static final double FAST = 600.0;
    /** The effect of a spark. */
    private static final String SPARK = "spark";

    /**
     * An aimed shot under gravity, fired at a fixed target out of its line, ends on it: {@code HIT_OBJECT}, the
     * target named, near it, once; then it is removed.
     */
    @Test
    void testAimedShotReachesTarget()
    {
        final ProjectileScene scene = new ProjectileScene();
        final long target = scene.target(15.0, 3.0, 1.0);
        final long shot = scene.shot(0.0, 1.0, 20.0);
        scene.gravities.add(shot).setAcceleration(GRAVITY);
        scene.projectiles.get(shot).setAimed(true);
        scene.world.flush();

        scene.system.aim(shot, 15.0, 3.0);
        assertTrue(scene.movables.get(shot).getVelocityY() > 0.0);
        scene.step(120);

        assertEquals(1, scene.ends.size());
        final ProjectileScene.End end = scene.ends.get(0);
        assertEquals(shot, end.id());
        assertSame(ProjectileEnd.HIT_OBJECT, end.end());
        assertEquals(target, end.other());
        assertEquals(15.0, end.x(), 1.0);
        assertEquals(3.0, end.y(), 1.0);
        assertNull(end.effect());
        assertFalse(scene.world.isAlive(shot));
        assertTrue(scene.world.isAlive(target));
    }

    /**
     * The same shot not aimed flies straight at the target and falls under it: it misses and ends on the wall.
     */
    @Test
    void testNotAimedFallsShort()
    {
        final ProjectileScene scene = new ProjectileScene();
        scene.target(15.0, 10.0, 1.0);
        final long shot = scene.shot(0.0, 10.0, 30.0);
        scene.gravities.add(shot).setAcceleration(GRAVITY);
        scene.world.flush();

        scene.system.aim(shot, 15.0, 10.0);
        assertEquals(30.0, scene.movables.get(shot).getVelocityX(), EPSILON);
        assertEquals(0.0, scene.movables.get(shot).getVelocityY(), EPSILON);
        scene.step(100);

        assertEquals(1, scene.ends.size());
        assertSame(ProjectileEnd.HIT_TILE, scene.ends.get(0).end());
    }

    /**
     * A shot ends on the wall with its effect, at its contact, without object.
     */
    @Test
    void testWall()
    {
        final ProjectileScene scene = new ProjectileScene();
        final long shot = scene.shot(25.0, 1.0, FAST);
        scene.projectiles.get(shot).setEffect(SPARK);
        scene.system.fire(shot, 1.0, 0.0);

        scene.step(3);

        assertEquals(List.of(new ProjectileScene.End(shot,
                                                     ProjectileEnd.HIT_TILE,
                                                     ProjectileScene.WALL_X - ProjectileScene.SHOT_SIZE / 2.0,
                                                     1.0,
                                                     World.NO_OBJECT,
                                                     SPARK)),
                     scene.ends);
        assertFalse(scene.world.isAlive(shot));
    }

    /**
     * A shot whose tiles do not end it is stopped by the wall and ends at its life, with its effect; a shot ends at
     * its life once, removed by the flush of that step.
     */
    @Test
    void testExpired()
    {
        final ProjectileScene scene = new ProjectileScene();
        final long shot = scene.shot(35.0, 1.0, 60.0);
        scene.projectiles.get(shot).setHittingTiles(false);
        scene.projectiles.get(shot).setEffect("puff");
        scene.lifetimes.add(shot).setDuration(0.5);
        scene.world.flush();
        scene.system.fire(shot, 1.0, 0.0);

        scene.step(29);
        assertTrue(scene.ends.isEmpty());
        assertEquals(ProjectileScene.WALL_X - ProjectileScene.SHOT_SIZE / 2.0,
                     scene.transformables.get(shot).getX(),
                     EPSILON);

        scene.step(2);
        assertEquals(1, scene.ends.size());
        assertSame(ProjectileEnd.EXPIRED, scene.ends.get(0).end());
        assertEquals("puff", scene.ends.get(0).effect());
        assertFalse(scene.world.isAlive(shot));
        scene.step(2);
        assertEquals(1, scene.ends.size());
    }

    /**
     * A shot whose mask excludes the layer of a target passes it and ends on the wall.
     */
    @Test
    void testMaskPasses()
    {
        final ProjectileScene scene = new ProjectileScene();
        scene.target(30.0, 1.0, 1.0);
        final long shot = scene.shot(15.0, 1.0, FAST);
        scene.collidables.get(shot).setMask(ProjectileScene.SHOT_LAYER);
        scene.system.fire(shot, 1.0, 0.0);

        scene.step(4);

        assertEquals(1, scene.ends.size());
        assertSame(ProjectileEnd.HIT_TILE, scene.ends.get(0).end());
    }

    /**
     * In one step, a shot that crosses two targets and touches the wall ends on the lowest target.
     */
    @Test
    void testPriority()
    {
        final ProjectileScene scene = new ProjectileScene();
        final long first = scene.target(38.0, 1.0, 0.5);
        scene.target(36.0, 1.0, 0.5);
        final long shot = scene.shot(32.0, 1.0, FAST);
        scene.system.fire(shot, 1.0, 0.0);

        scene.step(1);

        assertEquals(1, scene.ends.size());
        assertSame(ProjectileEnd.HIT_OBJECT, scene.ends.get(0).end());
        assertEquals(first, scene.ends.get(0).other());
    }

    /**
     * Two shots ending in one step are reported in ascending ID; created in the reverse order, the shots of the same
     * places end the same, still in ascending ID.
     */
    @Test
    void testOrder()
    {
        final List<ProjectileScene.End> forward = twoShots(false);
        final List<ProjectileScene.End> reversed = twoShots(true);

        assertEquals(2, forward.size());
        assertTrue(forward.get(0).id() < forward.get(1).id());
        assertTrue(reversed.get(0).id() < reversed.get(1).id());
        assertEquals(forward.get(0).y(), reversed.get(1).y());
        assertEquals(forward.get(1).y(), reversed.get(0).y());
        assertSame(forward.get(0).end(), reversed.get(1).end());
        assertSame(forward.get(1).end(), reversed.get(0).end());
        assertEquals(forward.get(0).x(), reversed.get(1).x());
        assertEquals(forward.get(1).x(), reversed.get(0).x());
    }

    /**
     * Fires two shots ending in the same step: one on a target, one on the wall.
     *
     * @param reverse {@code true} to create the shot of the wall first.
     * @return The ends.
     */
    private static List<ProjectileScene.End> twoShots(boolean reverse)
    {
        final ProjectileScene scene = new ProjectileScene();
        scene.target(38.0, 1.0, 0.5);
        final long hitting;
        final long walling;
        if (reverse)
        {
            walling = scene.shot(32.0, 5.0, FAST);
            hitting = scene.shot(32.0, 1.0, FAST);
        }
        else
        {
            hitting = scene.shot(32.0, 1.0, FAST);
            walling = scene.shot(32.0, 5.0, FAST);
        }
        scene.system.fire(hitting, 1.0, 0.0);
        scene.system.fire(walling, 1.0, 0.0);
        scene.step(1);
        return scene.ends;
    }

    /**
     * A fire normalizes the direction; an aim of a projectile not aimed is straight; the refusals of the operations
     * and of the listeners.
     */
    @Test
    void testOperations()
    {
        final ProjectileScene scene = new ProjectileScene();
        final long shot = scene.shot(0.0, 0.0, 10.0);
        scene.system.fire(shot, 3.0, 4.0);
        assertEquals(6.0, scene.movables.get(shot).getVelocityX(), EPSILON);
        assertEquals(8.0, scene.movables.get(shot).getVelocityY(), EPSILON);
        scene.projectiles.get(shot).setAimed(true);
        scene.system.aim(shot, 0.0, -2.0);
        assertEquals(-10.0, scene.movables.get(shot).getVelocityY(), EPSILON);

        assertThrows(IllegalArgumentException.class, () -> scene.system.fire(shot, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> scene.system.aim(shot, 0.0, 0.0));
        final long target = scene.target(5.0, 5.0, 1.0);
        assertThrows(IllegalArgumentException.class, () -> scene.system.fire(target, 1.0, 0.0));
        final long still = scene.world.create();
        scene.transformables.add(still);
        scene.movables.add(still);
        scene.projectiles.add(still);
        assertThrows(IllegalStateException.class, () -> scene.system.fire(still, 1.0, 0.0));
        scene.world.flush();
        assertThrows(IllegalStateException.class, () -> scene.system.aim(still, 1.0, 0.0));

        assertThrows(IllegalArgumentException.class, () -> scene.system.addProjectileListener(null));
        assertThrows(IllegalArgumentException.class, () -> scene.system.addProjectileListener(scene.recorder));
        assertSame(scene.system.getQuery(), scene.system.getQuery());
        assertEquals(2, scene.system.getQuery().getCount());
    }

    /**
     * A removed listener is no longer called and is not removed twice; many shots
     * ending in one step grow the buffer of the ends.
     */
    @Test
    void testListenersAndGrowth()
    {
        final ProjectileScene scene = new ProjectileScene();
        final int[] calls = new int[1];
        final ProjectileListener[] extra = new ProjectileListener[10];
        for (int i = 0; i < extra.length; i++)
        {
            extra[i] = (id, end, x, y, other, effect) -> calls[0]++;
            scene.system.addProjectileListener(extra[i]);
        }
        scene.system.removeProjectileListener(scene.recorder);
        assertThrows(IllegalArgumentException.class, () -> scene.system.removeProjectileListener(scene.recorder));
        for (int i = 0; i < 20; i++)
        {
            final long shot = scene.shot(30.0, 1.0 + i, FAST);
            scene.system.fire(shot, 1.0, 0.0);
        }

        scene.step(2);

        assertEquals(200, calls[0]);
        assertTrue(scene.ends.isEmpty());
        assertEquals(0, scene.system.getQuery().getCount());
    }
}
