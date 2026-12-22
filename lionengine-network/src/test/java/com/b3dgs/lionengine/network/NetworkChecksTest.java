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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Test the token and address checks of the sessions and the other drops by cause: a packet whose sender, token,
 * sequence, type or content does not fit its connection is dropped and counted, per connection or for the senders
 * without connection, never thrown (REQ-NET-003, REQ-NET-012, REQ-NET-014, ADR-0039 sections 2 and 4, ADR-0103).
 */
final class NetworkChecksTest
{
    /** Nonce of the raw requests. */
    private static final long NONCE = 0x0A0B_0C0D_0E0F_1011L;
    /** Token given by the raw server. */
    private static final long TOKEN = 0x1234_5678_9ABC_DEF0L;
    /** A reason code no reason has. */
    private static final int UNKNOWN_REASON = 99;

    /** Rig of the test. */
    private final SessionRig rig = new SessionRig();

    /**
     * Closes the rig.
     */
    @AfterEach
    void cleanUp()
    {
        rig.close();
    }

    /**
     * On the server, a packet of a connected address is counted on its connection: another token, a duplicate or too
     * old sequence, a corrupted, truncated or unknown packet, an unexpected type, a malformed leave; a packet of
     * another address is counted for the senders without connection, even with the right token.
     */
    @Test
    void testServerChecks()
    {
        try (RawPeer peer = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT));
             RawPeer stranger = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final NetAddress server = rig.getAddress();
            peer.prove(rig.getServer(), server, rig.clientConfig("Ann"), NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            rig.step();
            final long token = peer.pollAccept().getToken();

            peer.send(server, PacketType.DATA, token + 1L, 0);
            peer.send(server, PacketType.DATA, token, 0);
            peer.send(server, PacketType.DATA, token, 0);
            peer.send(server, PacketType.DATA, token, 100);
            peer.send(server, PacketType.DATA, token, 50);
            peer.send(server, PacketType.INFO_RESPONSE, token, 101);
            peer.send(server, PacketType.CONNECT_ACCEPT, 0L, 0);
            sendCorrupted(peer, server, token);
            sendTruncated(peer, server);
            sendUnknownType(peer, server, token);
            stranger.send(server, PacketType.DATA, token, 1);
            stranger.send(server, PacketType.DISCONNECT, token, 2);
            rig.step();

            final ConnectionStats stats = rig.getServer().getStats(1);
            assertEquals(1, stats.getDrops(DropCause.TOKEN));
            assertEquals(2, stats.getDrops(DropCause.DUPLICATE));
            assertEquals(2, stats.getDrops(DropCause.UNEXPECTED));
            assertEquals(1, stats.getDrops(DropCause.CHECKSUM));
            assertEquals(1, stats.getDrops(DropCause.TRUNCATED));
            assertEquals(1, stats.getDrops(DropCause.UNKNOWN_TYPE));
            assertEquals(0, stats.getDrops(DropCause.ADDRESS));
            assertEquals(2, rig.getServer().getDrops(DropCause.ADDRESS));

            SessionPacket.writeDisconnect(peer.begin(PacketType.DISCONNECT, token + 1L, 102),
                                          DisconnectReason.QUIT,
                                          "");
            peer.send(server);
            peer.begin(PacketType.DISCONNECT, token, 103).writeByte((byte) UNKNOWN_REASON);
            peer.send(server);
            rig.step();

            assertEquals(2, stats.getDrops(DropCause.TOKEN));
            assertEquals(1, stats.getDrops(DropCause.MALFORMED));
            assertEquals(1, rig.getServer().getConnectionCount());

            SessionPacket.writeDisconnect(peer.begin(PacketType.DISCONNECT, token, 104), DisconnectReason.QUIT, "");
            peer.send(server);
            rig.step();

            assertEquals(0, rig.getServer().getConnectionCount());
        }
    }

    /**
     * On the client, a packet of another address than the server, another token, a duplicate sequence, an unexpected
     * type or a malformed leave is dropped and counted; a repeated acceptance is not; a leave of the server reports its
     * reason and text.
     */
    @Test
    void testClientChecks()
    {
        try (RawPeer server = new RawPeer(rig.open(UdpTransport.DEFAULT_PORT + 1));
             RawPeer stranger = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final EventLog log = new EventLog();
            final NetworkClient client = rig.client(new ClientConfig(server.getAddress(),
                                                                     "Ann",
                                                                     SessionRig.GAME,
                                                                     SessionRig.VERSION));
            client.addConnectionListener(log);
            client.connect();
            final long nonce = server.pollRequest().getNonce();
            final NetAddress address = server.getSender();
            final Connection accepted = new Connection();
            accepted.setNonce(nonce);
            accepted.accept(1, TOKEN, 0);
            SessionPacket.writeAccept(server.begin(PacketType.CONNECT_ACCEPT, 0L, 0),
                                      accepted,
                                      rig.getServer().getConfig(),
                                      rig.getServer().getServerName());
            server.send(address);
            rig.step();

            assertEquals("CONNECTED", log.last());

            SessionPacket.writeAccept(server.begin(PacketType.CONNECT_ACCEPT, 0L, 0),
                                      accepted,
                                      rig.getServer().getConfig(),
                                      rig.getServer().getServerName());
            server.send(address);
            stranger.send(address, PacketType.DATA, TOKEN, 0);
            server.send(address, PacketType.DATA, TOKEN - 1L, 0);
            server.send(address, PacketType.DATA, TOKEN, 0);
            server.send(address, PacketType.DATA, TOKEN, 0);
            server.send(address, PacketType.CONNECT_REQUEST, 0L, 0);
            SessionPacket.writeReject(server.begin(PacketType.CONNECT_REJECT, 0L, 0),
                                      nonce,
                                      RejectReason.SERVER_FULL,
                                      "");
            server.send(address);
            server.begin(PacketType.DISCONNECT, TOKEN, 1).writeByte((byte) UNKNOWN_REASON);
            server.send(address);
            SessionPacket.writeDisconnect(server.begin(PacketType.DISCONNECT, TOKEN + 1L, 2),
                                          DisconnectReason.KICKED,
                                          "");
            server.send(address);
            rig.step();

            final ConnectionStats stats = client.getStats();
            assertEquals(1, stats.getDrops(DropCause.ADDRESS));
            assertEquals(2, stats.getDrops(DropCause.TOKEN));
            assertEquals(1, stats.getDrops(DropCause.DUPLICATE));
            assertEquals(2, stats.getDrops(DropCause.UNEXPECTED));
            assertEquals(1, stats.getDrops(DropCause.MALFORMED));
            assertEquals(ConnectionState.CONNECTED, client.getState());

            SessionPacket.writeDisconnect(server.begin(PacketType.DISCONNECT, TOKEN, 3),
                                          DisconnectReason.KICKED,
                                          "Bye");
            server.send(address);
            rig.step();

            assertEquals("DISCONNECTED KICKED Bye", log.last());
            assertEquals(1, client.getPlayerId());
        }
    }

    /**
     * Session tokens are random and distinct; a drawn {@code 0} or the token of another connection is drawn again. The
     * first four values are the secret of the cookies.
     */
    @Test
    void testTokensDrawnAgain()
    {
        final long[] values =
        {
            1L, 2L, 3L, 4L, 0L, TOKEN, TOKEN, 0L, TOKEN + 1L
        };
        final int[] next = new int[1];
        final TokenSource source = () -> values[next[0]++];
        try (NetworkServer server = SessionRig.server(SessionRig.serverConfig(),
                                                      rig.open(UdpTransport.DEFAULT_PORT + 1),
                                                      rig.getTime(),
                                                      source);
             RawPeer ann = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT));
             RawPeer bob = new RawPeer(rig.open(UdpTransport.EPHEMERAL_PORT)))
        {
            final NetAddress address = NetAddress.parse("100::", UdpTransport.DEFAULT_PORT + 1);
            ann.prove(server, address, rig.clientConfig("Ann"), NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            bob.prove(server, address, rig.clientConfig("Bob"), NONCE, UdpTransport.DEFAULT_MAX_PAYLOAD);
            server.update();

            assertEquals(TOKEN, ann.pollAccept().getToken());
            assertEquals(TOKEN + 1L, bob.pollAccept().getToken());
            assertEquals(values.length, next[0]);
        }
    }

    /**
     * The client draws a nonce again when it is {@code 0}, and a new one for each join.
     */
    @Test
    void testNonces()
    {
        final long[] values =
        {
            0L, NONCE, NONCE + 1L
        };
        final int[] next = new int[1];
        try (RawPeer server = new RawPeer(rig.open(UdpTransport.DEFAULT_PORT + 1));
             NetworkClient client = new NetworkClient(new ClientConfig(server.getAddress(),
                                                                       "Ann",
                                                                       SessionRig.GAME,
                                                                       SessionRig.VERSION).withTimeout(1.0),
                                                      rig.open(UdpTransport.EPHEMERAL_PORT),
                                                      rig.getTime(),
                                                      () -> values[next[0]++]))
        {
            client.connect();

            assertEquals(NONCE, server.pollRequest().getNonce());

            rig.getTime().advanceSeconds(1.0);
            client.update();
            client.connect();

            assertEquals(NONCE + 1L, server.pollRequest().getNonce());
            assertNotEquals(0, client.getStats().getConnectionAttempts());
        }
    }

    /**
     * Sends a sealed {@code DATA} packet with one flipped bit.
     *
     * @param peer The sender.
     * @param target The destination.
     * @param token The token.
     */
    private static void sendCorrupted(RawPeer peer, NetAddress target, long token)
    {
        final NetWriter writer = peer.begin(PacketType.DATA, token, 1);
        peer.getBuffers().seal();
        writer.getBuffer()[PacketHeader.SIZE - 1] ^= 1;
        peer.sendUnsealed(target);
    }

    /**
     * Sends a datagram shorter than a header.
     *
     * @param peer The sender.
     * @param target The destination.
     */
    private static void sendTruncated(RawPeer peer, NetAddress target)
    {
        final NetWriter writer = peer.getBuffers().getWriter();
        writer.clear();
        writer.writeLong(0L);
        peer.sendUnsealed(target);
    }

    /**
     * Sends a sealed packet of an unknown type.
     *
     * @param peer The sender.
     * @param target The destination.
     * @param token The token.
     */
    private static void sendUnknownType(RawPeer peer, NetAddress target, long token)
    {
        final NetWriter writer = peer.begin(PacketType.DATA, token, 2);
        writer.getBuffer()[PacketHeader.CHECKSUM_BYTES] = (byte) PacketType.values().length;
        peer.send(target);
    }
}
