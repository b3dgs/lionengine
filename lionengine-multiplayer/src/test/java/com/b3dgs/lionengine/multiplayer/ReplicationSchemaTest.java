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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.MessageCodec;
import com.b3dgs.lionengine.network.MessageType;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetReader;
import com.b3dgs.lionengine.network.NetWriter;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Test the replication schema and its builder: the registration hash against an independent FNV-1a, the refusals and
 * limits of the builder, the accessors, the session configuration, the refusal of a client with another schema, and
 * the replicated trait ids (REQ-MP-005, ADR-0038, ADR-0113).
 */
final class ReplicationSchemaTest
{
    /** First value of an FNV-1a hash of 32 bits. */
    private static final int OFFSET_BASIS = 0x811C9DC5;
    /** Prime of an FNV-1a hash of 32 bits. */
    private static final int PRIME = 0x01000193;
    /** Game id of the configurations. */
    private static final String GAME = "test:arena";
    /** Id of the first trait. */
    private static final String ID_ONE = "test:one";
    /** Id of the second trait. */
    private static final String ID_TWO = "test:two";
    /** Id of the first object type. */
    private static final String BALL = "test:ball";
    /** Id of the second object type, predicted. */
    private static final String CRATE = "test:crate";
    /** Id of an object type outside the schemas. */
    private static final String UNKNOWN = "test:unknown";
    /** Largest steps a join takes. */
    private static final int JOIN_STEPS = 10;

    /** The trait type of the first trait. */
    private static final TraitType<Object> TYPE_ONE = newType();
    /** The trait type of the second trait. */
    private static final TraitType<Object> TYPE_TWO = newType();
    /** The codec of the traits. */
    private static final TraitCodec<Object> CODEC = new NoCodec();
    /** The factory of the types. */
    private static final ReplicatedTypeFactory FACTORY = (objectId, ownerId) ->
    {
        // Never called: the schemas of these tests only describe registrations.
    };
    /** The first trait. */
    private static final ReplicatedTrait<Object> ONE = new ReplicatedTrait<>(ID_ONE, TYPE_ONE, CODEC);
    /** The second trait. */
    private static final ReplicatedTrait<Object> TWO = new ReplicatedTrait<>(ID_TWO, TYPE_TWO, CODEC);
    /** A first game message type. */
    private static final MessageType<Integer> GAME_A = new MessageType<>("test:a", Delivery.RELIABLE, new IntCodec());
    /** A second game message type. */
    private static final MessageType<Integer> GAME_B = new MessageType<>("test:b",
                                                                         Delivery.UNRELIABLE,
                                                                         new IntCodec());

    /**
     * Creates a trait type.
     *
     * @return A new trait type, distinct from the others.
     */
    private static TraitType<Object> newType()
    {
        return new TraitType<>()
        {
            @Override
            public Object create()
            {
                return new Object();
            }

            @Override
            public void reset(Object trait)
            {
                // Nothing to reset.
            }
        };
    }

    /**
     * Creates a list of digital actions with the ids and names {@code d0, d1, ...}.
     *
     * @param count The number of actions.
     * @return The actions.
     */
    private static List<Action> digital(int count)
    {
        final List<Action> actions = new ArrayList<>();
        for (int i = 0; i < count; i++)
        {
            actions.add(new Action(i, "d" + i, ActionKind.DIGITAL));
        }
        return actions;
    }

    /**
     * Adds analog actions with the ids from a first id and the names {@code a0, a1, ...}.
     *
     * @param actions The actions to complete.
     * @param count The number of actions to add.
     * @param firstId The id of the first.
     * @return The actions.
     */
    private static List<Action> addAnalog(List<Action> actions, int count, int firstId)
    {
        for (int i = 0; i < count; i++)
        {
            actions.add(new Action(firstId + i, "a" + i, ActionKind.ANALOG));
        }
        return actions;
    }

