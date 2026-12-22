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
package com.b3dgs.lionengine.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the game message types: their checks, their registration in the configurations (order, ranks, limits) and the
 * content hash over them, against an independent computation (REQ-NET-005, REQ-NET-011, ADR-0039 section 8, ADR-0103
 * decision 5, ADR-0109).
 */
final class MessageTypeTest
{
    /** Offset basis of the 32-bit FNV-1a hash. */
    private static final int OFFSET_BASIS = 0x811C_9DC5;
    /** Prime of the 32-bit FNV-1a hash. */
    private static final int PRIME = 0x0100_0193;
    /** Extra content hash of the tests. */
    private static final int EXTRA = 0x1234_5678;

    /**
     * Computes the 32-bit FNV-1a hash of bytes, independently of the module.
     *
     * @param bytes The bytes.
     * @return The hash.
     */
    private static int fnv(byte[] bytes)
    {
        int hash = OFFSET_BASIS;
        for (final byte value : bytes)
        {
            hash ^= value & 0xFF;
            hash *= PRIME;
        }
        return hash;
    }

    /**
     * Appends the hashed bytes of a type.
     *
     * @param bytes The bytes.
     * @param id The id of the type.
     * @param delivery The position of its delivery.
     */
    private static void append(ByteArrayOutputStream bytes, String id, int delivery)
    {
        bytes.writeBytes(id.getBytes(StandardCharsets.UTF_8));
        bytes.write(0);
        bytes.write(delivery);
    }

    /**
     * Creates a type with a codec of texts.
     *
     * @param id The id.
     * @param delivery The delivery.
     * @return The type.
     */
    private static MessageType<String> type(String id, Delivery delivery)
    {
        return new MessageType<>(id, delivery, TestMessages.TEXT.codec());
    }

    /**
     * A type keeps its id, delivery and codec.
     */
    @Test
    void testType()
    {
        final MessageType<String> type = type("game:say", Delivery.RELIABLE);

        assertEquals("game:say", type.id());
        assertEquals(Delivery.RELIABLE, type.delivery());
        assertSame(TestMessages.TEXT.codec(), type.codec());
        assertEquals("game:say (RELIABLE)", type.toString());
    }

    /**
     * An id that is not a registry id is refused.
     *
     * @param id The id.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "say", ":say", "game:", "Game:say", "game:Say", "1game:say", "game:say:loud", "game :say", "gàme:say"
    })
    void testInvalidId(String id)
    {
        final MessageCodec<String> codec = TestMessages.TEXT.codec();

        assertThrows(IllegalArgumentException.class, () -> new MessageType<>(id, Delivery.RELIABLE, codec));
    }

    /**
     * A missing argument is refused.
     */
    @Test
    void testMissing()
    {
        final MessageCodec<String> codec = TestMessages.TEXT.codec();

        assertThrows(IllegalArgumentException.class, () -> new MessageType<>(null, Delivery.RELIABLE, codec));
        assertThrows(IllegalArgumentException.class, () -> new MessageType<>("game:say", null, codec));
        final MessageCodec<String> none = null;
        assertThrows(IllegalArgumentException.class, () -> new MessageType<>("game:say", Delivery.RELIABLE, none));
    }

    /**
     * Each delivery numbers its types in registration order.
     */
    @Test
    void testRanks()
    {
        final MessageTypes types = MessageTypes.of(TestMessages.all());

        assertEquals(5, types.size());
        assertEquals(3, types.getReliableCount());
        assertEquals(2, types.getUnreliableCount());
        assertEquals(0, types.indexOf(TestMessages.TEXT));
        assertEquals(4, types.indexOf(TestMessages.COUNT));
        assertEquals(0, types.indexOf(type("test:text", Delivery.RELIABLE)));
        assertEquals(-1, types.indexOf(type("test:text", Delivery.UNRELIABLE)));
        assertEquals(-1, types.indexOf(type("test:other", Delivery.RELIABLE)));
        assertEquals(-1, types.indexOf(null));
        assertEquals(0, types.getRank(0));
        assertEquals(0, types.getRank(1));
        assertEquals(1, types.getRank(2));
        assertEquals(1, types.getRank(3));
        assertEquals(2, types.getRank(4));
        assertEquals(2, types.getReliableIndex(1));
        assertEquals(4, types.getReliableIndex(2));
        assertEquals(1, types.getUnreliableIndex(0));
        assertEquals(3, types.getUnreliableIndex(1));
        assertEquals("test:ping", types.getId(3));
        assertEquals(Delivery.UNRELIABLE, types.getDelivery(3));
    }

