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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.Track;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.HangState;
import com.b3dgs.lionengine.traits.Hanger;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.ProjectileEnd;
import com.b3dgs.lionengine.traits.TrackRider;
import com.b3dgs.lionengine.traits.TrackSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Runs {@code traits} on Android API 26 (ADR-0044): the reset states of {@code Transformable} and {@code Movable}, the
 * capture of the previous position at the step start, the integration of the velocity at steps of 1/30, 1/60 and 1/120
 * s, the speed clamp on the magnitude and the excluded trait types; the reset states of {@code Gravity} and {@code
 * Lifetime}, the acceleration up to the terminal velocity and the expiry with its removal at the flush, at the same
 * steps. Expected values are the ones of the JVM tests of {@code lionengine-traits} (TransformableTest, MovableTest,
 * TransformCaptureSystemTest, MovementSystemTest, GravityTest, GravitySystemTest, LifetimeTest, LifetimeSystemTest);
 * the standard trait factories reading an object definition file (ADR-0137), as the contract suites of the JVM tests
 * (TransformableFactoryContractTest and the five others); a rider through a loop of {@code TrackSystem} at the same
 * steps, going round once and out forward, or falling off a slow one, with the values of TrackSystemTest (REQ-STD-022,
 * ADR-0312); a box catching a rope, moving along it, letting go and climbing an edge, with the events of HangSystemTest
 * (REQ-STD-024, ADR-0426), and climbing down from a rope and an edge it stands on, with those of HangDescentTest
 * (ADR-0444), and following a rope that slopes until it falls past its end, then a climb cancelled, with those of
 * HangSurfaceTest, HangEndTest and HangCancelTest (ADR-0517); an aimed shot, a shot ending on a wall and at its life,
 * with the ends of ProjectileSystemTest (REQ-STD-025, ADR-0428).
 */
@RunWith(AndroidJUnit4.class)
public final class TraitsTest
{
    /** Tolerance on positions accumulated over many steps, in meters (MovementSystemTest). */
    private static final double EPSILON = 1e-9;
    /** A trait type with no data, excluded from the systems. */
    private static final TraitType<Object> MARKER = new TraitType<>()
    {
        @Override
        public Object create()
        {
            return new Object();
        }

        @Override
        public void reset(Object trait)
        {
            // No data.
        }
    };

    /**
     * Creates the test.
     */
    public TraitsTest()
    {
        super();
    }

