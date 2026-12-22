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
package com.b3dgs.lionengine.showcase.colonnade;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.composition.DepthObjects;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.DepthLayer;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.DepthCaptureSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The walk itself: the objects of a world, each with a position and a depth in meters, drawn in depth by one
 * {@link DepthLayer} fed by a {@link DepthObjects} (REQ-DEPTH-002, REQ-DEPTH-004, ADR-0304).
 *
 * <p>
 * <b>The objects.</b> {@link #PILLARS} columns stand in pairs on both sides of the axis, {@link #HALF_WIDTH} m from
 * it, a pair every {@link #PILLAR_SPACING} m; {@link #SLABS} joints of the paving cross the walk, one every
 * {@link #SLAB_SPACING} m; {@link #ARCHES} gates span it, one every {@link #ARCH_SPACING} m; {@link #TREES} cypresses
 * of several sizes stand outside the columns and {@link #GLOWS} fireflies drift between them. Every object is an object
 * of the world with a {@link Transformable} and a {@link Depth}, attached to the feed with the sprite that draws it;
 * the sprites are shared, one per image. One projection gives each object its place and its scale: no object has a law
 * of its own.
 * </p>
 *
 * <p>
 * <b>An endless walk.</b> The objects fill {@link #LENGTH} m of depth. One that passes behind the near limit of the
 * projection goes forward by that length, its previous depth with it so that no frame draws it on the way. A depth
 * cue fades the objects from {@link #FOG_START} to {@link #FOG_END} m into the night, where they are fully
 * transparent: an object comes back beyond that distance, unseen.
 * </p>
 *
 * <p>
 * Nothing is allocated by {@link #update(double, double)} and {@link #render(CommandBuffer, double)}. Runtime thread
 * only.
 * </p>
 */
final class Colonnade
{
    /** Depth the objects fill, in meters: an object that passes the walker comes back this far ahead. */
    static final double LENGTH = 96.0;
    /** Distance of the columns from the axis of the walk, in meters. */
    static final double HALF_WIDTH = 3.5;
    /** Depth between two pairs of columns, in meters. */
    static final double PILLAR_SPACING = 6.0;
    /** Number of columns, half on each side. */
    static final int PILLARS = 32;
    /** Depth between two joints of the paving, in meters. */
    static final double SLAB_SPACING = 3.0;
    /** Number of joints of the paving. */
    static final int SLABS = 32;
    /** Depth between two gates, in meters. */
    static final double ARCH_SPACING = 48.0;
    /** Number of gates. */
    static final int ARCHES = 2;
    /** Number of cypresses. */
    static final int TREES = 24;
    /** Number of fireflies. */
    static final int GLOWS = 32;
    /** Number of objects. */
    static final int OBJECTS = PILLARS + SLABS + ARCHES + TREES + GLOWS;
    /** Distance up to which an object keeps its colors, in meters. */
    static final double FOG_START = 20.0;
    /** Distance from which an object is fully transparent, in meters. */
    static final double FOG_END = 90.0;
    /** Render layer of the objects, above the scenery. */
    static final int OBJECTS_LAYER = 3;

    /** Color the objects darken to with the distance: the blue of the night. */
    private static final int FOG_TINT = 0xFF30407C;
    /** Depth of the first gate, in meters: between two pairs of columns. */
    private static final double ARCH_FIRST = 21.0;
    /** Depth of the first joint of the paving, in meters: between a pair of columns and the next gate. */
    private static final double SLAB_FIRST = 1.5;
    /** Nearest a cypress stands from the axis, in meters. */
    private static final double TREE_NEAR = 6.5;
    /** Width of the band the cypresses stand in, in meters. */
    private static final double TREE_BAND = 10.0;
    /** Smallest size of a cypress, as a factor of its image. */
    private static final double TREE_SMALL = 0.8;
    /** Range of the sizes of the cypresses, above the smallest. */
    private static final double TREE_RANGE = 0.7;
    /** Farthest a firefly rests from the axis, in meters. */
    private static final double GLOW_REACH = 3.0;
    /** Lowest rest height of a firefly, in meters. */
    private static final double GLOW_LOW = 0.6;
    /** Range of the rest heights of the fireflies, above the lowest. */
    private static final double GLOW_RANGE = 3.2;
    /** Reach of the drift of a firefly around its rest, in meters. */
    private static final double GLOW_DRIFT = 0.35;
    /** Speed of the drift up and down, in turns per second. */
    private static final double GLOW_RISE = 0.2;
    /** Speed of the drift from side to side, in turns per second. */
    private static final double GLOW_SWING = 0.11;
    /** Anchor at the middle of an axis. */
    private static final double MIDDLE = 0.5;
    /** Anchor at the bottom edge: an object standing on its point. */
    private static final double BOTTOM = 1.0;
    /** Seed of the places of the cypresses and of the fireflies: the picture is the same at each run. */
    private static final long SEED = 20_261_209L;

    /** The world of the objects. */
    private final World world = new World();
    /** The positions of the objects. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The depths of the objects. */
    private final TraitStorage<Depth> depths = world.register(Depth.TYPE);
    /** The projection. */
    private final Projection projection;
    /** The depth layer that draws the objects. */
    private final DepthLayer layer;
    /** The feed of the layer from the world. */
    private final DepthObjects feed;
    /** The objects: the columns, the joints, the gates, the cypresses, then the fireflies. */
    private final long[] ids = new long[OBJECTS];
    /** The fireflies. */
    private final Glow[] fireflies = new Glow[GLOWS];
    /** Number of objects created. */
    private int count;
    /** Time the fireflies have drifted, in seconds. */
    private double time;

    /**
     * Creates the walk, its first objects just ahead of a walker at depth {@code 0}.
     *
     * @param art The images of the demo.
     * @param projection The projection of the demo.
     */
    Colonnade(Art art, Projection projection)
    {
        super();

        this.projection = projection;
        layer = new DepthLayer(projection, OBJECTS);
        layer.setLayer(OBJECTS_LAYER);
        layer.setDepthCue(FOG_START, FOG_END, FOG_TINT, 0.0);
        feed = new DepthObjects(world, transformables, depths, layer);
        world.reseed(SEED);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new DepthCaptureSystem(world, depths), DepthCaptureSystem.SLOT);
        createStones(new Sprite(art.get(Art.PILLAR)), new Sprite(art.get(Art.SLAB)), new Sprite(art.get(Art.ARCH)));
        createTrees(new Sprite(art.get(Art.TREE)));
        createGlows(new Sprite(art.get(Art.GLOW)));
        world.flush();
    }

    /**
     * Creates the columns, the joints of the paving and the gates.
     *
     * @param pillar The sprite of a column.
     * @param slab The sprite of a joint.
     * @param arch The sprite of a gate.
     */
    private void createStones(Sprite pillar, Sprite slab, Sprite arch)
    {
        for (int i = 0; i < PILLARS; i++)
        {
            final double side = i % 2 == 0 ? -1.0 : 1.0;
            final int pair = i / 2;
            create(pillar, side * HALF_WIDTH, 0.0, (pair + 1) * PILLAR_SPACING, BOTTOM);
        }
        for (int i = 0; i < SLABS; i++)
        {
            create(slab, 0.0, 0.0, SLAB_FIRST + i * SLAB_SPACING, MIDDLE);
        }
        for (int i = 0; i < ARCHES; i++)
        {
            create(arch, 0.0, 0.0, ARCH_FIRST + i * ARCH_SPACING, BOTTOM);
        }
    }

    /**
     * Creates the cypresses, outside the columns, each with its size.
     *
     * @param tree The sprite of a cypress.
     */
    private void createTrees(Sprite tree)
    {
        final RandomSource random = world.getRandomSource();
        for (int i = 0; i < TREES; i++)
        {
            final double side = i % 2 == 0 ? -1.0 : 1.0;
            final double x = side * (TREE_NEAR + random.nextDouble() * TREE_BAND);
            final int handle = create(tree, x, 0.0, random.nextDouble() * LENGTH, BOTTOM);
            final double size = TREE_SMALL + random.nextDouble() * TREE_RANGE;
            layer.setScale(handle, size, size);
        }
    }

    /**
     * Creates the fireflies, between the columns.
     *
     * @param glow The sprite of a firefly.
     */
    private void createGlows(Sprite glow)
    {
        final RandomSource random = world.getRandomSource();
        for (int i = 0; i < GLOWS; i++)
        {
            final double x = (random.nextDouble() * 2.0 - 1.0) * GLOW_REACH;
            final double y = GLOW_LOW + random.nextDouble() * GLOW_RANGE;
            fireflies[i] = new Glow(x, y, random.nextDouble());
            create(glow, driftX(fireflies[i]), driftY(fireflies[i]), random.nextDouble() * LENGTH, MIDDLE);
        }
    }

    /**
     * Returns where a firefly is across the walk at the current time.
     *
     * @param glow The firefly.
     * @return The horizontal position, in meters.
     */
    private double driftX(Glow glow)
    {
        return glow.x + GLOW_DRIFT * Wave.at(time * GLOW_SWING + glow.phase * 2.0);
    }

    /**
     * Returns the height of a firefly at the current time.
     *
     * @param glow The firefly.
     * @return The height, in meters.
     */
    private double driftY(Glow glow)
    {
        return glow.y + GLOW_DRIFT * Wave.at(time * GLOW_RISE + glow.phase);
    }

    /**
     * Requests an object of the world and attaches it to the feed, before the flush that makes it alive.
     *
     * @param sprite The sprite that draws it.
     * @param x The horizontal position, in meters.
     * @param y The height, in meters.
     * @param z The depth, in meters.
     * @param anchorY The vertical anchor: the fraction of the height of the picture its position is at.
     * @return The handle of the object in the depth layer.
     */
    private int create(Sprite sprite, double x, double y, double z, double anchorY)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        final Depth depth = depths.add(id);
        depth.setZ(z);
        depth.setPreviousZ(z);
        depth.setAnchor(MIDDLE, anchorY);
        ids[count] = id;
        count++;
        return feed.attach(id, sprite);
    }

    /**
     * Advances the walk by one step: the world keeps the place of each object at the start of the step, the fireflies
     * drift, and the objects the walker has passed go back ahead of it.
     *
     * @param stepSeconds The step, in seconds.
     * @param cameraZ The depth of the walker at the end of the step, in meters.
     */
    void update(double stepSeconds, double cameraZ)
    {
        world.update(stepSeconds);
        time += stepSeconds;
        final int first = OBJECTS - GLOWS;
        for (int i = 0; i < GLOWS; i++)
        {
            transformables.get(ids[first + i]).setPosition(driftX(fireflies[i]), driftY(fireflies[i]));
        }
        final double limit = cameraZ + projection.getNear();
        for (int i = 0; i < OBJECTS; i++)
        {
            final Depth depth = depths.get(ids[i]);
            if (depth.getZ() < limit)
            {
                final double z = depth.getZ() + LENGTH;
                depth.setZ(z);
                depth.setPreviousZ(z);
            }
        }
    }

    /**
     * Draws the objects for the camera of the projection, from the farthest to the nearest.
     *
     * @param commands The render commands of the frame.
     * @param alpha The interpolation factor.
     */
    void render(CommandBuffer commands, double alpha)
    {
        feed.update(alpha);
        layer.render(commands);
    }

    /**
     * Returns the depth of an object.
     *
     * @param index The rank of the object, from {@code 0} to {@link #OBJECTS} excluded: the columns, the joints, the
     *            gates, the cypresses, then the fireflies.
     * @return The depth at the end of the last step, in meters.
     */
    double getDepth(int index)
    {
        return depths.get(ids[index]).getZ();
    }

    /**
     * Returns the handle of an object in the depth layer.
     *
     * @param index The rank of the object, as for {@link #getDepth(int)}.
     * @return The handle.
     */
    int getHandle(int index)
    {
        return feed.getHandle(ids[index]);
    }

    /**
     * Returns the depth layer of the objects.
     *
     * @return The depth layer.
     */
    DepthLayer getLayer()
    {
        return layer;
    }

    /**
     * A firefly, drifting around its rest.
     *
     * @param x The rest position across the walk, in meters.
     * @param y The rest height, in meters.
     * @param phase The phase of the drift, in turns.
     */
    private record Glow(double x, double y, double phase)
    {
        // Values only.
    }
}