    /**
     * The registration copies the array given, so that a later change of it changes nothing.
     */
    @Test
    void testCopy()
    {
        final MessageType<?>[] array = TestMessages.all();
        final ServerConfig config = SessionRig.serverConfig().withMessageTypes(array);
        final int hash = config.getContentHash();
        array[0] = TestMessages.COUNT;

        assertEquals(hash, config.getContentHash());
        assertEquals(0, config.getMessageTypes().indexOf(TestMessages.TEXT));
    }

    /**
     * A missing array or type, and an id registered twice, are refused.
     */
    @Test
    void testInvalidRegistration()
    {
        final ServerConfig server = SessionRig.serverConfig();
        final MessageType<?>[] none = null;
        final MessageType<?>[] missing =
        {
            TestMessages.TEXT, null
        };
        final MessageType<?>[] twice =
        {
            TestMessages.TEXT, type("test:text", Delivery.UNRELIABLE)
        };

        assertThrows(IllegalArgumentException.class, () -> server.withMessageTypes(none));
        assertThrows(IllegalArgumentException.class, () -> server.withMessageTypes(missing));
        assertThrows(IllegalArgumentException.class, () -> server.withMessageTypes(twice));
    }

    /**
     * Up to 16,352 reliable types (a code of 2 bytes) and 255 unreliable types (the game streams) are accepted, one
     * more is refused.
     */
    @Test
    void testLimits()
    {
        final MessageType<?>[] reliable = new MessageType<?>[MessageTypes.MAX_RELIABLE + 1];
        for (int i = 0; i < reliable.length; i++)
        {
            reliable[i] = type("test:r" + i, Delivery.RELIABLE);
        }
        final MessageType<?>[] unreliable = new MessageType<?>[MessageTypes.MAX_UNRELIABLE + 1];
        for (int i = 0; i < unreliable.length; i++)
        {
            unreliable[i] = type("test:u" + i, Delivery.UNRELIABLE);
        }
        final MessageType<?>[] mostReliable = Arrays.copyOf(reliable, MessageTypes.MAX_RELIABLE);
        final MessageType<?>[] mostUnreliable = Arrays.copyOf(unreliable, MessageTypes.MAX_UNRELIABLE);
        final ClientConfig client = new ClientConfig(NetAddress.parse("127.0.0.1", 1), "Ann", SessionRig.GAME, 1);

        assertEquals(16_352, MessageTypes.MAX_RELIABLE);
        assertEquals(255, MessageTypes.MAX_UNRELIABLE);
        assertEquals(MessageTypes.MAX_RELIABLE, client.withMessageTypes(mostReliable).getMessageTypes().size());
        assertEquals(MessageTypes.MAX_UNRELIABLE, client.withMessageTypes(mostUnreliable).getMessageTypes().size());
        assertEquals(2, NetWriter.varIntBytes(MessageTypes.MAX_RELIABLE - 1 + Protocol.SESSION_KINDS));
        assertThrows(IllegalArgumentException.class, () -> client.withMessageTypes(reliable));
        assertThrows(IllegalArgumentException.class, () -> client.withMessageTypes(unreliable));
    }

    /**
     * Without type, the content hash is the hash of the 4 big-endian bytes of the extra content hash (batch 3).
     */
    @Test
    void testHashWithoutType()
    {
        final byte[] extra =
        {
            0x12, 0x34, 0x56, 0x78
        };

        assertEquals(fnv(extra), ContentHash.of(MessageTypes.NONE, EXTRA));
        assertEquals(fnv(extra), SessionRig.serverConfig().withExtraContentHash(EXTRA).getContentHash());
        assertEquals(0, SessionRig.serverConfig().getMessageTypes().size());
    }

    /**
     * The content hash covers each type in order (id bytes, a zero byte, the position of the delivery), then the extra
     * content hash; the server and the client compute the same value.
     */
    @Test
    void testHash()
    {
        final ByteArrayOutputStream expected = new ByteArrayOutputStream();
        append(expected, "test:text", 0);
        append(expected, "test:position", 1);
        append(expected, "test:blob", 0);
        append(expected, "test:ping", 1);
        append(expected, "test:count", 0);
        expected.write(0x12);
        expected.write(0x34);
        expected.write(0x56);
        expected.write(0x78);
        final ServerConfig server = SessionRig.serverConfig()
                                              .withExtraContentHash(EXTRA)
                                              .withMessageTypes(TestMessages.all());
        final ClientConfig client = new ClientConfig(NetAddress.parse("127.0.0.1", 1), "Ann", SessionRig.GAME, 1);
        final ClientConfig typed = client.withMessageTypes(TestMessages.all()).withExtraContentHash(EXTRA);

        assertEquals(fnv(expected.toByteArray()), server.getContentHash());
        assertEquals(server.getContentHash(), typed.getContentHash());
        assertEquals(5, server.getMessageTypes().size());
        assertEquals(5, typed.getMessageTypes().size());
    }

