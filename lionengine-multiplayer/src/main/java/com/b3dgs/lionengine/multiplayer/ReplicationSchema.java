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

import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ContentHash;
import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.ServerConfig;

/**
 * The replication schema of a game: the replicated trait types with their codecs, the replicated object types with the
 * factory of this side, which types are predicted, and the input action layout (REQ-MP-005, ADR-0038, ADR-0113).
 *
 * <p>
 * Built once at startup with a {@link ReplicationSchemaBuilder}, identically on both sides, then immutable. Its
 * {@link #hash()} covers the registrations (ids, kinds, order); {@link #configure(ServerConfig, MessageType...)} and
 * {@link #configure(ClientConfig, MessageType...)} put it in a session configuration as its extra content hash, with
 * the message types of the snapshots ({@value #SNAPSHOT_TYPE_ID}, server to client) and of the inputs of the clients
 * ({@value #INPUT_TYPE_ID}, client to server: the snapshot acknowledgement and the input frames), both
 * {@code UNRELIABLE_FRAGMENTED}, before the game types, so that {@code network} refuses a client whose schema differs
 * with {@code CONTENT_MISMATCH}. A {@link ServerWorld} or a {@link ClientWorld} refuses a
 * session whose configuration was not made by this method.
 * </p>
 *
 * <p>
 * Each side builds its own schema, with its own factories (a host builds one for its server and one for its client).
 * Two schemas of the same registrations have the same hash and equal message types, so that a schema rebuilt
 * for the factories of a new world works with the sessions configured by the first one. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class ReplicationSchema
{
    /** Largest number of replicated trait types. */
    public static final int MAX_TRAITS = 64;
    /** Largest number of digital actions in the input layout. */
    public static final int MAX_DIGITAL_ACTIONS = 64;
    /** Largest number of analog actions in the input layout. */
    public static final int MAX_ANALOG_ACTIONS = 16;
    /** Registry id of the message type of the snapshots. */
    static final String SNAPSHOT_TYPE_ID = "lionengine:snapshot";
    /** Registry id of the message type of the inputs of the clients: snapshot acknowledgement and input frames. */
    static final String INPUT_TYPE_ID = "lionengine:input";

    /** Number of message types of {@code multiplayer}, registered before the game types. */
    private static final int MULTIPLAYER_TYPES = 2;
    /** Kind byte of a replicated trait in the hash. */
    private static final int KIND_TRAIT = 1;
    /** Kind byte of an object type in the hash. */
    private static final int KIND_OBJECT_TYPE = 2;
    /** Kind byte of a predicted object type in the hash. */
    private static final int KIND_PREDICTED_TYPE = 3;
    /** Kind byte of a digital action in the hash. */
    private static final int KIND_DIGITAL_ACTION = 4;
    /** Kind byte of an analog action in the hash. */
    private static final int KIND_ANALOG_ACTION = 5;
    /** Name of the argument in the message of a check. */
    private static final String CONFIGURATION_NAME = "Configuration";
    /** Name of the argument in the message of a check. */
    private static final String GAME_MESSAGE_TYPES_NAME = "Game message types";

    /** The replicated traits, by rank. */
    private final ReplicatedTrait<?>[] traits;
    /** The object type ids, by rank. */
    private final String[] typeIds;
    /** The factory of each object type. */
    private final ReplicatedTypeFactory[] factories;
    /** The predicted flag of each object type. */
    private final boolean[] predicted;
    /** The input action layout. */
    private final List<Action> actions;
    /** The layout of the input frames. */
    private final InputLayout layout;
    /** The hash of the registrations. */
    private final int hash;
    /** The message type of the snapshots. */
    private final MessageType<SnapshotMessage> snapshotType;
    /** The message type of the inputs. */
    private final MessageType<InputMessage> inputType;

    /**
     * Creates a schema from the copies made by its builder.
     *
     * @param traits The replicated traits, owned by the schema.
     * @param typeIds The object type ids, owned by the schema.
     * @param factories The factories, owned by the schema.
     * @param predicted The predicted flags, owned by the schema.
     * @param actions The input action layout, immutable.
     */
    ReplicationSchema(ReplicatedTrait<?>[] traits,
                      String[] typeIds,
                      ReplicatedTypeFactory[] factories,
                      boolean[] predicted,
                      List<Action> actions)
    {
        this.traits = traits;
        this.typeIds = typeIds;
        this.factories = factories;
        this.predicted = predicted;
        this.actions = actions;
        layout = new InputLayout(actions);
        hash = computeHash();
        snapshotType = new MessageType<>(SNAPSHOT_TYPE_ID, Delivery.UNRELIABLE_FRAGMENTED, new SnapshotCodec());
        inputType = new MessageType<>(INPUT_TYPE_ID, Delivery.UNRELIABLE_FRAGMENTED, new InputCodec(layout));
    }

    /**
     * Returns the 32-bit FNV-1a hash of the registrations: for each trait in order, the kind byte {@code 1}, the UTF-8
     * bytes of its id and a {@code 0} byte; then for each object type in order, the kind byte {@code 2} ({@code 3} when
     * predicted), its id and a {@code 0} byte; then for each action in order, the kind byte {@code 4} (digital) or
     * {@code 5} (analog), its id as one byte, its name and a {@code 0} byte.
     *
     * @return The hash, the same on every side for the same registrations.
     */
    public int hash()
    {
        return hash;
    }

    /**
     * Returns a server configuration for this schema: a copy holding the schema hash as its extra content hash and the
     * message types of the snapshots and of the inputs followed by the game types (commands included), replacing the
     * types registered before.
     *
     * @param config The configuration (never {@code null}).
     * @param gameTypes The game message types, in registration order (never {@code null}), the same on the clients.
     * @return The configuration to create the {@code NetworkServer} with.
     * @throws IllegalArgumentException If an argument is {@code null}, or the game types are refused by
     *             {@link ServerConfig#withMessageTypes(MessageType...)} (a {@code null} or repeated type, an id given
     *             twice, {@value #SNAPSHOT_TYPE_ID} and {@value #INPUT_TYPE_ID} included).
     */
    public ServerConfig configure(ServerConfig config, MessageType<?>... gameTypes)
    {
        Checks.notNull(config, CONFIGURATION_NAME);
        Checks.notNull(gameTypes, GAME_MESSAGE_TYPES_NAME);
        return config.withExtraContentHash(hash).withMessageTypes(withSnapshot(gameTypes));
    }

    /**
     * Returns a client configuration for this schema: a copy holding the schema hash as its extra content hash and the
     * message types of the snapshots and of the inputs followed by the game types (commands included), replacing the
     * types registered before.
     *
     * @param config The configuration (never {@code null}).
     * @param gameTypes The game message types, in registration order (never {@code null}), the same as the server.
     * @return The configuration to create the {@code NetworkClient} with.
     * @throws IllegalArgumentException If an argument is {@code null}, or the game types are refused by
     *             {@link ClientConfig#withMessageTypes(MessageType...)}.
     */
    public ClientConfig configure(ClientConfig config, MessageType<?>... gameTypes)
    {
        Checks.notNull(config, CONFIGURATION_NAME);
        Checks.notNull(gameTypes, GAME_MESSAGE_TYPES_NAME);
        return config.withExtraContentHash(hash).withMessageTypes(withSnapshot(gameTypes));
    }

    /**
     * Returns the number of replicated trait types.
     *
     * @return The count, in {@code [0, }{@value #MAX_TRAITS}{@code ]}.
     */
    int getTraitCount()
    {
        return traits.length;
    }

    /**
     * Returns the number of replicated object types.
     *
     * @return The count.
     */
    int getObjectTypeCount()
    {
        return typeIds.length;
    }

    /**
     * Tells whether an object type is predicted.
     *
     * @param typeId The object type id.
     * @return {@code true} if registered with {@link ReplicationSchemaBuilder#addPredictedObjectType}.
     * @throws IllegalArgumentException If the type is not registered.
     */
    boolean isPredicted(String typeId)
    {
        return predicted[checkedTypeRank(typeId)];
    }

    /**
     * Tells whether the object type of a rank is predicted.
     *
     * @param typeRank The object type rank, in {@code [0, getObjectTypeCount())}.
     * @return {@code true} if registered with {@link ReplicationSchemaBuilder#addPredictedObjectType}.
     */
    boolean isPredicted(int typeRank)
    {
        return predicted[typeRank];
    }

    /**
     * Returns the input action layout.
     *
     * @return The actions, in registration order, unmodifiable.
     */
    public List<Action> getActions()
    {
        return actions;
    }

    /**
     * Returns the layout of the input frames.
     *
     * @return The layout of {@link #getActions()}.
     */
    InputLayout getLayout()
    {
        return layout;
    }

    /**
     * Copies the replicated traits, by rank.
     *
     * @param into The array receiving them, {@link #getTraitCount()} long.
     */
    void copyTraits(ReplicatedTrait<?>[] into)
    {
        System.arraycopy(traits, 0, into, 0, traits.length);
    }

    /**
     * Finds the rank of a replicated trait, by equality.
     *
     * @param trait The trait (may be {@code null}).
     * @return The rank, or {@code -1} if not registered.
     */
    int rankOf(ReplicatedTrait<?> trait)
    {
        int rank = -1;
        for (int i = 0; rank < 0 && i < traits.length; i++)
        {
            if (traits[i].equals(trait))
            {
                rank = i;
            }
        }
        return rank;
    }

    /**
     * Returns the rank of an object type.
     *
     * @param typeId The object type id.
     * @return The rank.
     * @throws IllegalArgumentException If the type is not registered.
     */
    int checkedTypeRank(String typeId)
    {
        int rank = -1;
        for (int i = 0; rank < 0 && i < typeIds.length; i++)
        {
            if (typeIds[i].equals(typeId))
            {
                rank = i;
            }
        }
        if (rank < 0)
        {
            throw new IllegalArgumentException("Object type not in the schema: " + typeId);
        }
        return rank;
    }

    /**
     * Returns the id of an object type.
     *
     * @param rank The rank, in {@code [0, getObjectTypeCount())}.
     * @return The id.
     */
    String getTypeId(int rank)
    {
        return typeIds[rank];
    }

    /**
     * Returns the factory of an object type.
     *
     * @param rank The rank, in {@code [0, getObjectTypeCount())}.
     * @return The factory.
     */
    ReplicatedTypeFactory getFactory(int rank)
    {
        return factories[rank];
    }

    /**
     * Returns the message type of the snapshots.
     *
     * @return The type, registered by the configurations of this schema.
     */
    MessageType<SnapshotMessage> getSnapshotType()
    {
        return snapshotType;
    }

    /**
     * Returns the message type of the inputs of the clients.
     *
     * @return The type, registered by the configurations of this schema.
     */
    MessageType<InputMessage> getInputType()
    {
        return inputType;
    }

    /**
     * Returns the message types of a configuration: the snapshots, the inputs, then the game types.
     *
     * @param gameTypes The game types.
     * @return The types.
     */
    private MessageType<?>[] withSnapshot(MessageType<?>[] gameTypes)
    {
        final MessageType<?>[] types = new MessageType<?>[gameTypes.length + MULTIPLAYER_TYPES];
        types[0] = snapshotType;
        types[1] = inputType;
        System.arraycopy(gameTypes, 0, types, MULTIPLAYER_TYPES, gameTypes.length);
        return types;
    }

    /**
     * Computes the hash of the registrations.
     *
     * @return The hash.
     */
    private int computeHash()
    {
        final ContentHash registrations = new ContentHash();
        for (final ReplicatedTrait<?> trait : traits)
        {
            registrations.addByte(KIND_TRAIT);
            registrations.addText(trait.id());
        }
        for (int i = 0; i < typeIds.length; i++)
        {
            final int kind;
            if (predicted[i])
            {
                kind = KIND_PREDICTED_TYPE;
            }
            else
            {
                kind = KIND_OBJECT_TYPE;
            }
            registrations.addByte(kind);
            registrations.addText(typeIds[i]);
        }
        for (int i = 0; i < actions.size(); i++)
        {
            final Action action = actions.get(i);
            final int kind;
            if (action.kind() == ActionKind.DIGITAL)
            {
                kind = KIND_DIGITAL_ACTION;
            }
            else
            {
                kind = KIND_ANALOG_ACTION;
            }
            registrations.addByte(kind);
            registrations.addByte(action.id());
            registrations.addText(action.name());
        }
        return registrations.get();
    }
}