    /**
     * A new or reset trait has every field at zero and no speed limit; a negative maximum speed is refused.
     */
    @Test
    public void testResetStates()
    {
        final Transformable transformable = Transformable.TYPE.create();
        transformable.setPosition(1.0, 2.0);
        transformable.setSize(3.0, 4.0);
        transformable.setPreviousPosition(5.0, 6.0);
        Transformable.TYPE.reset(transformable);
        assertEquals(0.0, transformable.getX(), 0.0);
        assertEquals(0.0, transformable.getHeight(), 0.0);
        assertEquals(0.0, transformable.getPreviousY(), 0.0);

        final Movable movable = Movable.TYPE.create();
        assertEquals(Double.POSITIVE_INFINITY, movable.getMaxSpeed(), 0.0);
        movable.setVelocity(3.0, -4.0);
        movable.setMaxSpeed(6.0);
        Movable.TYPE.reset(movable);
        assertEquals(0.0, movable.getVelocityX(), 0.0);
        assertEquals(Double.POSITIVE_INFINITY, movable.getMaxSpeed(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> movable.setMaxSpeed(-0.5));
        assertThrows(IllegalArgumentException.class, () -> movable.setMaxSpeed(Double.NaN));
    }

    /**
     * One second of steps moves an object by its velocity whatever the step; the previous position is one step
     * behind; a speed above the limit is scaled to it, direction kept.
     */
    @Test
    public void testIntegrationAndClamp()
    {
        final int[] rates = {30, 60, 120};
        for (final int rate : rates)
        {
            final double step = 1.0 / rate;
            final World world = new World();
            final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
            final TraitStorage<Movable> movables = world.register(Movable.TYPE);
            world.addSystem(new TransformCaptureSystem(world));
            world.addSystem(new MovementSystem(world));
            final long free = world.create();
            transformables.add(free).setPosition(1.0, 2.0);
            movables.add(free).setVelocity(2.0, -3.0);
            final long clamped = world.create();
            transformables.add(clamped);
            final Movable movable = movables.add(clamped);
            movable.setVelocity(-30.0, 40.0);
            movable.setMaxSpeed(10.0);
            world.flush();

            for (int i = 0; i < rate; i++)
            {
                world.update(step);
            }

            assertEquals(3.0, transformables.get(free).getX(), EPSILON);
            assertEquals(-1.0, transformables.get(free).getY(), EPSILON);
            assertEquals(3.0 - 2.0 * step, transformables.get(free).getPreviousX(), EPSILON);
            assertEquals(-6.0, movables.get(clamped).getVelocityX(), EPSILON);
            assertEquals(8.0, movables.get(clamped).getVelocityY(), EPSILON);
            assertEquals(-6.0, transformables.get(clamped).getX(), EPSILON);
            assertEquals(8.0, transformables.get(clamped).getY(), EPSILON);
        }
    }

    /**
     * The capture runs before a game system moving an object without a velocity; an object carrying an excluded trait
     * is neither captured nor moved.
     */
    @Test
    public void testCaptureAndExcluded()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Object> proxies = world.register(MARKER);
        final TraitStorage<?>[] excluded = {proxies};
        final long walker = world.create();
        transformables.add(walker).setPosition(1.0, 2.0);
        final long proxy = world.create();
        transformables.add(proxy).setPosition(2.0, 2.0);
        movables.add(proxy).setVelocity(60.0, 0.0);
        proxies.add(proxy);
        world.flush();
        world.addSystem(step -> transformables.get(walker).setPosition(5.0, 6.0), 500);
        world.addSystem(new MovementSystem(world, excluded));
        world.addSystem(new TransformCaptureSystem(world, excluded));

        world.update(1.0 / 60.0);

        assertEquals(5.0, transformables.get(walker).getX(), 0.0);
        assertEquals(1.0, transformables.get(walker).getPreviousX(), 0.0);
        assertEquals(2.0, transformables.get(walker).getPreviousY(), 0.0);
        assertEquals(2.0, transformables.get(proxy).getX(), 0.0);
        assertEquals(0.0, transformables.get(proxy).getPreviousX(), 0.0);
    }

