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

import com.b3dgs.lionengine.ecs.TraitListener;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The joints of a {@link DynamicsSystem}, in creation order: their creation, removal and listeners, the pairs of bodies
 * they keep from colliding, and their part in each step (REQ-DYN-004, ADR-0221, ADR-0239).
 *
 * <p>
 * Created with {@link #create(World, TraitStorage, TraitStorage)}, which registers it as a {@link TraitListener} of the
 * world: the removal of a {@link RigidBody}, of its object too, removes the joints of that body at the flush and
 * reports them to the {@link JointListener}s. At each step, {@link #bind(Bodies)} finds the index of the bodies of
 * each joint and the pairs that do not collide; {@link #prepare(Bodies, double)} marks the solved joints and warm
 * starts them; {@link #solveVelocities(Bodies)} and {@link #solvePositions(Bodies)} run one iteration of each;
 * {@link #store(Bodies)} keeps the values read by the game. The arrays grow when a joint is created, never in a step.
 * </p>
 */
final class Joints implements TraitListener
{
    /** No listener. */
    private static final JointListener[] NO_LISTENERS = new JointListener[0];
    /** Initial capacity. */
    private static final int CAPACITY = 8;
    /** Shift of the first index in a packed pair. */
    private static final int SHIFT = 32;
    /** Name of an anchor coordinate. */
    private static final String ANCHOR = "Anchor";

    /** The world. */
    private final World world;
    /** The transformables. */
    private final TraitStorage<Transformable> transformables;
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies;
    /** The anchors and reference angle of the joint being created. */
    private final double[] frame = new double[Joint.FRAME];
    /** The joints, in creation order. */
    private Joint[] created = new Joint[CAPACITY];
    /** Number of joints. */
    private int count;
    /** The packed pairs of body indices that do not collide, sorted. */
    private long[] unlinked = new long[CAPACITY];
    /** Number of pairs that do not collide. */
    private int unlinkedCount;
    /** The listeners, replaced at each change. */
    private JointListener[] listeners = NO_LISTENERS;

    /**
     * Creates the joints.
     *
     * @param world The world.
     * @param transformables The transformables.
     * @param bodies The rigid bodies.
     */
    private Joints(World world, TraitStorage<Transformable> transformables, TraitStorage<RigidBody> bodies)
    {
        super();
        this.world = world;
        this.transformables = transformables;
        this.bodies = bodies;
    }

    /**
     * Creates the joints of a system and registers them as a trait listener of its world.
     *
     * @param world The world.
     * @param transformables The transformables.
     * @param bodies The rigid bodies.
     * @return The joints.
     */
    static Joints create(World world, TraitStorage<Transformable> transformables, TraitStorage<RigidBody> bodies)
    {
        final Joints joints = new Joints(world, transformables, bodies);
        world.addTraitListener(joints);
        return joints;
    }

    /**
     * Creates a distance joint of the length between its anchors.
     *
     * @param objectA The first object.
     * @param objectB The second object.
     * @param anchorAX The anchor on {@code A}, horizontal, in world meters.
     * @param anchorAY The anchor on {@code A}, vertical, in world meters.
     * @param anchorBX The anchor on {@code B}, horizontal, in world meters.
     * @param anchorBY The anchor on {@code B}, vertical, in world meters.
     * @return The joint.
     */
    DistanceJoint createDistance(long objectA,
                                 long objectB,
                                 double anchorAX,
                                 double anchorAY,
                                 double anchorBX,
                                 double anchorBY)
    {
        frame(objectA, objectB, anchorAX, anchorAY, anchorBX, anchorBY);
        final double dx = anchorBX - anchorAX;
        final double dy = anchorBY - anchorAY;
        final double length = Math.sqrt(dx * dx + dy * dy);
        if (length <= 0.0)
        {
            throw new IllegalArgumentException("Anchors of a distance joint at the same point");
        }
        final DistanceJoint joint = new DistanceJoint(this, objectA, objectB, frame, length);
        add(joint);
        return joint;
    }

    /**
     * Creates a revolute joint.
     *
     * @param objectA The first object.
     * @param objectB The second object.
     * @param anchorX The anchor, horizontal, in world meters.
     * @param anchorY The anchor, vertical, in world meters.
     * @return The joint.
     */
    RevoluteJoint createRevolute(long objectA, long objectB, double anchorX, double anchorY)
    {
        frame(objectA, objectB, anchorX, anchorY, anchorX, anchorY);
        final RevoluteJoint joint = new RevoluteJoint(this, objectA, objectB, frame);
        add(joint);
        return joint;
    }

    /**
     * Creates a weld joint.
     *
     * @param objectA The first object.
     * @param objectB The second object.
     * @param anchorX The anchor, horizontal, in world meters.
     * @param anchorY The anchor, vertical, in world meters.
     * @return The joint.
     */
    WeldJoint createWeld(long objectA, long objectB, double anchorX, double anchorY)
    {
        frame(objectA, objectB, anchorX, anchorY, anchorX, anchorY);
        final WeldJoint joint = new WeldJoint(this, objectA, objectB, frame);
        add(joint);
        return joint;
    }

    /**
     * Removes a joint and wakes its bodies.
     *
     * @param joint The joint.
     * @throws IllegalArgumentException If the joint is {@code null}, of another system or already removed.
     */
    void remove(Joint joint)
    {
        if (joint == null || joint.getOwner() != this || joint.isRemoved())
        {
            throw new IllegalArgumentException("Joint is null, of another system or already removed");
        }
        removeAt(indexOf(joint));
        joint.markRemoved();
        wakeBody(joint.getObjectA());
        wakeBody(joint.getObjectB());
    }

    /**
     * Adds a listener at the end of the list.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void addListener(JointListener listener)
    {
        if (listener == null || indexOf(listener) >= 0)
        {
            throw new IllegalArgumentException("Joint listener is null or already registered");
        }
        final JointListener[] grown = new JointListener[listeners.length + 1];
        System.arraycopy(listeners, 0, grown, 0, listeners.length);
        grown[listeners.length] = listener;
        listeners = grown;
    }

    /**
     * Removes a listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void removeListener(JointListener listener)
    {
        final int index = indexOf(listener);
        if (index < 0)
        {
            throw new IllegalArgumentException("Joint listener not registered");
        }
        final JointListener[] shrunk = new JointListener[listeners.length - 1];
        System.arraycopy(listeners, 0, shrunk, 0, index);
        System.arraycopy(listeners, index + 1, shrunk, index, shrunk.length - index);
        listeners = shrunk;
    }

    /**
     * Returns the number of joints.
     *
     * @return The joints not removed.
     */
    int getCount()
    {
        return count;
    }

    /**
     * Returns a joint.
     *
     * @param index The joint, in creation order, in {@code [0, getCount())}.
     * @return The joint.
     */
    Joint get(int index)
    {
        return created[index];
    }

    /**
     * Wakes the bodies of a joint.
     *
     * @param joint The joint.
     */
    void wake(Joint joint)
    {
        wakeBody(joint.getObjectA());
        wakeBody(joint.getObjectB());
    }

    /**
     * Finds the index of the bodies of each joint in the step, and the pairs of bodies kept from colliding.
     *
     * @param state The bodies of the step, gathered.
     */
    void bind(Bodies state)
    {
        unlinkedCount = 0;
        for (int j = 0; j < count; j++)
        {
            final Joint joint = created[j];
            joint.indexA = state.indexOf(joint.getObjectA());
            joint.indexB = state.indexOf(joint.getObjectB());
            joint.solved = false;
            if (joint.isBound() && !joint.isCollideConnected())
            {
                unlinked[unlinkedCount] = pack(joint.indexA, joint.indexB);
                unlinkedCount++;
            }
        }
        NarrowPhase.sort(unlinked, unlinkedCount);
    }

    /**
     * Tells whether a joint keeps two bodies of the step from colliding.
     *
     * @param first The index of a body.
     * @param second The index of the other body.
     * @return {@code true} if a joint without collision links them.
     */
    boolean excludes(int first, int second)
    {
        final long key = pack(first, second);
        int low = 0;
        int high = unlinkedCount - 1;
        boolean found = false;
        while (!found && low <= high)
        {
            final int middle = (low + high) >>> 1;
            final long value = unlinked[middle];
            found = value == key;
            if (value < key)
            {
                low = middle + 1;
            }
            else
            {
                high = middle - 1;
            }
        }
        return found;
    }

    /**
     * Marks the joints the step solves (both bodies stepped, one an awake dynamic body) and warm starts them.
     *
     * @param state The bodies, their islands woken.
     * @param step The step, in seconds.
     */
    void prepare(Bodies state, double step)
    {
        for (int j = 0; j < count; j++)
        {
            final Joint joint = created[j];
            final boolean awake = joint.isBound()
                                  && (isAwakeDynamic(state, joint.indexA) || isAwakeDynamic(state, joint.indexB));
            joint.solved = awake;
            if (joint.solved)
            {
                joint.prepare(state, step);
            }
        }
    }

    /**
     * Runs one velocity iteration of the solved joints, in creation order.
     *
     * @param state The bodies.
     */
    void solveVelocities(Bodies state)
    {
        for (int j = 0; j < count; j++)
        {
            if (created[j].solved)
            {
                created[j].solveVelocity(state);
            }
        }
    }

    /**
     * Runs one position iteration of the solved joints, in creation order.
     *
     * @param state The bodies.
     */
    void solvePositions(Bodies state)
    {
        for (int j = 0; j < count; j++)
        {
            if (created[j].solved)
            {
                created[j].solvePosition(state);
            }
        }
    }

    /**
     * Keeps the values of the solved joints a game reads.
     *
     * @param state The bodies, written back.
     */
    void store(Bodies state)
    {
        for (int j = 0; j < count; j++)
        {
            if (created[j].solved)
            {
                created[j].store(state);
            }
        }
    }

    /**
     * Removes the joints of a body whose {@link RigidBody} is removed, and reports them.
     *
     * @param objectId The object.
     * @param traitTypeId The trait type ID.
     */
    @Override
    public void onTraitRemoved(long objectId, int traitTypeId)
    {
        if (traitTypeId == bodies.getTypeId())
        {
            int j = 0;
            while (j < count)
            {
                final Joint joint = created[j];
                if (joint.getObjectA() == objectId || joint.getObjectB() == objectId)
                {
                    removeAt(j);
                    joint.markRemoved();
                    wakeBody(joint.getObjectA() == objectId ? joint.getObjectB() : joint.getObjectA());
                    deliver(joint, objectId);
                    j = 0;
                }
                else
                {
                    j++;
                }
            }
        }
    }

    /**
     * Writes the anchors of a new joint in the frame of each body, and the reference angle, into {@link #frame}.
     *
     * @param objectA The first object.
     * @param objectB The second object.
     * @param anchorAX The anchor on {@code A}, horizontal, in world meters.
     * @param anchorAY The anchor on {@code A}, vertical, in world meters.
     * @param anchorBX The anchor on {@code B}, horizontal, in world meters.
     * @param anchorBY The anchor on {@code B}, vertical, in world meters.
     * @throws IllegalArgumentException If the objects are the same, stale, without {@link Transformable} or
     *             {@link RigidBody}, or an anchor is not finite.
     * @throws IllegalStateException If an object is pending, waiting for the flush.
     */
    private void frame(long objectA, long objectB, double anchorAX, double anchorAY, double anchorBX, double anchorBY)
    {
        Checks.finite(anchorAX, ANCHOR);
        Checks.finite(anchorAY, ANCHOR);
        Checks.finite(anchorBX, ANCHOR);
        Checks.finite(anchorBY, ANCHOR);
        if (objectA == objectB)
        {
            throw new IllegalArgumentException("Joint of a body with itself: " + objectA);
        }
        final double angleA = local(objectA, anchorAX, anchorAY, Joint.ANCHOR_AX);
        final double angleB = local(objectB, anchorBX, anchorBY, Joint.ANCHOR_BX);
        frame[Joint.REFERENCE_ANGLE] = angleB - angleA;
    }

    /**
     * Writes a world point in the frame of a body into {@link #frame}.
     *
     * @param id The object.
     * @param x The point horizontal coordinate, in world meters.
     * @param y The point vertical coordinate, in world meters.
     * @param index The index of the horizontal coordinate in the frame, the vertical one following it.
     * @return The angle of the body, in radians.
     * @throws IllegalArgumentException If the object is stale, or without {@link Transformable} or {@link RigidBody}.
     * @throws IllegalStateException If the object is pending, waiting for the flush.
     */
    private double local(long id, double x, double y, int index)
    {
        if (!transformables.has(id) || !bodies.has(id))
        {
            throw new IllegalArgumentException("Object without Transformable or RigidBody: " + id);
        }
        final Transformable center = transformables.get(id);
        final double angle = Math.toRadians(bodies.get(id).getAngle());
        final double cos = Math.cos(angle);
        final double sin = Math.sin(angle);
        final double dx = x - center.getX();
        final double dy = y - center.getY();
        frame[index] = cos * dx + sin * dy;
        frame[index + 1] = -sin * dx + cos * dy;
        return angle;
    }

    /**
     * Adds a joint at the end and wakes its bodies.
     *
     * @param joint The joint.
     */
    private void add(Joint joint)
    {
        if (count == created.length)
        {
            final Joint[] grown = new Joint[created.length * 2];
            System.arraycopy(created, 0, grown, 0, count);
            created = grown;
            unlinked = new long[grown.length];
        }
        created[count] = joint;
        count++;
        wake(joint);
    }

    /**
     * Removes the joint at an index, keeping the order of the others.
     *
     * @param index The index.
     */
    private void removeAt(int index)
    {
        System.arraycopy(created, index + 1, created, index, count - index - 1);
        count--;
        created[count] = null;
    }

    /**
     * Returns the index of a joint.
     *
     * @param joint The joint, not removed.
     * @return The index.
     */
    private int indexOf(Joint joint)
    {
        int index = -1;
        for (int j = 0; index < 0 && j < count; j++)
        {
            if (created[j] == joint)
            {
                index = j;
            }
        }
        return index;
    }

    /**
     * Returns the position of a listener, by identity.
     *
     * @param listener The listener looked for, possibly {@code null}.
     * @return The position, {@code -1} if absent.
     */
    private int indexOf(JointListener listener)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < listeners.length; i++)
        {
            if (listeners[i] == listener)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Delivers a removed joint to the listeners current at the start of the event.
     *
     * @param joint The joint.
     * @param objectId The object removed.
     */
    private void deliver(Joint joint, long objectId)
    {
        final JointListener[] current = listeners;
        for (final JointListener listener : current)
        {
            listener.onRemoved(joint, objectId);
        }
    }

    /**
     * Wakes a body still alive with its {@link RigidBody}.
     *
     * @param id The object.
     */
    private void wakeBody(long id)
    {
        if (world.isAlive(id) && bodies.has(id))
        {
            bodies.get(id).setSleeping(false);
        }
    }

    /**
     * Tells whether a body of the step is dynamic and awake.
     *
     * @param state The bodies.
     * @param i The body index.
     * @return {@code true} for an awake dynamic body.
     */
    private static boolean isAwakeDynamic(Bodies state, int i)
    {
        return state.awake[i] && state.isDynamic(i);
    }

    /**
     * Packs a pair of body indices, the lower first.
     *
     * @param first An index.
     * @param second The other index.
     * @return The packed pair.
     */
    private static long pack(int first, int second)
    {
        return (long) Math.min(first, second) << SHIFT | Math.max(first, second);
    }
}