    /**
     * The fragmented unreliable delivery hashes its position {@code 2} and takes an unreliable stream rank, so that the
     * hashes of the other deliveries stay those of network batch 6 (ADR-0115).
     */
    @Test
    void testHashFragmented()
    {
        final ByteArrayOutputStream expected = new ByteArrayOutputStream();
        append(expected, "test:text", 0);
        append(expected, "test:burst", 2);
        append(expected, "test:ping", 1);
        expected.write(0);
        expected.write(0);
        expected.write(0);
        expected.write(0);
        final MessageType<byte[]> plain = new MessageType<>("test:burst",
                                                            Delivery.UNRELIABLE,
                                                            TestMessages.BURST.codec());
        final ServerConfig server = SessionRig.serverConfig()
                                              .withMessageTypes(TestMessages.TEXT,
                                                                TestMessages.BURST,
                                                                TestMessages.PING);
        final MessageTypes types = server.getMessageTypes();

        assertEquals(fnv(expected.toByteArray()), server.getContentHash());
        assertEquals(2, Delivery.UNRELIABLE_FRAGMENTED.ordinal());
        assertEquals(2, types.getUnreliableCount());
        assertEquals(0, types.getRank(1));
        assertEquals(1, types.getRank(2));
        assertEquals(1, types.getUnreliableIndex(0));
        assertEquals(-1, types.indexOf(plain));
    }

    /**
     * Another order, another delivery, another id or a type missing changes the content hash; registering again
     * replaces the types.
     */
    @Test
    void testHashChanges()
    {
        final ServerConfig base = SessionRig.serverConfig().withMessageTypes(TestMessages.TEXT, TestMessages.POSITION);
        final int hash = base.getContentHash();

        assertNotEquals(hash,
                        SessionRig.serverConfig()
                                  .withMessageTypes(TestMessages.POSITION, TestMessages.TEXT)
                                  .getContentHash());
        assertNotEquals(hash,
                        SessionRig.serverConfig()
                                  .withMessageTypes(TestMessages.TEXT, type("test:position", Delivery.RELIABLE))
                                  .getContentHash());
        assertNotEquals(hash,
                        SessionRig.serverConfig()
                                  .withMessageTypes(TestMessages.TEXT, type("test:place", Delivery.UNRELIABLE))
                                  .getContentHash());
        assertNotEquals(hash, SessionRig.serverConfig().withMessageTypes(TestMessages.TEXT).getContentHash());
        assertEquals(hash, base.withMessageTypes(TestMessages.TEXT, TestMessages.POSITION).getContentHash());
        assertEquals(SessionRig.serverConfig().getContentHash(), base.withMessageTypes().getContentHash());
        assertEquals(0, base.withMessageTypes().getMessageTypes().size());
    }

    /**
     * Both configurations tell the registered types, by equality; the client configuration of a server joins it: same
     * game, types, content and timeout.
     */
    @Test
    void testClientOfServer()
    {
        final ServerConfig server = SessionRig.serverConfig()
                                              .withExtraContentHash(EXTRA)
                                              .withTimeout(2.0)
                                              .withMessageTypes(TestMessages.TEXT);
        final NetAddress address = NetAddress.parse("127.0.0.1", 1);
        final ClientConfig client = server.toClient(address, "Ann");

        assertEquals(address, client.getServer());
        assertEquals("Ann", client.getPlayerName());
        assertEquals(server.getGameId(), client.getGameId());
        assertEquals(server.getGameVersion(), client.getGameVersion());
        assertEquals(server.getContentHash(), client.getContentHash());
        assertEquals(EXTRA, client.getExtraContentHash());
        assertEquals(2.0, client.getTimeout());
        assertTrue(server.isRegistered(TestMessages.TEXT));
        assertTrue(client.isRegistered(TestMessages.TEXT));
        assertFalse(server.isRegistered(TestMessages.BLOB));
        assertFalse(client.isRegistered(TestMessages.BLOB));
        assertFalse(client.isRegistered(null));
        assertThrows(IllegalArgumentException.class, () -> server.toClient(null, "Ann"));
        assertThrows(IllegalArgumentException.class, () -> server.toClient(address, null));
        final NetAddress noPort = address.withPort(0);
        assertThrows(IllegalArgumentException.class, () -> server.toClient(noPort, "Ann"));
    }
}
