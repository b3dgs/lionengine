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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.SlottedSystem;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BroadPhase;
import com.b3dgs.lionengine.physics.MarkQuery;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.TileShapes;

/**
 * Standard system {@code Collision}: pushes the movers out of the tiles and of the solid objects, then finds the
 * objects whose shapes overlap, reports the pairs that start and stop overlapping, and casts rays against them
 * (REQ-STD-005, REQ-STD-008, REQ-STD-010, REQ-STD-011, REQ-STD-012, REQ-STD-014 to REQ-STD-018, REQ-STD-023,
 * REQ-MAP-008, REQ-MAP-009, REQ-MAP-021, ADR-0030, ADR-0034, ADR-0082, ADR-0083, ADR-0132, ADR-0136, ADR-0210,
 * ADR-0257, ADR-0263, ADR-0424, ADR-0463). The exact rules are those of {@code docs/features/collision.md}.
 *
 * <p>
 * <b>First, the push-out.</b> A mover is an object having a {@link Transformable}, a {@link Collidable} that is not a
 * trigger, a {@link Movable} and none of the excluded trait types. From its displacement of the step, measured from the
 * previous position {@link TransformCaptureSystem} captured, each mover is stopped, one axis after the other (X, then
 * Y), touching:
 * </p>
 * <ul>
 * <li>the tiles given with {@link #setTiles(TileShapes)}, whatever its layer and mask: the solid ones on every side;
 * the one-way platforms only when it falls onto their top; the slopes, from above, which it lands on, climbs and
 * descends; the sided cells by the sides they have. A game with one map gives the map itself;</li>
 * <li>the solid, platform and pushable objects whose layers and masks accept it ({@link CollisionRole}): a moving solid
 * or platform object also carries what stands on it and pushes what is in its way, a pushable one is pushed by the
 * movers that walk into it;</li>
 * <li>the bodies of another system ({@link #setSolidBodies(SolidBodies)}), as solid objects.</li>
 * </ul>
 *
 * <p>
 * The velocity component into what stopped a mover is set to {@code 0}, and its {@link Jumpable}, if it has one, is
 * grounded when something is under it, cleared otherwise. The contacts go to the {@link TileContactListener}s and the
 * {@link SolidContactListener}s. An object at rest without displacement is not grounded: give it a {@link Gravity}. In
 * a world where the type {@link Movable} is not registered, nothing moves and there is no push-out.
 * </p>
 *
 * <p>
 * <b>Then, the pairs.</b> Among the objects having a {@link Transformable} and a {@link Collidable} and none of the
 * excluded trait types, triggers included, a pair is two objects whose masks include the layer of each other and whose
 * shapes, boxes or circles, overlap (shapes that only touch do not). The system reports to its
 * {@link CollisionListener}s every pair that stopped overlapping since the previous step, then every pair that started,
 * each in ascending {@code (objectA, objectB)}; the pairs of the step are read with {@link #getPairCount()},
 * {@link #getObjectA(int)} and {@link #getObjectB(int)}. An object that leaves the query (removed, a trait removed)
 * leaves its pairs. A pair stops nothing by itself: only the roles above do.
 * </p>
 *
 * <p>
 * <b>Speed.</b> An object that moves more than half of the smallest box in a step can pass through a tile or another
 * object: bound it with {@link Movable#setMaxSpeed(double)}, or make it swept
 * ({@link Collidable#setSwept(boolean)}): it is then stopped along its path, and its pairs are those it crossed too.
 * </p>
 *
 * <p>
 * Units: meters, Y up; the positions, sizes and offsets are finite. The results depend only on the traits, the shapes
 * and the IDs, never on the iteration order of the query, rendering or a frontend; they are the same on every platform.
 * </p>
 *
 * <p>
 * Slot: {@value #SLOT} (ADR-0034), after {@link MovementSystem} ({@value MovementSystem#SLOT}) and before
 * {@link LifetimeSystem} ({@value LifetimeSystem#SLOT}); the game reacts in its listeners or in systems between the
 * two. The marks of the cells ({@link #setMarkQuery(MarkQuery)}) are kept for the {@link GroundProbe} and change no
 * collision.
 * </p>
 *
 * <p>
 * Preconditions: the trait types are registered in the given world before the system is created, which reads their
 * storages from it; the system is added to that world only, with {@link World#addSystem(SlottedSystem)}. It allocates
 * nothing per step once its buffers fit the busiest step, a warm-up cost. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class CollisionSystem implements SlottedSystem
{
    /** The slot of the system (ADR-0034). */
    public static final int SLOT = 4000;

    /** The name of the listeners in the messages. */
    private static final String LISTENER = "Collision";
    /** No listener. */
    private static final CollisionListener[] NO_LISTENERS = new CollisionListener[0];

    /** The transformables. */
    private final TraitReader<Transformable> transformables;
    /** The collidables. */
    private final TraitReader<Collidable> collidables;
    /** The colliding objects. */
    private final Query colliding;
    /** The broad phase. */
    private final BroadPhase broadPhase;
    /** The box of the object being added. */
    private final Box box = new Box();
    /** The shapes of the objects of the last step, per broad-phase index, owned by the caster. */
    private final ObjectShapes shapes;
    /** The ray cast of the objects. */
    private final ObjectRayCaster caster;
    /** The pairs of the last step, sorted. */
    private PairList pairs;
    /** The pairs being found. */
    private PairList found;
    /** The push-out. */
    private final TilePushOut pushOut;
    /** The listeners, in registration order, replaced on each change. */
    private CollisionListener[] listeners = NO_LISTENERS;
    /** The tiles, {@code null} for none. */
    private ShapeQuery tiles;
    /** The marks of the cells, {@code null} for none. */
    private MarkQuery marks;

    /**
     * Creates the system, with the default cell size, without tiles and without excluded trait type.
     *
     * @param world The world the system is added to.
     * @throws IllegalArgumentException If the world is {@code null}.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable} and
     *             {@link Collidable}, if called during a flush, or if the world failed.
     */
    public CollisionSystem(World world)
    {
        this(world, Storages.NONE);
    }

    /**
     * Creates the system, with the default cell size and without tiles, skipping the objects that carry any of the
     * excluded trait types (REQ-STD-011), for example network proxies (ADR-0038).
     *
     * @param world The world the system is added to.
     * @param excluded The storages of the excluded trait types in the world, possibly none, for the push-out and the
     *            pairs; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, or the excluded set contains {@code null}, a
     *             storage of another world or one of a type the system uses.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable} and
     *             {@link Collidable}, if called during a flush, or if the world failed.
     */
    public CollisionSystem(World world, TraitStorage<?>[] excluded)
    {
        this(world, BroadPhase.DEFAULT_CELL_SIZE, excluded);
    }

    /**
     * Creates the system without tiles, with the cell size of its world, skipping the objects that carry any of the
     * excluded trait types (REQ-STD-011).
     *
     * @param world The world the system is added to.
     * @param cellSize The cell size of the broad phase, in meters, positive and finite
     *            ({@link BroadPhase#DEFAULT_CELL_SIZE} by default): about the size of the most common objects or more.
     * @param excluded The storages of the excluded trait types in the world, possibly none, for the push-out and the
     *            pairs; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, the cell size is not positive and finite, or the
     *             excluded set contains {@code null}, a storage of another world or one of a type the system uses.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable} and
     *             {@link Collidable}, if called during a flush, or if the world failed.
     */
    public CollisionSystem(World world, double cellSize, TraitStorage<?>[] excluded)
    {
        final TraitStorage<Transformable> transformableStorage = Storages.getRequired(world, Transformable.TYPE);
        final TraitStorage<Collidable> collidableStorage = Storages.getRequired(world, Collidable.TYPE);
        final int capacity = Math.max(collidableStorage.getCapacity(), 1);
        broadPhase = new BroadPhase(cellSize, capacity);
        colliding = world.createQuery(new TraitStorage<?>[]
        {
            transformableStorage, collidableStorage
        }, excluded);
        transformables = transformableStorage.createReader(colliding);
        collidables = collidableStorage.createReader(colliding);
        caster = new ObjectRayCaster(broadPhase, capacity);
        shapes = caster.getShapes();
        pairs = new PairList(capacity);
        found = new PairList(capacity);
        pushOut = new TilePushOut(world, excluded, cellSize);
    }

    /**
     * Returns the colliding objects.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link Collidable} and no excluded trait.
     */
    public Query getQuery()
    {
        return colliding;
    }

    /**
     * Returns the objects pushed out of the solid shapes.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link Collidable}, a {@link Movable} and no
     *         excluded trait; the triggers among them are not pushed. {@code null} if the type {@link Movable} was not
     *         registered in the world when the system was created: nothing moves.
     */
    public Query getTileQuery()
    {
        return pushOut.getQuery();
    }

    /**
     * Returns the tiles the movers collide with.
     *
     * @return The shapes given to {@link #setTiles(TileShapes)} or {@link #setTiles(ShapeQuery)}, {@code null} for
     *         none.
     */
    public ShapeQuery getTiles()
    {
        return tiles;
    }

    /**
     * Sets the tiles the movers collide with, every kind at once: the solid shapes, the one-way platforms, the slopes
     * and the sided cells (REQ-MAP-008, REQ-MAP-009, REQ-MAP-021, REQ-STD-018, ADR-0463), for example the map of a new
     * level; used from the next step of the system. A game with several maps gives shapes of its own that query each of
     * them. The marks of the cells are apart ({@link #setMarkQuery(MarkQuery)}).
     *
     * @param tiles The shapes, kept; {@code null} for none (without tiles nor solid objects, nothing is pushed and the
     *            grounded flags are not written).
     * @throws IllegalStateException If shapes are given and the type {@link Movable} was not registered in the world
     *             when the system was created: no object could collide with them.
     */
    public void setTiles(TileShapes tiles)
    {
        checkMovers(tiles);
        this.tiles = tiles;
        pushOut.setShapeQuery(tiles);
        if (tiles == null)
        {
            clearKinds();
        }
        else
        {
            pushOut.setPlatformQuery(tiles::queryPlatforms);
            pushOut.setSlopeQuery(tiles::querySlopes);
            pushOut.getSides().setQuery(tiles::querySides);
        }
    }

    /**
     * Sets the tiles the movers collide with as solid shapes only, without platforms, slopes nor sided cells: shapes
     * that are no map, such as a list of boxes; used from the next step of the system. Shapes that are a
     * {@link TileShapes} are set whole, as by {@link #setTiles(TileShapes)}.
     *
     * @param tiles The solid shapes, kept; {@code null} for none.
     * @throws IllegalStateException As {@link #setTiles(TileShapes)}.
     */
    public void setTiles(ShapeQuery tiles)
    {
        if (tiles instanceof final TileShapes shapes)
        {
            setTiles(shapes);
        }
        else
        {
            checkMovers(tiles);
            this.tiles = tiles;
            pushOut.setShapeQuery(tiles);
            clearKinds();
        }
    }

    /**
     * Removes the platforms, the slopes and the sided cells.
     */
    private void clearKinds()
    {
        pushOut.setPlatformQuery(null);
        pushOut.setSlopeQuery(null);
        pushOut.getSides().setQuery(null);
    }

    /**
     * Checks that some object can collide with the given tiles.
     *
     * @param given The tiles, {@code null} for none.
     * @throws IllegalStateException If there are tiles and no mover.
     */
    private void checkMovers(ShapeQuery given)
    {
        if (given != null && pushOut.getQuery() == null)
        {
            throw new IllegalStateException("Movable not registered in the world when the collision system was created:"
                                            + " nothing to push out of the tiles");
        }
    }

    /**
     * Returns the push-out, for the {@link GroundProbe}, which reads its queries.
     *
     * @return The push-out.
     */
    TilePushOut getPushOut()
    {
        return pushOut;
    }

    /**
     * Returns the marks of the cells read by the {@link GroundProbe} (REQ-MAP-023, ADR-0424).
     *
     * @return The mark query, {@code null} for none.
     * @since 11.0.0
     */
    public MarkQuery getMarkQuery()
    {
        return marks;
    }

    /**
     * Sets the marks of the cells read by the {@link GroundProbe}, for example the {@code TileMarks} of the map of a
     * new level (REQ-MAP-023, ADR-0424); read from the next probe. The marks change no collision.
     *
     * @param marks The mark query, kept; {@code null} for none.
     * @since 11.0.0
     */
    public void setMarkQuery(MarkQuery marks)
    {
        this.marks = marks;
    }

    /**
     * Returns the bodies of another system seen as solid objects.
     *
     * @return The bodies, {@code null} for none.
     */
    public SolidBodies getSolidBodies()
    {
        return pushOut.getSolidBodies();
    }

    /**
     * Sets the bodies of another system seen as solid objects by the movers from the next step, such as the rigid
     * bodies of a {@code DynamicsSystem} of the optional module {@code dynamics}, which sets itself here when attached
     * (ADR-0257).
     *
     * @param bodies The bodies, kept; {@code null} for none.
     */
    public void setSolidBodies(SolidBodies bodies)
    {
        pushOut.setSolidBodies(bodies);
    }

    /**
     * Adds a tile contact listener at the end of the list, told of each side of an object a solid shape or a platform
     * stopped in the push-out (REQ-STD-012, ADR-0136); it receives the contacts from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     * @since 11.0.0
     */
    public void addTileContactListener(TileContactListener listener)
    {
        pushOut.addListener(listener);
    }

    /**
     * Removes a tile contact listener; it receives no contact from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     * @since 11.0.0
     */
    public void removeTileContactListener(TileContactListener listener)
    {
        pushOut.removeListener(listener);
    }

    /**
     * Adds a solid contact listener at the end of the list, told of each contact of a mover with a solid or platform
     * object and of each mover crushed (REQ-STD-016, ADR-0210); it receives them from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     * @since 11.0.0
     */
    public void addSolidContactListener(SolidContactListener listener)
    {
        pushOut.addSolidListener(listener);
    }

    /**
     * Removes a solid contact listener; it receives nothing from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     * @since 11.0.0
     */
    public void removeSolidContactListener(SolidContactListener listener)
    {
        pushOut.removeSolidListener(listener);
    }

    /**
     * Returns the cell size of the broad phase.
     *
     * @return The cell size, in meters.
     */
    public double getCellSize()
    {
        return broadPhase.getCellSize();
    }

    /**
     * Adds a collision listener at the end of the list, told of the pairs that start and stop overlapping; it receives
     * the events from the next one, also when added by a listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    public void addCollisionListener(CollisionListener listener)
    {
        listeners = ListenerArrays.add(listeners, listener, LISTENER);
    }

    /**
     * Removes a collision listener; it receives no event from the next one, also when removed by a listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    public void removeCollisionListener(CollisionListener listener)
    {
        listeners = ListenerArrays.remove(listeners, listener, LISTENER);
    }

    /**
     * Returns the number of overlapping pairs.
     *
     * @return The pairs found by the last step of the system, {@code 0} before the first one; during the delivery of
     *         its events, the pairs of that step.
     */
    public int getPairCount()
    {
        return pairs.getCount();
    }

    /**
     * Returns the lower object of an overlapping pair.
     *
     * @param pair The pair, in [0, {@link #getPairCount()}), in ascending order of {@code (objectA, objectB)}.
     * @return The lower object ID of the pair, as of the last step of the system.
     * @throws IllegalArgumentException If the pair is outside its range.
     */
    public long getObjectA(int pair)
    {
        checkPair(pair);
        return pairs.getFirst(pair);
    }

    /**
     * Returns the higher object of an overlapping pair.
     *
     * @param pair The pair, in [0, {@link #getPairCount()}), in ascending order of {@code (objectA, objectB)}.
     * @return The higher object ID of the pair, as of the last step of the system.
     * @throws IllegalArgumentException If the pair is outside its range.
     */
    public long getObjectB(int pair)
    {
        checkPair(pair);
        return pairs.getSecond(pair);
    }

    /**
     * Casts a ray against the objects of the last step of the system and finds the nearest one it meets (REQ-STD-015,
     * ADR-0210).
     *
     * <p>
     * The ray covers the points {@code (x + t * dx, y + t * dy)} for {@code t} in [0, 1]. The objects tested are those
     * of the last step, with their shapes at its end (after the push-out): an object moved, removed or changed since
     * is met as it was, so a game casts from a system after slot {@value #SLOT} or between steps. Triggers are never
     * met, and an object only if its layer is in the mask. The hit is that of {@link com.b3dgs.lionengine.physics.Ray}:
     * the fraction of the ray, the contact point and the normal out of the shape; an object strictly containing the
     * origin is met at {@code 0} with a normal of {@code (0, 0)}, and a ray that only grazes a shape does not meet it.
     * On a tie, the lower ID. Allocates nothing once its buffer fits the busiest cast (a warm-up cost). Runtime thread
     * only.
     * </p>
     *
     * @param x The origin horizontal coordinate, in meters, finite.
     * @param y The origin vertical coordinate, in meters, finite.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param mask The layers the ray meets, {@link Collidable#ALL_LAYERS} for every layer.
     * @param hit The hit receiving the nearest contact, unchanged if none.
     * @return The ID of the nearest object met, {@link World#NO_OBJECT} if none, before the first step included.
     * @throws IllegalArgumentException If a value is not finite or the hit is {@code null}.
     * @since 11.0.0
     */
    public long castRay(double x, double y, double dx, double dy, int mask, RayHit hit)
    {
        return caster.cast(x, y, dx, dy, mask, hit);
    }

    @Override
    public int getSlot()
    {
        return SLOT;
    }

    /**
     * Pushes the objects out of the solid shapes, if any, then finds the overlapping pairs and reports the exits, then
     * the enters, to the listeners.
     *
     * @param stepSeconds The constant step, in seconds, positive and finite (ADR-0017); not used, the displacements and
     *            boxes being those of the positions moved before.
     * @throws IllegalArgumentException If the position of a colliding object is not finite.
     */
    @Override
    public void update(double stepSeconds)
    {
        pushOut.update(colliding, transformables, collidables);
        addBoxes();
        final int candidates = broadPhase.findPairs();
        found.clear();
        for (int i = 0; i < candidates; i++)
        {
            final int first = broadPhase.getFirst(i);
            final int second = broadPhase.getSecond(i);
            if (collidables.get(first).accepts(collidables.get(second)) && shapes.overlaps(first, second))
            {
                final long a = shapes.getId(first);
                final long b = shapes.getId(second);
                found.add(Math.min(a, b), Math.max(a, b));
            }
        }
        found.sort();
        final PairList last = pairs;
        pairs = found;
        found = last;
        report(found, pairs, false);
        report(pairs, found, true);
    }

    /**
     * Adds the shape of every colliding object, then its box to the broad phase (its bounding box, or its path box in a
     * step with a swept object), the object of index {@code i} at position {@code i} of the query.
     */
    private void addBoxes()
    {
        broadPhase.clear();
        shapes.clear();
        final int count = colliding.getCount();
        for (int i = 0; i < count; i++)
        {
            shapes.add(colliding.getId(i), transformables.get(i), collidables.get(i));
        }
        for (int i = 0; i < count; i++)
        {
            shapes.getBounds(i, box);
            broadPhase.add(box);
        }
    }

    /**
     * Reports the pairs of a sorted list that are not in another sorted list.
     *
     * @param from The pairs reported if absent from {@code against}.
     * @param against The pairs compared with.
     * @param enter {@code true} to report enters, {@code false} to report exits.
     */
    private void report(PairList from, PairList against, boolean enter)
    {
        final int count = from.getCount();
        final int otherCount = against.getCount();
        int j = 0;
        for (int i = 0; i < count; i++)
        {
            while (j < otherCount && against.compare(j, from, i) < 0)
            {
                j++;
            }
            if (j == otherCount || against.compare(j, from, i) != 0)
            {
                deliver(from.getFirst(i), from.getSecond(i), enter);
            }
        }
    }

    /**
     * Delivers an event to the listeners current at its start.
     *
     * @param objectA The lower ID.
     * @param objectB The higher ID.
     * @param enter {@code true} for an enter, {@code false} for an exit.
     */
    private void deliver(long objectA, long objectB, boolean enter)
    {
        for (final CollisionListener listener : listeners)
        {
            if (enter)
            {
                listener.onEnter(objectA, objectB);
            }
            else
            {
                listener.onExit(objectA, objectB);
            }
        }
    }

    /**
     * Checks a pair position.
     *
     * @param pair The pair.
     * @throws IllegalArgumentException If the pair is outside [0, {@link #getPairCount()}).
     */
    private void checkPair(int pair)
    {
        if (pair < 0 || pair >= pairs.getCount())
        {
            throw new IllegalArgumentException("Pair outside [0, " + pairs.getCount() + "): " + pair);
        }
    }
}