    /**
     * A new or reset gravity has no acceleration and no terminal velocity, a new or reset lifetime never expires;
     * negative or not-a-number limits and durations are refused.
     */
    @Test
    public void testGravityAndLifetimeResetStates()
    {
        final Gravity gravity = Gravity.TYPE.create();
        assertEquals(0.0, gravity.getAcceleration(), 0.0);
        assertEquals(Double.POSITIVE_INFINITY, gravity.getTerminalVelocity(), 0.0);
        gravity.setAcceleration(-9.81);
        gravity.setTerminalVelocity(20.0);
        Gravity.TYPE.reset(gravity);
        assertEquals(0.0, gravity.getAcceleration(), 0.0);
        assertEquals(Double.POSITIVE_INFINITY, gravity.getTerminalVelocity(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> gravity.setTerminalVelocity(-0.5));
        assertThrows(IllegalArgumentException.class, () -> gravity.setTerminalVelocity(Double.NaN));

        final Lifetime lifetime = Lifetime.TYPE.create();
        assertEquals(Double.POSITIVE_INFINITY, lifetime.getDuration(), 0.0);
        lifetime.setDuration(1.5);
        Lifetime.TYPE.reset(lifetime);
        assertEquals(Double.POSITIVE_INFINITY, lifetime.getDuration(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> lifetime.setDuration(-0.5));
        assertThrows(IllegalArgumentException.class, () -> lifetime.setDuration(Double.NaN));
    }

    /**
     * One second of steps adds the acceleration to the vertical velocity whatever the step, the movement integrates it
     * ({@code a * (1 + dt) / 2}); a fall stops speeding up at its terminal velocity; a velocity beyond it is kept
     * (GravitySystemTest).
     */
    @Test
    public void testGravity()
    {
        final int[] rates = {30, 60, 120};
        for (final int rate : rates)
        {
            final double step = 1.0 / rate;
            final World world = new World();
            final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
            final TraitStorage<Movable> movables = world.register(Movable.TYPE);
            final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
            world.addSystem(new GravitySystem(world));
            world.addSystem(new MovementSystem(world));
            final long free = world.create();
            transformables.add(free);
            movables.add(free).setVelocity(2.0, 0.0);
            gravities.add(free).setAcceleration(-6.0);
            final long falling = world.create();
            transformables.add(falling);
            movables.add(falling);
            final Gravity limited = gravities.add(falling);
            limited.setAcceleration(-6.0);
            limited.setTerminalVelocity(3.0);
            final long diving = world.create();
            transformables.add(diving);
            movables.add(diving).setVelocity(0.0, -10.0);
            final Gravity dive = gravities.add(diving);
            dive.setAcceleration(-6.0);
            dive.setTerminalVelocity(3.0);
            world.flush();

            for (int i = 0; i < rate; i++)
            {
                world.update(step);
            }

            assertEquals(-6.0, movables.get(free).getVelocityY(), EPSILON);
            assertEquals(2.0, movables.get(free).getVelocityX(), 0.0);
            assertEquals(2.0, transformables.get(free).getX(), EPSILON);
            assertEquals(-6.0 * (1.0 + step) / 2.0, transformables.get(free).getY(), EPSILON);
            assertEquals(-3.0, movables.get(falling).getVelocityY(), 0.0);
            assertEquals(-10.0, movables.get(diving).getVelocityY(), 0.0);
        }
    }

    /**
     * An object of half a second is removed by the flush of the step its count-down reaches zero, once; an excluded
     * object never expires (LifetimeSystemTest).
     */
    @Test
    public void testLifetime()
    {
        final int[] rates = {30, 60, 120};
        for (final int rate : rates)
        {
            final double step = 1.0 / rate;
            final World world = new World();
            final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);
            final TraitStorage<Object> proxies = world.register(MARKER);
            final TraitStorage<?>[] excluded = {proxies};
            world.addSystem(new LifetimeSystem(world, excluded));
            final long id = world.create();
            lifetimes.add(id).setDuration(0.5);
            final long proxy = world.create();
            lifetimes.add(proxy).setDuration(0.0);
            proxies.add(proxy);
            world.flush();
            double remaining = 0.5;
            int expiry = 0;
            do
            {
                remaining -= step;
                expiry++;
            }
            while (remaining > 0.0);

            for (int i = 1; i < expiry; i++)
            {
                world.update(step);
                assertTrue(world.isAlive(id));
            }
            world.update(step);

            assertFalse(world.isAlive(id));
            assertTrue(world.isAlive(proxy));
            assertEquals(1, world.getObjectCount());
            assertTrue(expiry == rate / 2 || expiry == rate / 2 + 1);
        }
    }

    /**
     * An object created from a definition file with the six standard factories has the values of its file; a runtime
     * state or an invalid value is refused naming the id and the parameter.
     */
    @Test
    public void testStandardFactories()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register(Transformable.ID, transformables, Transformable.FACTORY);
        registry.register(Movable.ID, movables, Movable.FACTORY);
        registry.register(Gravity.ID, gravities, Gravity.FACTORY);
        registry.register(Jumpable.ID, jumpables, Jumpable.FACTORY);
        registry.register(Collidable.ID, collidables, Collidable.FACTORY);
        registry.register(Lifetime.ID, lifetimes, Lifetime.FACTORY);
        final JsonReader reader = new JsonReader();
        final String file = "{\"format\": \"lionengine.object\", \"version\": 1, \"traits\": {"
                            + "\"lionengine:transformable\": {\"x\": 1.5, \"y\": 2.0, \"width\": 0.5, "
                            + "\"height\": 1.0}, "
                            + "\"lionengine:movable\": {\"velocityX\": 3.0, \"maxSpeed\": 8.0}, "
                            + "\"lionengine:gravity\": {\"acceleration\": -10.0, \"terminalVelocity\": 12.0}, "
                            + "\"lionengine:jumpable\": {\"impulse\": 5.0, \"variableHeight\": true}, "
                            + "\"lionengine:collidable\": {\"width\": 0.5, \"height\": 1.0, \"layer\": 2, "
                            + "\"mask\": -1, \"trigger\": true}, "
                            + "\"lionengine:lifetime\": {\"duration\": 0.25}}}";
        final ObjectDefinition definition = ObjectDefinition.read(reader.read(file, "hero.json"), registry);

        final long id = definition.create();
        world.flush();

        assertEquals(1.5, transformables.get(id).getPreviousX(), EPSILON);
        assertEquals(1.0, transformables.get(id).getHeight(), EPSILON);
        assertEquals(3.0, movables.get(id).getVelocityX(), EPSILON);
        assertEquals(8.0, movables.get(id).getMaxSpeed(), EPSILON);
        assertEquals(-10.0, gravities.get(id).getAcceleration(), EPSILON);
        assertEquals(5.0, jumpables.get(id).getImpulse(), EPSILON);
        assertTrue(jumpables.get(id).isVariableHeight());
        assertEquals(Jumpable.DEFAULT_COYOTE_TIME, jumpables.get(id).getCoyoteTime(), EPSILON);
        assertEquals(2, collidables.get(id).getLayer());
        assertTrue(collidables.get(id).isTrigger());
        assertEquals(0.25, lifetimes.get(id).getDuration(), EPSILON);
        final JsonValue runtime = reader.read(file.replace("\"variableHeight\": true", "\"grounded\": true"), "a.json");
        final JsonValue negative = reader.read(file.replace("\"duration\": 0.25", "\"duration\": -1"), "b.json");
        assertEquals("grounded",
                     assertThrows(DefinitionException.class,
                                  () -> ObjectDefinition.read(runtime, registry)).getParameter());
        assertEquals("duration",
                     assertThrows(DefinitionException.class,
                                  () -> ObjectDefinition.read(negative, registry)).getParameter());
    }

