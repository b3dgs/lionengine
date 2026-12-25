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
package com.b3dgs.lionengine.examples.tilemap;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.HangEvent;
import com.b3dgs.lionengine.traits.HangSystem;
import com.b3dgs.lionengine.traits.Hanger;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link RopeExample}: the standard pipeline (capture, gravity, movement, hang, collision) with the solid
 * tiles and the marks of a map, the three kinds of lines, a box with a hanger, and the events printed.
 */
final class RopeClimber
{
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** An event printed: the event, the kind, the ends and the height of the line. */
    private static final String EVENT = "%s %s from %.2f to %.2f at %.2f";
    /** The names of the kinds, by index. */
    private static final String[] KINDS =
    {
        "rope", "edge", "slope"
    };

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The hangers. */
    private final TraitStorage<Hanger> hangers = world.register(Hanger.TYPE);
    /** The box. */
    private final long box = world.create();
    /** The events printed. */
    private final List<String> lines = new ArrayList<>();
    /** The hang system. */
    private final HangSystem hang;

    /**
     * Creates the world and the box.
     *
     * @param map The map: its solid tiles, its cells marked by {@link RopeLines#createMarks(TileMap)}.
     * @param x The horizontal center of the box, in meters.
     * @param top The top of the box, in meters.
     */
    RopeClimber(TileMap map, double x, double top)
    {
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        hang = new HangSystem(world, RopeLines.createKinds());
        hang.setMarkQuery(RopeLines.createMarks(map));
        hang.setTiles(map);
        hang.addHangListener(this::print);
        world.addSystem(hang);
        final CollisionSystem collision = new CollisionSystem(world);
        collision.setTiles(map);
        world.addSystem(collision);

        final double y = top - RopeExample.BOX_HEIGHT * HALF;
        final Transformable transformable = transformables.add(box);
        transformable.place(x, y);
        transformable.setSize(RopeExample.BOX_WIDTH, RopeExample.BOX_HEIGHT);
        movables.add(box);
        gravities.add(box).setAcceleration(RopeExample.GRAVITY);
        collidables.add(box).setSize(RopeExample.BOX_WIDTH, RopeExample.BOX_HEIGHT);
        jumpables.add(box);
        final Hanger hanger = hangers.add(box);
        hanger.setHands(RopeExample.HANDS_X, 0.0);
        hanger.setClimbDuration(RopeExample.CLIMB_DURATION);
        world.flush();
    }

    /**
     * Prints an event of the hang system.
     *
     * @param id The object, the box.
     * @param event The event.
     * @param kind The kind of the line.
     * @param minX The left end of the line, in meters.
     * @param maxX The right end of the line, in meters.
     * @param y The height of the line, in meters.
     */
    private void print(long id, HangEvent event, int kind, double minX, double maxX, double y)
    {
        lines.add(String.format(Locale.ROOT, EVENT, event, KINDS[kind], minX, maxX, y));
    }

    /**
     * Plays one step.
     *
     * @param stepSeconds The step, in seconds.
     */
    void step(double stepSeconds)
    {
        world.update(stepSeconds);
    }

    /**
     * Moves the box along its line.
     *
     * @param speed The horizontal velocity, in meters per second.
     */
    void move(double speed)
    {
        final Movable movable = movables.get(box);
        movable.setVelocity(speed, movable.getVelocityY());
    }

    /**
     * Lets the box go of its line.
     */
    void release()
    {
        hang.release(box);
    }

    /**
     * Lets the box go at once, hanging or climbing: what a hit does.
     *
     * @return {@code true} if it let go.
     */
    boolean cancel()
    {
        return hang.cancel(box);
    }

    /**
     * Sets how far past the end of its line the box lets go.
     *
     * @param margin The margin, in meters.
     */
    void setEndMargin(double margin)
    {
        hangers.get(box).setEndMargin(margin);
    }

    /**
     * Climbs the box up onto its line.
     *
     * @return {@code true} if the climb started.
     */
    boolean climb()
    {
        return hang.climb(box);
    }

    /**
     * Climbs the box down from the line it stands on, to hang from it.
     *
     * @return {@code true} if the climb down started.
     */
    boolean descend()
    {
        return hang.descend(box);
    }

    /**
     * Tells whether the box hangs.
     *
     * @return {@code true} while it hangs.
     */
    boolean isHanging()
    {
        return hangers.get(box).isHanging();
    }

    /**
     * Returns the gradient of the line under the hands of the box.
     *
     * @return The rise over the run, positive rising to the right.
     */
    double getGradient()
    {
        return hangers.get(box).getLineGradient();
    }

    /**
     * Tells whether the box is grounded.
     *
     * @return {@code true} if standing on the floor.
     */
    boolean isGrounded()
    {
        return jumpables.get(box).isGrounded();
    }

    /**
     * Returns the horizontal velocity of the box.
     *
     * @return The velocity, in meters per second.
     */
    double getSpeed()
    {
        return movables.get(box).getVelocityX();
    }

    /**
     * Returns the horizontal center of the box.
     *
     * @return The center, in meters.
     */
    double getX()
    {
        return transformables.get(box).getX();
    }

    /**
     * Returns the horizontal place of the hands of the box.
     *
     * @return The place, in meters.
     */
    double getHandsX()
    {
        return getX() + RopeExample.HANDS_X;
    }

    /**
     * Returns the top of the box.
     *
     * @return The top, in meters.
     */
    double getTop()
    {
        return transformables.get(box).getY() + RopeExample.BOX_HEIGHT * HALF;
    }

    /**
     * Returns the bottom of the box.
     *
     * @return The bottom, in meters.
     */
    double getBottom()
    {
        return transformables.get(box).getY() - RopeExample.BOX_HEIGHT * HALF;
    }

    /**
     * Returns the events printed.
     *
     * @return The lines, live.
     */
    List<String> getLines()
    {
        return lines;
    }
}
