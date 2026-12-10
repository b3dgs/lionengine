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

import java.util.Arrays;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitListener;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionRole;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.SolidBodies;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The coupling of a {@link DynamicsSystem} with a {@link CollisionSystem} (REQ-DYN-005, ADR-0221, ADR-0257, ADR-0307):
 * the rigid bodies as solid objects for the movers, their push by the movers, and the refusal of an object that is both
 * a rigid body and a mover.
 *
 * <p>
 * After each step of the dynamics, the bodies of the step that are not sensors and whose object is not already a solid,
 * platform or pushable object of the collision (a non-trigger {@link Collidable} of another role than {@link
 * CollisionRole#NONE}) are given to the push-out of the collision system, in ascending ID, with their layer, mask,
 * bounding boxes and outlines (the corners of a box or polygon turned with the body, none for a circle, ADR-0307) at
 * the start and at the end of the step. A mover walking into a dynamic body applies to it, at the
 * contact, the impulse that brings the speed of the body at that point, along the push, to the speed of the mover,
 * bounded by the push force of the settings times the step, applied at the start of the next step ({@link
 * RigidBody#applyImpulseAt(double, double, double, double)}); the body gives way when its point of contact moves away
 * from the mover, along the push, faster than the sleep speed of the settings at the end of the step (the residual
 * speed of a body held against another one, of either sign, does not make the mover start and stop at alternate
 * steps). Static and kinematic bodies are not pushed and stop the mover.
 * </p>
 *
 * <p>
 * Registered as a {@link TraitListener}, it refuses at the flush an object that has a {@link RigidBody}, a
 * {@link Collidable} and a {@link Movable}. The arrays double when a step has more bodies, and never shrink.
 * </p>
 */
final class Coupling implements SolidBodies, TraitListener
{
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Values of a box: min X, min Y, max X, max Y. */
    private static final int BOX = 4;
    /** Offset of the min Y of a box. */
    private static final int MIN_Y = 1;
    /** Offset of the max X of a box. */
    private static final int MAX_X = 2;
    /** Offset of the max Y of a box. */
    private static final int MAX_Y = 3;
    /** Values of an outline: two per corner. */
    private static final int OUTLINE = 2 * SolidBodies.MAX_CORNERS;

    /** The transformables. */
    private final TraitStorage<Transformable> transformables;
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies;
    /** The collidables. */
    private final TraitStorage<Collidable> collidables;
    /** The movables. */
    private final TraitStorage<Movable> movables;
    /** The settings. */
    private final DynamicsSettings settings;
    /** The solid and platform objects seen as kinematic boxes. */
    private final SolidProxies proxies;
    /** The IDs of the bodies given to the push-out. */
    private long[] ids = new long[0];
    /** Their rigid bodies. */
    private RigidBody[] traits = new RigidBody[0];
    /** Their bounding boxes at the start of the step: min X, min Y, max X, max Y. */
    private double[] start = new double[0];
    /** Their bounding boxes at the end of the step: min X, min Y, max X, max Y. */
    private double[] end = new double[0];
    /** Their outlines at the start of the step: the corners, x then y, {@link #OUTLINE} values per body. */
    private double[] startOutline = new double[0];
    /** Their outlines at the end of the step. */
    private double[] endOutline = new double[0];
    /** The number of corners of their outlines, {@code 0} for a circle. */
    private int[] corners = new int[0];
    /** The number of bodies given to the push-out. */
    private int count;
    /** The last step, in seconds. */
    private double step;

    /**
     * Creates the coupling.
     *
     * @param proxies The solid and platform objects seen as kinematic boxes.
     * @param transformables The transformables.
     * @param bodies The rigid bodies.
     * @param collidables The collidables.
     * @param movables The movables.
     * @param settings The settings of the dynamics.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    Coupling(SolidProxies proxies,
             TraitStorage<Transformable> transformables,
             TraitStorage<RigidBody> bodies,
             TraitStorage<Collidable> collidables,
             TraitStorage<Movable> movables,
             DynamicsSettings settings)
    {
        this.proxies = proxies;
        this.transformables = transformables;
        this.bodies = bodies;
        this.collidables = collidables;
        this.movables = movables;
        this.settings = settings;
    }

    /**
     * Creates the coupling of a dynamics system with a collision system, after checking the objects of the world.
     *
     * @param collision The collision system.
     * @param stepped The objects of the dynamics.
     * @param transformables The transformables.
     * @param bodies The rigid bodies.
     * @param collidables The collidables.
     * @param movables The movables.
     * @param settings The settings of the dynamics.
     * @return The coupling, not yet registered.
     * @throws IllegalStateException If an object has a {@link RigidBody}, a {@link Collidable} and a {@link Movable}.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    static Coupling create(CollisionSystem collision,
                           Query stepped,
                           TraitStorage<Transformable> transformables,
                           TraitStorage<RigidBody> bodies,
                           TraitStorage<Collidable> collidables,
                           TraitStorage<Movable> movables,
                           DynamicsSettings settings)
    {
        final SolidProxies proxies = new SolidProxies(collision.getQuery(), transformables, collidables, bodies);
        final Coupling coupling = new Coupling(proxies, transformables, bodies, collidables, movables, settings);
        for (int i = 0; i < stepped.getCount(); i++)
        {
            coupling.check(stepped.getId(i));
        }
        return coupling;
    }

    /**
     * Returns the solid and platform objects seen as kinematic boxes.
     *
     * @return The proxies.
     */
    SolidProxies getProxies()
    {
        return proxies;
    }

    /**
     * Collects the solid and platform objects of the step, before the bodies are gathered.
     *
     * @param seconds The step, in seconds.
     */
    void prepare(double seconds)
    {
        step = seconds;
        proxies.collect(settings, seconds);
    }

    /**
     * Records the bodies given to the push-out and their boxes and outlines at the start of the step, their shapes
     * placed there.
     *
     * @param state The bodies of the step.
     */
    void begin(Bodies state)
    {
        count = 0;
        for (int i = 0; i < state.count; i++)
        {
            if (!state.proxy[i] && !state.traits[i].isSensor() && !isObject(state.ids[i]))
            {
                if (count == ids.length)
                {
                    grow(Math.max(1, count * 2));
                }
                ids[count] = state.ids[i];
                traits[count] = state.traits[i];
                bounds(state.traits[i], start, count);
                corners[count] = outline(state.traits[i], startOutline, count);
                count++;
            }
        }
    }

    /**
     * Records the boxes and outlines of the bodies at the end of the step, their shapes placed there; a body still for
     * the sleep speeds of the settings at the end of the step is still for the movers too: its box and outline at the
     * start are those at the end, so that the jitter of a resting body neither carries nor pushes them.
     */
    void end()
    {
        for (int k = 0; k < count; k++)
        {
            bounds(traits[k], end, k);
            outline(traits[k], endOutline, k);
            if (isStill(traits[k]))
            {
                System.arraycopy(end, k * BOX, start, k * BOX, BOX);
                System.arraycopy(endOutline, k * OUTLINE, startOutline, k * OUTLINE, OUTLINE);
            }
        }
    }

    /**
     * Refuses an object that has a {@link RigidBody}, a {@link Collidable} and a {@link Movable}, when it gets one of
     * them.
     *
     * @param objectId The object.
     * @param traitTypeId The trait type ID.
     * @throws IllegalStateException If the object has the three traits.
     */
    @Override
    public void onTraitAdded(long objectId, int traitTypeId)
    {
        if (isCoupled(traitTypeId))
        {
            check(objectId);
        }
    }

    /**
     * Refuses an object that has a {@link RigidBody}, a {@link Collidable} and a {@link Movable}.
     *
     * @param objectId The object.
     * @throws IllegalStateException If the object has the three traits.
     */
    void check(long objectId)
    {
        if (bodies.has(objectId) && collidables.has(objectId) && movables.has(objectId))
        {
            throw new IllegalStateException("Object "
                                            + objectId
                                            + " is both a rigid body and a mover: RigidBody, Collidable and Movable");
        }
    }

    @Override
    public int getSolidCount()
    {
        return count;
    }

    @Override
    public long getSolidId(int index)
    {
        return ids[index];
    }

    @Override
    public int getSolidLayer(int index)
    {
        return traits[index].getLayer();
    }

    @Override
    public int getSolidMask(int index)
    {
        return traits[index].getMask();
    }

    @Override
    public void getSolidBoxes(int index, Box previous, Box current)
    {
        set(start, index, previous);
        set(end, index, current);
    }

    @Override
    public int getSolidOutline(int index, double[] previous, double[] current)
    {
        final int cornerCount = corners[index];
        System.arraycopy(startOutline, index * OUTLINE, previous, 0, cornerCount * 2);
        System.arraycopy(endOutline, index * OUTLINE, current, 0, cornerCount * 2);
        return cornerCount;
    }

    @Override
    public boolean push(int index, long mover, double velocityX, double pointX, double pointY)
    {
        final RigidBody body = traits[index];
        final long id = ids[index];
        if (body.getType() != BodyType.DYNAMIC || !bodies.has(id) || bodies.get(id) != body)
        {
            return false;
        }
        final double direction = Math.signum(velocityX);
        final double armY = pointY - transformables.get(id).getY();
        final double turning = body.isFixedRotation() ? 0.0 : Math.toRadians(body.getAngularVelocity());
        final double away = (body.getVelocityX() - turning * armY) * direction;
        final double relative = Math.abs(velocityX) - away;
        if (relative > 0.0)
        {
            final double inverseInertia = body.isFixedRotation() ? 0.0 : 1.0 / body.getInertia();
            final double effective = 1.0 / body.getMass() + armY * armY * inverseInertia;
            final double impulse = Math.min(relative / effective, settings.getPushForce() * step);
            if (impulse > 0.0)
            {
                body.applyImpulseAt(impulse * direction, 0.0, pointX, pointY);
            }
        }
        return away > settings.getSleepSpeed();
    }

    /**
     * Tells whether a body is still: under the sleep speeds of the settings.
     *
     * @param body The body.
     * @return {@code true} if its linear and angular speeds are under the sleep speeds.
     */
    private boolean isStill(RigidBody body)
    {
        final double speed = Math.hypot(body.getVelocityX(), body.getVelocityY());
        return speed < settings.getSleepSpeed() && Math.abs(body.getAngularVelocity()) < settings.getSleepSpin();
    }

    /**
     * Tells whether a trait type is one of the coupled ones.
     *
     * @param traitTypeId The trait type ID.
     * @return {@code true} for {@link RigidBody}, {@link Collidable} and {@link Movable}.
     */
    private boolean isCoupled(int traitTypeId)
    {
        return traitTypeId == bodies.getTypeId()
               || traitTypeId == collidables.getTypeId()
               || traitTypeId == movables.getTypeId();
    }

    /**
     * Tells whether an object is a solid, platform or pushable object of the collision.
     *
     * @param id The object.
     * @return {@code true} if it has a non-trigger {@link Collidable} of another role than {@link CollisionRole#NONE}.
     */
    private boolean isObject(long id)
    {
        if (!collidables.has(id))
        {
            return false;
        }
        final Collidable collidable = collidables.get(id);
        return collidable.getRole() != CollisionRole.NONE && !collidable.isTrigger();
    }

    /**
     * Writes the bounding box of a body, its shape placed.
     *
     * @param body The body.
     * @param boxes The boxes, four values each.
     * @param index The box index.
     */
    private static void bounds(RigidBody body, double[] boxes, int index)
    {
        final int at = index * BOX;
        if (body.isCircle())
        {
            final double radius = body.getCircle().getRadius();
            boxes[at] = body.getCircle().getX() - radius;
            boxes[at + MIN_Y] = body.getCircle().getY() - radius;
            boxes[at + MAX_X] = body.getCircle().getX() + radius;
            boxes[at + MAX_Y] = body.getCircle().getY() + radius;
        }
        else
        {
            boxes[at] = body.getConvexShape().getMinX();
            boxes[at + MIN_Y] = body.getConvexShape().getMinY();
            boxes[at + MAX_X] = body.getConvexShape().getMaxX();
            boxes[at + MAX_Y] = body.getConvexShape().getMaxY();
        }
    }

    /**
     * Writes the outline of a body: the corners of its placed convex shape, none for a circle.
     *
     * @param body The body, its shape placed.
     * @param outlines The outlines, {@link #OUTLINE} values each.
     * @param index The outline index.
     * @return The number of corners, {@code 0} for a circle.
     */
    private static int outline(RigidBody body, double[] outlines, int index)
    {
        if (body.isCircle())
        {
            return 0;
        }
        final ConvexShape shape = body.getConvexShape();
        final int count = shape.getVertexCount();
        final int at = index * OUTLINE;
        for (int i = 0; i < count; i++)
        {
            outlines[at + 2 * i] = shape.getVertexX(i);
            outlines[at + 2 * i + 1] = shape.getVertexY(i);
        }
        return count;
    }

    /**
     * Sets a box from its bounds.
     *
     * @param boxes The boxes, four values each.
     * @param index The box index.
     * @param box The box, written.
     */
    private static void set(double[] boxes, int index, Box box)
    {
        final int at = index * BOX;
        box.set((boxes[at] + boxes[at + MAX_X]) * HALF,
                (boxes[at + MIN_Y] + boxes[at + MAX_Y]) * HALF,
                boxes[at + MAX_X] - boxes[at],
                boxes[at + MAX_Y] - boxes[at + MIN_Y]);
    }

    /**
     * Grows the arrays.
     *
     * @param capacity The new capacity, greater than the current one.
     */
    private void grow(int capacity)
    {
        ids = Arrays.copyOf(ids, capacity);
        traits = Arrays.copyOf(traits, capacity);
        start = Arrays.copyOf(start, capacity * BOX);
        end = Arrays.copyOf(end, capacity * BOX);
        startOutline = Arrays.copyOf(startOutline, capacity * OUTLINE);
        endOutline = Arrays.copyOf(endOutline, capacity * OUTLINE);
        corners = Arrays.copyOf(corners, capacity);
    }
}