    /**
     * Runs a rider on a run-up, a loop (radius 1.75) and a run-out, until it leaves the track at its ground line or
     * the time is over.
     *
     * @param rate The updates per second.
     * @param speed The running speed, in meters per second.
     * @return The result: the steps, the falls, whether it was upside down, then its horizontal position and velocity.
     */
    private static double[] ride(int rate, double speed)
    {
        final double step = 1.0 / rate;
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<TrackRider> riders = world.register(TrackRider.TYPE);
        final TrackSystem system = new TrackSystem(world);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(system);
        system.addTrack(new Track(-3.0, 0.0, 0.0).line(3.0).arc(1.75, 360.0).line(3.0));
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(-3.2, 0.45);
        transformable.setPreviousPosition(-3.2, 0.45);
        movables.add(id).setVelocity(speed, 0.0);
        gravities.add(id).setAcceleration(-42.0);
        collidables.add(id).setSize(0.7, 0.9);
        final TrackRider rider = riders.add(id);
        rider.setGravity(-5.25);
        rider.setGripSpeed(3.0);
        world.flush();
        int steps = 0;
        int falls = 0;
        boolean upsideDown = false;
        boolean left = false;
        while (!left && steps < 10 * rate)
        {
            final boolean before = rider.isRiding();
            world.update(step);
            steps++;
            if (rider.isRiding())
            {
                upsideDown = upsideDown || rider.getAngle() > 170.0 && rider.getAngle() < 190.0;
            }
            else if (before)
            {
                left = Math.abs(transformable.getY() - 0.45) <= EPSILON;
                falls += left ? 0 : 1;
            }
        }
        return new double[]
        {
            steps, falls, upsideDown ? 1.0 : 0.0, transformable.getX(), movables.get(id).getVelocityX()
        };
    }

