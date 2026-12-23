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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Test the challenge of a join on both sides: a request without the cookie of its address is answered by it and leaves
 * nothing on the server; a client sends its request again with it (REQ-NET-014, ADR-0474).
 */
final class JoinChallengeTest
{
    /** Nonce of the raw requests. */
    private static final long NONCE = 0x0BAD_0000_0000_0001L;
    /** Size of the raw requests. */
    private static final int REQUEST = UdpTransport.LOWEST_MAX_PAYLOAD;

    /** Rig of the test. */
    private final SessionRig rig = new SessionRig();
    /** Peer of the test. */
    private final RawPeer peer = new RawPeer(rig.open(0));

    /**
     * Closes the rig.
     */
    @AfterEach
    void cleanUp()
    {
        peer.close();
        rig.close();
    }

    /**
     * Sends a request with a cookie and updates the server.
     *
     * @param nonce The nonce.
     * @param cookie The cookie.
     */
    private void request(long nonce, long cookie)
    {
        peer.request(rig.getAddress(), rig.clientConfig("Eve"), nonce, cookie, REQUEST);
        rig.getServer().update();
    }

    /**
     * A request without cookie gets a challenge, smaller than itself, and nothing is kept nor asked: no slot, no
     * refusal, no authentication. With the cookie it is checked.
     */
    @Test
    void testChallenge()
    {
        final int[] asked = new int[1];
        rig.getServer().setAuthenticator((sender, name, data) ->
        {
            asked[0]++;
            return "No";
        });
        request(NONCE, 0L);
        final SessionPacket challenge = peer.pollChallenge();

        assertEquals(NONCE, challenge.getNonce());
        assertTrue(peer.getBuffers().getReader().getSize() < Protocol.MIN_REQUEST);
        assertEquals(0, asked[0]);
        assertEquals(0, rig.getServer().getJoins().getAdmission().getRejectionCount());
        assertNull(peer.poll());

        request(NONCE, challenge.getCookie());

        assertEquals("No", peer.pollReject().getText());
        assertEquals(1, asked[0]);
        assertEquals(1, rig.getServer().getJoins().getAdmission().getRejectionCount());
    }

    /**
     * A cookie given to another address or for another nonce, an invented one and an expired one are answered by
     * another challenge.
     */
    @Test
    void testWrongCookies()
    {
        final long own;
        try (RawPeer other = new RawPeer(rig.open(0)))
        {
            other.request(rig.getAddress(), rig.clientConfig("Eve"), NONCE, REQUEST);
            rig.getServer().update();
            final long foreign = other.pollChallenge().getCookie();
            request(NONCE, foreign);
            own = peer.pollChallenge().getCookie();
            assertNotEquals(foreign, own);
        }
        request(NONCE, own + 1L);
        assertEquals(own, peer.pollChallenge().getCookie());
        request(NONCE + 1L, own);
        assertNotEquals(own, peer.pollChallenge().getCookie());

        rig.getTime().advanceSeconds(2.0 * Protocol.COOKIE_PERIOD);
        request(NONCE, own);
        final long renewed = peer.pollChallenge().getCookie();
        assertNotEquals(own, renewed);

        request(NONCE, renewed);
        assertEquals(1, peer.pollAccept().getPlayerId());
    }

    /**
     * A client sends its request again at once with the cookie, and only once for a repeated challenge; it ignores a
     * challenge of another nonce, one with a token and a truncated one; its attempt still ends at its timeout.
     */
    @Test
    void testClient()
    {
        final EventLog log = new EventLog();
        final NetworkClient client = rig.client(new ClientConfig(peer.getAddress(),
                                                                 "Ann",
                                                                 SessionRig.GAME,
                                                                 SessionRig.VERSION).withTimeout(1.0));
        client.addConnectionListener(log);
        client.connect();
        final JoinRequest first = peer.pollRequest();
        final long nonce = first.getNonce();
        final NetAddress address = peer.getSender();
        assertEquals(0L, first.getCookie());

        challenge(address, 0L, nonce + 1L);
        challenge(address, 1L, nonce);
        peer.send(address, PacketType.CONNECT_CHALLENGE, 0L, 0);
        client.update();
        assertNull(peer.poll());
        assertEquals(2, client.getStats().getDrops(DropCause.TOKEN));
        assertEquals(1, client.getStats().getDrops(DropCause.MALFORMED));

        challenge(address, 0L, nonce);
        challenge(address, 0L, nonce);
        client.update();
        final JoinRequest second = peer.pollRequest();
        assertEquals(nonce, second.getNonce());
        assertEquals(NONCE, second.getCookie());
        assertNull(peer.poll());
        assertEquals(2, client.getStats().getConnectionAttempts());

        rig.getTime().advanceSeconds(Protocol.RESEND_INTERVAL);
        client.update();
        assertEquals(NONCE, peer.pollRequest().getCookie());

        rig.getTime().advanceSeconds(Protocol.RESEND_INTERVAL);
        challenge(address, 0L, nonce);
        client.update();
        assertEquals("DISCONNECTED TIMEOUT", log.last());

        challenge(address, 0L, nonce);
        client.update();
        assertEquals(1, client.getStats().getDrops(DropCause.UNEXPECTED));

        client.connect();
        assertEquals(0L, peer.pollRequest().getCookie());
    }

    /**
     * Sends a challenge of the cookie {@link #NONCE}.
     *
     * @param target The client.
     * @param token The token of its header.
     * @param nonce The nonce.
     */
    private void challenge(NetAddress target, long token, long nonce)
    {
        SessionPacket.writeChallenge(peer.begin(PacketType.CONNECT_CHALLENGE, token, 0), nonce, NONCE);
        peer.send(target);
    }
}