    /**
     * Creates a builder holding a number of traits, each with its own trait type.
     *
     * @param count The number of traits.
     * @return The builder.
     */
    private static ReplicationSchemaBuilder traits(int count)
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();
        for (int i = 0; i < count; i++)
        {
            builder.addTrait(new ReplicatedTrait<>("test:t" + i, newType(), CODEC));
        }
        return builder;
    }

    /**
     * Registers an object type, predicted or not.
     *
     * @param builder The builder.
     * @param id The type id.
     * @param factory The factory.
     * @param predicted {@code true} to register it predicted.
     * @return The builder.
     */
    private static ReplicationSchemaBuilder addType(ReplicationSchemaBuilder builder,
                                                    String id,
                                                    ReplicatedTypeFactory factory,
                                                    boolean predicted)
    {
        final ReplicationSchemaBuilder result;
        if (predicted)
        {
            result = builder.addPredictedObjectType(id, factory);
        }
        else
        {
            result = builder.addObjectType(id, factory);
        }
        return result;
    }

    /**
     * Creates the base schema.
     *
     * @return The schema.
     */
    private static ReplicationSchema base()
    {
        return new Spec().build();
    }

    /**
     * Creates the base server configuration.
     *
     * @return The configuration.
     */
    private static ServerConfig serverConfig()
    {
        return new ServerConfig("Test", GAME, 1);
    }

    /**
     * Creates the base client configuration.
     *
     * @return The configuration.
     */
    private static ClientConfig clientConfig()
    {
        return new ClientConfig(NetAddress.parse("127.0.0.1", 7000), "Ann", GAME, 1);
    }

    /**
     * The registrations of a schema, written as lists so that a variant changes one, and their hash computed
     * independently of the code under test.
     */
    private static final class Spec
    {
        /** The traits. */
        final List<ReplicatedTrait<?>> traits = new ArrayList<>(List.of(ONE, TWO));
        /** The object type ids. */
        final List<String> typeIds = new ArrayList<>(List.of(BALL, CRATE));
        /** The predicted flags of the types. */
        final List<Boolean> predicted = new ArrayList<>(List.of(Boolean.FALSE, Boolean.TRUE));
        /** The actions. */
        final List<Action> actions = new ArrayList<>(List.of(new Action(0, "jump", ActionKind.DIGITAL),
                                                             new Action(1, "fire", ActionKind.DIGITAL),
                                                             new Action(2, "move", ActionKind.ANALOG)));

        /**
         * Creates the registrations of the base schema.
         */
        Spec()
        {
            super();
        }

        /**
         * Builds the schema of the registrations.
         *
         * @return The schema.
         */
        ReplicationSchema build()
        {
            final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();
            for (final ReplicatedTrait<?> trait : traits)
            {
                builder.addTrait(trait);
            }
            for (int i = 0; i < typeIds.size(); i++)
            {
                addType(builder, typeIds.get(i), FACTORY, predicted.get(i).booleanValue());
            }
            return builder.setActions(actions).build();
        }

        /**
         * Computes the FNV-1a hash of the documented bytes: for each trait, {@code 1}, its UTF-8 id and {@code 0}; for
         * each object type, {@code 2} ({@code 3} if predicted), its id and {@code 0}; for each action, {@code 4}
         * (digital) or {@code 5} (analog), its id as one byte, its name and {@code 0}.
         *
         * @return The hash.
         */
        int expectedHash()
        {
            final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            for (final ReplicatedTrait<?> trait : traits)
            {
                bytes.write(1);
                bytes.writeBytes(trait.id().getBytes(StandardCharsets.UTF_8));
                bytes.write(0);
            }
            for (int i = 0; i < typeIds.size(); i++)
            {
                bytes.write(predicted.get(i).booleanValue() ? 3 : 2);
                bytes.writeBytes(typeIds.get(i).getBytes(StandardCharsets.UTF_8));
                bytes.write(0);
            }
            for (final Action action : actions)
            {
                bytes.write(action.kind() == ActionKind.DIGITAL ? 4 : 5);
                bytes.write(action.id());
                bytes.writeBytes(action.name().getBytes(StandardCharsets.UTF_8));
                bytes.write(0);
            }
            int hash = OFFSET_BASIS;
            for (final byte data : bytes.toByteArray())
            {
                hash ^= data & 0xFF;
                hash *= PRIME;
            }
            return hash;
        }
    }

    /**
     * A change of one registration of the base schema.
     */
    private enum Variant
    {
        /** The order of the traits. */
        TRAIT_ORDER(spec -> Collections.reverse(spec.traits)),
        /** The id of a trait. */
        TRAIT_ID(spec -> spec.traits.set(0, new ReplicatedTrait<>("test:uno", TYPE_ONE, CODEC))),
        /** A trait missing. */
        TRAIT_MISSING(spec -> spec.traits.remove(1)),
        /** The id of an object type. */
        TYPE_ID(spec -> spec.typeIds.set(0, "test:orb")),
        /** The order of the object types, with their flags. */
        TYPE_ORDER(spec ->
        {
            Collections.reverse(spec.typeIds);
            Collections.reverse(spec.predicted);
        }),
        /** The predicted flag of a type. */
        PREDICTED(spec -> spec.predicted.set(1, Boolean.FALSE)),
        /** The order of the actions. */
        ACTION_ORDER(spec -> Collections.swap(spec.actions, 0, 1)),
        /** The id of an action. */
        ACTION_ID(spec -> spec.actions.set(0, new Action(5, "jump", ActionKind.DIGITAL))),
        /** The name of an action. */
        ACTION_NAME(spec -> spec.actions.set(0, new Action(0, "leap", ActionKind.DIGITAL))),
        /** The kind of an action. */
        ACTION_KIND(spec -> spec.actions.set(2, new Action(2, "move", ActionKind.DIGITAL))),
        /** An extra action. */
        EXTRA_ACTION(spec -> spec.actions.add(new Action(3, "aim", ActionKind.ANALOG)));

        /** The change. */
        private final Consumer<Spec> change;

        /**
         * Creates a variant.
         *
         * @param change The change of the registrations.
         */
        Variant(Consumer<Spec> change)
        {
            this.change = change;
        }

        /**
         * Creates the registrations of the variant.
         *
         * @return The registrations.
         */
        Spec spec()
        {
            final Spec spec = new Spec();
            change.accept(spec);
            return spec;
        }
    }

    /**
     * A codec that does nothing: the schemas of these tests are not replicated.
     */
    private static final class NoCodec implements TraitCodec<Object>
    {
        @Override
        public void write(Object trait, NetWriter writer)
        {
            // Nothing to write.
        }

        @Override
        public void read(NetReader reader, Object trait)
        {
            // Nothing to read.
        }
    }

    /**
     * A codec of the game message types.
     */
    private static final class IntCodec implements MessageCodec<Integer>
    {
        @Override
        public void write(NetWriter writer, Integer message)
        {
            writer.writeInt(message.intValue());
        }

        @Override
        public Integer read(NetReader reader)
        {
            return Integer.valueOf(reader.readInt());
        }
    }

    /**
     * A connection listener keeping the last change.
     */
    private static final class Recorder implements ConnectionListener
    {
        /** The last refusal. */
        RejectReason reject;

        /**
         * Creates a recorder.
         */
        Recorder()
        {
            super();
        }

        @Override
        public void onRejected(RejectReason reason, String text)
        {
            reject = reason;
        }
    }

    /**
     * The hash of an empty schema is the FNV-1a offset basis, and the base schema follows the documented bytes.
     */
    @Test
    void testHashDocumentedBytes()
    {
        final ReplicationSchema empty = new ReplicationSchemaBuilder().build();
        final Spec spec = new Spec();

        assertEquals(OFFSET_BASIS, empty.hash());
        assertEquals(spec.expectedHash(), spec.build().hash());
    }

    /**
     * Each change of a registration changes the hash, which follows the documented bytes.
     *
     * @param variant The change.
     */
    @ParameterizedTest
    @EnumSource(Variant.class)
    void testHashChanges(Variant variant)
    {
        final Spec spec = variant.spec();
        final int hash = spec.build().hash();

        assertEquals(spec.expectedHash(), hash);
        assertNotEquals(base().hash(), hash);
    }

    /**
     * The hashes of the base schema and of every variant are all distinct.
     */
    @Test
    void testHashesDistinct()
    {
        final Set<Integer> hashes = new HashSet<>();
        hashes.add(Integer.valueOf(base().hash()));
        for (final Variant variant : Variant.values())
        {
            hashes.add(Integer.valueOf(variant.spec().build().hash()));
        }

        assertEquals(Variant.values().length + 1, hashes.size());
    }

    /**
     * Other factories, codecs and trait types with the same ids give the same hash.
     */
    @Test
    void testHashIgnoresFactoriesAndCodecs()
    {
        final ReplicationSchema other = new ReplicationSchemaBuilder().addTrait(new ReplicatedTrait<>(ID_ONE,
                                                                                                       newType(),
                                                                                                       new NoCodec()))
                                                                      .addTrait(new ReplicatedTrait<>(ID_TWO,
                                                                                                      newType(),
                                                                                                      new NoCodec()))
                                                                      .addObjectType(BALL, (id, owner) ->
                                                                      {
                                                                          // Another factory.
                                                                      })
                                                                      .addPredictedObjectType(CRATE, new TagFactory())
                                                                      .setActions(new Spec().actions)
                                                                      .build();

        assertEquals(base().hash(), other.hash());
    }

    /**
     * A null trait is refused.
     */
    @Test
    void testNullTrait()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();

        assertThrows(IllegalArgumentException.class, () -> builder.addTrait(null));
    }

    /**
     * A trait id already registered is refused.
     */
    @Test
    void testTraitIdTaken()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder().addTrait(ONE);
        final ReplicatedTrait<Object> sameId = new ReplicatedTrait<>(ID_ONE, TYPE_TWO, CODEC);

        assertThrows(IllegalArgumentException.class, () -> builder.addTrait(sameId));
    }

    /**
     * A trait type already registered by another id is refused.
     */
    @Test
    void testTraitTypeTaken()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder().addTrait(ONE);
        final ReplicatedTrait<Object> sameType = new ReplicatedTrait<>("test:other", TYPE_ONE, CODEC);

        assertThrows(IllegalArgumentException.class, () -> builder.addTrait(sameType));
    }

    /**
     * Sixty-four traits are accepted, the sixty-fifth is refused.
     */
    @Test
    void testTraitLimit()
    {
        final ReplicationSchemaBuilder builder = traits(ReplicationSchema.MAX_TRAITS);
        final ReplicatedTrait<Object> extra = new ReplicatedTrait<>("test:extra", newType(), CODEC);

        assertEquals(ReplicationSchema.MAX_TRAITS, builder.build().getTraitCount());
        assertThrows(IllegalArgumentException.class, () -> builder.addTrait(extra));
    }

    /**
     * An object type id that is not a registry id is refused, predicted or not.
     *
     * @param predicted {@code true} to register the type predicted.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testInvalidTypeId(boolean predicted)
    {
        for (final String id : new String[]
        {
            null, "", "abc", "A:b", ":b", "a:", "a:b:c"
        })
        {
            final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();

            assertThrows(IllegalArgumentException.class, () -> addType(builder, id, FACTORY, predicted), id);
        }
    }

    /**
     * An object type id already registered is refused, predicted or not.
     *
     * @param predicted {@code true} to register the second type predicted.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testDuplicateTypeId(boolean predicted)
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder().addObjectType(BALL, FACTORY);

        assertThrows(IllegalArgumentException.class, () -> addType(builder, BALL, FACTORY, predicted));
    }

    /**
     * A null factory is refused, predicted or not.
     *
     * @param predicted {@code true} to register the type predicted.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        false, true
    })
    void testNullFactory(boolean predicted)
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();

        assertThrows(IllegalArgumentException.class, () -> addType(builder, BALL, null, predicted));
    }

    /**
     * A null action list is refused.
     */
    @Test
    void testNullActions()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();

        assertThrows(IllegalArgumentException.class, () -> builder.setActions(null));
    }

    /**
     * A null action in the list is refused.
     */
    @Test
    void testNullAction()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();
        final List<Action> actions = Arrays.asList(new Action(0, "jump", ActionKind.DIGITAL), null);

        assertThrows(IllegalArgumentException.class, () -> builder.setActions(actions));
    }

    /**
     * Two actions with the same id are refused.
     */
    @Test
    void testDuplicateActionId()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();
        final List<Action> actions = List.of(new Action(0, "jump", ActionKind.DIGITAL),
                                             new Action(0, "fire", ActionKind.ANALOG));

        assertThrows(IllegalArgumentException.class, () -> builder.setActions(actions));
    }

    /**
     * Two actions with the same name are refused.
     */
    @Test
    void testDuplicateActionName()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();
        final List<Action> actions = List.of(new Action(0, "jump", ActionKind.DIGITAL),
                                             new Action(1, "jump", ActionKind.DIGITAL));

        assertThrows(IllegalArgumentException.class, () -> builder.setActions(actions));
    }

    /**
     * More than 64 digital actions are refused.
     */
    @Test
    void testTooManyDigitalActions()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();
        final List<Action> actions = digital(ReplicationSchema.MAX_DIGITAL_ACTIONS + 1);

        assertThrows(IllegalArgumentException.class, () -> builder.setActions(actions));
    }

    /**
     * More than 16 analog actions are refused.
     */
    @Test
    void testTooManyAnalogActions()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder();
        final List<Action> actions = addAnalog(new ArrayList<>(), ReplicationSchema.MAX_ANALOG_ACTIONS + 1, 0);

        assertThrows(IllegalArgumentException.class, () -> builder.setActions(actions));
    }

    /**
     * Sixty-four digital and sixteen analog actions are accepted.
     */
    @Test
    void testActionLimits()
    {
        final List<Action> actions = addAnalog(digital(ReplicationSchema.MAX_DIGITAL_ACTIONS),
                                               ReplicationSchema.MAX_ANALOG_ACTIONS,
                                               ReplicationSchema.MAX_DIGITAL_ACTIONS);

        final ReplicationSchema schema = new ReplicationSchemaBuilder().setActions(actions).build();

        assertEquals(actions, schema.getActions());
    }

    /**
     * Setting the actions replaces the layout set before.
     */
    @Test
    void testActionsReplaced()
    {
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder().setActions(digital(3));
        final List<Action> second = digital(1);

        final ReplicationSchema schema = builder.setActions(second).build();

        assertEquals(second, schema.getActions());
    }

    /**
     * The action list is copied: changing the source afterwards changes nothing.
     */
    @Test
    void testActionsCopied()
    {
        final List<Action> actions = digital(2);
        final ReplicationSchemaBuilder builder = new ReplicationSchemaBuilder().setActions(actions);
        final int hash = builder.build().hash();
        actions.add(new Action(9, "extra", ActionKind.DIGITAL));

        final ReplicationSchema schema = builder.build();

        assertEquals(2, schema.getActions().size());
        assertEquals(hash, schema.hash());
    }

    /**
     * The actions of a schema are unmodifiable.
     */
    @Test
    void testActionsUnmodifiable()
    {
        final List<Action> actions = base().getActions();
        final Action extra = new Action(9, "extra", ActionKind.DIGITAL);

        assertThrows(UnsupportedOperationException.class, () -> actions.add(extra));
    }

    /**
     * The counts, the predicted flags and the ranks of the base schema.
     */
    @Test
    void testAccessors()
    {
        final ReplicationSchema schema = base();

        assertEquals(2, schema.getTraitCount());
        assertEquals(2, schema.getObjectTypeCount());
        assertFalse(schema.isPredicted(BALL));
        assertTrue(schema.isPredicted(CRATE));
        assertEquals(0, schema.rankOf(ONE));
        assertEquals(1, schema.rankOf(TWO));
        assertEquals(0, schema.checkedTypeRank(BALL));
        assertEquals(1, schema.checkedTypeRank(CRATE));
        assertEquals(CRATE, schema.getTypeId(1));
    }

    /**
     * A trait is found by equality, and an unknown or null trait has no rank.
     */
    @Test
    void testRankOf()
    {
        final ReplicationSchema schema = base();
        final ReplicatedTrait<Object> equal = new ReplicatedTrait<>(ID_TWO, TYPE_TWO, CODEC);
        final ReplicatedTrait<Object> other = new ReplicatedTrait<>("test:other", newType(), CODEC);

        assertEquals(1, schema.rankOf(equal));
        assertEquals(-1, schema.rankOf(other));
        assertEquals(-1, schema.rankOf(null));
    }

    /**
     * An object type outside the schema is refused.
     */
    @Test
    void testUnknownType()
    {
        final ReplicationSchema schema = base();

        assertThrows(IllegalArgumentException.class, () -> schema.isPredicted(UNKNOWN));
        assertThrows(IllegalArgumentException.class, () -> schema.checkedTypeRank(UNKNOWN));
    }

    /**
     * A server configuration holds the schema hash, the snapshot and acknowledgement types before the game types.
     */
    @Test
    void testConfigureServer()
    {
        final ReplicationSchema schema = base();

        final ServerConfig config = schema.configure(serverConfig(), GAME_A, GAME_B);

        assertEquals(schema.hash(), config.getExtraContentHash());
        assertTrue(config.isRegistered(schema.getSnapshotType()));
        assertTrue(config.isRegistered(schema.getInputType()));
        assertTrue(config.isRegistered(GAME_A));
        assertTrue(config.isRegistered(GAME_B));
        assertFalse(schema.configure(serverConfig()).isRegistered(GAME_A));
        assertTrue(schema.configure(serverConfig()).isRegistered(schema.getInputType()));
    }

    /**
     * A client configuration holds the schema hash, the snapshot and acknowledgement types before the game types.
     */
    @Test
    void testConfigureClient()
    {
        final ReplicationSchema schema = base();

        final ClientConfig config = schema.configure(clientConfig(), GAME_A, GAME_B);

        assertEquals(schema.hash(), config.getExtraContentHash());
        assertTrue(config.isRegistered(schema.getSnapshotType()));
        assertTrue(config.isRegistered(schema.getInputType()));
        assertTrue(config.isRegistered(GAME_A));
        assertTrue(config.isRegistered(GAME_B));
        assertFalse(schema.configure(clientConfig()).isRegistered(GAME_A));
        assertTrue(schema.configure(clientConfig()).isRegistered(schema.getInputType()));
    }

    /**
     * The server and the client configurations of one schema and the same game types have the same content hash.
     */
    @Test
    void testConfigureSameContentHash()
    {
        final ReplicationSchema schema = base();

        final ServerConfig server = schema.configure(serverConfig(), GAME_A, GAME_B);
        final ClientConfig client = schema.configure(clientConfig(), GAME_A, GAME_B);

        assertEquals(server.getContentHash(), client.getContentHash());
        assertNotEquals(schema.configure(serverConfig(), GAME_A).getContentHash(), server.getContentHash());
    }

    /**
     * A null server configuration is refused.
     */
    @Test
    void testConfigureServerNullConfig()
    {
        final ReplicationSchema schema = base();

        assertThrows(IllegalArgumentException.class, () -> schema.configure((ServerConfig) null, GAME_A));
    }

    /**
     * A null array of game types is refused for a server.
     */
    @Test
    void testConfigureServerNullTypes()
    {
        final ReplicationSchema schema = base();
        final ServerConfig config = serverConfig();

        assertThrows(IllegalArgumentException.class, () -> schema.configure(config, (MessageType<?>[]) null));
    }

    /**
     * A null client configuration is refused.
     */
    @Test
    void testConfigureClientNullConfig()
    {
        final ReplicationSchema schema = base();

        assertThrows(IllegalArgumentException.class, () -> schema.configure((ClientConfig) null, GAME_A));
    }

    /**
     * A null array of game types is refused for a client.
     */
    @Test
    void testConfigureClientNullTypes()
    {
        final ReplicationSchema schema = base();
        final ClientConfig config = clientConfig();

        assertThrows(IllegalArgumentException.class, () -> schema.configure(config, (MessageType<?>[]) null));
    }

    /**
     * A game type with the id of the snapshots is refused, on both sides.
     */
    @Test
    void testConfigureSnapshotIdTaken()
    {
        final ReplicationSchema schema = base();
        final MessageType<Integer> clash = new MessageType<>(ReplicationSchema.SNAPSHOT_TYPE_ID,
                                                             Delivery.UNRELIABLE,
                                                             new IntCodec());
        final ServerConfig server = serverConfig();
        final ClientConfig client = clientConfig();

        assertThrows(IllegalArgumentException.class, () -> schema.configure(server, clash));
        assertThrows(IllegalArgumentException.class, () -> schema.configure(client, clash));
    }

    /**
     * Two schemas of the same registrations have equal snapshot and input message types, both cut into fragments; a
     * schema of other actions has another input type.
     */
    @Test
    void testSnapshotTypeEqual()
    {
        assertEquals(base().getSnapshotType(), new Spec().build().getSnapshotType());
        assertEquals(ReplicationSchema.SNAPSHOT_TYPE_ID, base().getSnapshotType().id());
        assertEquals(Delivery.UNRELIABLE_FRAGMENTED, base().getSnapshotType().delivery());
        assertEquals(base().getInputType(), new Spec().build().getInputType());
        assertEquals(ReplicationSchema.INPUT_TYPE_ID, base().getInputType().id());
        assertEquals(Delivery.UNRELIABLE_FRAGMENTED, base().getInputType().delivery());
        final Spec other = new Spec();
        other.actions.add(new Action(3, "aim", ActionKind.ANALOG));
        assertNotEquals(base().getInputType(), other.build().getInputType());
        assertEquals(base().getLayout(), new Spec().build().getLayout());
    }

    /**
     * A client whose schema has another trait order is refused at join with a content mismatch.
     */
    @Test
    void testContentMismatchAtJoin()
    {
        final ReplicationSchema other = new ReplicationSchemaBuilder().addTrait(TestTraits.MOVE)
                                                                      .addTrait(TestTraits.TRANSFORM)
                                                                      .addTrait(TestTraits.GRAVITY)
                                                                      .addTrait(TestTraits.JUMP)
                                                                      .addTrait(TestTraits.COLLIDE)
                                                                      .addTrait(TestTraits.LIFETIME)
                                                                      .addObjectType(TestTraits.BALL, FACTORY)
                                                                      .addPredictedObjectType(TestTraits.CRATE,
                                                                                              FACTORY)
                                                                      .build();
        final Recorder recorder = new Recorder();
        try (ReplicationRig rig = new ReplicationRig())
        {
            final ClientConfig config = new ClientConfig(rig.getAddress(),
                                                         "Dan",
                                                         ReplicationRig.GAME,
                                                         ReplicationRig.VERSION);
            final NetworkClient client = new NetworkClient(other.configure(config),
                                                           rig.getNetwork().open(UdpTransport.EPHEMERAL_PORT),
                                                           rig.getTime());
            client.addConnectionListener(recorder);
            client.connect();
            for (int i = 0; i < JOIN_STEPS; i++)
            {
                rig.step();
                client.update();
            }
            client.close();

            assertEquals(RejectReason.CONTENT_MISMATCH, recorder.reject);
            assertEquals(ConnectionState.DISCONNECTED, client.getState());
            assertEquals(0, rig.getServer().session.getPlayers().size());
        }
    }

    /**
     * An invalid replicated trait id is refused.
     *
     * @param id The id.
     */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings =
    {
        "", "abc", ":a", "a:", "A:b", "a:B", "1a:b", "a:b c", "a:b:c", "_a:b"
    })
    void testInvalidTraitId(String id)
    {
        assertThrows(IllegalArgumentException.class, () -> new ReplicatedTrait<>(id, TYPE_ONE, CODEC));
    }

    /**
     * A valid replicated trait id is accepted and is its text.
     *
     * @param id The id.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "a:b", "a1_-:b2-_"
    })
    void testValidTraitId(String id)
    {
        final ReplicatedTrait<Object> trait = new ReplicatedTrait<>(id, TYPE_ONE, CODEC);

        assertEquals(id, trait.id());
        assertEquals(id, trait.toString());
    }

    /**
     * A null trait type is refused.
     */
    @Test
    void testTraitNullType()
    {
        assertThrows(IllegalArgumentException.class, () -> new ReplicatedTrait<>(ID_ONE, null, CODEC));
    }

    /**
     * A null codec is refused.
     */
    @Test
    void testTraitNullCodec()
    {
        assertThrows(IllegalArgumentException.class, () -> new ReplicatedTrait<>(ID_ONE, TYPE_ONE, null));
    }
}
