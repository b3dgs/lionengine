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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.multiplayer.ReplicatedTypeFactory;
import com.b3dgs.lionengine.multiplayer.ReplicationSchema;
import com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder;
import com.b3dgs.lionengine.multiplayer.StandardCodecs;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * What a network match of Bog and Bone sends (real-time-strategy.md, "Network play"; ADR-0288): the game id and
 * version, the replication schema and the game messages, the same on every side.
 *
 * <p>
 * The schema replicates the position of every object with the standard codec of {@code Transformable} (interpolated)
 * and the game traits with {@link Codecs}, in this order: positions, units, buildings, mines, shots, bodies, sides; the
 * object types are {@code bog:unit}, {@code bog:building}, {@code bog:mine}, {@code bog:shot}, {@code bog:body} and
 * {@code bog:side}. The input frames hold no action: they tell the server which tick each
 * player sees (ADR-0621), and every order is a command ({@link OrderMessage}). The game messages, registered
 * after the schema in this order: {@code bog:order}, {@code bog:tile}, {@code bog:events}, {@code bog:setup},
 * {@code bog:start}.
 * </p>
 *
 * @since 11.0.0
 */
public final class Wire
{
    /** The game id. */
    static final String GAME = "showcase:bog";
    /** The version of the game on the wire. */
    static final int VERSION = 1;
    /** The players of a match. */
    public static final int PLAYERS = Side.COUNT;
    /** The ticks between the start of a match and the first step of its rules: 0.5 s. */
    public static final int START_DELAY = 30;
    /** The object type of a unit. */
    static final String UNIT = "bog:unit";
    /** The object type of a building. */
    static final String BUILDING = "bog:building";
    /** The object type of a mine. */
    static final String MINE = "bog:mine";
    /** The object type of a shot. */
    static final String SHOT = "bog:shot";
    /** The object type of a body. */
    static final String BODY = "bog:body";
    /** The object type of a side. */
    static final String SIDE = "bog:side";
    /** A factory that adds nothing. */
    private static final ReplicatedTypeFactory NONE = (objectId, ownerId) ->
    {
        // The replicated traits are added by multiplayer, or by the game on the server.
    };

    /**
     * Builds the schema with factories that add nothing: the schema of the configurations and of the server.
     *
     * @return The schema.
     */
    public static ReplicationSchema schema()
    {
        return schema(NONE);
    }

    /**
     * Builds the schema.
     *
     * @param units The factory of a unit, that adds the traits of its side.
     * @return The schema.
     */
    static ReplicationSchema schema(ReplicatedTypeFactory units)
    {
        return new ReplicationSchemaBuilder().addTrait(StandardCodecs.TRANSFORMABLE)
                                             .addTrait(Codecs.UNIT)
                                             .addTrait(Codecs.BUILDING)
                                             .addTrait(Codecs.MINE)
                                             .addTrait(Codecs.SHOT)
                                             .addTrait(Codecs.BODY)
                                             .addTrait(Codecs.SIDE)
                                             .addObjectType(UNIT, units)
                                             .addObjectType(BUILDING, NONE)
                                             .addObjectType(MINE, NONE)
                                             .addObjectType(SHOT, NONE)
                                             .addObjectType(BODY, NONE)
                                             .addObjectType(SIDE, NONE)
                                             .build();
    }

    /**
     * Returns the configuration of the server of a host.
     *
     * @param name The name of the server: the name of the host's player.
     * @return The configuration: the game, its version, {@value #PLAYERS} players, the schema and the messages.
     */
    public static ServerConfig server(String name)
    {
        return schema().configure(new ServerConfig(name, GAME, VERSION).withMaxPlayers(PLAYERS),
                                  OrderMessage.TYPE,
                                  TileChange.TYPE,
                                  Events.TYPE,
                                  Setup.TYPE,
                                  Start.TYPE);
    }

    /**
     * Returns the configuration of the client of a player.
     *
     * @param server The address of the server.
     * @param name The name of the player.
     * @return The configuration: the game, its version, the schema and the messages.
     */
    public static ClientConfig client(NetAddress server, String name)
    {
        return schema().configure(new ClientConfig(server, name, GAME, VERSION),
                                  OrderMessage.TYPE,
                                  TileChange.TYPE,
                                  Events.TYPE,
                                  Setup.TYPE,
                                  Start.TYPE);
    }

    /**
     * Private constructor.
     */
    private Wire()
    {
        throw new UnsupportedOperationException();
    }
}
