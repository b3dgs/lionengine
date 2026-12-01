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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Test the game messages of {@link Delivery#UNRELIABLE_FRAGMENTED} between sessions over a loopback network: their
 * size limit of 65,536 bytes cut into fragments of each connection, both ways and to everyone, and the size of a number
 * of fragments of a player (REQ-NET-011, ADR-0115).
 */
final class FragmentedMessageTest
{
    /** Steps that deliver everything over a loopback network. */
    private static final int SETTLE = 3;
    /** Largest message. */
    private static final int MAX_SIZE = 65_536;
    /** Largest message in one fragment at the default datagram size of 1,200 bytes. */
    private static final int ONE_FRAGMENT = 1173;
    /** Fragment size at the default datagram size. */
    private static final int FRAGMENT = 1171;
    /** Largest message in one fragment at the lowest datagram size of 512 bytes. */
    private static final int ONE_FRAGMENT_LOWEST = 485;
    /** Fragment size at the lowest datagram size. */
    private static final int FRAGMENT_LOWEST = 483;
    /** The default snapshot limit of {@code multiplayer}, in fragments. */
    private static final int SNAPSHOT_FRAGMENTS = 64;

    /** Rig. */
    private SessionRig rig;
    /** Server. */
    private NetworkServer server;
    /** Messages of the server. */
    private final TestMessages serverLog = new TestMessages();
    /** Ann, at the default datagram size. */
    private NetworkClient ann;
    /** Messages of Ann. */
    private final TestMessages annLog = new TestMessages();
    /** Dan, at the lowest datagram size. */
    private NetworkClient dan;
    /** Messages of Dan. */
    private final TestMessages danLog = new TestMessages();

    /**
     * Registers the types of the tests and a fragmented type on every session; joins Ann and Dan.
     *
     * @param types The types.
     * @return The types with {@link TestMessages#BURST} last.
     */
    private static MessageType<?>[] withBurst(MessageType<?>[] types)
    {
        final MessageType<?>[] all = new MessageType<?>[types.length + 1];
        System.arraycopy(types, 0, all, 0, types.length);
        all[types.length] = TestMessages.BURST;
        return all;
    }

    /**
     * Joins Ann and Dan, every session listening to the bursts.
     */
    @BeforeEach
    void before()
    {
        final MessageType<?>[] types = withBurst(TestMessages.all());
        rig = new SessionRig(SessionRig.serverConfig().withMessageTypes(types));
        server = rig.getServer();
        server.addMessageListener(TestMessages.BURST, serverLog::onBytes);
        ann = rig.client(rig.clientConfig("Ann").withMessageTypes(types));
        ann.addMessageListener(TestMessages.BURST, annLog::onBytes);
        ann.connect();
        dan = rig.client(rig.clientConfig("Dan").withMessageTypes(types),
                         rig.open(UdpTransport.EPHEMERAL_PORT, UdpTransport.LOWEST_MAX_PAYLOAD));
        dan.addMessageListener(TestMessages.BURST, danLog::onBytes);
        dan.connect();
        rig.run(SETTLE);
    }

    /**
     * Closes the rig.
     */
    @AfterEach
    void after()
    {
        rig.close();
    }

    /**
     * A fragmented message of up to 65,536 bytes arrives whole both ways, at every datagram size; a larger one is
     * refused at the call, a broadcast reaching nobody.
     */
    @Test
    void testDelivery()
    {
        final byte[] largest = TestMessages.bytes(MAX_SIZE);
        final byte[] tooLarge = TestMessages.bytes(MAX_SIZE + 1);
        final int annId = ann.getPlayerId();

        assertThrows(IllegalArgumentException.class, () -> server.send(annId, TestMessages.BURST, tooLarge));
        assertThrows(IllegalArgumentException.class, () -> server.sendToAll(TestMessages.BURST, tooLarge));
        assertThrows(IllegalArgumentException.class, () -> dan.send(TestMessages.BURST, tooLarge));
        server.send(annId, TestMessages.BURST, largest);
        server.sendToAll(TestMessages.BURST, TestMessages.bytes(ONE_FRAGMENT + 1));
        ann.send(TestMessages.BURST, TestMessages.bytes(FRAGMENT * 2));
        dan.send(TestMessages.BURST, largest);
        rig.run(SETTLE);

        assertEquals(List.of("1 bytes 2342", "2 bytes 65536"), serverLog.getReceived());
        assertEquals(List.of("0 bytes 65536", "0 bytes 1174"), annLog.getReceived());
        assertEquals(List.of("0 bytes 1174"), danLog.getReceived());
    }

    /**
     * The size of a number of fragments follows the datagram size of the connection of each player, one fragment being
     * one datagram, and stops at 65,536 bytes; out of range fragments, an unknown player and a closed server are
     * refused.
     */
    @Test
    void testMaxFragmentedSize()
    {
        final int annId = ann.getPlayerId();
        final int danId = dan.getPlayerId();

        assertEquals(ONE_FRAGMENT, server.getMaxFragmentedSize(annId, 1));
        assertEquals(FRAGMENT * 2, server.getMaxFragmentedSize(annId, 2));
        assertEquals(FRAGMENT * 55, server.getMaxFragmentedSize(annId, 55));
        assertEquals(MAX_SIZE, server.getMaxFragmentedSize(annId, 56));
        assertEquals(MAX_SIZE, server.getMaxFragmentedSize(annId, SNAPSHOT_FRAGMENTS));
        assertEquals(ONE_FRAGMENT_LOWEST, server.getMaxFragmentedSize(danId, 1));
        assertEquals(FRAGMENT_LOWEST * SNAPSHOT_FRAGMENTS, server.getMaxFragmentedSize(danId, SNAPSHOT_FRAGMENTS));
        assertEquals(MAX_SIZE, server.getMaxFragmentedSize(danId, 255));
        assertEquals(server.getMaxUnreliableSize(danId), server.getMaxFragmentedSize(danId, 1));
        assertThrows(IllegalArgumentException.class, () -> server.getMaxFragmentedSize(annId, 0));
        assertThrows(IllegalArgumentException.class, () -> server.getMaxFragmentedSize(annId, 256));
        assertThrows(IllegalArgumentException.class, () -> server.getMaxFragmentedSize(0, 1));
        server.close();
        assertThrows(IllegalStateException.class, () -> server.getMaxFragmentedSize(annId, 1));
    }
}
