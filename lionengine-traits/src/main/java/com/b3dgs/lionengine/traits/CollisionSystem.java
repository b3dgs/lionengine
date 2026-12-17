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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BroadPhase;
import com.b3dgs.lionengine.physics.MarkQuery;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SlopeQuery;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Standard system {@code Collision}: pushes the objects out of the solid tiles, then finds the objects whose shapes
 * overlap and reports the pairs that start and stop overlapping, and casts rays against them (REQ-STD-005,
 * REQ-STD-008, REQ-STD-010, REQ-STD-011, REQ-MAP-008, REQ-MAP-009, REQ-STD-012, REQ-STD-014, REQ-STD-015,
 * REQ-STD-018, ADR-0011, ADR-0021, ADR-0028, ADR-0030, ADR-0034, ADR-0082, ADR-0083, ADR-0132, ADR-0136, ADR-0210,
 * ADR-0263).
 *
 * <p>
 * Tiles (ADR-0083): a system created with the storages of {@link Movable} and {@link Jumpable} pushes objects out of
 * the solid shapes of its {@link ShapeQuery} (the solid tiles of a map, given at construction or by
 * {@link #setShapeQuery(ShapeQuery)}; none by default), first at each step, before the object detection, so the pairs
 * are those of the pushed positions. The pushed objects are the non-trigger ones having a {@link Transformable}, a
 * {@link Collidable} and a {@link Movable} and none of the excluded trait types ({@link #getTileQuery()}): triggers are
 * never pushed out, and an object without {@link Movable} is not pushed. Every pushed object collides with the tiles,
 * whatever its layer and mask. For each one, its displacement of the step being measured from its previous position
 * (captured by {@link TransformCaptureSystem} at the step start):
 * </p>
 * <ol>
 * <li>X pass: its box at {@code (x, previousY)}; moving right, it is put at the left of the leftmost overlapping shape,
 * moving left at the right of the rightmost one;</li>
 * <li>Y pass: its box at the resolved X and {@code y}; moving down, it is put on the highest overlapping shape, moving
 * up under the lowest one;</li>
 * <li>an axis without displacement has no pass; a velocity component pointing into a shape that stopped the object is
 * set to {@code 0};</li>
 * <li>the {@link Jumpable} of the object, if it has one, is grounded if and only if the Y pass pushed it up (a contact
 * below); with no shape, platform, side or slope query, the flags are not written;</li>
 * <li>each pass that stopped the object reports the side and the shape to the {@link TileContactListener}s
 * ({@link #addTileContactListener(TileContactListener)}, ADR-0136), synchronously.</li>
 * </ol>
 *
 * <p>
 * One-way platforms (REQ-MAP-009, ADR-0132): the system also takes a second {@link ShapeQuery}, of the platforms
 * ({@link #setPlatformQuery(ShapeQuery)}, none by default; for a tile map, {@code map::queryPlatforms}). In the Y pass
 * of an object moving down, a platform overlapping its box counts as a solid shape when its top is at or under the
 * bottom of the box at the previous position: the object lands on it, is grounded and stands on it while gravity pulls
 * it. Otherwise a platform is passable: on X, moving up, and for an object already lower than its top, so an object
 * jumps through it from below, walks through it from the sides and lands on it from above.
 * </p>
 *
 * <p>
 * Slopes (REQ-STD-018, ADR-0229 decision 3, ADR-0263): the system also takes a {@link SlopeQuery} of floor slopes
 * ({@link #setSlopeQuery(SlopeQuery)}, none by default; for a tile map, {@code map::querySlopes}). An object meets a
 * slope by its point, the middle of the bottom of its box, at an X inside the box of the slope, edges included, and
 * only from above: its point at the vertical reference must be at or above the surface at its end X, less {@code k}
 * times its horizontal move of the step and {@code 1e-6} m, where the steepness {@code k} of the slope is the absolute
 * rise over the run of its line, {@code 1} at least (REQ-STD-023, ADR-0423: a slope of 45 degrees or gentler has the
 * allowances of one of 45 degrees, a steeper one, up to a rise of 3 for 1, those multiplied by its steepness). A slope
 * has a floor where its line is in its box or above it ({@code Slope.hasFloor}): a steep slope may end inside its
 * cell. A slope never stops an object on X and never from below: it walks through its high end from the side and
 * jumps through it from under it. In the Y pass, among the slopes its box at the end position overlaps:
 * </p>
 * <ol>
 * <li>landing and climbing: an object whose point ends under such a surface is put on it, moving down or up (a path
 * shallower than the slope meets it from above), its downward velocity set to {@code 0}, grounded, the contact below
 * reported with the box of the slope;</li>
 * <li>descending: an object grounded at the previous step (the flag of its {@link Jumpable}) and not moving up whose
 * point ends over such a surface by at most {@code k} times half the width of its box plus its horizontal move, plus
 * {@code 1e-6} m, is
 * put on it too, its box stopped on the way by a solid shape, an object or a platform; an object without
 * {@link Jumpable} only lands;</li>
 * <li>the object ends on the highest of its floors: the solid tops, the platform tops and the surface;</li>
 * <li>stepping: in the X pass, an object grounded at the previous step whose point stood on a slope (within
 * {@code 1e-6} m) is not stopped by a solid shape whose top is at most {@code k} times half the width of its box plus
 * its horizontal move, plus {@code 1e-6} m, above its bottom there, {@code k} of the slope it stood on: it steps onto
 * it in the Y pass, as at the top of a slope.</li>
 * </ol>
 *
 * <p>
 * A grounded object without vertical displacement has a Y pass when slopes are set, so it climbs and descends them
 * without gravity. A pushable pushed on X follows the slope under its point at its new X by the same rules; solid and
 * platform objects are never moved by a slope. A swept object not grounded at the previous step also casts its point
 * along its path against the surfaces, met from above only (at most one slope contact, a contact below); a swept object
 * then ends on the slopes by the Y pass of its end position, grounded at the previous step if it was or if its sweep
 * met a floor.
 * </p>
 *
 * <p>
 * Sided cells (REQ-MAP-021, REQ-STD-023, ADR-0423): the system also takes a {@link SideQuery} of the cells solid on
 * some of their sides only ({@link #setSideQuery(SideQuery)}, none by default; for a tile map, {@code
 * map::querySides}). A sided cell blocks a mover crossing one of its solid sides from outside, its box beyond that side
 * at its previous position (within {@code 1e-6} m), and nothing else: a {@link TileSides#LEFT} side stops a mover
 * moving right in the X pass at the left of the cell, a {@link TileSides#RIGHT} side one moving left, a
 * {@link TileSides#BOTTOM} side one moving up in the Y pass under the cell, and a {@link TileSides#TOP} side is a floor
 * by the rule of the platforms. The velocity into the side is set to {@code 0} and the contact reported with the box of
 * the cell. A mover already inside a cell is not pushed by a side it was not beyond; a swept mover meets a cell only by
 * one of its solid sides. The movers meet the sides; solid and platform objects are never moved by them.
 * </p>
 *
 * <p>
 * Marks (REQ-MAP-023, ADR-0423): the system keeps a {@link MarkQuery} of the marks of the cells ({@link
 * #setMarkQuery(MarkQuery)}, none by default; for a tile map, its {@code TileMarks}) for the {@link GroundProbe}; the
 * marks change no collision.
 * </p>
 *
 * <p>
 * A pushed box ends exactly touching the shape, never overlapping it. Since boxes that only touch do not overlap, a
 * resting object is grounded at each step only while something moves it down into the floor, such as a {@link Gravity};
 * an object resting without displacement is not grounded. The X pass at the previous Y keeps an object walking on a
 * floor of several tiles from catching on their seams, and a falling object reaching the corner of a wall lands on it.
 * The tile contacts go to the {@link TileContactListener}s (ADR-0136). The displacement per step of an object that is
 * not swept must stay under half of the smallest box, the object's and the tile's (for a tile of 1 m, 0.5 m per step,
 * 30 m/s at a step of 1/60 s), or the object can pass through a tile or be pushed out on the wrong side.
 * </p>
 *
 * <p>
 * Swept objects ({@link Collidable#setSwept(boolean)}, ADR-0210): a swept object whose box at its previous position
 * overlaps no solid shape is not resolved by the two passes but moved along its path: its box is swept from its
 * previous position along its displacement against the solid shapes and, moving down, the platforms met from above; at
 * the first contact it is put touching the shape, its velocity component into it is set to {@code 0}, the contact is
 * reported like a pass (a contact below grounds it; at a corner, the contact below or above), and the rest of its
 * displacement on the other axis is swept again, so it slides along a floor or a wall; at most two contacts per step.
 * A swept object overlapping a solid shape at its previous position is resolved by the two passes.
 * </p>
 *
 * <p>
 * Objects: for the objects having a {@link Transformable} and a {@link Collidable} and none of the excluded trait
 * types, after the push-out:
 * </p>
 * <ol>
 * <li>builds the box of each object, centered on {@code (x + offsetX, y + offsetY)} with the size of its
 * {@link Collidable} (the bounding box of a circle), and finds the overlapping boxes with a uniform-grid
 * {@link BroadPhase} of the cell size of the system (one per world, {@link BroadPhase#DEFAULT_CELL_SIZE} by default);
 * boxes that only touch by an edge or a corner do not overlap ({@link Box#overlaps(Box)});</li>
 * <li>keeps the pairs whose layers and masks accept each other: each mask includes the other's layer; and whose
 * shapes overlap exactly, a pair with a circle by the strict test of {@link com.b3dgs.lionengine.physics.Circle}
 * (circles that only touch do not overlap; ADR-0210);</li>
 * <li>sorts them by {@code (objectA, objectB)}, {@code objectA < objectB}: the pairs of the step, read by
 * {@link #getPairCount()}, {@link #getObjectA(int)} and {@link #getObjectB(int)};</li>
 * <li>compares them with the pairs of its previous step and reports to its {@link CollisionListener}s every pair that
 * stopped overlapping ({@link CollisionListener#onExit(long, long)}), then every pair that started
 * ({@link CollisionListener#onEnter(long, long)}), each in ascending order. A pair whose object left the query since
 * the previous step (removed, or its {@link Collidable} or {@link Transformable} removed, or an excluded trait added)
 * is an exit.</li>
 * </ol>
 *
 * <p>
 * Solid and platform objects ({@link Collidable#setRole(CollisionRole)}, REQ-STD-016, ADR-0210): in a system created
 * with the tile storages, the non-trigger objects of role {@link CollisionRole#SOLID} or {@link CollisionRole#PLATFORM}
 * block the movers (the non-trigger objects of role {@link CollisionRole#NONE} of the push-out query) whose layers and
 * masks accept them, and are never moved by the collision. First in the push-out, each moving one, in ascending ID,
 * carries its riders (the movers that stood on it at the previous positions) and pushes the movers in its way; then
 * each mover, in ascending ID, is resolved by the passes above against the solid tiles and the solid objects at their
 * end positions, and lands on the platform objects by the one-way rule; a mover pushed or carried during the step that
 * still overlaps a solid tile or a solid object is crushed. The contacts with the objects and the crushes go to the
 * {@link SolidContactListener}s ({@link #addSolidContactListener(SolidContactListener)}). A carried or pushed mover
 * keeps its velocity.
 * </p>
 *
 * <p>
 * Bodies of another system (REQ-DYN-005, ADR-0257): the bodies of the {@link SolidBodies} set by
 * {@link #setSolidBodies(SolidBodies)} (none by default), such as the rigid bodies of the optional module
 * {@code dynamics}, are solid objects of the push-out at the boxes they give for the step. A mover of role
 * {@link CollisionRole#NONE}, not swept, that the X pass puts against one tells it its velocity before the stop; it
 * keeps that velocity if the body gives way, and loses its component into the body otherwise. A body meets a mover by
 * its real shape, a polygon by its outline turned with it rather than by its bounding box, and by the side it comes
 * from (ADR-0307): it blocks a move of the mover only if it was beyond the side the move goes toward at the start of
 * the step, and a mover that starts the step inside it is left there, neither pushed, carried, blocked nor crushed by
 * it, until it is out of it.
 * </p>
 *
 * <p>
 * Pushable objects (REQ-STD-017, ADR-0210): the non-trigger objects of role {@link CollisionRole#PUSHABLE} of the
 * push-out query are movers too (carried, pushed and crushed by the solid and platform objects), resolved before the
 * other movers, in ascending ID, against the solid tiles, the solid objects, the platforms and the other pushables;
 * then they block the other movers like solid objects at their current positions. A mover of role {@link
 * CollisionRole#NONE} walking into one on X (beyond its side at the previous position) first pushes it against its box,
 * the pushable stopped by the solid tiles, the solid objects, the other pushables and the other non-trigger movers of
 * role {@link CollisionRole#NONE} its box would overlap (ADR-0220; no chain), and keeps its velocity unless the
 * pushable stops it; it stands on it and bumps under it on Y. The velocity of a pushed pushable is left as is; a swept
 * mover is stopped by a pushable without pushing it.
 * </p>
 *
 * <p>
 * Otherwise object versus object is detection only (ADR-0030): no object is moved or stopped by another, trigger or
 * not, and every accepted pair is reported, triggers and solid objects included; the game reacts in its listeners or in
 * systems between 4000 and 5000. An object that is not swept and moves more than half of the smallest box per step can
 * pass through another one unseen; the {@link Movable} speed clamp keeps the displacement bounded (ADR-0030, decision
 * 6). A swept object gives the broad phase its path box, the union of its bounding boxes at the previous and the end
 * positions (and, in a step with a swept object, every object does, so that the objects crossing by their relative
 * motion are found), and a pair with it is kept if the shapes overlap at the end of the step or if the swept shape
 * entered the other one during the step: the sweep of its shape from its previous position along its displacement minus
 * the other's displacement meets the other's shape at its previous position, the two not overlapping there (ADR-0210).
 * A shot crossing a target in one step thus reports an enter, then an exit at the next step.
 * </p>
 *
 * <p>
 * Ray cast (ADR-0210): {@link #castRay(double, double, double, double, int, RayHit)} returns the nearest object a ray
 * meets among the objects of the last step, by their shapes at the end of that step (after the push-out), never a
 * trigger, only those whose layer is in the mask of the ray; on a tie, the lower ID. It walks the cells of the broad
 * phase along the ray, nearest first, so its cost grows with the cells crossed, not with the number of objects. A
 * circle is pushed out of the tiles as its bounding box.
 * </p>
 *
 * <p>
 * Units: meters. Determinism: the pushed positions depend only on each object, the shapes and the solid, platform and
 * pushable objects (each mover is resolved alone, after the solids carried and pushed it in ascending ID, the pushables
 * first), the pairs and the events only on the boxes, layers, masks, roles and IDs, never on the iteration order of the
 * query, rendering or a frontend; they are the same on every platform (exact {@code double} comparisons, sort by ID).
 * </p>
 *
 * <p>
 * Slot: {@value #SLOT} (ADR-0034), after {@link MovementSystem} (3000), so the boxes are those of the moved positions,
 * and before {@link LifetimeSystem} (5000); game reactions to collisions run between 4000 and 5000.
 * </p>
 *
 * <p>
 * Preconditions: the storages are the ones {@link World#register(com.b3dgs.lionengine.ecs.TraitType)} returned in the
 * given world; the system is added to that world only, once, with {@link World#addSystem(GameSystem, int)} and
 * {@link #SLOT}; the positions, sizes and offsets are finite. It creates one query (two with the tiles) and one broad
 * phase at construction and allocates nothing per step once its capacities fit the busiest step: they start at the
 * trait capacity of the world for the objects and the pairs and double when a step needs more, and the tile buffer
 * starts empty and grows to {@code max(count, 2 * length)} boxes when a query finds more shapes, a warm-up cost.
 * Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class CollisionSystem implements GameSystem
{
    /** The slot of the system (ADR-0034). */
    public static final int SLOT = 4000;

    /** No object met by a ray. */
    public static final long NO_OBJECT = ObjectRayCaster.NO_OBJECT;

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
    /** The tile push-out, {@code null} without the tile storages. */
    private final TilePushOut pushOut;
    /** The listeners, in registration order, replaced on each change. */
    private CollisionListener[] listeners = NO_LISTENERS;
    /** The marks of the cells, {@code null} for none. */
    private MarkQuery marks;

    /**
     * Creates the system, with the default cell size and without excluded trait type.
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @throws IllegalArgumentException If an argument is {@code null} or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public CollisionSystem(World world,
                           TraitStorage<Transformable> transformables,
                           TraitStorage<Collidable> collidables)
    {
        this(world, transformables, collidables, BroadPhase.DEFAULT_CELL_SIZE, MovementSystem.NO_EXCLUDED);
    }

    /**
     * Creates the system, with the default cell size, skipping the objects that carry any of the excluded trait types
     * (REQ-STD-011), for example network proxies (ADR-0038).
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param excluded The storages of the excluded trait types in the world, possibly none; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, the excluded set contains {@code null},
     *             {@code transformables} or {@code collidables}, or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public CollisionSystem(World world,
                           TraitStorage<Transformable> transformables,
                           TraitStorage<Collidable> collidables,
                           TraitStorage<?>[] excluded)
    {
        this(world, transformables, collidables, BroadPhase.DEFAULT_CELL_SIZE, excluded);
    }

    /**
     * Creates the system with the cell size of its world, skipping the objects that carry any of the excluded trait
     * types (REQ-STD-011).
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param cellSize The cell size of the broad phase, in meters, positive and finite
     *            ({@link BroadPhase#DEFAULT_CELL_SIZE} by default).
     * @param excluded The storages of the excluded trait types in the world, possibly none; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, the cell size is not positive and finite, the
     *             excluded set contains {@code null}, {@code transformables} or {@code collidables}, or a storage
     *             belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public CollisionSystem(World world,
                           TraitStorage<Transformable> transformables,
                           TraitStorage<Collidable> collidables,
                           double cellSize,
                           TraitStorage<?>[] excluded)
    {
        this(world, transformables, collidables, null, null, cellSize, excluded, false);
    }

    /**
     * Creates the system pushing the objects out of the solid shapes of a query, with the default cell size and without
     * excluded trait type (ADR-0083).
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param movables The storage of {@link Movable#TYPE} in the world.
     * @param jumpables The storage of {@link Jumpable#TYPE} in the world, whose grounded flags the push-out writes.
     * @param tiles The solid shapes, for example the solid tiles of a map; {@code null} for none until
     *            {@link #setShapeQuery(ShapeQuery)}.
     * @throws IllegalArgumentException If a storage or the world is {@code null}, or a storage belongs to another
     *             world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public CollisionSystem(World world,
                           TraitStorage<Transformable> transformables,
                           TraitStorage<Collidable> collidables,
                           TraitStorage<Movable> movables,
                           TraitStorage<Jumpable> jumpables,
                           ShapeQuery tiles)
    {
        this(world, transformables, collidables, movables, jumpables, BroadPhase.DEFAULT_CELL_SIZE,
             MovementSystem.NO_EXCLUDED);
        pushOut.setShapeQuery(tiles);
    }

    /**
     * Creates the system pushing the objects out of solid shapes, with the cell size of its world, skipping the
     * objects that carry any of the excluded trait types (REQ-STD-011, ADR-0083); the shapes are set by
     * {@link #setShapeQuery(ShapeQuery)}, none until then.
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param movables The storage of {@link Movable#TYPE} in the world.
     * @param jumpables The storage of {@link Jumpable#TYPE} in the world, whose grounded flags the push-out writes.
     * @param cellSize The cell size of the broad phase, in meters, positive and finite
     *            ({@link BroadPhase#DEFAULT_CELL_SIZE} by default).
     * @param excluded The storages of the excluded trait types in the world, possibly none, applied to the object
     *            detection and to the push-out; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, the cell size is not positive and finite, the
     *             excluded set contains {@code null}, {@code transformables}, {@code collidables} or {@code movables},
     *             or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public CollisionSystem(World world,
                           TraitStorage<Transformable> transformables,
                           TraitStorage<Collidable> collidables,
                           TraitStorage<Movable> movables,
                           TraitStorage<Jumpable> jumpables,
                           double cellSize,
                           TraitStorage<?>[] excluded)
    {
        this(world, transformables, collidables, movables, jumpables, cellSize, excluded, true);
    }

    /**
     * Creates the system.
     *
     * @param world The world the system is added to.
     * @param transformables The storage of {@link Transformable#TYPE} in the world.
     * @param collidables The storage of {@link Collidable#TYPE} in the world.
     * @param movables The storage of {@link Movable#TYPE} in the world, used with the tiles only.
     * @param jumpables The storage of {@link Jumpable#TYPE} in the world, used with the tiles only.
     * @param cellSize The cell size of the broad phase, in meters, positive and finite.
     * @param excluded The storages of the excluded trait types in the world, possibly none; the array is not kept.
     * @param withTiles {@code true} to push the objects out of the solid shapes.
     * @throws IllegalArgumentException If an argument is invalid.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    private CollisionSystem(World world,
                            TraitStorage<Transformable> transformables,
                            TraitStorage<Collidable> collidables,
                            TraitStorage<Movable> movables,
                            TraitStorage<Jumpable> jumpables,
                            double cellSize,
                            TraitStorage<?>[] excluded,
                            boolean withTiles)
    {
        MovementSystem.check(world, transformables, "Transformable");
        if (withTiles)
        {
            MovementSystem.check(world, movables, "Movable");
            MovementSystem.check(world, jumpables, "Jumpable");
        }
        MovementSystem.check(world, collidables, "Collidable");
        MovementSystem.checkExcluded(excluded);
        final int capacity = Math.max(collidables.getCapacity(), 1);
        broadPhase = new BroadPhase(cellSize, capacity);
        colliding = world.createQuery(new TraitStorage<?>[]
        {
            transformables, collidables
        }, excluded);
        this.transformables = transformables.createReader(colliding);
        this.collidables = collidables.createReader(colliding);
        caster = new ObjectRayCaster(broadPhase, capacity);
        shapes = caster.getShapes();
        pairs = new PairList(capacity);
        found = new PairList(capacity);
        if (withTiles)
        {
            pushOut = new TilePushOut(world, transformables, collidables, movables, jumpables, excluded, cellSize);
        }
        else
        {
            pushOut = null;
        }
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
     *         excluded trait; the triggers among them are not pushed.
     * @throws IllegalStateException If the system was created without the tile storages.
     */
    public Query getTileQuery()
    {
        return checkTiles().getQuery();
    }

    /**
     * Returns the solid shapes the objects are pushed out of.
     *
     * @return The shape query, {@code null} for none.
     * @throws IllegalStateException If the system was created without the tile storages.
     */
    public ShapeQuery getShapeQuery()
    {
        return checkTiles().getShapeQuery();
    }

    /**
     * Sets the solid shapes the objects are pushed out of, for example the solid tiles of the map of a new level; used
     * from the next step of the system. One query per world: a game with several maps gives a query of its own that
     * queries each of them.
     *
     * @param tiles The shape query, kept; {@code null} for none (the objects are not pushed and their grounded flags
     *            not written).
     * @throws IllegalStateException If the system was created without the tile storages.
     */
    public void setShapeQuery(ShapeQuery tiles)
    {
        checkTiles().setShapeQuery(tiles);
    }

    /**
     * Returns the one-way platforms the falling objects land on (REQ-MAP-009, ADR-0132).
     *
     * @return The platform query, {@code null} for none.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public ShapeQuery getPlatformQuery()
    {
        return checkTiles().getPlatformQuery();
    }

    /**
     * Sets the one-way platforms the falling objects land on, for example {@code map::queryPlatforms} of the map of a
     * new level (REQ-MAP-009, ADR-0132); used from the next step of the system. A platform holds an object falling onto
     * its top only: it is passable on X, moving up and from under its top.
     *
     * @param platforms The platform query, kept; {@code null} for none.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public void setPlatformQuery(ShapeQuery platforms)
    {
        checkTiles().setPlatformQuery(platforms);
    }

    /**
     * Returns the floor slopes the objects land on, climb and descend (REQ-STD-018, ADR-0263).
     *
     * @return The slope query, {@code null} for none.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public SlopeQuery getSlopeQuery()
    {
        return checkTiles().getSlopeQuery();
    }

    /**
     * Sets the floor slopes the objects land on, climb and descend, for example {@code map::querySlopes} of the map of
     * a new level (REQ-STD-018, ADR-0263); used from the next step of the system. A slope holds an object meeting its
     * surface from above only: it never stops it on X or from below.
     *
     * @param slopes The slope query, kept; {@code null} for none.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public void setSlopeQuery(SlopeQuery slopes)
    {
        checkTiles().setSlopeQuery(slopes);
    }

    /**
     * Returns the cells solid on some of their sides only (REQ-MAP-021, ADR-0423).
     *
     * @return The side query, {@code null} for none.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public SideQuery getSideQuery()
    {
        return checkTiles().getSides().getQuery();
    }

    /**
     * Sets the cells solid on some of their sides only, for example {@code map::querySides} of the map of a new level
     * (REQ-MAP-021, REQ-STD-023, ADR-0423); used from the next step of the system. A sided cell blocks a mover crossing
     * one of its solid sides from outside, and nothing else.
     *
     * @param sides The side query, kept; {@code null} for none.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public void setSideQuery(SideQuery sides)
    {
        checkTiles().getSides().setQuery(sides);
    }

    /**
     * Returns the marks of the cells read by the {@link GroundProbe} (REQ-MAP-023, ADR-0423).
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
     * new level (REQ-MAP-023, ADR-0423); read from the next probe. The marks change no collision.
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
     * @throws IllegalStateException If the system was created without the tile storages.
     */
    public SolidBodies getSolidBodies()
    {
        return checkTiles().getSolidBodies();
    }

    /**
     * Sets the bodies of another system seen as solid objects by the movers from the next step, such as the rigid
     * bodies of a {@code DynamicsSystem} of the optional module {@code dynamics}, which sets itself here when attached
     * (ADR-0257).
     *
     * @param bodies The bodies, kept; {@code null} for none.
     * @throws IllegalStateException If the system was created without the tile storages.
     */
    public void setSolidBodies(SolidBodies bodies)
    {
        checkTiles().setSolidBodies(bodies);
    }

    /**
     * Adds a tile contact listener at the end of the list, told of each side of an object a solid shape or a platform
     * stopped in the push-out (REQ-STD-012, ADR-0136); it receives the contacts from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public void addTileContactListener(TileContactListener listener)
    {
        checkTiles().addListener(listener);
    }

    /**
     * Removes a tile contact listener; it receives no contact from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public void removeTileContactListener(TileContactListener listener)
    {
        checkTiles().removeListener(listener);
    }

    /**
     * Adds a solid contact listener at the end of the list, told of each contact of a mover with a solid or platform
     * object and of each mover crushed (REQ-STD-016, ADR-0210); it receives them from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public void addSolidContactListener(SolidContactListener listener)
    {
        checkTiles().addSolidListener(listener);
    }

    /**
     * Removes a solid contact listener; it receives nothing from the next step.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     * @throws IllegalStateException If the system was created without the tile storages.
     * @since 11.0.0
     */
    public void removeSolidContactListener(SolidContactListener listener)
    {
        checkTiles().removeSolidListener(listener);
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
     * Adds a listener at the end of the list; it receives the events from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    public void addListener(CollisionListener listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Collision listener is null or already registered");
        }
        final CollisionListener[] grown = new CollisionListener[listeners.length + 1];
        System.arraycopy(listeners, 0, grown, 0, listeners.length);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Removes a listener; it receives no event from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    public void removeListener(CollisionListener listener)
    {
        final int index = indexOf(listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Collision listener not registered");
        }
        final CollisionListener[] shrunk = new CollisionListener[listeners.length - 1];
        System.arraycopy(listeners, 0, shrunk, 0, index);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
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
     * @return The ID of the nearest object met, {@link #NO_OBJECT} if none, before the first step included.
     * @throws IllegalArgumentException If a value is not finite or the hit is {@code null}.
     * @since 11.0.0
     */
    public long castRay(double x, double y, double dx, double dy, int mask, RayHit hit)
    {
        return caster.cast(x, y, dx, dy, mask, hit);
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
        if (pushOut != null)
        {
            pushOut.update(colliding, transformables, collidables);
        }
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
     * Returns the tile push-out.
     *
     * @return The push-out.
     * @throws IllegalStateException If the system was created without the tile storages.
     */
    private TilePushOut checkTiles()
    {
        if (pushOut == null)
        {
            throw new IllegalStateException("Collision system created without the tile storages");
        }
        return pushOut;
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

    /**
     * Returns the position of a listener, by identity.
     *
     * @param listener The listener looked for, possibly {@code null}.
     * @return The position, {@code -1} if absent.
     */
    private int indexOf(CollisionListener listener)
    {
        for (int i = 0; i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                return i;
            }
        }
        return -1;
    }
}
