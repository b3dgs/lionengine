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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Track;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TrackRider;
import com.b3dgs.lionengine.traits.TrackSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A runner through a loop: at running speed it goes round, upside down at the top, and leaves forward; slower, it
 * falls off the wall, lands back on the loop and leaves backward (REQ-STD-022, ADR-0312).
 *
 * <p>
 * The {@link Track} is a run-up of {@value #RUN_UP} m from {@code x = -RUN_UP}, a loop of a radius of
 * {@value #RADIUS} m (an arc of 360 degrees to the left, standing on {@code (0, 0)}) and a run-out of {@value #RUN_UP}
 * m; the {@link TrackSystem} holds it. The runner, a box of {@value #WIDTH} by {@value #HEIGHT} m pulled by a gravity
 * of {@value #GRAVITY} m/s&sup2; when free, starts just behind the start of the track, running right: it enters the
 * track at its first step. Along the track, its {@link TrackRider} gives it a gravity of {@value #TRACK_GRAVITY}
 * m/s&sup2; and a grip speed of {@value #GRIP_SPEED} m/s. At {@value #RUN_SPEED} m/s it goes round and leaves the
 * track at its end, at the speed it entered with; at {@value #SLOW_SPEED} m/s it falls off past the wall of the loop,
 * lands back on the loop, slides back and leaves the track at its start, going left; the same at 30, 60 or 120 steps
 * per second. The track has no ground under it: once it left, the runner falls. Headless; nothing is rendered.
 * </p>
 *
 * @since 11.0.0
 */
public final class LoopExample
{
    /** Radius of the loop, in meters. */
    public static final double RADIUS = 1.75;
    /** Length of the run-up and of the run-out, in meters. */
    public static final double RUN_UP = 3.0;
    /** Gravity of the free runner, in meters per second squared. */
    public static final double GRAVITY = -42.0;
    /** Gravity along the track, in meters per second squared. */
    public static final double TRACK_GRAVITY = -5.25;
    /** Grip speed, in meters per second. */
    public static final double GRIP_SPEED = 3.0;
    /** Running speed, enough to go round, in meters per second. */
    public static final double RUN_SPEED = 7.5;
    /** Speed too slow to go round, in meters per second. */
    public static final double SLOW_SPEED = 5.5;
    /** Width of the box of the runner, in meters. */
    public static final double WIDTH = 0.7;
    /** Height of the box of the runner, in meters. */
    public static final double HEIGHT = 0.9;

    /** Longest run, in seconds. */
    private static final double DURATION = 10.0;
    /** A full turn, in degrees. */
    private static final double FULL_TURN = 360.0;
    /** A half turn, in degrees. */
    private static final double HALF_TURN = 180.0;
    /** Largest gap between the angle of a runner upside down and a half turn, in degrees. */
    private static final double UPSIDE_DOWN = 10.0;
    /** Tolerance of the point of the runner on the line of the ground, in meters. */
    private static final double EPSILON = 1e-9;

    /**
     * Private constructor.
     */
    private LoopExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Builds the track and the runner, and runs it until it leaves the track at one of its ends.
     *
     * @param stepSeconds The step of the game, in seconds, positive.
     * @param speed The speed of the runner, in meters per second, positive.
     * @return What the runner did.
     */
    public static Result run(double stepSeconds, double speed)
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<TrackRider> riders = world.register(TrackRider.TYPE);
        final TrackSystem tracks = new TrackSystem(world, transformables, movables, collidables, riders);
        tracks.addTrack(new Track(-RUN_UP, 0.0, 0.0).line(RUN_UP).arc(RADIUS, FULL_TURN).line(RUN_UP));
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(tracks, TrackSystem.SLOT);

        final long id = world.create();
        final double x = -RUN_UP - speed * stepSeconds / 2.0;
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, HEIGHT / 2.0);
        transformable.setPreviousPosition(x, HEIGHT / 2.0);
        movables.add(id).setVelocity(speed, 0.0);
        gravities.add(id).setAcceleration(GRAVITY);
        collidables.add(id).setSize(WIDTH, HEIGHT);
        final TrackRider rider = riders.add(id);
        rider.setGravity(TRACK_GRAVITY);
        rider.setGripSpeed(GRIP_SPEED);
        world.flush();
        return ride(world, rider, transformable, movables.get(id), stepSeconds);
    }

    /**
     * Runs the runner until it leaves the track at one of its ends.
     *
     * @param world The world.
     * @param rider The rider of the runner.
     * @param transformable The position of the runner.
     * @param movable The velocity of the runner.
     * @param stepSeconds The step of the game, in seconds.
     * @return What the runner did.
     */
    private static Result ride(World world,
                               TrackRider rider,
                               Transformable transformable,
                               Movable movable,
                               double stepSeconds)
    {
        int steps = 0;
        int falls = 0;
        boolean upsideDown = false;
        boolean left = false;
        while (!left && steps * stepSeconds < DURATION)
        {
            final boolean riding = rider.isRiding();
            world.update(stepSeconds);
            steps++;
            upsideDown = upsideDown || Math.abs(rider.getAngle() - HALF_TURN) < UPSIDE_DOWN;
            if (riding && !rider.isRiding())
            {
                final boolean ground = Math.abs(transformable.getY() - HEIGHT / 2.0) < EPSILON;
                left = ground;
                falls += ground ? 0 : 1;
            }
        }
        return new Result(steps, falls, upsideDown, transformable.getX(), movable.getVelocityX());
    }

    /**
     * What the runner did.
     *
     * @param steps The steps until it left the track at one of its ends.
     * @param falls The times it fell off the loop.
     * @param upsideDown {@code true} if it was upside down at the top of the loop.
     * @param exitX Its center when it left the track, in meters: beyond {@link #RUN_UP} forward, before
     *            {@code -RUN_UP} backward.
     * @param exitVelocityX Its horizontal velocity when it left the track, in meters per second, negative backward.
     * @since 11.0.0
     */
    public record Result(int steps, int falls, boolean upsideDown, double exitX, double exitVelocityX)
    {
        // Value type of the example.
    }
}
