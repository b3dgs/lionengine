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
package com.b3dgs.lionengine.examples.multiplayer;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.NetProxy;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Replicates a world of balls from a server to a guest with complete snapshots (REQ-MP-004, REQ-MP-005, REQ-MP-008,
 * REQ-STD-011, ADR-0113).
 *
 * <p>
 * Both sides build the schema of {@link BallTraits}, each with its factory, and create their session with its
 * {@code configure} method, so that the content hash checked at join covers it. The server side ({@code Arena}) wraps
 * its world in a {@link ServerWorld}, creates three moving balls with {@code create}, and its
 * {@code MovementSystem} moves them; every third step it sends a complete snapshot. The guest wraps its world in a
 * {@link ClientWorld}: each snapshot creates, updates and removes the proxies, which carry {@link NetProxy} and which
 * its own {@code MovementSystem} excludes, so that only the snapshots move them. After 2 s the server removes a ball
 * and creates one owned by the guest; after 4 s it stops every ball, and once the last snapshots arrived each proxy
 * holds exactly the position of its ball. The session runs over a "LAN" {@link LoopbackNetwork} whose transports
 * receive through a {@link ConditionedTransport}; a lost snapshot is replaced by the next one. Each step of
 * {@value #STEPS_PER_SECOND} per second updates the server world, then the client world, and the time is a
 * {@link NetworkTime} the run advances itself, so that a run gives the same result for the same conditions.
 * </p>
 *
 * <p>
 * Over a real network the server uses {@code UdpTransport.open(UdpTransport.DEFAULT_PORT)}, the guest
 * {@code UdpTransport.open(UdpTransport.EPHEMERAL_PORT)} and the server's IP literal, and both read
 * {@code System::nanoTime}. The proxies are shown 0.1 s behind the newest snapshot, interpolated
 * ({@link InterpolationExample}); input frames are shown by {@link NetworkInputExample}.
 * </p>
 *
 * @since 11.0.0
 */
public final class ReplicationExample
{
    /** Steps per second of the run. */
    public static final int STEPS_PER_SECOND = 60;
    /** Game id of the example. */
    public static final String GAME = "demo:balls";
    /** Game version of the example. */
    public static final int VERSION = 1;
    /** A LAN with some latency, jitter and loss, both ways. */
    public static final NetworkConditions LAN = new NetworkConditions(0.03, 0.005, 0.05, 0.0, 0.0, 7L);

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / STEPS_PER_SECOND);
    /** Duration of one step, in seconds. */
    private static final double STEP_SECONDS = 1.0 / STEPS_PER_SECOND;
    /** Steps of each phase: 2 s. */
    private static final int PHASE_STEPS = 120;
    /** Seed offset of the guest's conditions. */
    private static final long GUEST_SEED = 1L;
    /** Balls created at the start. */
    private static final int BALLS = 3;

    /**
     * Runs the example.
     *
     * @param lan The conditions of the LAN (never {@code null}).
     * @return The outcome.
     */
    public static ReplicationResult run(NetworkConditions lan)
    {
        final long[] now =
        {
            0L
        };
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverTransport = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final Arena arena = new Arena(serverTransport, time);
        final NetworkConditions guestLan = new NetworkConditions(lan.latency(),
                                                                 lan.jitter(),
                                                                 lan.loss(),
                                                                 lan.duplication(),
                                                                 lan.reordering(),
                                                                 lan.seed() + GUEST_SEED);
        final Guest guest = new Guest(serverTransport.getLocalAddress(),
                                      new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT),
                                                               guestLan,
                                                               time),
                                      time);
        guest.connect();
        long first = 0L;
        for (int i = 0; i < BALLS; i++)
        {
            final long ball = arena.spawn(0, i, 1.0 + i, 0.5 * i);
            if (i == 0)
            {
                first = ball;
            }
        }
        steps(now, arena, guest);
        arena.remove(first);
        arena.spawn(guest.getPlayerId(), -1.0, -1.0, 0.0);
        steps(now, arena, guest);
        arena.stop();
        steps(now, arena, guest);
        final ReplicationResult result = new ReplicationResult(arena.getBalls(),
                                                               guest.getProxies(),
                                                               guest.getCreated(),
                                                               guest.getSnapshotTick(),
                                                               guest.matches(arena),
                                                               arena.getOversized());
        guest.close();
        arena.close();
        return result;
    }

    /**
     * Runs the steps of one phase: the time, the server world, then the client world.
     *
     * @param now The current time, in nanoseconds, advanced.
     * @param arena The server side.
     * @param guest The client side.
     */
    private static void steps(long[] now, Arena arena, Guest guest)
    {
        for (int i = 0; i < PHASE_STEPS; i++)
        {
            now[0] += STEP_NANOS;
            arena.update(STEP_SECONDS);
            guest.update(STEP_SECONDS);
        }
    }

    /**
     * Runs the example over the LAN conditions and logs its outcome. A Java 25 launch entry point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        final ReplicationResult result = run(LAN);
        log.log(LogLevel.INFO, "Balls on the server:", result.serverBalls());
        log.log(LogLevel.INFO, "Proxies on the guest:", result.guestBalls());
        log.log(LogLevel.INFO, "Proxies created:", result.proxiesCreated());
        log.log(LogLevel.INFO, "Last snapshot tick:", result.snapshotTick());
        log.log(LogLevel.INFO, result.converged() ? "Proxies at the server positions" : "Proxies differ");
    }

    /**
     * Private constructor.
     */
    private ReplicationExample()
    {
        throw new UnsupportedOperationException();
    }
}
