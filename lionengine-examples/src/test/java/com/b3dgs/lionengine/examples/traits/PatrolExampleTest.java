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
package com.b3dgs.lionengine.examples.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Transformable;
import com.sun.management.ThreadMXBean;

/**
 * Tests of the game-defined trait {@link Patrol}, its {@link PatrolSystem}, {@link Patrolling} and
 * {@link PatrolExample}: the conventions of the standard traits, with the standard systems (REQ-STD-007,
 * REQ-TRAIT-001, ADR-0034, ADR-0085).
 */
final class PatrolExampleTest
{
    /** Bytes per {@link Patrol}, as documented. */
    private static final double PATROL_BYTES = 40.0;
    /** Instances created per memory measure. */
    private static final int INSTANCES = 10_000;
    /** Guards of the allocation measure. */
    private static final int GUARDS = 1000;
    /** Steps of the allocation measure. */
    private static final int STEPS = 1000;
    /** Allocation tolerance, in bytes, over every measured step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** The step the walker first turns left at. */
    private static final int WALKER_TURN = 121;
    /** The step the faller lands at. */
    private static final int FALLER_LANDING = 36;

    /**
     * Step by step: the walker walks right at its speed, turns left at its right bound and right again at its left
     * bound; the faller falls, lands on the floor and walks between its bounds.
     */
    @Test
    void testStepByStep()
    {
        final Patrolling patrolling = new Patrolling();
        final double walk = Patrolling.WALKER_SPEED * Patrolling.STEP_SECONDS;
        patrolling.step();
        assertEquals(Patrolling.WALKER_X + walk, patrolling.getWalker().getX());
        assertTrue(patrolling.getWalkerPatrol().isMovingRight());
        for (int step = 2; step < WALKER_TURN; step++)
        {
            patrolling.step();
            assertTrue(patrolling.getWalkerPatrol().isMovingRight(), "Step " + step);
            assertEquals(Patrolling.STANDING_Y, patrolling.getWalker().getY());
        }
        final double right = patrolling.getWalker().getX();
        assertTrue(right >= Patrolling.WALKER_MAX_X - 1e-9, () -> "Right end: " + right);
        patrolling.step();
        assertFalse(patrolling.getWalkerPatrol().isMovingRight());
        assertEquals(right - walk, patrolling.getWalker().getX(), 1e-12);

        double minFaller = Double.POSITIVE_INFINITY;
        double maxFaller = Double.NEGATIVE_INFINITY;
        boolean turnedRight = false;
        for (int step = WALKER_TURN + 1; step <= PatrolExample.STEPS; step++)
        {
            patrolling.step();
            turnedRight |= patrolling.getWalkerPatrol().isMovingRight();
            assertTrue(patrolling.getWalker().getX() >= Patrolling.WALKER_MIN_X - walk);
            assertTrue(patrolling.getWalker().getX() <= Patrolling.WALKER_MAX_X + walk);
            minFaller = Math.min(minFaller, patrolling.getFaller().getX());
            maxFaller = Math.max(maxFaller, patrolling.getFaller().getX());
        }
        assertTrue(turnedRight, "The walker turns right at its left bound");
        assertTrue(patrolling.isFallerGrounded());
        assertEquals(Patrolling.STANDING_Y, patrolling.getFaller().getY());
        assertTrue(minFaller < Patrolling.FALLER_MIN_X + 0.1 && maxFaller > Patrolling.FALLER_MAX_X - 0.1);
        assertEquals(2, patrolling.getPatrolSystem().getQuery().getCount());
    }

    /**
     * The faller lands at its step, its horizontal velocity set by the patrol while it falls.
     */
    @Test
    void testFallerLands()
    {
        final Patrolling patrolling = new Patrolling();
        for (int step = 1; step < FALLER_LANDING; step++)
        {
            patrolling.step();
            assertFalse(patrolling.isFallerGrounded(), "Step " + step);
            assertEquals(Patrolling.FALLER_SPEED, patrolling.getFallerMovable().getVelocityX());
        }
        patrolling.step();
        assertTrue(patrolling.isFallerGrounded());
        assertEquals(Patrolling.STANDING_Y, patrolling.getFaller().getY());
        assertEquals(0.0, patrolling.getFallerMovable().getVelocityY());
    }

    /**
     * The example runs.
     */
    @Test
    void testRun()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        final Patrolling played = PatrolExample.run(log);

