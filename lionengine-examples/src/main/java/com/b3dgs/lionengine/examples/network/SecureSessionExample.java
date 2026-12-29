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
package com.b3dgs.lionengine.examples.network;

import java.util.HashSet;
import java.util.Set;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.network.secure.HostKey;
import com.b3dgs.lionengine.network.secure.HostVerifier;
import com.b3dgs.lionengine.network.secure.SecureServerTransport;
import com.b3dgs.lionengine.network.secure.SecureState;
import com.b3dgs.lionengine.network.secure.SecureTransport;

/**
 * An encrypted session, and the two ways a player knows the host (REQ-NET-022, ADR-0613).
 *
 * <p>
 * The host reads its {@link HostKey} from its private files, saved the first time it hosted, and shows its
 * fingerprint. A friend got the fingerprint with the address, in a message: the client trusts this host only. Another
 * player found the server on the network: the first join is refused, the game shows the fingerprint, and the player
 * who accepts it joins; the fingerprint is kept, so that the next joins ask nothing while the host is the same.
 * </p>
 *
 * <p>
 * The transports of a {@link LoopbackNetwork} stand for {@code UdpTransport.open(UdpTransport.DEFAULT_PORT)} on the
 * host and {@code UdpTransport.open(UdpTransport.EPHEMERAL_PORT)} on the clients, and the time for
 * {@code System::nanoTime}.
 * </p>
 *
 * @since 11.0.0
 */
public final class SecureSessionExample
{
    /** Duration of a step, in nanoseconds. */
    private static final long STEP_NANOS = 16_666_667L;
    /** Steps of a join: 1.5 s, the transport asking again about a refused host after 1 s only. */
    private static final int JOIN_STEPS = 90;

    /**
     * Runs the example.
     *
     * @return The outcome.
     */
    public static SecureSessionResult run()
    {
        // The first time: generate, then save encode() in the private files of the game, for example with a SaveStore.
        final byte[] saved = HostKey.generate().encode();
        final HostKey key = HostKey.decode(saved);

        final long[] now = new long[1];
        final Clock time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final SecureServerTransport transport = new SecureServerTransport(network.open(UdpTransport.DEFAULT_PORT),
                                                                          key,
                                                                          time);
        final NetAddress address = transport.getLocalAddress();
        final Set<String> known = new HashSet<>();
        final SecureTransport friendEnd = client(network, HostVerifier.trusting(key.getFingerprint()), time);
        final SecureTransport visitorEnd = client(network, (server, print) -> known.contains(print), time);
        try (NetworkServer server = new NetworkServer(JoinConfigs.server(), transport, time);
             NetworkClient friend = new NetworkClient(JoinConfigs.client(address, "Friend"), friendEnd, time);
             NetworkClient visitor = new NetworkClient(JoinConfigs.client(address, "Visitor"), visitorEnd, time))
        {
            final boolean friendJoined = join(now, server, friend, friendEnd);
            final boolean visitorRefused = !join(now, server, visitor, visitorEnd);
            // The game asks here: "Is this the host you want?", with the fingerprint.
            final String shown = visitorEnd.getFingerprint();
            known.add(shown);
            final boolean visitorAccepted = join(now, server, visitor, visitorEnd);
            return new SecureSessionResult(key.getFingerprint(),
                                           friendJoined,
                                           shown,
                                           visitorRefused,
                                           visitorAccepted,
                                           server.getConnectionCount());
        }
    }

    /**
     * Opens the encrypted transport of a client.
     *
     * @param network The network.
     * @param verifier Tells the hosts to trust.
     * @param time The time.
     * @return The transport.
     */
    private static SecureTransport client(LoopbackNetwork network, HostVerifier verifier, Clock time)
    {
        return new SecureTransport(network.open(UdpTransport.EPHEMERAL_PORT), verifier, time);
    }

    /**
     * Joins the server, and leaves at once when its key is refused, instead of waiting for the timeout.
     *
     * @param now The time holder, in nanoseconds.
     * @param server The server.
     * @param client The client.
     * @param transport The transport of the client.
     * @return {@code true} if joined.
     */
    private static boolean join(long[] now, NetworkServer server, NetworkClient client, SecureTransport transport)
    {
        client.connect();
        for (int step = 0; step < JOIN_STEPS; step++)
        {
            now[0] += STEP_NANOS;
            server.update();
            client.update();
            if (transport.getState() == SecureState.REFUSED)
            {
                client.disconnect();
            }
        }
        return client.getState() == ConnectionState.CONNECTED;
    }

    /**
     * Private constructor.
     */
    private SecureSessionExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example and logs its outcome.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final SecureSessionResult result = run();
        log.log(LogLevel.INFO, "Fingerprint of the host: " + result.fingerprint());
        log.log(LogLevel.INFO, "Friend joined: " + result.friend());
        log.log(LogLevel.INFO, "Visitor refused first: " + result.refused() + ", shown " + result.shown());
        log.log(LogLevel.INFO, "Visitor joined once accepted: " + result.accepted());
        log.log(LogLevel.INFO, "Players:", result.players());
    }
}
