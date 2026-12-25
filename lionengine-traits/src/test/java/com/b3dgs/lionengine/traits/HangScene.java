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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.TileShapes;

/**
 * The world of the tests of {@link HangSystem}: the standard pipeline (capture, gravity, movement, hang, collision)
 * over a grid of solid tiles, a grid of one-way platforms, a grid of slopes and a grid of marks of 1 m, the same shapes
 * given to the hang and to the collision, and the events reported, one line each (ADR-0426, ADR-0444, ADR-0517).
 */
final class HangScene
{
    /** The rope: moved along, not climbed, the mark {@code 0}. */
    static final HangKind ROPE = new HangKind(1, true, false);
    /** The edge: climbed, not moved along, the mark {@code 1}. */
    static final HangKind EDGE = new HangKind(2, false, true);
    /** The rope a box stands on and climbs down from: moved along and climbed, the mark {@code 2}. */
    static final HangKind LINE = new HangKind(4, true, true);
    /** The gravity, in meters per second squared. */
    static final double GRAVITY = -20.0;
    /** The step, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** Width of a box, in meters. */
    static final double WIDTH = 0.5;
    /** Height of a box, in meters. */
    static final double HEIGHT = 1.0;

    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The world. */
    final World world = new World();
    /** The transformables. */
    final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The collidables. */
    final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The jumpables. */
    final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The hangers. */
    final TraitStorage<Hanger> hangers = world.register(Hanger.TYPE);
    /** The gravities. */
    final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The solid tiles. */
    final TileGrid tiles;
    /** The one-way platforms, none at first. */
    final TileGrid platforms;
    /** The slopes, none at first. */
    final SlopeCells slopes;
    /** The marks. */
    final MarkCells marks;
    /** The system tested. */
    final HangSystem system;
    /** The collision. */
    final CollisionSystem collision;
    /** The events, one line each: {@code id event kind minX maxX y}. */
    final List<String> events = new ArrayList<>();
    /** The listener recording the events. */
    final HangListener recorder = (id, event, kind, minX, maxX, y) -> events.add(id
                                                                                 + " "
                                                                                 + event
                                                                                 + " "
                                                                                 + kind
                                                                                 + " "
                                                                                 + minX
                                                                                 + " "
                                                                                 + maxX
                                                                                 + " "
                                                                                 + y);

    /**
     * Creates the scene with the rope and the edge as kinds 0 and 1.
     *
     * @param columns The columns of the grids.
     * @param rows The rows of the grids.
     */
    HangScene(int columns, int rows)
    {
        this(columns, rows, ROPE, EDGE);
    }

    /**
     * Creates the scene.
     *
     * @param columns The columns of the grids.
     * @param rows The rows of the grids.
     * @param kinds The kinds of the system.
     */
    HangScene(int columns, int rows, HangKind... kinds)
    {
        this(columns, rows, HangSystem.SLOT, kinds);
    }

    /**
     * Creates the scene, the system at a slot of the game.
     *
     * @param columns The columns of the grids.
     * @param rows The rows of the grids.
     * @param slot The slot of the system.
     * @param kinds The kinds of the system.
     */
    HangScene(int columns, int rows, int slot, HangKind... kinds)
    {
        tiles = new TileGrid(columns, rows);
        platforms = new TileGrid(columns, rows);
        slopes = new SlopeCells(columns, rows);
        marks = new MarkCells(columns, rows);
        final TileShapes shapes = new ComposedTiles(tiles, platforms, slopes, null);
        system = new HangSystem(world, kinds);
        system.setMarkQuery(marks);
        system.setTiles(shapes);
        system.addHangListener(recorder);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(system, slot);
        collision = new CollisionSystem(world);
        collision.setTiles(shapes);
        world.addSystem(collision);
    }

    /**
     * Adds a falling box with a hanger, and flushes.
     *
     * @param x The horizontal center of the box, in meters.
     * @param top The top of the box, in meters: its hands by default.
     * @return The ID of the box.
     */
    long add(double x, double top)
    {
        final long id = world.create();
        final double y = top - HEIGHT * HALF;
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        transformable.setSize(WIDTH, HEIGHT);
        movables.add(id);
        collidables.add(id).setSize(WIDTH, HEIGHT);
        jumpables.add(id);
        gravities.add(id).setAcceleration(GRAVITY);
        hangers.add(id);
        world.flush();
        return id;
    }

    /**
     * Plays steps.
     *
     * @param steps The number of steps.
     */
    void step(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            world.update(STEP);
        }
    }

    /**
     * Plays steps until a box hangs, at most a number of steps.
     *
     * @param id The box.
     * @param most The most steps.
     * @return The steps played.
     */
    int stepUntilHanging(long id, int most)
    {
        int steps = 0;
        while (steps < most && !hanger(id).isHanging())
        {
            world.update(STEP);
            steps++;
        }
        return steps;
    }

    /**
     * Returns the hanger of a box.
     *
     * @param id The box.
     * @return The hanger.
     */
    Hanger hanger(long id)
    {
        return hangers.get(id);
    }

    /**
     * Returns the horizontal center of a box.
     *
     * @param id The box.
     * @return The center, in meters.
     */
    double getX(long id)
    {
        return transformables.get(id).getX();
    }

    /**
     * Returns the top of a box.
     *
     * @param id The box.
     * @return The top, in meters.
     */
    double getTop(long id)
    {
        return transformables.get(id).getY() + HEIGHT * HALF;
    }

    /**
     * Returns the bottom of a box.
     *
     * @param id The box.
     * @return The bottom, in meters.
     */
    double getBottom(long id)
    {
        return transformables.get(id).getY() - HEIGHT * HALF;
    }

    /**
     * Sets the velocity of a box.
     *
     * @param id The box.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     */
    void setVelocity(long id, double velocityX, double velocityY)
    {
        movables.get(id).setVelocity(velocityX, velocityY);
    }
}
