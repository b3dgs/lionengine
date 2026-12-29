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
package com.b3dgs.lionengine.examples.dynamics;

import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.MassData;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A sledge of a concave outline that carries a ball down a hill of slope tiles, and a dumbbell of three shapes thrown
 * up through a one-way plank: bodies of several shapes on every kind of tile of a map (REQ-DYN-006, REQ-DYN-007,
 * ADR-0590, ADR-0591).
 *
 * <p>
 * {@link DynamicsSystem#setTiles} takes the whole map of {@link SledgeHillMap}: its solid tiles, its slopes and its
 * one-way tiles hold the bodies. A game that wants the solid tiles only gives {@code map::query}.
 * </p>
 *
 * <p>
 * The position of a body is its center of mass: {@link MassData} gives this center in the coordinates of the parts,
 * which places the sledge by its bottom. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class SledgeHillExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Height of the ground, in meters. */
    public static final double GROUND = 1.0;
    /** Height of the hill, in meters. */
    public static final double HILL = 3.0;
    /** Height of the top of the plank, in meters. */
    public static final double PLANK = 4.0;
    /** Where the hill ends, in meters. */
    public static final double FOOT_X = 6.0;
    /** The middle of the plank, in meters. */
    public static final double PLANK_X = 18.5;
    /** Radius of the ball and of the ends of the dumbbell, in meters. */
    public static final double RADIUS = 0.2;

    /** Outline of the sledge, counter-clockwise from its lower left corner, in meters. */
    private static final double[] OUTLINE =
    {
        0.0, 0.0, 1.2, 0.0, 1.2, 0.5, 1.05, 0.5, 1.05, 0.15, 0.15, 0.15, 0.15, 0.5, 0.0, 0.5
    };
    /** Height of the floor of the sledge, in meters. */
    private static final double SLEDGE_FLOOR = 0.15;
    /** Friction of the sledge. */
    private static final double ICE = 0.05;
    /** Speed of the sledge at the start, in meters per second. */
    private static final double PUSH = 3.0;
    /** Speed of the dumbbell, in meters per second. */
    private static final double THROW = 11.0;
    /** Half length of the dumbbell, in meters. */
    private static final double HALF_LENGTH = 0.5;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
    /** The map. */
    private final SledgeHillMap map;
    /** The sledge. */
    private final long sledge;
    /** The ball. */
    private final long ball;

    /**
     * Creates the map, the sledge at the top of the hill and the ball in it.
     *
     * @param cache The image cache of the game, its resources holding {@link SledgeHillMap#TILES_IMAGE}.
     */
    public SledgeHillExample(ImageCache cache)
    {
        super();

        map = new SledgeHillMap(cache);
        final DynamicsSystem dynamics = new DynamicsSystem(world);
        dynamics.setTiles(map.getTiles());
        world.addSystem(dynamics);

        final CompoundShape hull = new CompoundShape();
        hull.addOutline(OUTLINE);
        final MassData mass = new MassData();
        mass.compute(hull, RigidBody.DEFAULT_DENSITY);
        sledge = create(1.0, HILL + mass.getCenterY());
        final RigidBody body = bodies.add(sledge);
        body.setShape(hull);
        body.setFriction(ICE);
        body.setVelocity(PUSH, 0.0);

        ball = create(1.0, HILL + SLEDGE_FLOOR + RADIUS);
        bodies.add(ball).setShape(new Circle(0.0, 0.0, RADIUS));
        world.flush();
    }

    /**
     * Plays one step.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Throws a dumbbell up from the ground under the plank: it crosses the plank, then falls back on it.
     *
     * @return The dumbbell, whose position is given by {@link #getPosition(long)}.
     */
    public long throwDumbbell()
    {
        final CompoundShape shape = new CompoundShape();
        shape.add(new OrientedBox(0.0, 0.0, HALF_LENGTH, RADIUS / 2.0, 0.0));
        shape.add(new Circle(-HALF_LENGTH, 0.0, RADIUS));
        shape.add(new Circle(HALF_LENGTH, 0.0, RADIUS));
        final long dumbbell = create(PLANK_X, GROUND + RADIUS);
        final RigidBody body = bodies.add(dumbbell);
        body.setShape(shape);
        body.setVelocity(0.0, THROW);
        world.flush();
        return dumbbell;
    }

    /**
     * Returns the position of an object: its center of mass.
     *
     * @param id The object.
     * @return The position, reused by the world.
     */
    public Transformable getPosition(long id)
    {
        return transformables.get(id);
    }

    /**
     * Returns the sledge.
     *
     * @return The object ID.
     */
    public long getSledge()
    {
        return sledge;
    }

    /**
     * Returns the ball.
     *
     * @return The object ID.
     */
    public long getBall()
    {
        return ball;
    }

    /**
     * Releases the images and closes the map.
     */
    public void close()
    {
        map.close();
    }

    /**
     * Creates an object.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The object ID.
     */
    private long create(double x, double y)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        return id;
    }
}
