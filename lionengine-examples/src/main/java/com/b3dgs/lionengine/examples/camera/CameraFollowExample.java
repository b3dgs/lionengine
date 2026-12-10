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
package com.b3dgs.lionengine.examples.camera;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.composition.WorldFollowLookup;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A camera following a running hero of the world through {@link WorldFollowLookup}, smoothed, snapped on a teleport,
 * and stopping when the hero is removed (REQ-CAM-004, REQ-CAM-005, ADR-0017, ADR-0029, ADR-0074, ADR-0092).
 *
 * <p>
 * The hero starts at {@code (2, 1.5)} and runs right at {@link #HERO_SPEED} m/s, moved by the standard
 * {@link MovementSystem}. The camera follows its ID with a time constant of {@link #TIME_CONSTANT} s and starts on it
 * with {@link Camera#snap()}. Each update step is: {@link Camera#capture()}, the world update (its systems, then its
 * flush), then {@link Camera#update(double)}, so the camera samples the hero where the step left it. After one second
 * the camera trails the hero by a little less than {@code speed * timeConstant}, 1 m. Then the hero is teleported 40 m
 * further: the camera snaps to it instead of sweeping across the level. Then the hero is removed: at the next step its
 * ID is stale, the camera stops following and keeps its last position, without exception. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraFollowExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Steps of the run: one second. */
    public static final int STEPS = 60;
    /** Speed of the hero, in meters per second. */
    public static final double HERO_SPEED = 4.0;
    /** Time constant of the camera smoothing, in seconds. */
    public static final double TIME_CONSTANT = 0.25;
    /** Distance of the teleport, in meters. */
    public static final double TELEPORT = 40.0;

    /** Initial horizontal position of the hero, in meters. */
    private static final double START_X = 2.0;
    /** Vertical position of the hero center, in meters. */
    private static final double START_Y = 1.5;
    /** Width of the logical frame, in pixels. */
    private static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    private static final int FRAME_HEIGHT = 240;
    /** Width of the view, in meters. */
    private static final double VIEW_WIDTH = 20.0;

    /**
     * Private constructor.
     */
    private CameraFollowExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example.
     *
     * @return The positions of the run.
     */
    public static Result run()
    {
        final World world = new World(new WorldConfig(1, 1));
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final long hero = createHero(world, transformables, movables);

        // #region camera-follow
        final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
        camera.getFollow().setLookup(new WorldFollowLookup(world, transformables));
        camera.getFollow().setTimeConstant(TIME_CONSTANT);
        camera.getFollow().start(hero);
        camera.snap();
        // #endregion camera-follow

        // #region camera-step
        for (int step = 0; step < STEPS; step++)
        {
            camera.capture();
            world.update(STEP_SECONDS);
            camera.update(STEP_SECONDS);
        }
        // #endregion camera-step
        final double heroX = transformables.get(hero).getX();
        final double cameraX = camera.getX();

        // A teleport: the camera snaps instead of sweeping.
        teleport(transformables.get(hero));
        camera.capture();
        world.update(STEP_SECONDS);
        camera.snap();
        final double snappedX = camera.getX();

        // The hero is removed at the flush of this step: the camera stops at its last position.
        world.remove(hero);
        camera.capture();
        world.update(STEP_SECONDS);
        camera.update(STEP_SECONDS);

        return new Result(heroX, cameraX, snappedX, camera.getFollow().isActive(), camera.getX());
    }

    /**
     * Adds the standard systems and the running hero, and flushes.
     *
     * @param world The world.
     * @param transformables The storage of the positions.
     * @param movables The storage of the velocities.
     * @return The ID of the hero.
     */
    private static long createHero(World world,
                                   TraitStorage<Transformable> transformables,
                                   TraitStorage<Movable> movables)
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final long hero = world.create();
        final Transformable transformable = transformables.add(hero);
        transformable.setPosition(START_X, START_Y);
        transformable.setPreviousPosition(START_X, START_Y);
        movables.add(hero).setVelocity(HERO_SPEED, 0.0);
        world.flush();
        return hero;
    }

    /**
     * Teleports the hero {@link #TELEPORT} meters to the right, without sweep of its own drawing.
     *
     * @param hero The position of the hero.
     */
    private static void teleport(Transformable hero)
    {
        hero.setPosition(hero.getX() + TELEPORT, START_Y);
        hero.setPreviousPosition(hero.getX(), START_Y);
    }

    /**
     * Result of the example.
     *
     * @param heroX The horizontal position of the hero after one second, in meters.
     * @param cameraX The horizontal position of the camera center after one second, in meters.
     * @param snappedX The horizontal position of the camera center after the snap on the teleported hero, in meters.
     * @param followingAfterRemoval {@code true} if the camera still follows after the hero was removed.
     * @param keptX The horizontal position of the camera center after the removal, in meters.
     * @since 11.0.0
     */
    public record Result(double heroX, double cameraX, double snappedX, boolean followingAfterRemoval, double keptX)
    {
        // Value type of the example.
    }
}