    /**
     * At 7.5 m/s a rider enters the loop, goes round once upside down and leaves forward on the line of the ground,
     * with the steps, position and velocity computed on the JVM at 1/30, 1/60 and 1/120 s
     * (TrackSystemTest.testRunThrough; REQ-STD-022, ADR-0312). At 5.5 m/s it falls off once, lands back and leaves
     * backward, never upside down (testFallOff).
     */
    @Test
    public void testTrackRider()
    {
        final int[] rates = {30, 60, 120};
        final double[] steps = {82.0, 163.0, 325.0};
        final double[] positions = {3.2172835142221636, 3.0916230719464366, 3.030060104647646};
        final double[] velocities = {7.499411906788208, 7.499860900995545, 7.500070022068921};
        for (int i = 0; i < rates.length; i++)
        {
            final double[] run = ride(rates[i], 7.5);
            assertEquals(steps[i], run[0], 0.0);
            assertEquals(0.0, run[1], 0.0);
            assertEquals(1.0, run[2], 0.0);
            assertEquals(positions[i], run[3], 1e-6);
            assertEquals(velocities[i], run[4], 0.05);

            final double[] fall = ride(rates[i], 5.5);
            assertEquals(1.0, fall[1], 0.0);
            assertEquals(0.0, fall[2], 0.0);
            assertTrue(fall[3] < -3.0);
            assertTrue(fall[4] < 0.0);
        }
    }

    /**
     * A box falling onto a rope catches it, hands on the line, velocity 0, not grounded, the event once; it moves
     * along the rope and stops with its hands at its end; letting go reports the event and it falls to the floor
     * (REQ-STD-024, ADR-0426, HangSystemTest.testCatch, testMoveAlong, testRelease).
     */
    @Test
    public void testRope()
    {
        final DeviceHangScene scene = new DeviceHangScene(20, 14, new Box(10.0, 0.5, 20.0, 1.0));
        scene.marks.set(5, 5, 4, DeviceHangScene.ROPE.marks());
        final long id = scene.add(6.5, 7.5);

        assertTrue(scene.stepUntilHanging(id, 240) < 240);

        final Hanger hanger = scene.hangers.get(id);
        assertEquals(HangState.HANGING, hanger.getState());
        assertEquals(0, hanger.getKind());
        assertEquals(5.0, hanger.getLineMinX(), 0.0);
        assertEquals(9.0, hanger.getLineMaxX(), 0.0);
        assertEquals(6.0, hanger.getLineY(), 0.0);
        assertEquals(6.0, scene.getTop(id), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityY(), 0.0);
        assertFalse(scene.jumpables.get(id).isGrounded());
        assertEquals(List.of(id + " CATCH 0 5.0 9.0 6.0"), scene.events);

        scene.movables.get(id).setVelocity(3.0, 0.0);
        scene.step(10);
        assertEquals(7.0, scene.getX(id), EPSILON);
        scene.step(60);
        assertTrue(hanger.isHanging());
        assertEquals(9.0, scene.getX(id), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityX(), 0.0);
        assertEquals(6.0, scene.getTop(id), EPSILON);

        assertTrue(scene.system.release(id));
        assertFalse(scene.system.release(id));
        assertEquals(HangState.FREE, hanger.getState());
        assertEquals(Hanger.DEFAULT_DELAY, hanger.getDelayLeft(), 0.0);
        assertEquals(id + " RELEASE 0 5.0 9.0 6.0", scene.events.get(1));
        scene.step(240);
        assertEquals(1.0, scene.getBottom(id), EPSILON);
        assertEquals(2, scene.events.size());
    }

