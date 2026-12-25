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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SlopeQuery;
import com.b3dgs.lionengine.physics.TileShapes;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.HangKind;
import com.b3dgs.lionengine.traits.HangSystem;
import com.b3dgs.lionengine.traits.Hanger;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of the device tests of the ropes and climbing edges: the standard pipeline (capture, gravity, movement,
 * hang, collision) over solid boxes, one-way platforms, slopes and a grid of marks, and the events reported, one line
 * each, as {@code HangScene} of the JVM tests of {@code lionengine-traits} (ADR-0426, ADR-0444, ADR-0517).
 */
final class DeviceHangScene
{
    /** The rope: moved along, not climbed, the mark {@code 0}. */
    static final HangKind ROPE = new HangKind(1, true, false);
    /** The edge: climbed, not moved along, the mark {@code 1}. */
    static final HangKind EDGE = new HangKind(2, false, true);
    /** The rope a box stands on and climbs down from: moved along and climbed, the mark {@code 2}. */
    static final HangKind LINE = new HangKind(4, true, true);
    /** The rope that follows the slopes of its cells: moved along and climbed, the mark {@code 3}. */
    static final HangKind SLOPE = HangKind.surface(8, true, true);
    /** The step, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** Width of a box, in meters. */
    static final double WIDTH = 0.5;
    /** Height of a box, in meters. */
    static final double HEIGHT = 1.0;

    /** The gravity, in meters per second squared. */
    private static final double GRAVITY = -20.0;

    /** The world. */
    final World world = new World();
    /** The transformables. */
    final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The jumpables. */
    final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The hangers. */
    final TraitStorage<Hanger> hangers = world.register(Hanger.TYPE);
    /** The marks. */
    final DeviceGrid marks;
    /** The system tested. */
    final HangSystem system;
    /** The events, one line each: {@code id event kind minX maxX y}. */
    final List<String> events = new ArrayList<>();

    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The gravities. */
    private final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The collision. */
    private final CollisionSystem collision;
    /** The solid boxes. */
    private final ShapeQuery floor;

    /**
     * Creates the scene with the rope, the edge and the line climbed down and the sloping rope as kinds 0 to 3, without
     * platform nor slope.
     *
     * @param columns The columns of the marks.
     * @param rows The rows of the marks.
     * @param solids The solid boxes, the floor first.
     */
    DeviceHangScene(int columns, int rows, Box... solids)
    {
        marks = new DeviceGrid(columns, rows);
        system = new HangSystem(world, new HangKind[]
        {
            ROPE, EDGE, LINE, SLOPE
        });
        system.setMarkQuery(marks);
        system.setTiles(DeviceGrid.boxes(solids));
        system.addHangListener((id, event, kind, minX, maxX, y) -> events.add(id
                                                                          + " "
                                                                          + event
                                                                          + " "
                                                                          + kind
                                                                          + " "
                                                                          + minX
                                                                          + " "
                                                                          + maxX
                                                                          + " "
                                                                          + y));
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(system);
        collision = new CollisionSystem(world);
        floor = DeviceGrid.boxes(solids);
        collision.setTiles(floor);
        world.addSystem(collision);
    }

    /**
     * Sets the one-way platforms the boxes land on, which the climb down does not count as solid.
     *
     * @param platforms The platforms.
     */
    void setPlatforms(Box... platforms)
    {
        collision.setTiles(new DeviceTiles(floor, DeviceGrid.boxes(platforms), null, null));
    }

    /**
     * Sets the slopes the lines follow and the boxes land on.
     *
     * @param slopes The slopes.
     */
    void setSlopes(SlopeQuery slopes)
    {
        final TileShapes tiles = new DeviceTiles(floor, null, slopes, null);
        system.setTiles(tiles);
        collision.setTiles(tiles);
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
        final double y = top - HEIGHT * 0.5;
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
        while (steps < most && !hangers.get(id).isHanging())
        {
            world.update(STEP);
            steps++;
        }
        return steps;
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
        return transformables.get(id).getY() + HEIGHT * 0.5;
    }

    /**
     * Returns the bottom of a box.
     *
     * @param id The box.
     * @return The bottom, in meters.
     */
    double getBottom(long id)
    {
        return transformables.get(id).getY() - HEIGHT * 0.5;
    }
}
