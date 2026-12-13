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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.ConnectionListener;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkServer;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Hosts a session, joins it, refuses a player and leaves it (REQ-NET-005, REQ-NET-006, REQ-NET-012, ADR-0103).
 *
 * <p>
 * The host runs a {@link NetworkServer} and its own {@link NetworkClient}. The server listens on two transports: one
 * of a "LAN" {@link LoopbackNetwork} whose transports receive through a {@link ConditionedTransport} (the latency,
 * jitter and loss of the {@link NetworkConditions}), where guests join, and one of a "local" loopback network, added
 * with {@link NetworkServer#addHostTransport(Transport)}, where the host's own client joins without delay and gets the
 * host flag. A guest joins
 * over the LAN; a second guest asking for the same name, ignoring case, is refused with
 * {@link RejectReason#NAME_TAKEN}; the guest plays a while (only keepalives flow), reads its
 * {@code ConnectionStats}, then leaves; finally the server stops and the host's client is told
 * {@link DisconnectReason#SERVER_SHUTDOWN}. Each step of {@value #STEPS_PER_SECOND} per second updates every session
 * once, and the time is a {@link NetworkTime} the run advances itself, so that a run gives the same result for the
 * same conditions.
 * </p>
 *
 * <p>
 * Over a real network the server uses {@code UdpTransport.open(UdpTransport.DEFAULT_PORT)}, a guest
 * {@code UdpTransport.open(UdpTransport.EPHEMERAL_PORT)} and the server's IP literal with
 * {@code NetAddress.parse("192.168.1.10", UdpTransport.DEFAULT_PORT)}, and every session reads
 * {@code System::nanoTime}.
 * </p>
 *
 * @since 11.0.0
 */
public final class JoinExample
{
    /** Steps per second of the run. */
    public static final int STEPS_PER_SECOND = 60;
    /** A LAN with some latency, jitter and loss, both ways. */
    public static final NetworkConditions LAN = JoinConfigs.LAN;
    /** Game id of the example. */
    public static final String GAME = JoinConfigs.GAME;

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / STEPS_PER_SECOND);
    /** Steps the guest plays before leaving: 10 s. */
    private static final int PLAY_STEPS = 600;
    /** Steps waited after each event: 1 s. */
    private static final int WAIT_STEPS = 60;

    /**
     * Runs the example. The nested blocks are the lifetimes of the sessions: the guests leave at the end of theirs,
     * then the server stops at the end of its own, while the host's client lives through both.
     *
     * @param lan The conditions of the LAN, applied to what each LAN transport receives.
     * @return The outcome.
     */
    public static JoinResult run(NetworkConditions lan)
    {
        final long[] now = new long[1];
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork local = new LoopbackNetwork();
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverLocal = local.open(UdpTransport.DEFAULT_PORT);
        final Transport serverLan = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final EndListener hostEnd = new EndListener();
        final JoinResult played;
        final int playersAfterLeave;
        try (NetworkClient host = new NetworkClient(JoinConfigs.client(serverLocal.getLocalAddress(), "Host"),
                                                    local.open(UdpTransport.EPHEMERAL_PORT),
                                                    time))
        {
            host.addListener(hostEnd);
            try (NetworkServer server = new NetworkServer(JoinConfigs.server(), serverLan, time))
            {
                server.addHostTransport(serverLocal);
                host.connect();
                played = play(now, server, host, network, serverLan.getLocalAddress(), lan);
                steps(now, WAIT_STEPS, server, host);
                playersAfterLeave = server.getConnectionCount();
            }
            steps(now, WAIT_STEPS, null, host);
            return new JoinResult(host.getPlayerId(),
                                  played.guestId(),
                                  played.refusal(),
                                  played.roundTrip(),
                                  played.loss(),
                                  playersAfterLeave,
                                  hostEnd.getDisconnectReason());
        }
    }

    /**
     * Joins a guest and a second guest with the same name over the LAN, lets the guest play, then both leave at the end
     * of their block.
     *
     * @param now The time holder, in nanoseconds.
     * @param server The server.
     * @param host The host's own client, connecting.
     * @param network The LAN.
     * @param address The LAN address of the server.
     * @param lan The conditions of the LAN.
     * @return What the guests got: the guest id, the refusal, the round trip and the loss.
     */
    private static JoinResult play(long[] now,
                                   NetworkServer server,
                                   NetworkClient host,
                                   LoopbackNetwork network,
                                   NetAddress address,
                                   NetworkConditions lan)
    {
        final NetworkTime time = () -> now[0];
        final EndListener refusal = new EndListener();
        try (NetworkClient guest = new NetworkClient(JoinConfigs.client(address, "Guest"),
                                                     new ConditionedTransport(network.open(0), lan, time),
                                                     time);
             NetworkClient late = new NetworkClient(JoinConfigs.client(address, "GUEST"),
                                                    new ConditionedTransport(network.open(0), lan, time),
                                                    time))
        {
            late.addListener(refusal);
            guest.connect();
            steps(now, WAIT_STEPS, server, host, guest);
            late.connect();
            steps(now, WAIT_STEPS, server, host, guest, late);
            steps(now, PLAY_STEPS, server, host, guest);
            return new JoinResult(0,
                                  guest.getPlayerId(),
                                  refusal.getRejectReason(),
                                  guest.getStats().getRoundTrip(),
                                  guest.getStats().getPacketLoss(),
                                  0,
                                  null);
        }
    }

    /**
     * Runs steps: advances the time, then updates the server (if given first) and the clients.
     *
     * @param now The time holder, in nanoseconds.
     * @param count The number of steps.
     * @param server The server, or {@code null} once stopped.
     * @param clients The clients.
     */
    private static void steps(long[] now, int count, NetworkServer server, NetworkClient... clients)
    {
        for (int step = 0; step < count; step++)
        {
            now[0] += STEP_NANOS;
            if (server != null)
            {
                server.update();
            }
            for (final NetworkClient client : clients)
            {
                client.update();
            }
        }
    }

    /**
     * Private constructor.
     */
    private JoinExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example over the {@link #LAN} conditions and logs its outcome.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final JoinResult result = run(LAN);
        log.log(LogLevel.INFO, "Host and guest player ids:", result.hostId(), result.guestId());
        log.log(LogLevel.INFO, "Second guest refused: " + result.refusal());
        log.log(LogLevel.INFO, "Guest round trip (s):", result.roundTrip());
        log.log(LogLevel.INFO, "Guest packet loss:", result.loss());
        log.log(LogLevel.INFO, "Players after the guest left:", result.playersAfterLeave());
        log.log(LogLevel.INFO, "Host client disconnected with: " + result.hostEnd());
    }

    /**
     * Keeps the reasons of the last end of a connection.
     */
    private static final class EndListener implements ConnectionListener
    {
        /** Reason of the last refusal. */
        private RejectReason rejectReason;
        /** Reason of the last other end. */
        private DisconnectReason disconnectReason;

        /**
         * Creates a listener without reason.
         */
        EndListener()
        {
            super();
        }

        @Override
        public void onConnectionChanged(ConnectionState state,
                                        RejectReason reject,
                                        DisconnectReason disconnect,
                                        String text)
        {
            if (state == ConnectionState.DISCONNECTED)
            {
                rejectReason = reject;
                disconnectReason = disconnect;
            }
        }

        /**
         * Returns the reason of the last refusal.
         *
         * @return The reason, or {@code null}.
         */
        RejectReason getRejectReason()
        {
            return rejectReason;
        }

        /**
         * Returns the reason of the last other end.
         *
         * @return The reason, or {@code null}.
         */
        DisconnectReason getDisconnectReason()
        {
            return disconnectReason;
        }
    }
}
