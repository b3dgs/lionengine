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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import java.util.List;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.tilemap.TiledObject;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The hedgehogs, the enemies of the level: objects of the world that walk back and forth, and the system that turns
 * them around.
 *
 * <p>
 * Each hedgehog comes from an object of type {@value #TYPE} of the Tiled level: a rectangle on the ground, the path the
 * hedgehog walks along. A hedgehog has a position and a velocity only: no gravity and no collision box, so it stays on
 * its path. At each step this system, run before the movement ({@link #SLOT}), asks the {@link Patrol} of each hedgehog
 * for its velocity, and the standard movement system moves it. A hedgehog does not hurt by itself: the rules of the
 * level ask {@link #touches(double, double, double, double)} with the box of the fox.
 * </p>
 *
 * @since 11.0.0
 */
public final class Hedgehogs implements GameSystem
{
    /** The type of the hedgehog paths in the Tiled level. */
    public static final String TYPE = "hedgehog";
    /** The slot of the system: input and intent, before the movement (ADR-0034). */
    public static final int SLOT = 500;
    /** Width of a hedgehog, in meters. */
    public static final double WIDTH = 0.8;
    /** Height of a hedgehog, in meters. */
    public static final double HEIGHT = 0.6;
    /** Walking speed, in meters per second. */
    public static final double SPEED = 2.0;

    /** The positions. */
    private final TraitStorage<Transformable> transformables;
    /** The velocities. */
    private final TraitStorage<Movable> movables;
    /** The ID of each hedgehog. */
    private final long[] ids;
    /** The patrol of each hedgehog. */
    private final Patrol[] patrols;

    // #region hedgehog-create
    /**
     * Creates the hedgehogs in the world, each at the right end of its path, walking to the left. They become alive at
     * the next flush of the world; add this system to the world at {@link #SLOT}.
     *
     * @param world The world.
     * @param paths The hedgehog paths of the level, one hedgehog each.
     */
    public Hedgehogs(LevelWorld world, List<TiledObject> paths)
    {
        super();

        transformables = world.getTransformables();
        movables = world.getMovables();
        ids = new long[paths.size()];
        patrols = new Patrol[ids.length];
        for (int i = 0; i < ids.length; i++)
        {
            final TiledObject path = paths.get(i);
            patrols[i] = new Patrol(path.x() + WIDTH / 2.0, path.x() + path.width() - WIDTH / 2.0, SPEED);
            ids[i] = world.getWorld().create();
            final Transformable transformable = transformables.add(ids[i]);
            transformable.setSize(WIDTH, HEIGHT);
            transformable.setPosition(patrols[i].getRight(), path.y() + HEIGHT / 2.0);
            transformable.setPreviousPosition(patrols[i].getRight(), path.y() + HEIGHT / 2.0);
            movables.add(ids[i]).setVelocity(-SPEED, 0.0);
        }
    }
    // #endregion hedgehog-create

    // #region hedgehog-patrol
    @Override
    public void update(double stepSeconds)
    {
        for (int i = 0; i < ids.length; i++)
        {
            final Movable movable = movables.get(ids[i]);
            final double x = transformables.get(ids[i]).getX();
            movable.setVelocity(patrols[i].getVelocity(x, movable.getVelocityX()), 0.0);
        }
    }
    // #endregion hedgehog-patrol

    // #region hedgehog-touch
    /**
     * Tells whether a box touches a hedgehog.
     *
     * @param left The left edge of the box, in meters.
     * @param bottom The bottom edge of the box, in meters, Y up.
     * @param width The width of the box, in meters.
     * @param height The height of the box, in meters.
     * @return {@code true} if the box overlaps at least one hedgehog.
     */
    public boolean touches(double left, double bottom, double width, double height)
    {
        boolean touched = false;
        for (int i = 0; i < ids.length && !touched; i++)
        {
            final Transformable hedgehog = transformables.get(ids[i]);
            final boolean horizontal = Area.overlap(hedgehog.getX() - WIDTH / 2.0, WIDTH, left, width);
            touched = horizontal && Area.overlap(hedgehog.getY() - HEIGHT / 2.0, HEIGHT, bottom, height);
        }
        return touched;
    }
    // #endregion hedgehog-touch

    /**
     * Returns the number of hedgehogs.
     *
     * @return The number of hedgehogs.
     */
    public int size()
    {
        return ids.length;
    }

    /**
     * Returns the position of a hedgehog, read from its storage at each call.
     *
     * @param index The hedgehog, from {@code 0} to {@link #size()} excluded.
     * @return The position, the center of the hedgehog in meters.
     */
    public Transformable getTransformable(int index)
    {
        return transformables.get(ids[index]);
    }

    /**
     * Returns the facing of a hedgehog: the direction of its walk.
     *
     * @param index The hedgehog, from {@code 0} to {@link #size()} excluded.
     * @return {@code 1} walking right, {@code -1} walking left.
     */
    public int getFacing(int index)
    {
        return movables.get(ids[index]).getVelocityX() > 0.0 ? 1 : -1;
    }
}
