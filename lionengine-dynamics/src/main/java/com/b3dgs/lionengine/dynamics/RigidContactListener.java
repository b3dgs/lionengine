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

/**
 * Receives the contacts of the rigid bodies of a {@link DynamicsSystem}: the begin and the end of the contact of each
 * pair (REQ-DYN-003, ADR-0018, ADR-0221, ADR-0233).
 *
 * <p>
 * Registered with {@link DynamicsSystem#addContactListener(RigidContactListener)}, called synchronously on the runtime
 * thread at the end of each step of the system, once the bodies are written back: first every end, then every begin,
 * each in ascending contact key (the lower ID {@code A}, then its tiles by center, then the higher ID {@code B}), at
 * most one event per pair and step; the listeners in registration order for each event. A pair is in contact while its
 * manifold has a point, a resting contact being kept up to a gap of the slop (ADR-0227). Trigger contacts are reported
 * too ({@link RigidContact#isTrigger()}). The contacts between sleeping bodies neither begin nor end while they sleep.
 * </p>
 *
 * <p>
 * An end is also reported when a body of a pair in contact is removed, loses its {@link RigidBody}, its shape or its
 * {@link com.b3dgs.lionengine.traits.Transformable}, or when the layers and masks no longer accept each other: at the
 * first step of the system after the change, with the values of the last step of the contact; a removed object's ID
 * is stale during the call.
 * </p>
 *
 * <p>
 * A listener runs inside the step of the world, like a system at slot {@value DynamicsSystem#SLOT}: it may read and
 * change trait data (applied from the next step) and record structural changes (applied at the flush that ends the
 * step); it must not flush or update the world, nor add or remove a system. The contact given is a view owned by the
 * system, valid during the call only: copy its values to keep them. A listener added or removed during a delivery
 * takes effect from the next event. No allocation by the system per event. Both methods do nothing by default.
 * </p>
 *
 * @since 11.0.0
 */
public interface RigidContactListener
{
    /**
     * Called when two bodies, or a body and a tile, start touching.
     *
     * @param contact The contact of the step: its normal impulse is the one the step applied.
     */
    default void onBegin(RigidContact contact)
    {
        // Nothing by default: the listener ignores this event.
    }

    /**
     * Called when two bodies, or a body and a tile, stop touching, or one of them left the dynamics.
     *
     * @param contact The contact of its last step, with the values of that step.
     */
    default void onEnd(RigidContact contact)
    {
        // Nothing by default: the listener ignores this event.
    }
}
