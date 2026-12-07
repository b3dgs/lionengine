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

import com.b3dgs.lionengine.dynamics.BodyType;
import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.Joint;
import com.b3dgs.lionengine.dynamics.JointListener;
import com.b3dgs.lionengine.dynamics.RevoluteJoint;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.dynamics.RigidContact;
import com.b3dgs.lionengine.dynamics.RigidContactListener;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A rope bridge of planks on revolute joints between two cliffs, a crate dropped on it and a river under it that only
 * reports what falls in: joints, a sensor and the contact and joint listeners of {@code dynamics} (REQ-DYN-003,
 * REQ-DYN-004, ADR-0221, ADR-0233, ADR-0239).
 *
 * <p>
 * The game registers {@link Transformable} and {@link RigidBody}, adds {@link TransformCaptureSystem} and the
 * {@link DynamicsSystem}, and creates the bodies: two static cliffs whose top is at {@code y = }{@value #DECK}, from
 * {@code x = -}{@value #HALF_GAP} and {@code x = }{@value #HALF_GAP} outward; {@value #PLANKS} dynamic planks of one
 * meter across the gap, longer than the gap so that the bridge hangs, placed in a V from the top of the cliffs, the
 * angle of each plank set on its body; a crate of {@value #CRATE_SIDE} m dropped from {@value #CRATE_DROP} m above the
 * cliffs over the middle of the bridge; and a static river under the bridge made a sensor
 * ({@link RigidBody#setSensor(boolean)}): its contacts are reported, never solved, so bodies fall through it. Once the
 * bodies are flushed, it joins each plank to the next one, and the end planks to the cliffs, with
 * {@link DynamicsSystem#createRevoluteJoint(long, long, double, double)} at their shared edge, given as a world point;
 * the two planks of a joint do not collide with each other, so their touching edges do not fight the joints.
 * </p>
 *
 * <p>
 * One listener of the game is both a {@link RigidContactListener} (registered with
 * {@link DynamicsSystem#addContactListener(RigidContactListener)}), which counts the landings of the crate on the
 * bridge and the bodies entering the river, and a {@link JointListener} (registered with
 * {@link DynamicsSystem#addJointListener(JointListener)}), which counts the joints removed with a plank: breaking a
 * plank ({@link #breakPlank(int)}) removes its object, and the flush that ends the next step removes its two joints.
 * </p>
 *
 * <p>
 * Each {@link #step()} is one {@code World.update} with the constant step. Everything is reused: no allocation per
 * step. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class RopeBridgeExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Planks of the bridge. */
    public static final int PLANKS = 10;
    /** Height of the top of the cliffs and of the bridge, in meters. */
    public static final double DECK = 2.0;
    /** Half width of the gap between the cliffs, in meters. */
    public static final double HALF_GAP = 4.5;
    /** Side of the crate, in meters. */
    public static final double CRATE_SIDE = 0.8;
    /** Height of the bottom of the crate above the cliffs at the start, in meters. */
    public static final double CRATE_DROP = 1.0;
    /** Height of the top of the river, in meters. */
    public static final double RIVER_TOP = -2.0;
    /** Half thickness of a plank, in meters. */
    private static final double PLANK_HALF_THICKNESS = 0.1;
    /** Half width of a plank, in meters. */
    private static final double PLANK_HALF_WIDTH = 0.5;
    /** Half size of a cliff, in meters. */
    private static final double CLIFF_HALF_SIZE = 3.0;
    /** Half thickness of the river, in meters. */
    private static final double RIVER_HALF_THICKNESS = 0.5;
    /** Density of the crate, in kilograms per square meter. */
    private static final double CRATE_DENSITY = 2.0;
    /** Height of the joints at the cliffs, on the middle line of the planks, in meters. */
    private static final double PLANK_Y = DECK - PLANK_HALF_THICKNESS;
    /** Horizontal span of a plank in the V of the start, in meters. */
    private static final double RUN = HALF_GAP * 2.0 / PLANKS;
    /** Vertical span of a plank in the V of the start, in meters: the plank is one meter long. */
    private static final double DROP = Math.sqrt(1.0 - RUN * RUN);

    /** The world. */
    private final World world = new World(new WorldConfig(16, 16));
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
    /** The planks, from the left. */
    private final long[] plankIds = new long[PLANKS];
    /** The joints, from the left: the left cliff to the first plank, then plank to plank, then to the right cliff. */
    private final RevoluteJoint[] joints = new RevoluteJoint[PLANKS + 1];
    /** The crate. */
    private final long crate;
    /** The listener of the contacts and the removed joints. */
    private final Events events;

    /**
     * Creates the world, the cliffs, the bridge, the crate and the river, flushes, then joins the planks.
     */
    public RopeBridgeExample()
    {
        super();
        final DynamicsSystem dynamics = new DynamicsSystem(world, transformables, bodies);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(dynamics, DynamicsSystem.SLOT);
        final double cliffX = HALF_GAP + CLIFF_HALF_SIZE;
        final double cliffY = DECK - CLIFF_HALF_SIZE;
        final long left = create(BodyType.STATIC, -cliffX, cliffY, 0.0, CLIFF_HALF_SIZE, CLIFF_HALF_SIZE);
        final long right = create(BodyType.STATIC, cliffX, cliffY, 0.0, CLIFF_HALF_SIZE, CLIFF_HALF_SIZE);
        createPlanks();
        final double half = CRATE_SIDE / 2.0;
        crate = create(BodyType.DYNAMIC, 0.0, DECK + CRATE_DROP + half, 0.0, half, half);
        final double riverY = RIVER_TOP - RIVER_HALF_THICKNESS;
        final long river = create(BodyType.STATIC, 0.0, riverY, 0.0, HALF_GAP, RIVER_HALF_THICKNESS);
        world.flush();
        bodies.get(crate).setDensity(CRATE_DENSITY);
        bodies.get(river).setSensor(true);
        for (int i = 0; i <= PLANKS; i++)
        {
            final long first = i == 0 ? left : plankIds[i - 1];
            final long second = i == PLANKS ? right : plankIds[i];
            final double y = PLANK_Y - Math.min(i, PLANKS - i) * DROP;
            joints[i] = dynamics.createRevoluteJoint(first, second, -HALF_GAP + i * RUN, y);
        }
        events = new Events(crate, river);
        dynamics.addContactListener(events);
        dynamics.addJointListener(events);
    }

    /**
     * Plays one step: capture, then the dynamics step, then the flush.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Breaks a plank: its object is removed at the flush that ends the next step, and its two joints with it.
     *
     * @param index The plank, {@code 0} for the leftmost.
     * @throws ArrayIndexOutOfBoundsException If the index is outside {@code [0, PLANKS)}.
     */
    public void breakPlank(int index)
    {
        world.remove(plankIds[index]);
    }

    /**
     * Returns the center of the crate.
     *
     * @return The position, reused by the world.
     */
    public Transformable getCrate()
    {
        return transformables.get(crate);
    }

    /**
     * Returns the center of a plank.
     *
     * @param index The plank, {@code 0} for the leftmost.
     * @return The position, reused by the world.
     * @throws ArrayIndexOutOfBoundsException If the index is outside {@code [0, PLANKS)}.
     */
    public Transformable getPlank(int index)
    {
        return transformables.get(plankIds[index]);
    }

    /**
     * Returns the distance between the two anchors of a joint, at the poses of its bodies: how far the joint is from
     * holding them together.
     *
     * @param index The joint, {@code 0} for the left cliff, {@value #PLANKS} for the right one.
     * @return The distance, in meters, {@code 0} for a joint removed.
     * @throws ArrayIndexOutOfBoundsException If the index is outside {@code [0, PLANKS]}.
     */
    public double getJointGap(int index)
    {
        final Joint joint = joints[index];
        double gap = 0.0;
        if (!joint.isRemoved())
        {
            final double dx = anchorX(joint.getObjectB(), joint.getLocalAnchorBX(), joint.getLocalAnchorBY())
                              - anchorX(joint.getObjectA(), joint.getLocalAnchorAX(), joint.getLocalAnchorAY());
            final double dy = anchorY(joint.getObjectB(), joint.getLocalAnchorBX(), joint.getLocalAnchorBY())
                              - anchorY(joint.getObjectA(), joint.getLocalAnchorAX(), joint.getLocalAnchorAY());
            gap = Math.sqrt(dx * dx + dy * dy);
        }
        return gap;
    }

    /**
     * Returns the landings of the crate on the bridge.
     *
     * @return The contacts begun between the crate and a plank.
     */
    public int getLandings()
    {
        return events.landings;
    }

    /**
     * Returns the bodies that entered the river.
     *
     * @return The contacts begun with the river.
     */
    public int getRiverEntries()
    {
        return events.entries;
    }

    /**
     * Tells whether the crate fell in the river.
     *
     * @return {@code true} once the crate touched the river.
     */
    public boolean isCrateInRiver()
    {
        return events.crateInRiver;
    }

    /**
     * Returns the joints removed with a plank.
     *
     * @return The joints reported to the joint listener.
     */
    public int getRemovedJoints()
    {
        return events.removed;
    }

    /**
     * Creates the planks in a V from the top of the cliffs, each turned along its span.
     */
    private void createPlanks()
    {
        final double slope = Math.toDegrees(Math.atan2(DROP, RUN));
        for (int i = 0; i < PLANKS; i++)
        {
            final int fromEnd = Math.min(i, PLANKS - 1 - i);
            final double x = -HALF_GAP + (i + 0.5) * RUN;
            final double y = PLANK_Y - (fromEnd + 0.5) * DROP;
            final double angle = 2 * i < PLANKS ? -slope : slope;
            plankIds[i] = create(BodyType.DYNAMIC, x, y, angle, PLANK_HALF_WIDTH, PLANK_HALF_THICKNESS);
        }
    }

    /**
     * Creates an object with a position and a box body.
     *
     * @param type The type of the body.
     * @param x The center horizontal coordinate, in meters.
     * @param y The center vertical coordinate, in meters.
     * @param angle The angle, in degrees.
     * @param halfWidth The half width, in meters.
     * @param halfHeight The half height, in meters.
     * @return The object ID.
     */
    private long create(BodyType type, double x, double y, double angle, double halfWidth, double halfHeight)
    {
        final long id = world.create();
        final Transformable center = transformables.add(id);
        center.setPosition(x, y);
        center.setPreviousPosition(x, y);
        final RigidBody body = bodies.add(id);
        body.setShape(new OrientedBox(0.0, 0.0, halfWidth, halfHeight, 0.0));
        body.setType(type);
        body.setAngle(angle);
        return id;
    }

    /**
     * Returns the horizontal world coordinate of an anchor in the frame of a body.
     *
     * @param id The body.
     * @param localX The anchor horizontal coordinate in the frame of the body, in meters.
     * @param localY The anchor vertical coordinate in the frame of the body, in meters.
     * @return The world coordinate, in meters.
     */
    private double anchorX(long id, double localX, double localY)
    {
        final double angle = Math.toRadians(bodies.get(id).getAngle());
        return transformables.get(id).getX() + Math.cos(angle) * localX - Math.sin(angle) * localY;
    }

    /**
     * Returns the vertical world coordinate of an anchor in the frame of a body.
     *
     * @param id The body.
     * @param localX The anchor horizontal coordinate in the frame of the body, in meters.
     * @param localY The anchor vertical coordinate in the frame of the body, in meters.
     * @return The world coordinate, in meters.
     */
    private double anchorY(long id, double localX, double localY)
    {
        final double angle = Math.toRadians(bodies.get(id).getAngle());
        return transformables.get(id).getY() + Math.sin(angle) * localX + Math.cos(angle) * localY;
    }

    /**
     * The listener of the game: counts the landings of the crate, the entries in the river and the removed joints.
     */
    private static final class Events implements RigidContactListener, JointListener
    {
        /** The crate. */
        private final long crate;
        /** The river. */
        private final long river;
        /** Landings of the crate on a plank. */
        private int landings;
        /** Entries in the river. */
        private int entries;
        /** Whether the crate entered the river. */
        private boolean crateInRiver;
        /** Joints removed with a plank. */
        private int removed;

        /**
         * Creates the listener.
         *
         * @param crate The crate.
         * @param river The river.
         */
        Events(long crate, long river)
        {
            super();
            this.crate = crate;
            this.river = river;
        }

        @Override
        public void onBegin(RigidContact contact)
        {
            final long a = contact.getObjectA();
            final long b = contact.getObjectB();
            if (contact.isSensor() && (a == river || b == river))
            {
                entries++;
                crateInRiver |= a == crate || b == crate;
            }
            else if (!contact.isSensor() && (a == crate || b == crate))
            {
                landings++;
            }
        }

        @Override
        public void onRemoved(Joint joint, long objectId)
        {
            removed++;
        }
    }
}
