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

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Proxy marker: the replicated object of a client whose replicated state comes only from the snapshots of the server
 * (REQ-MP-008, REQ-STD-011, ADR-0038, ADR-0113).
 *
 * <p>
 * No data. {@link ClientWorld} adds it, with {@link Replicated}, to each object a snapshot brings, except the objects
 * it predicts (a predicted type owned by the local player, ADR-0128), which the client systems simulate; game code
 * may not add or remove it. A client never simulates a proxy: every simulation system of the client world excludes
 * it, the standard systems through the excluded storages of their constructor (REQ-STD-011), the game systems through
 * the exclude set of their query, for example
 * </p>
 *
 * <pre>
 * new MovementSystem(world, transformables, movables, new TraitStorage&lt;?&gt;[]
 * {
 *     clientWorld.getProxies()
 * });
 * </pre>
 *
 * <p>
 * Registered by {@link ClientWorld} in its world, read through {@link ClientWorld#getProxies()}. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class NetProxy
{
    /** The trait type, registered by the client worlds: creates instances, which hold nothing to reset. */
    static final TraitType<NetProxy> TYPE = new TraitType<>()
    {
        @Override
        public NetProxy create()
        {
            return new NetProxy();
        }

        @Override
        public void reset(NetProxy trait)
        {
            // Nothing to reset: a marker holds no data.
        }
    };

    /**
     * Creates a marker, for the trait type only.
     */
    private NetProxy()
    {
        super();
    }

    @Override
    public String toString()
    {
        return "NetProxy";
    }
}
