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
package com.b3dgs.lionengine.examples.debug;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.debug.CollisionBoxes;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link DebugOverlayExample}: three crates bouncing between the edges of the frame across a trigger
 * zone, each bounce logged at {@link LogLevel#INFO}, drawn as filled rectangles with their collision boxes outlined by
 * {@link CollisionBoxes} (REQ-DEBUG-004, ADR-0214).
 *
 * @since 11.0.0
 */
final class Crates
{
    /** Pixels per meter of the view. */
    static final double PIXELS_PER_METER = 10.0;
    /** Side of a crate, in meters. */
    static final double SIDE = 2.0;
    /** Message of a bounce, followed by the step. */
    static final String BOUNCED = "Crate bounced at step";
    /** Color of a crate: sand. */
    static final int CRATE = 0xFFC0A060;
    /** Layer of the crates. */
    static final int CRATE_LAYER = 1;
    /** Layer of the collision boxes, above the crates. */
    static final int BOX_LAYER = 2;

    /** Heights of the crates, in meters. */
    private static final double[] HEIGHTS =
    {
        4.0, 9.0, 14.0
    };
    /** Horizontal starts of the crates, in meters. */
    private static final double[] STARTS =
    {
        5.0, 15.0, 25.0
    };
    /** Horizontal velocities of the crates, in meters per second. */
    private static final double[] VELOCITIES =
    {
        6.0, -9.0, 12.0
    };
    /** Width of the trigger zone, in meters. */
    private static final double ZONE_WIDTH = 6.0;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** World of the crates. */
    private final World world = new World();
    /** Positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** Velocities. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** Collision boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** Ids of the crates. */
    private final long[] ids = new long[HEIGHTS.length];
    /** Outlines of the collision boxes. */
    private final CollisionBoxes boxes;
    /** View from meters to pixels, Y up to Y down. */
    private final ViewTransform view;
    /** Log of the bounces. */
    private final Log log;
    /** Width of the world, in meters. */
    private final double widthMeters;
    /** Steps played. */
    private long steps;
    /** Bounces seen. */
    private int bounces;

    /**
     * Creates the crates and the trigger zone in the middle of the frame.
     *
     * @param width The logical frame width, in pixels.
     * @param height The logical frame height, in pixels.
     * @param log The log of the bounces.
     */
    Crates(int width, int height, Log log)
    {
        this.log = log;
        widthMeters = width / PIXELS_PER_METER;
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = world.create();
            transformables.add(ids[i]).setPosition(STARTS[i], HEIGHTS[i]);
            movables.add(ids[i]).setVelocity(VELOCITIES[i], 0.0);
            collidables.add(ids[i]).setSize(SIDE, SIDE);
        }
        final long zone = world.create();
        final double heightMeters = height / PIXELS_PER_METER;
        transformables.add(zone).setPosition(widthMeters * HALF, heightMeters * HALF);
        final Collidable area = collidables.add(zone);
        area.setSize(ZONE_WIDTH, heightMeters);
        area.setTrigger(true);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.flush();
        for (int i = 0; i < ids.length; i++)
        {
            final Transformable position = transformables.get(ids[i]);
            position.setPreviousPosition(position.getX(), position.getY());
        }
        boxes = new CollisionBoxes(world, transformables, collidables);
        view = new ViewTransform(PIXELS_PER_METER, 0.0, height);
    }

    /**
     * Moves the crates one step and turns back those that reach an edge.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        world.update(stepSeconds);
        steps++;
        for (int i = 0; i < ids.length; i++)
        {
            final double x = transformables.get(ids[i]).getX();
            final Movable movable = movables.get(ids[i]);
            final double velocity = movable.getVelocityX();
            final boolean left = x - SIDE * HALF < 0.0 && velocity < 0.0;
            final boolean right = x + SIDE * HALF > widthMeters && velocity > 0.0;
            if (left || right)
            {
                movable.setVelocity(-velocity, 0.0);
                bounces++;
                log.log(LogLevel.INFO, BOUNCED, steps);
            }
        }
    }

    /**
     * Draws the crates as filled rectangles, then the outlines of the collision boxes above them.
     *
     * @param commands The command buffer of the frame.
     * @param shapes The shapes.
     * @param alpha The interpolation factor of the render callback.
     */
    void draw(CommandBuffer commands, Shapes shapes, double alpha)
    {
        shapes.layer(CRATE_LAYER).color(CRATE);
        for (int i = 0; i < ids.length; i++)
        {
            final Transformable position = transformables.get(ids[i]);
            final double x = position.getPreviousX() + (position.getX() - position.getPreviousX()) * alpha;
            final double left = view.toScreenX(x - SIDE * HALF);
            final double top = view.toScreenY(position.getY() + SIDE * HALF);
            final double side = SIDE * PIXELS_PER_METER;
            shapes.fillRectangle(commands, (float) left, (float) top, (float) side, (float) side);
        }
        shapes.layer(BOX_LAYER).width(1.0F);
        boxes.draw(commands, shapes, view, alpha);
    }

    /**
     * Returns the bounces seen.
     *
     * @return The number of bounces.
     */
    int getBounces()
    {
        return bounces;
    }
}
