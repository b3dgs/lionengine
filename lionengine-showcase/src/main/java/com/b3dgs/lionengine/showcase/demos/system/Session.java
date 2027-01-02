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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * What the two computers of the demo of the network agree on.
 *
 * @since 11.0.0
 */
final class Session
{
    /** The type of the boats. */
    static final String BOAT = "demos:boat";
    /** The identifier of the game on the network. */
    private static final String GAME = "showcase:demos";

    /**
     * Returns what the computers share of a boat: its place and its speed.
     *
     * @return The schema.
     */
    static ReplicationSchema createSchema()
    {
        return new ReplicationSchemaBuilder().addTrait(StandardCodecs.TRANSFORMABLE)
                                             .addTrait(StandardCodecs.MOVABLE)
                                             .addObjectType(BOAT, (object, owner) ->
                                             {
                                                 // A boat has nothing but what is shared.
                                             })
                                             .build();
    }

    /**
     * Returns the session.
     *
     * @return The settings of the session.
     */
    static ServerConfig createConfig()
    {
        return createSchema().configure(new ServerConfig("Demo", GAME, 1));
    }

    /**
     * No instance.
     */
    private Session()
    {
        throw new UnsupportedOperationException();
    }
}