    /**
     * A box hanging from the edge of a ledge, its hands beyond its side, climbs up onto it and stands on it, grounded,
     * then climbs back down and hangs where it hung; a rope cannot be climbed (HangSystemTest.testClimb,
     * testClimbRefused, HangDescentTest.testDescendLedge).
     */
    @Test
    public void testClimbingEdge()
    {
        final DeviceHangScene scene = new DeviceHangScene(20, 14,
                                                          new Box(10.0, 0.5, 20.0, 1.0),
                                                          new Box(12.5, 3.0, 5.0, 6.0));
        scene.marks.set(10, 5, 1, DeviceHangScene.EDGE.marks());
        final long id = scene.add(9.75, 7.5);
        scene.hangers.get(id).setHands(0.35, 0.0);
        scene.stepUntilHanging(id, 240);
        assertTrue(scene.hangers.get(id).isHanging());
        assertEquals(1, scene.hangers.get(id).getKind());
        assertEquals(9.75, scene.getX(id), EPSILON);
        assertEquals(6.0, scene.getTop(id), EPSILON);

        assertTrue(scene.system.climb(id));
        assertEquals(HangState.CLIMBING, scene.hangers.get(id).getState());
        scene.step(1);

        assertEquals(HangState.FREE, scene.hangers.get(id).getState());
        assertEquals(10.1, scene.getX(id), EPSILON);
        assertEquals(6.0, scene.getBottom(id), EPSILON);
        assertEquals(id + " CLIMB 1 10.0 11.0 6.0", scene.events.get(scene.events.size() - 1));
        scene.step(10);
        assertTrue(scene.jumpables.get(id).isGrounded());
        assertEquals(6.0, scene.getBottom(id), EPSILON);

        assertTrue(scene.system.descend(id));
        assertTrue(scene.hangers.get(id).isDescending());
        scene.step(1);
        assertTrue(scene.hangers.get(id).isHanging());
        assertEquals(9.75, scene.getX(id), EPSILON);
        assertEquals(6.0, scene.getTop(id), EPSILON);
        assertEquals(List.of(id + " CATCH 1 10.0 11.0 6.0",
                             id + " CLIMB 1 10.0 11.0 6.0",
                             id + " CLIMB 1 10.0 11.0 6.0",
                             id + " CATCH 1 10.0 11.0 6.0"),
                     scene.events);

        final DeviceHangScene rope = new DeviceHangScene(20, 14, new Box(10.0, 0.5, 20.0, 1.0));
        rope.marks.set(5, 5, 4, DeviceHangScene.ROPE.marks());
        final long hanging = rope.add(6.5, 7.5);
        rope.stepUntilHanging(hanging, 240);
        assertFalse(rope.system.climb(hanging));
        assertTrue(rope.hangers.get(hanging).isHanging());
    }

