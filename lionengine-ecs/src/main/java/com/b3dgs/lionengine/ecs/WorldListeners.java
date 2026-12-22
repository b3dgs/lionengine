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
package com.b3dgs.lionengine.ecs;

import com.b3dgs.lionengine.ListenerArrays;

/**
 * The listeners of a world and the delivery of the flush events to them (REQ-ECS-007, ADR-0018, ADR-0034, ADR-0077).
 *
 * <p>
 * Each list is an array replaced on every registration and removal (copy on write), and each delivery iterates the
 * array current at its start: a listener added or removed during a delivery takes effect from the next event, at the
 * end of that delivery (ADR-0018), and a delivery allocates nothing. Registrations allocate, outside the steady paths.
 * </p>
 */
final class WorldListeners
{
    /** No object listener. */
    private static final ObjectListener[] NO_OBJECT_LISTENERS = new ObjectListener[0];
    /** No trait listener. */
    private static final TraitListener[] NO_TRAIT_LISTENERS = new TraitListener[0];
    /** The name of the object listeners in the messages. */
    private static final String OBJECT = "Object";
    /** The name of the trait listeners in the messages. */
    private static final String TRAIT = "Trait";

    /** The object listeners, in registration order. */
    private ObjectListener[] objectListeners = NO_OBJECT_LISTENERS;
    /** The trait listeners, in registration order. */
    private TraitListener[] traitListeners = NO_TRAIT_LISTENERS;

    /**
     * Creates empty lists.
     */
    WorldListeners()
    {
        super();
    }

    /**
     * Adds an object listener at the end of its list.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void addObjectListener(ObjectListener listener)
    {
        objectListeners = ListenerArrays.add(objectListeners, listener, OBJECT);
    }

    /**
     * Removes an object listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void removeObjectListener(ObjectListener listener)
    {
        objectListeners = ListenerArrays.remove(objectListeners, listener, OBJECT);
    }

    /**
     * Adds a trait listener at the end of its list.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered.
     */
    void addTraitListener(TraitListener listener)
    {
        traitListeners = ListenerArrays.add(traitListeners, listener, TRAIT);
    }

    /**
     * Removes a trait listener.
     *
     * @param listener The listener.
     * @throws IllegalArgumentException If the listener is not registered.
     */
    void removeTraitListener(TraitListener listener)
    {
        traitListeners = ListenerArrays.remove(traitListeners, listener, TRAIT);
    }

    /**
     * Delivers a creation.
     *
     * @param objectId The object ID.
     */
    void created(long objectId)
    {
        for (final ObjectListener listener : objectListeners)
        {
            listener.onCreated(objectId);
        }
    }

    /**
     * Delivers a destruction.
     *
     * @param objectId The object ID.
     */
    void destroyed(long objectId)
    {
        for (final ObjectListener listener : objectListeners)
        {
            listener.onDestroyed(objectId);
        }
    }

    /**
     * Delivers a trait addition.
     *
     * @param objectId The object ID.
     * @param typeId The trait type ID.
     */
    void traitAdded(long objectId, int typeId)
    {
        for (final TraitListener listener : traitListeners)
        {
            listener.onTraitAdded(objectId, typeId);
        }
    }

    /**
     * Delivers a trait removal.
     *
     * @param objectId The object ID.
     * @param typeId The trait type ID.
     */
    void traitRemoved(long objectId, int typeId)
    {
        for (final TraitListener listener : traitListeners)
        {
            listener.onTraitRemoved(objectId, typeId);
        }
    }
}
