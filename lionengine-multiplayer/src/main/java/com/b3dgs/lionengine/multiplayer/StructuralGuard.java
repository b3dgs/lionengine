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
package com.b3dgs.lionengine.multiplayer;

import com.b3dgs.lionengine.ecs.TraitListener;
import com.b3dgs.lionengine.ecs.TraitStorage;

/**
 * The client structural rule: outside the flushes of {@code multiplayer}, a change that game code makes to the
 * replicated objects of a client world fails at the flush (REQ-MP-008, ADR-0038 section 10, ADR-0113).
 *
 * <p>
 * Refused with {@link IllegalStateException}, thrown from the flush: the addition or the removal of {@link Replicated}
 * or {@link NetProxy} (so creating or removing a replicated object), and the removal of a replicated trait of the
 * schema from an object that carries {@link Replicated}. Client-only traits may be added to and removed from replicated
 * objects. As for any listener exception, the world is undefined afterwards (ADR-0030).
 * </p>
 */
final class StructuralGuard implements TraitListener
{
    /** The replication traits. */
    private final TraitStorage<Replicated> replicated;
    /** The proxy markers. */
    private final TraitStorage<NetProxy> proxies;
    /** The replicated traits of the schema. */
    private final WorldTraits traits;
    /** {@code true} during the flushes of {@code multiplayer}. */
    private boolean open;

    /**
     * Creates a closed guard.
     *
     * @param replicated The replication traits.
     * @param proxies The proxy markers.
     * @param traits The replicated traits of the schema.
     */
    StructuralGuard(TraitStorage<Replicated> replicated, TraitStorage<NetProxy> proxies, WorldTraits traits)
    {
        this.replicated = replicated;
        this.proxies = proxies;
        this.traits = traits;
    }

    /**
     * Opens or closes the guard: open during the flushes of {@code multiplayer}.
     *
     * @param open {@code true} to let the changes through.
     */
    void setOpen(boolean open)
    {
        this.open = open;
    }

    @Override
    public void onTraitAdded(long objectId, int traitTypeId)
    {
        if (!open && isMarker(traitTypeId))
        {
            throw new IllegalStateException("Game code added a replication marker to object " + objectId
                                            + " of a client world: only multiplayer creates replicated objects");
        }
    }

    @Override
    public void onTraitRemoved(long objectId, int traitTypeId)
    {
        if (!open && (isMarker(traitTypeId) || traits.contains(traitTypeId) && replicated.has(objectId)))
        {
            throw new IllegalStateException("Game code removed replicated object " + objectId + " or its trait "
                                            + traitTypeId
                                            + " in a client world: only multiplayer removes replicated objects and"
                                            + " their replicated traits");
        }
    }

    /**
     * Tells whether a type is {@link Replicated} or {@link NetProxy}.
     *
     * @param traitTypeId The type ID.
     * @return {@code true} for a replication marker.
     */
    private boolean isMarker(int traitTypeId)
    {
        return traitTypeId == replicated.getTypeId() || traitTypeId == proxies.getTypeId();
    }
}