    /**
     * A box standing on a rope, a one-way platform, climbs down in 51 steps of 1/50 s, held where it stood, then hangs
     * from it with its hands on the line, velocity 0, not grounded, the events {@code CLIMB} then {@code CATCH}; it
     * moves along it, and lets go through it to the floor; on a solid tile under the rope the climb down is refused
     * (REQ-STD-024, ADR-0444, HangDescentTest.testDescendRope, testDescendThenAsBefore, testRefused).
     */
    @Test
    public void testClimbDown()
    {
        final DeviceHangScene scene = new DeviceHangScene(20, 14, new Box(10.0, 0.5, 20.0, 1.0));
        scene.setPlatforms(new Box(7.0, 5.5, 4.0, 1.0));
        scene.marks.set(5, 5, 4, DeviceHangScene.LINE.marks());
        final long id = scene.add(6.5, 7.0);
        final Hanger hanger = scene.hangers.get(id);
        hanger.setClimbDuration(51.0 / 50.0);
        scene.step(10);
        assertTrue(scene.jumpables.get(id).isGrounded());
        assertEquals(6.0, scene.getBottom(id), EPSILON);

        assertTrue(scene.system.descend(id));
        assertEquals(HangState.CLIMBING, hanger.getState());
        assertTrue(hanger.isDescending());
        assertEquals(2, hanger.getKind());
        assertEquals(List.of(id + " CLIMB 2 5.0 9.0 6.0"), scene.events);
        for (int i = 0; i < 50; i++)
        {
            scene.world.update(1.0 / 50.0);
            assertEquals(HangState.CLIMBING, hanger.getState());
            assertEquals(6.0, scene.getBottom(id), EPSILON);
        }
        scene.world.update(1.0 / 50.0);
        assertTrue(hanger.isHanging());
        assertFalse(hanger.isDescending());
        assertEquals(6.0, scene.getTop(id), EPSILON);
        assertEquals(6.5, scene.getX(id), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityY(), 0.0);
        assertFalse(scene.jumpables.get(id).isGrounded());
        assertEquals(List.of(id + " CLIMB 2 5.0 9.0 6.0", id + " CATCH 2 5.0 9.0 6.0"), scene.events);

        scene.movables.get(id).setVelocity(3.0, 0.0);
        scene.step(10);
        assertEquals(7.0, scene.getX(id), EPSILON);
        assertTrue(scene.system.release(id));
        scene.step(240);
        assertEquals(1.0, scene.getBottom(id), EPSILON);

        final DeviceHangScene solid = new DeviceHangScene(20, 14,
                                                          new Box(10.0, 0.5, 20.0, 1.0),
                                                          new Box(7.0, 5.5, 4.0, 1.0));
        solid.marks.set(5, 5, 4, DeviceHangScene.LINE.marks());
        final long standing = solid.add(6.5, 7.0);
        solid.step(10);
        assertTrue(solid.jumpables.get(standing).isGrounded());
        assertFalse(solid.system.descend(standing));
        assertEquals(HangState.FREE, solid.hangers.get(standing).getState());
        assertTrue(solid.events.isEmpty());
    }

    /**
     * A box follows a rope of 45 degrees from cell to cell, its gradient read, and lets go once its hands are past the
     * end by more than the margin; a climb is cancelled, the box free where it hung (REQ-STD-024, ADR-0517,
     * HangSurfaceTest.testFollow, HangEndTest.testMargin, HangCancelTest.testClimbing).
     */
    @Test
    public void testSlopingRope()
    {
        final DeviceHangScene scene = new DeviceHangScene(20, 14, new Box(10.0, 0.5, 20.0, 1.0));
        scene.setSlopes(PhysicsTest.slopes(new Slope(5.5, 8.5, 1.0, 1.0, 1.0, 0.0),
                                           new Slope(6.5, 7.5, 1.0, 1.0, 1.0, 0.0)));
        scene.marks.set(5, 8, 1, DeviceHangScene.SLOPE.marks()).set(6, 7, 1, DeviceHangScene.SLOPE.marks());
        final long id = scene.add(5.5, 8.51);
        final Hanger hanger = scene.hangers.get(id);
        hanger.setEndMargin(0.25);
        hanger.setDelay(0.0);
        hanger.setClimbDuration(0.5);
        assertTrue(scene.stepUntilHanging(id, 10) < 10);
        assertEquals(8.5, scene.getTop(id), EPSILON);
        assertEquals(-1.0, hanger.getLineGradient(), EPSILON);

        assertTrue(scene.system.climb(id));
        scene.step(5);
        assertFalse(scene.system.release(id));
        assertTrue(scene.system.cancel(id));
        assertEquals(HangState.FREE, hanger.getState());
        assertEquals(8.5, scene.getTop(id), EPSILON);
        assertEquals(id + " RELEASE 3 5.0 7.0 8.5", scene.events.get(1));

        scene.transformables.get(id).place(5.5, 8.01);
        assertTrue(scene.stepUntilHanging(id, 10) < 10);
        scene.movables.get(id).setVelocity(1.0, 0.0);
        scene.step(45);
        assertEquals(6.25, scene.getX(id), EPSILON);
        assertEquals(7.75, scene.getTop(id), EPSILON);
        scene.step(60);
        assertTrue(hanger.isHanging());
        assertEquals(7.0, scene.getTop(id), EPSILON);
        scene.step(2);
        assertFalse(hanger.isHanging());
    }

