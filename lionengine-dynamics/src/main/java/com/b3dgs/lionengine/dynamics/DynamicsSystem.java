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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.SlottedSystem;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.BroadPhase;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * System {@code Dynamics}: steps the rigid bodies with gravity, forces, impulses, contacts and joints, puts the still
 * islands to sleep, stops the swept bodies at their time of impact and reports the contacts (REQ-DYN-001, REQ-DYN-002,
 * REQ-DYN-003, REQ-DYN-004, REQ-DET-001, REQ-RT-006, ADR-0016, ADR-0017, ADR-0021, ADR-0082, ADR-0221, ADR-0224,
 * ADR-0227, ADR-0233, ADR-0239).
 *
 * <p>
 * At each step, over the objects having a {@link Transformable} (the center of mass) and a {@link RigidBody} with a
 * shape, in ascending object ID, with the gravity and the values of its {@link DynamicsSettings}:
 * </p>
 * <ol>
 * <li>integrates the velocities of the awake dynamic bodies: gravity times their gravity scale, forces, torques and
 * impulses applied since the previous step (then cleared), damping;</li>
 * <li>broad phase on the bounding boxes, grown by the slop, with a {@link BroadPhase}; the pairs with a dynamic body
 * whose layers and masks accept each other (each mask includes the other one's layer) and that no {@link Joint} keeps
 * from colliding ({@link Joint#isCollideConnected()}); the tiles of the {@link ShapeQuery}
 * ({@link #setTiles(ShapeQuery)}: solid, slopes, platforms and sided cells) overlapping the grown box of a dynamic
 * body, met whatever the layer and mask of the body;</li>
 * <li>narrow phase: the contact manifold of each candidate pair ({@link com.b3dgs.lionengine.physics.ContactManifold}),
 * at most two points, kept as a contact when it has a point, one manifold for each two parts of the bodies made of
 * several shapes; the contacts are in ascending key: the lower ID, its tiles
 * (by center) before its bodies (by ID); a contact is a trigger contact when one of its bodies is a trigger; sleeping
 * bodies take part as the others;</li>
 * <li>waking ({@link RigidBody#isSleeping()}): the dynamic bodies of a contact without a trigger that ended, or that
 * began between bodies already stepped, wake; the islands (dynamic bodies linked by contacts without a trigger and by
 * joints) that have an awake body wake whole, and so does a dynamic body touching, or jointed to, a moving kinematic
 * body; the step solves the contacts without a trigger and the joints that have an awake dynamic body, the others cost
 * no iteration;</li>
 * <li>velocity iterations: in each one, first the joints in creation order, then the contacts in ascending key, by
 * sequential impulses: on the normal (the sum clamped at zero) and the friction (clamped by the combined friction
 * times the normal impulse) of the contacts, warm started from the impulses of the point of the same feature key in
 * the contact of the same key at the previous step, the restitution applying only above the restitution threshold of
 * relative normal speed; on the constraints of the joints, warm started from their impulses of the previous step;</li>
 * <li>for each awake dynamic swept body ({@link RigidBody#isSwept()}), the time of impact of its move against the
 * static and kinematic bodies and the tiles, by conservative advancement: it moves only to its earliest hit
 * (ADR-0233);</li>
 * <li>integrates the positions and the angles of the dynamic and kinematic bodies;</li>
 * <li>position iterations: split position correction of the depth beyond the slop, by the correction factor, then
 * of the whole error of each rigid joint, never changing the velocities;</li>
 * <li>sleeping: each awake dynamic body under the sleep speeds of the settings counts the time it stays so; an island
 * whose bodies all stayed so for the sleep time, touching no moving kinematic body, falls asleep, its velocities set to
 * {@code 0};</li>
 * <li>writes the positions to the {@link Transformable}s and the angles, normalized to {@code [0, 360)} (ADR-0016),
 * and the velocities to the {@link RigidBody}s, and places their shapes; a body that slept the whole step is left
 * as it was;</li>
 * <li>reports the end, then the begin, of the contacts to the {@link RigidContactListener}s.</li>
 * </ol>
 *
 * <p>
 * A static body never moves and keeps its velocities as set; a kinematic body moves by its velocities and pushes the
 * dynamic bodies without being pushed; a body without shape is not stepped (its loads are cleared). The solid tiles
 * have the friction and the restitution of the settings. The system owns the joints it creates
 * ({@link #createDistanceJoint(long, long, double, double, double, double)},
 * {@link #createRevoluteJoint(long, long, double, double)}, {@link #createWeldJoint(long, long, double, double)}):
 * removed by {@link #removeJoint(Joint)}, or at the flush that removes the {@link RigidBody} of one of their bodies,
 * reported to the {@link JointListener}s. Attached to a {@link CollisionSystem}
 * ({@link #attach(CollisionSystem)}), its solid and platform objects are kinematic boxes
 * for the bodies, and the bodies solid objects pushed by its movers (ADR-0257).
 * </p>
 *
 * <p>
 * Units: meters, seconds, kilograms, degrees in the traits (radians inside). Determinism: every order is by object ID
 * and contact key, so the same world and inputs give the same results (REQ-DET-001); no hash order, clock or random
 * source. The sines and the cosines are those of {@link com.b3dgs.lionengine.Angles} and {@link Math#sqrt} rounds
 * exactly, so the results have the same bits on every platform (REQ-DET-003, ADR-0476).
 * </p>
 *
 * <p>
 * Slot: {@value #SLOT}, after {@link MovementSystem} ({@value MovementSystem#SLOT}) and before
 * {@link CollisionSystem} ({@value CollisionSystem#SLOT}); the previous positions are captured by
 * {@link TransformCaptureSystem} at the start of the step, as for every object.
 * </p>
 *
 * <p>
 * Preconditions: the trait types are registered in the given world before the system is created, which reads their
 * storages from it; the system is added to that world only, with {@link World#addSystem(SlottedSystem)}; the positions
 * are finite. It creates one query and registers one {@link com.b3dgs.lionengine.ecs.TraitListener} in the world at
 * construction, which removes the joints of a removed body. Its arrays start at the trait capacity of the world and
 * double when a step has more bodies, pairs, contacts or tiles, a warm-up cost; a step allocates nothing once they fit
 * the busiest step, its events included (REQ-RT-006). Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class DynamicsSystem implements SlottedSystem
{
    /** The slot of the system: after the movement, before the collision (ADR-0221). */
    public static final int SLOT = 3500;

    /** The transformables. */
    private final TraitStorage<Transformable> transformables;
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies;
    /** The stepped objects. */
    private final Query stepped;
    /** The settings. */
    private final DynamicsSettings settings = new DynamicsSettings();
    /** The bodies of the step. */
    private final Bodies state;
    /** The broad and narrow phases. */
    private final NarrowPhase narrowPhase;
    /** The solver. */
    private final ContactSolver solver = new ContactSolver();
    /** The contact events and their listeners. */
    private final ContactEvents events = new ContactEvents();
    /** The time of impact of the swept bodies. */
    private final BodySweep sweep;
    /** The joints. */
    private final Joints joints;
    /** The ray cast of the bodies. */
    private final BodyRayCaster caster;
    /** The contacts of the step. */
    private ContactSet contacts;
    /** The contacts of the previous step. */
    private ContactSet previous;
    /** The solid tiles, {@code null} for none. */
    private ShapeQuery tiles;
    /** The contacts solved by the last step. */
    private int solved;
    /** The world. */
    private final World world;
    /** The coupling with a collision system, {@code null} until attached. */
    private Coupling coupling;

    /**
     * Creates the system, with the default cell size of the broad phase and without excluded trait type.
     *
     * @param world The world the system is added to.
     * @throws IllegalArgumentException If the world is {@code null}.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable} and
     *             {@link RigidBody}, if called during a flush, or if the world failed.
     */
    public DynamicsSystem(World world)
    {
        this(world, Bodies.NO_EXCLUDED);
    }

    /**
     * Creates the system, with the default cell size of the broad phase, skipping the objects that carry any of the
     * excluded trait types (REQ-STD-011, ADR-0463), for example network proxies (ADR-0038).
     *
     * @param world The world the system is added to.
     * @param excluded The storages of the excluded trait types in the world, possibly none; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, or the excluded set contains {@code null}, a
     *             storage of another world or one of a type the system needs.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable} and
     *             {@link RigidBody}, if called during a flush, or if the world failed.
     */
    public DynamicsSystem(World world, TraitStorage<?>[] excluded)
    {
        this(world, BroadPhase.DEFAULT_CELL_SIZE, excluded);
    }

    /**
     * Creates the system with the cell size of its world, skipping the objects that carry any of the excluded trait
     * types (REQ-STD-011, ADR-0463).
     *
     * @param world The world the system is added to.
     * @param cellSize The cell size of the broad phase, in meters, positive and finite
     *            ({@link BroadPhase#DEFAULT_CELL_SIZE} by default).
     * @param excluded The storages of the excluded trait types in the world, possibly none; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, the cell size is not positive and finite, or the
     *             excluded set contains {@code null}, a storage of another world or one of a type the system needs.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable} and
     *             {@link RigidBody}, if called during a flush, or if the world failed.
     */
    public DynamicsSystem(World world, double cellSize, TraitStorage<?>[] excluded)
    {
        Checks.notNull(world, "World");
        this.world = world;
        transformables = world.getStorage(Transformable.TYPE);
        bodies = world.getStorage(RigidBody.TYPE);
        stepped = Bodies.createQuery(world, transformables, bodies, excluded);
        final int capacity = Math.max(1, bodies.getCapacity());
        narrowPhase = new NarrowPhase(cellSize, capacity);
        sweep = new BodySweep(capacity);
        state = new Bodies(capacity);
        caster = BodyRayCaster.create(state);
        contacts = new ContactSet(capacity);
        previous = new ContactSet(capacity);
        joints = Joints.create(world, transformables, bodies);
    }

    /**
     * Returns the settings, read at each step.
     *
     * @return The settings, owned by the system: a change applies from the next step.
     */
    public DynamicsSettings getSettings()
    {
        return settings;
    }

    /**
     * Returns the tiles that hold the bodies.
     *
     * @return The shapes given to {@link #setTiles(ShapeQuery)}, {@code null} for none.
     */
    public ShapeQuery getTiles()
    {
        return tiles;
    }

    /**
     * Sets the tiles that hold the dynamic bodies from the next step, whatever the layer and mask of the bodies
     * (REQ-DYN-007, ADR-0591). The solid shapes are static boxes. When the shapes are
     * {@link com.b3dgs.lionengine.physics.TileShapes}, a tile map as it is for example, the others hold the bodies too:
     * <ul>
     * <li>a slope is solid under its surface, met from every side;</li>
     * <li>a platform holds a body that was whole above its top at the start of the step, and lets the others pass;</li>
     * <li>a cell solid on some of its sides holds a body by a solid side it was whole beyond at the start of the
     * step.</li>
     * </ul>
     * The side of a slope that the next tile hides stops nothing: a body slides over the seam. To hold the bodies by
     * the solid tiles only, give the query of the map, {@code map::query}.
     *
     * @param tiles The shapes, for example a tile map; {@code null} for none.
     */
    public void setTiles(ShapeQuery tiles)
    {
        this.tiles = tiles;
    }

    /**
     * Returns the stepped objects.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link RigidBody} and no excluded trait.
     */
    public Query getQuery()
    {
        return stepped;
    }

    /**
     * Attaches the system to the collision system of its world, so that the rigid bodies and the
     * kinematic collision coexist (REQ-DYN-005, ADR-0221, ADR-0257). From the next step:
     * <ul>
     * <li>the objects of the collision query whose {@link Collidable} is of role
     * {@link com.b3dgs.lionengine.traits.CollisionRole#SOLID} or
     * {@link com.b3dgs.lionengine.traits.CollisionRole#PLATFORM}, not a trigger, of positive size, and that have no
     * {@link RigidBody} are kinematic boxes for the bodies: angle {@code 0}, the size of their collidable box, their
     * layer and mask, the friction and restitution of the solid tiles, moving from their previous position to their
     * current one over the step; a platform object is one-way, met only by a body above it at the start of the step
     * (ADR-0132); their contacts go to the {@link RigidContactListener}s with the ID of the object;</li>
     * <li>the bodies that are not triggers, whose object is not already a solid, platform or pushable object of the
     * collision, are solid objects for its movers at their outlines at the end of the step, a circle at its bounding
     * box ({@link CollisionSystem#setSolidBodies(com.b3dgs.lionengine.traits.SolidBodies)}): the movers stand on them,
     * are carried, pushed, stopped and crushed by them (ADR-0210, ADR-0307);</li>
     * <li>a mover of role {@link com.b3dgs.lionengine.traits.CollisionRole#NONE}, not swept, walking into a dynamic
     * body applies to it, at the contact, the impulse that brings the speed of its point of contact along the push to
     * the speed of the mover, at most the push force of the settings times the step ({@link
     * DynamicsSettings#setPushForce(double)}), applied at the start of the next step; the mover keeps its velocity if
     * the body gives way (its point of contact moving away from it along the push faster than the sleep speed of the
     * settings, {@link DynamicsSettings#setSleep(double, double, double)}) and is stopped otherwise, as by a static or
     * kinematic body;</li>
     * <li>an object having a {@link RigidBody}, a {@link Collidable} and a {@link Movable} is refused at the flush with
     * {@link IllegalStateException} (the world is undefined afterwards, ADR-0030), as is one already in the world when
     * attaching.</li>
     * </ul>
     *
     * <p>
     * The collision system runs after this one ({@value CollisionSystem#SLOT}), so its movers see the bodies where this
     * step put them; a game that does not attach the systems pays none of this.
     * </p>
     *
     * @param collision The collision system of the world.
     * @throws IllegalArgumentException If the collision system is {@code null}.
     * @throws IllegalStateException If the system is already attached, if the world has not registered the types of
     *             {@link Collidable} and {@link Movable}, or if an object of the world has a {@link RigidBody}, a
     *             {@link Collidable} and a {@link Movable}; nothing is attached.
     * @since 11.0.0
     */
    public void attach(CollisionSystem collision)
    {
        Checks.notNull(collision, "Collision system");
        if (coupling != null)
        {
            throw new IllegalStateException("Dynamics system already attached");
        }
        final Coupling created = Coupling.create(collision,
                                                 stepped,
                                                 transformables,
                                                 bodies,
                                                 world.getStorage(Collidable.TYPE),
                                                 world.getStorage(Movable.TYPE),
                                                 settings);
        collision.setSolidBodies(created);
        world.addTraitListener(created);
        coupling = created;
    }

    /**
     * Casts a ray against the bodies of the last step of the system and finds the nearest one it meets: the line of
     * sight, or the shot, that {@link CollisionSystem#castRay(double, double, double, double, int, RayHit)} gives for
     * the objects having a {@link Collidable} (ADR-0476).
     *
     * <p>
     * The ray covers the points {@code (x + t * dx, y + t * dy)} for {@code t} in [0, 1]. The bodies are met where the
     * last step left them, by their real shape, a circle, a turned box or a polygon: one moved or turned since is met
     * as it was, and one added, given another shape or removed since is not met. Triggers are never met, and a body
     * only if its layer is in the mask; its own mask is not read. The hit is that of {@link
     * com.b3dgs.lionengine.physics.Ray}: the fraction of the ray, the contact point and the normal out of the shape; a
     * body strictly containing the origin is met at {@code 0} with a normal of {@code (0, 0)}, and a ray that only
     * grazes a shape does not meet it. On a tie, the lower ID.
     * </p>
     *
     * <p>
     * Neither the solid tiles nor the objects of an attached collision system are met: a game that needs them casts the
     * same ray by {@link com.b3dgs.lionengine.physics.RayCaster} and by the collision system, and keeps the lowest
     * fraction. The time of a cast grows with the number of bodies. Allocates nothing once its arrays fit the bodies (a
     * warm-up cost). Runtime thread only.
     * </p>
     *
     * @param x The origin horizontal coordinate, in meters, finite.
     * @param y The origin vertical coordinate, in meters, finite.
     * @param dx The displacement horizontal component, in meters, finite.
     * @param dy The displacement vertical component, in meters, finite.
     * @param mask The layers the ray meets, {@link Collidable#ALL_LAYERS} for every layer.
     * @param hit The hit receiving the nearest contact, unchanged if none.
     * @return The ID of the nearest body met, {@link World#NO_OBJECT} if none, before the first step included.
     * @throws IllegalArgumentException If a value is not finite or the hit is {@code null}.
     * @since 11.0.0
     */
    public long castRay(double x, double y, double dx, double dy, int mask, RayHit hit)
    {
        return caster.cast(x, y, dx, dy, mask, hit);
    }

    /**
     * Adds a contact listener at the end of the list; it receives the events from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    public void addContactListener(RigidContactListener listener)
    {
        events.add(listener);
    }

    /**
     * Removes a contact listener; it receives no event from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    public void removeContactListener(RigidContactListener listener)
    {
        events.remove(listener);
    }

    /**
     * Creates a distance joint between two bodies, of the length between its anchors, rigid; it acts from the next
     * step and wakes both bodies.
     *
     * @param objectA The first object, alive, with a {@link Transformable} and a {@link RigidBody}.
     * @param objectB The second object, alive, with a {@link Transformable} and a {@link RigidBody}, not {@code A}.
     * @param anchorAX The anchor on {@code A}, horizontal, in world meters at the current pose of {@code A}.
     * @param anchorAY The anchor on {@code A}, vertical, in world meters.
     * @param anchorBX The anchor on {@code B}, horizontal, in world meters at the current pose of {@code B}.
     * @param anchorBY The anchor on {@code B}, vertical, in world meters.
     * @return The joint, owned by the system.
     * @throws IllegalArgumentException If the objects are the same, stale or without one of the traits, an anchor is
     *             not finite, or the anchors are at the same point.
     * @throws IllegalStateException If an object is pending, waiting for the flush.
     */
    public DistanceJoint createDistanceJoint(long objectA,
                                             long objectB,
                                             double anchorAX,
                                             double anchorAY,
                                             double anchorBX,
                                             double anchorBY)
    {
        return joints.createDistance(objectA, objectB, anchorAX, anchorAY, anchorBX, anchorBY);
    }

    /**
     * Creates a revolute joint between two bodies at a point, without limits nor motor; it acts from the next step and
     * wakes both bodies.
     *
     * @param objectA The first object, alive, with a {@link Transformable} and a {@link RigidBody}.
     * @param objectB The second object, alive, with a {@link Transformable} and a {@link RigidBody}, not {@code A}.
     * @param anchorX The shared anchor, horizontal, in world meters at the current poses of the bodies.
     * @param anchorY The shared anchor, vertical, in world meters.
     * @return The joint, owned by the system.
     * @throws IllegalArgumentException If the objects are the same, stale or without one of the traits, or the anchor
     *             is not finite.
     * @throws IllegalStateException If an object is pending, waiting for the flush.
     */
    public RevoluteJoint createRevoluteJoint(long objectA, long objectB, double anchorX, double anchorY)
    {
        return joints.createRevolute(objectA, objectB, anchorX, anchorY);
    }

    /**
     * Creates a weld joint between two bodies at a point, keeping their relative position and angle; it acts from the
     * next step and wakes both bodies.
     *
     * @param objectA The first object, alive, with a {@link Transformable} and a {@link RigidBody}.
     * @param objectB The second object, alive, with a {@link Transformable} and a {@link RigidBody}, not {@code A}.
     * @param anchorX The anchor, horizontal, in world meters at the current poses of the bodies.
     * @param anchorY The anchor, vertical, in world meters.
     * @return The joint, owned by the system.
     * @throws IllegalArgumentException If the objects are the same, stale or without one of the traits, or the anchor
     *             is not finite.
     * @throws IllegalStateException If an object is pending, waiting for the flush.
     */
    public WeldJoint createWeldJoint(long objectA, long objectB, double anchorX, double anchorY)
    {
        return joints.createWeld(objectA, objectB, anchorX, anchorY);
    }

    /**
     * Removes a joint, from the next step, and wakes its bodies; not reported to the {@link JointListener}s.
     *
     * @param joint The joint, created by this system and not removed yet.
     * @throws IllegalArgumentException If the joint is {@code null}, of another system or already removed.
     */
    public void removeJoint(Joint joint)
    {
        joints.remove(joint);
    }

    /**
     * Adds a joint listener at the end of the list; it receives the joints removed with their bodies from the next
     * one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    public void addJointListener(JointListener listener)
    {
        joints.addListener(listener);
    }

    /**
     * Removes a joint listener; it receives no event from the next one.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    public void removeJointListener(JointListener listener)
    {
        joints.removeListener(listener);
    }

    /**
     * Returns the number of joints.
     *
     * @return The joints not removed.
     */
    int getJointCount()
    {
        return joints.getCount();
    }

    /**
     * Returns the number of contacts the last step solved.
     *
     * @return The contacts solved, those without a trigger and with an awake dynamic body.
     */
    int getSolvedCount()
    {
        return solved;
    }

    @Override
    public int getSlot()
    {
        return SLOT;
    }

    /**
     * Steps the rigid bodies.
     *
     * @param stepSeconds The constant step, in seconds, positive and finite (ADR-0017).
     */
    @Override
    public void update(double stepSeconds)
    {
        state.gather(stepped, transformables, bodies, prepareProxies(stepSeconds));
        joints.bind(state);
        state.integrateVelocities(settings, stepSeconds);
        state.place();
        if (coupling != null)
        {
            coupling.begin(state);
        }
        final ContactSet swap = previous;
        previous = contacts;
        contacts = swap;
        narrowPhase.find(state, tiles, settings, previous, joints, contacts, stepSeconds);
        events.wake(state, previous, contacts);
        Islands.link(state, contacts, joints, settings);
        solved = ContactSolver.prepare(state, contacts, previous, settings, stepSeconds);
        joints.prepare(state, stepSeconds);
        for (int i = 0; i < settings.getVelocityIterations(); i++)
        {
            joints.solveVelocities(state);
            solver.solveVelocities(state, contacts);
        }
        sweep.sweep(state, narrowPhase.getBroadPhase(), tiles, joints, settings, stepSeconds);
        state.integratePositions(stepSeconds);
        for (int i = 0; i < settings.getPositionIterations(); i++)
        {
            solver.solvePositions(state, contacts, settings);
            joints.solvePositions(state);
        }
        Islands.sleep(state, contacts, joints, settings, stepSeconds);
        state.writeBack();
        caster.invalidate();
        if (coupling != null)
        {
            coupling.end();
        }
        joints.store(state);
        events.dispatch(state, previous, contacts);
    }

    /**
     * Collects the solid and platform objects of the attached collision system for the step.
     *
     * @param stepSeconds The step, in seconds.
     * @return The kinematic boxes of the objects, {@code null} if the system is not attached.
     */
    private SolidProxies prepareProxies(double stepSeconds)
    {
        if (coupling == null)
        {
            return null;
        }
        coupling.prepare(stepSeconds);
        return coupling.getProxies();
    }
}
