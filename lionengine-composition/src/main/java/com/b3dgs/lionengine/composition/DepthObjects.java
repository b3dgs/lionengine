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
package com.b3dgs.lionengine.composition;

import java.util.Arrays;

import com.b3dgs.lionengine.ecs.ObjectListener;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.DepthLayer;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The feed of a depth layer from a world: each attached object of the world is drawn by its sprite in the layer, at
 * the place its {@link Transformable} and its {@link Depth} give (REQ-DEPTH-004, ADR-0031, ADR-0250, ADR-0254).
 *
 * <p>
 * {@code traits} does not depend on {@code graphics}: this class joins them. {@link #attach(long, Sprite)} gives an
 * object its sprite in the layer and {@link #detach(long)} takes it out. Each frame, {@link #update(double)} writes
 * into the layer the place of every attached object, interpolated between the start and the end of the last step:
 * the X and the Y of its {@link Transformable} (the center of the object, in meters, X to the right, Y up), the Z of
 * its {@link Depth} (in meters, away from the viewer) and the anchor of its {@link Depth}. The layer then draws them
 * with everything else it holds: the game sorts and scales nothing.
 * </p>
 *
 * <pre>{@code
 * DepthObjects objects = new DepthObjects(world, transformables, depths, scene);
 * objects.attach(asteroid, asteroidSprite);              // an object ID of the world and the sprite that draws it
 *
 * // each frame, in the render phase:
 * projection.setCamera(0.0, 1.5, cameraZ);
 * objects.update(alpha);                                 // interpolated places; dead objects leave the layer
 * scene.render(commands);
 * }</pre>
 *
 * <p>
 * <b>Life of an attached object.</b> An object may be attached as soon as it is created, before the flush that makes
 * it alive and gives it its traits: it stays hidden until the first update that finds it alive with a
 * {@link Transformable} and a {@link Depth}, and is drawn from that frame. It leaves the layer and the feed by itself
 * at the first update that finds it no longer alive, or, once it was drawn, without one of the two traits: a game
 * removes an object from its world and does nothing else. This holds for an object that lived between two updates
 * only, or that was removed before the flush that created it: from the first object attached before its flush, the
 * feed listens to its world (an {@link ObjectListener}) to know the objects that become alive, until
 * {@link #clear()}. An ID that names no object of the world when it is attached (that of a removed object) is the one
 * case left to the game: nothing ever tells it apart from a waiting object, so it stays attached and hidden until
 * {@link #detach(long)} or {@link #clear()}.
 * </p>
 *
 * <p>
 * <b>Handles.</b> An attached object is an object of the layer, with a handle ({@link #attach(long, Sprite)} returns
 * it, {@link #getHandle(long)} gives it again), through which the game sets what the feed does not write: the scale,
 * the tint and the alpha of the object ({@link DepthLayer#setScale(int, double, double)} and the like), and its
 * visibility once it is drawn. The feed writes the position and the anchor at each update, and the visibility twice:
 * hidden when attached, shown at the first frame it is drawn. A handle is good as long as its object is attached:
 * once the object left, the layer gives the handle to the next object added, so a game asks for it again
 * ({@link #isAttached(long)}, {@link #getHandle(long)}) instead of keeping it from one frame to the next. The handle
 * belongs to the feed: the game takes the object out with {@link #detach(long)}, never with
 * {@link DepthLayer#remove(int)}, and calls {@link #clear()} before {@link DepthLayer#clear()}. A game that did
 * otherwise gets the {@code IllegalArgumentException} of the layer from the call that meets the handle the layer no
 * longer knows; the feed has taken the object out of its own count before it calls the layer, so that
 * {@link #detach(long)} or {@link #clear()} leave it sound, ready for other objects. The layer may hold other
 * objects, added by the game itself: the feed leaves them alone.
 * </p>
 *
 * <p>
 * Room for as many objects as the layer holds is allocated at the creation; the feed doubles it when more objects are
 * attached, the only allocation after the creation with the registration of its listener (at the first object
 * attached before its flush, again after a {@link #clear()}) and its removal by {@link #clear()}:
 * {@link #update(double)} allocates nothing. A plain object with no resource of its own, which needs no closing; the
 * sprites and their images are the game's. Runtime thread only: {@link #update(double)} in the render phase, before
 * {@link DepthLayer#render(com.b3dgs.lionengine.render.CommandBuffer)}; the other methods at any time, also from a
 * system or from a listener of the world.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthObjects
{
    /** State of an attached object that was never alive: hidden, waiting for its flush. */
    private static final byte PENDING = 0;
    /** State of an attached object that was alive, not yet found with its two traits: hidden. */
    private static final byte ALIVE = 1;
    /** State of an attached object found alive with its two traits: drawn. */
    private static final byte DRAWN = 2;
    /** State of an object that is gone: it leaves at the end of the update. */
    private static final byte GONE = 3;
    /** Growth factor of the capacity. */
    private static final int GROWTH = 2;

    /** The world of the objects. */
    private final World world;
    /** The positions of the objects. */
    private final TraitStorage<Transformable> transformables;
    /** The depths of the objects. */
    private final TraitStorage<Depth> depths;
    /** The layer that draws the objects. */
    private final DepthLayer layer;
    /**
     * Listener of the world, registered from the first object attached before its flush until the clearing: an
     * attached object that waited for its flush is known as alive from then on, so that the first update that finds
     * it no longer alive takes it out.
     */
    private final ObjectListener arrivals = new ObjectListener()
    {
        @Override
        public void onCreated(long objectId)
        {
            if (waiting > 0)
            {
                final int rank = Arrays.binarySearch(ids, 0, count, objectId);
                if (rank >= 0 && states[rank] == PENDING)
                {
                    states[rank] = ALIVE;
                    waiting--;
                }
            }
        }
    };
    /** IDs of the attached objects, in increasing order. */
    private long[] ids;
    /** Handles of the attached objects in the layer, by rank. */
    private int[] handles;
    /** States of the attached objects, by rank. */
    private byte[] states;
    /** Number of attached objects. */
    private int count;
    /** Number of attached objects that were never alive, waiting for their flush. */
    private int waiting;
    /** Whether the listener is registered in the world. */
    private boolean listening;

    /**
     * Creates the feed of a layer from a world, with no object attached.
     *
     * @param world The world of the objects.
     * @param transformables The storage of {@link Transformable#TYPE} registered in the world.
     * @param depths The storage of {@link Depth#TYPE} registered in the world.
     * @param layer The depth layer that draws the objects.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public DepthObjects(World world,
                        TraitStorage<Transformable> transformables,
                        TraitStorage<Depth> depths,
                        DepthLayer layer)
    {
        super();

        this.world = notNull(world, "World");
        this.transformables = notNull(transformables, "Transformable storage");
        this.depths = notNull(depths, "Depth storage");
        this.layer = notNull(layer, "Depth layer");
        final int capacity = layer.getCapacity();
        ids = new long[capacity];
        handles = new int[capacity];
        states = new byte[capacity];
    }

    /**
     * Gives an object its sprite in the layer. The object is hidden until the first {@link #update(double)} that finds
     * it alive with a {@link Transformable} and a {@link Depth}, then drawn. Attaching an object that is already
     * attached changes its sprite and nothing else.
     *
     * @param objectId The ID of an object of the world, alive or created and waiting for its flush.
     * @param sprite The sprite that draws the object, read at each rendering of the layer.
     * @return The handle of the object in the layer, for its scale, its tint, its alpha and its visibility; good as
     *         long as the object is attached.
     * @throws IllegalArgumentException If the ID is not positive (no object has such an ID) or the sprite is
     *             {@code null}; nothing is changed.
     */
    public int attach(long objectId, Sprite sprite)
    {
        if (objectId <= World.NO_OBJECT)
        {
            throw new IllegalArgumentException("Not an object ID: " + objectId);
        }
        notNull(sprite, "Sprite");
        final int found = Arrays.binarySearch(ids, 0, count, objectId);
        final int handle;
        if (found >= 0)
        {
            handle = handles[found];
            layer.setSprite(handle, sprite);
        }
        else
        {
            handle = layer.add(sprite, 0.0, 0.0, 0.0);
            layer.setVisible(handle, false);
            insert(-found - 1, objectId, handle);
            if (world.isAlive(objectId))
            {
                states[-found - 1] = ALIVE;
            }
            else
            {
                await();
            }
        }
        return handle;
    }

    /**
     * Takes an object out of the layer. An object that is not attached, or that already left because it was removed
     * from the world, changes nothing.
     *
     * @param objectId The ID of the object, any value.
     * @throws IllegalArgumentException If the game removed the handle of the object from the layer itself: the
     *             object is detached all the same.
     */
    public void detach(long objectId)
    {
        final int rank = Arrays.binarySearch(ids, 0, count, objectId);
        if (rank >= 0)
        {
            final int handle = handles[rank];
            if (states[rank] == PENDING)
            {
                waiting--;
            }
            final int after = count - rank - 1;
            System.arraycopy(ids, rank + 1, ids, rank, after);
            System.arraycopy(handles, rank + 1, handles, rank, after);
            System.arraycopy(states, rank + 1, states, rank, after);
            count--;
            layer.remove(handle);
        }
    }

    /**
     * Tells whether an object is attached: given a sprite, and neither detached nor gone from the world at an update
     * since.
     *
     * @param objectId The ID of the object, any value.
     * @return {@code true} if the object is attached, drawn or still hidden.
     */
    public boolean isAttached(long objectId)
    {
        return Arrays.binarySearch(ids, 0, count, objectId) >= 0;
    }

    /**
     * Returns the handle of an attached object in the layer.
     *
     * @param objectId The ID of an attached object.
     * @return The handle {@link #attach(long, Sprite)} returned for it.
     * @throws IllegalArgumentException If the object is not attached.
     */
    public int getHandle(long objectId)
    {
        final int rank = Arrays.binarySearch(ids, 0, count, objectId);
        if (rank < 0)
        {
            throw new IllegalArgumentException("Object not attached: " + objectId);
        }
        return handles[rank];
    }

    /**
     * Returns the number of attached objects.
     *
     * @return The number of attached objects, drawn or still hidden.
     */
    public int size()
    {
        return count;
    }

    /**
     * Takes every attached object out of the layer, and stops listening to the world. The objects the game added to
     * the layer itself stay. A feed that is dropped while its world goes on is cleared first, so that the world keeps
     * nothing of it.
     *
     * @throws IllegalArgumentException If the game removed the handle of an attached object from the layer itself, or
     *             cleared the layer first: the feed is empty and listens no longer all the same, and every handle the
     *             layer still knew is removed from it.
     */
    public void clear()
    {
        final int attached = count;
        count = 0;
        waiting = 0;
        if (listening)
        {
            listening = false;
            world.removeObjectListener(arrivals);
        }
        release(0, attached);
    }

    /**
     * Writes the place of every attached object into the layer: for each one that is alive with a
     * {@link Transformable} and a {@link Depth}, the position {@code previous + (current - previous) * alpha} on the
     * three axes and the anchor of its {@link Depth}; such an object found for the first time is shown. An object that
     * is no longer alive, or that was drawn and has lost one of the two traits, leaves the layer and the feed.
     * Allocates nothing.
     *
     * @param alpha The interpolation factor of the frame, from {@code 0} (the start of the last step) to {@code 1}
     *            (its end).
     * @throws IllegalArgumentException If {@code alpha} is outside {@code [0, 1]}: nothing is changed. If the position
     *             of an object is not finite, or if the game removed its handle from the layer itself: the layer
     *             refuses it, and the objects after it in the order of their IDs are neither written nor taken out in
     *             that call; the objects found gone before it have left the feed and the layer.
     */
    public void update(double alpha)
    {
        if (Double.isNaN(alpha) || alpha < 0.0 || alpha > 1.0)
        {
            throw new IllegalArgumentException("Alpha outside [0, 1]: " + alpha);
        }
        int gone = 0;
        try
        {
            for (int rank = 0; rank < count; rank++)
            {
                if (world.isAlive(ids[rank]))
                {
                    place(rank, alpha);
                }
                else if (states[rank] != PENDING)
                {
                    states[rank] = GONE;
                }
                if (states[rank] == GONE)
                {
                    gone++;
                }
            }
        }
        finally
        {
            if (gone > 0)
            {
                compact();
            }
        }
    }

    /**
     * Places an alive object: written into the layer when it has its two traits; gone when it was drawn and has lost
     * one; otherwise still hidden, and known as alive.
     *
     * @param rank The rank of the object.
     * @param alpha The interpolation factor.
     */
    private void place(int rank, double alpha)
    {
        final long objectId = ids[rank];
        if (transformables.has(objectId) && depths.has(objectId))
        {
            write(rank, objectId, alpha);
        }
        else if (states[rank] == DRAWN)
        {
            states[rank] = GONE;
        }
        else
        {
            states[rank] = ALIVE;
        }
    }

    /**
     * Writes the interpolated place and the anchor of an object into the layer, and shows it if it was hidden.
     *
     * @param rank The rank of the object.
     * @param objectId The ID of the object, alive with its two traits.
     * @param alpha The interpolation factor.
     */
    private void write(int rank, long objectId, double alpha)
    {
        final Transformable transformable = transformables.get(objectId);
        final Depth depth = depths.get(objectId);
        final int handle = handles[rank];
        final double previousX = transformable.getPreviousX();
        final double previousY = transformable.getPreviousY();
        final double previousZ = depth.getPreviousZ();
        layer.setPosition(handle,
                          previousX + (transformable.getX() - previousX) * alpha,
                          previousY + (transformable.getY() - previousY) * alpha,
                          previousZ + (depth.getZ() - previousZ) * alpha);
        layer.setAnchor(handle, depth.getAnchorX(), depth.getAnchorY());
        if (states[rank] != DRAWN)
        {
            states[rank] = DRAWN;
            layer.setVisible(handle, true);
        }
    }

    /**
     * Counts one more attached object that waits for its flush, and starts listening to the world for the first one:
     * the listener then stays, since registering it for each object would allocate at each one.
     */
    private void await()
    {
        if (!listening)
        {
            listening = true;
            world.addObjectListener(arrivals);
        }
        waiting++;
    }

    /**
     * Removes the objects that are gone from the feed, keeping the order of the others, then from the layer: the feed
     * is sound before the layer is called, whatever the layer answers. The handles of the objects that are gone are
     * gathered after those kept, each kept object taking the place of one that is gone.
     */
    private void compact()
    {
        int kept = 0;
        for (int rank = 0; rank < count; rank++)
        {
            if (states[rank] != GONE)
            {
                final int gone = handles[kept];
                ids[kept] = ids[rank];
                handles[kept] = handles[rank];
                states[kept] = states[rank];
                handles[rank] = gone;
                kept++;
            }
        }
        final int end = count;
        count = kept;
        release(kept, end);
    }

    /**
     * Removes from the layer the handles of objects that already left the feed: each one, whatever the layer answers
     * for the others.
     *
     * @param from The rank of the first handle.
     * @param to The rank after the last handle.
     * @throws IllegalArgumentException The first refusal of the layer (a handle the game removed from it), with the
     *             others suppressed, once every handle was given to it.
     */
    private void release(int from, int to)
    {
        IllegalArgumentException refused = null;
        for (int rank = from; rank < to; rank++)
        {
            try
            {
                layer.remove(handles[rank]);
            }
            catch (final IllegalArgumentException exception)
            {
                if (refused == null)
                {
                    refused = exception;
                }
                else
                {
                    refused.addSuppressed(exception);
                }
            }
        }
        if (refused != null)
        {
            throw refused;
        }
    }

    /**
     * Inserts an object at its rank, as never found alive, growing the feed when it is full.
     *
     * @param rank The rank that keeps the IDs in increasing order.
     * @param objectId The ID of the object.
     * @param handle The handle of the object in the layer.
     */
    private void insert(int rank, long objectId, int handle)
    {
        if (count == ids.length)
        {
            final int capacity = ids.length * GROWTH;
            ids = Arrays.copyOf(ids, capacity);
            handles = Arrays.copyOf(handles, capacity);
            states = Arrays.copyOf(states, capacity);
        }
        final int after = count - rank;
        System.arraycopy(ids, rank, ids, rank + 1, after);
        System.arraycopy(handles, rank, handles, rank + 1, after);
        System.arraycopy(states, rank, states, rank + 1, after);
        ids[rank] = objectId;
        handles[rank] = handle;
        states[rank] = PENDING;
        count++;
    }

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param <T> The type of the argument.
     * @param argument The argument.
     * @param name The name of the argument in the message.
     * @return The argument.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    private static <T> T notNull(T argument, String name)
    {
        if (argument == null)
        {
            throw new IllegalArgumentException(name + " is null");
        }
        return argument;
    }
}