    /**
     * An aimed shot under gravity ends on its target once, then is removed; a shot ends on the wall with its effect
     * at its contact; a shot whose tiles do not end it ends at its life, once (REQ-STD-025, ADR-0428,
     * ProjectileSystemTest.testAimedShotReachesTarget, testWall, testExpired).
     */
    @Test
    public void testProjectiles()
    {
        final DeviceProjectileScene scene = new DeviceProjectileScene();
        final long target = scene.target(15.0, 3.0, 1.0);
        final long shot = scene.shot(0.0, 1.0, 20.0);
        scene.gravities.add(shot).setAcceleration(-9.81);
        scene.projectiles.get(shot).setAimed(true);
        scene.world.flush();
        scene.system.aim(shot, 15.0, 3.0);
        assertTrue(scene.movables.get(shot).getVelocityY() > 0.0);
        scene.step(120);
        assertEquals(1, scene.ends.size());
        assertEquals(ProjectileEnd.HIT_OBJECT, scene.kinds.get(0));
        assertTrue(scene.ends.get(0), scene.ends.get(0).startsWith(shot + " HIT_OBJECT "));
        assertTrue(scene.ends.get(0), scene.ends.get(0).endsWith(" " + target + " null"));
        assertFalse(scene.world.isAlive(shot));
        assertTrue(scene.world.isAlive(target));

        final DeviceProjectileScene wall = new DeviceProjectileScene();
        final long fast = wall.shot(25.0, 1.0, 600.0);
        wall.projectiles.get(fast).setEffect("spark");
        wall.system.fire(fast, 1.0, 0.0);
        wall.step(3);
        assertEquals(List.of(fast
                             + " HIT_TILE "
                             + (DeviceProjectileScene.WALL_X - DeviceProjectileScene.SHOT_SIZE / 2.0)
                             + " 1.0 "
                             + World.NO_OBJECT
                             + " spark"),
                     wall.ends);
        assertFalse(wall.world.isAlive(fast));

        final DeviceProjectileScene life = new DeviceProjectileScene();
        final long slow = life.shot(35.0, 1.0, 60.0);
        life.projectiles.get(slow).setHittingTiles(false);
        life.projectiles.get(slow).setEffect("puff");
        life.lifetimes.add(slow).setDuration(0.5);
        life.world.flush();
        life.system.fire(slow, 1.0, 0.0);
        life.step(29);
        assertTrue(life.ends.isEmpty());
        assertEquals(DeviceProjectileScene.WALL_X - DeviceProjectileScene.SHOT_SIZE / 2.0,
                     life.transformables.get(slow).getX(),
                     EPSILON);
        life.step(2);
        assertEquals(List.of(ProjectileEnd.EXPIRED), life.kinds);
        assertTrue(life.ends.get(0), life.ends.get(0).endsWith(" puff"));
        assertFalse(life.world.isAlive(slow));
        life.step(2);
        assertEquals(1, life.ends.size());
    }
}