        assertEquals(Patrolling.STANDING_Y, played.getWalker().getY());
        assertEquals(Patrolling.STANDING_Y, played.getFaller().getY());
    }

    /**
     * The trait: reset state, accessors, invalid values, turn rules, and the reset of its type.
     */
    @Test
    void testTrait()
    {
        final Patrol patrol = Patrol.TYPE.create();
        assertEquals(0.0, patrol.getMinX());
        assertEquals(0.0, patrol.getMaxX());
        assertEquals(0.0, patrol.getSpeed());
        assertTrue(patrol.isMovingRight());

        patrol.setBounds(-1.0, 2.0);
        patrol.setSpeed(3.0);
        assertEquals(-1.0, patrol.getMinX());
        assertEquals(2.0, patrol.getMaxX());
        assertEquals(3.0, patrol.getSpeed());
        assertEquals(3.0, patrol.walk(0.0));
        assertEquals(-3.0, patrol.walk(2.0));
        assertEquals(-3.0, patrol.walk(0.0));
        assertEquals(3.0, patrol.walk(-1.0));
        assertTrue(patrol.isMovingRight());
        patrol.walk(5.0);
        assertFalse(patrol.isMovingRight());

        assertThrows(IllegalArgumentException.class, () -> patrol.setBounds(1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> patrol.setBounds(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> patrol.setBounds(0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> patrol.setSpeed(-1.0));
        assertThrows(IllegalArgumentException.class, () -> patrol.setSpeed(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> patrol.setSpeed(Double.POSITIVE_INFINITY));
        patrol.setBounds(1.0, 1.0);

        Patrol.TYPE.reset(patrol);
        assertEquals(0.0, patrol.getMinX());
        assertEquals(0.0, patrol.getMaxX());
        assertEquals(0.0, patrol.getSpeed());
        assertTrue(patrol.isMovingRight());
    }

    /**
     * The system: its query, the excluded trait types, an object without {@code Movable} skipped, and invalid
     * arguments.
     */
    @Test
    void testSystem()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Patrol> patrols = world.register(Patrol.TYPE);
        final TraitStorage<Transformable> others = new World().register(Transformable.TYPE);
        final TraitStorage<?>[] excluded =
        {
            movables
        };
        final PatrolSystem system = new PatrolSystem(world, transformables, movables, patrols);
        world.addSystem(system, PatrolSystem.SLOT);
        final long guard = world.create();
        transformables.add(guard);
        movables.add(guard);
        patrols.add(guard).setSpeed(2.0);
        final long statue = world.create();
        transformables.add(statue);
        patrols.add(statue).setSpeed(2.0);
        world.flush();
        world.update(1.0 / 60.0);

        assertEquals(1, system.getQuery().getCount());
        assertEquals(-2.0, movables.get(guard).getVelocityX(), "At the right bound 0: turns left");
        assertTrue(patrols.get(statue).isMovingRight(), "Without Movable: not processed");

        final TraitStorage<?>[] none = new TraitStorage<?>[0];
        assertThrows(IllegalArgumentException.class, () -> new PatrolSystem(null, transformables, movables, patrols));
        assertThrows(IllegalArgumentException.class, () -> new PatrolSystem(world, null, movables, patrols));
        assertThrows(IllegalArgumentException.class, () -> new PatrolSystem(world, transformables, null, patrols));
        assertThrows(IllegalArgumentException.class, () -> new PatrolSystem(world, transformables, movables, null));
        assertThrows(IllegalArgumentException.class,
                     () -> new PatrolSystem(world, transformables, movables, patrols, null));
        assertThrows(IllegalArgumentException.class,
                     () -> new PatrolSystem(world, transformables, movables, patrols, excluded));
        assertThrows(IllegalArgumentException.class, () -> new PatrolSystem(world, others, movables, patrols, none));
    }

    /**
     * Objects carrying an excluded trait type are skipped; a {@code Lifetime} stands in for a proxy marker.
     */
    @Test
    void testExcluded()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Patrol> patrols = world.register(Patrol.TYPE);
        final TraitStorage<Lifetime> proxies = world.register(Lifetime.TYPE);
        final PatrolSystem system = new PatrolSystem(world, transformables, movables, patrols, new TraitStorage<?>[]
        {
            proxies
        });
        world.addSystem(system, PatrolSystem.SLOT);
        final long proxy = world.create();
        transformables.add(proxy);
        movables.add(proxy);
        patrols.add(proxy).setSpeed(2.0);
        proxies.add(proxy);
        world.flush();
        world.update(1.0 / 60.0);

        assertEquals(0, system.getQuery().getCount());
        assertEquals(0.0, movables.get(proxy).getVelocityX());
    }

    /**
     * A patrol takes at most its documented bytes per instance, measured as the standard traits.
     */
    @Test
    void testBytesPerInstance()
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final Object[] instances = new Object[INSTANCES];
        double bytes = 0.0;
        for (int round = 0; round < 2; round++)
        {
            final long before = bean.getCurrentThreadAllocatedBytes();
            for (int i = 0; i < INSTANCES; i++)
            {
                instances[i] = Patrol.TYPE.create();
            }
            bytes = (bean.getCurrentThreadAllocatedBytes() - before) / (double) INSTANCES;
        }
        assertNotNull(instances[INSTANCES - 1]);
        final double measured = bytes;
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, "Patrol bytes per instance:", measured);
        assertTrue(Math.round(measured) <= PATROL_BYTES, () -> "Patrol: " + measured);
    }

    /**
     * Steps of 1,000 patrolling guards on a floor, with the standard systems, allocate nothing, measured in steady
     * state by {@link AllocationMeasure}.
     */
    @Test
    void testSteadyStateAllocatesNothing()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Patrol> patrols = world.register(Patrol.TYPE);
        final PatrolSystem system = new PatrolSystem(world, transformables, movables, patrols);
        world.addSystem(system, PatrolSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        for (int i = 0; i < GUARDS; i++)
        {
            final long id = world.create();
            transformables.add(id).setPosition(i, 0.0);
            movables.add(id);
            final Patrol patrol = patrols.add(id);
            patrol.setBounds(i - 0.5, i + 0.5);
            patrol.setSpeed(1.0 + i % 3);
        }
        world.flush();
        for (int step = 0; step < STEPS; step++)
        {
            world.update(1.0 / 60.0);
        }

        final long allocated = AllocationMeasure.steadyState(() -> play(world), ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(GUARDS, system.getQuery().getCount());
    }

    /**
     * Runs the measured steps.
     *
     * @param world The world.
     */
    private static void play(World world)
    {
        for (int step = 0; step < STEPS; step++)
        {
            world.update(1.0 / 60.0);
        }
    }
}
