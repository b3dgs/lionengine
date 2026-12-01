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

import com.b3dgs.lionengine.multiplayer.Host;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.platform.MulticastLock;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A two-player platformer hosted by one of the players: the host runs the server and its own ordinary client in one
 * process ({@link Host}), the guest joins over a "LAN" with latency and loss, and each player's jumper responds at once
 * on its own client, predicted, while the server stays the reference (REQ-MP-011, REQ-MP-013, REQ-MP-014, REQ-MP-015,
 * ADR-0038 section 14, ADR-0117, ADR-0130).
 *
 * <p>
 * Both players run the same game code ({@code Jumper}): standard traits replicated with the
 * {@link com.b3dgs.lionengine.multiplayer.StandardCodecs}, run by the standard systems. The host ({@code Hilltop})
 * attaches the level ({@link Host#attach}) and creates a jumper for each player; the guest ({@code Climber}) creates
 * its client world with the epoch of the host's level, which a game sends in its join or level-change message. The
 * host runs right and the guest left, both jumping, then both rest: every client then holds both jumpers at the
 * server's positions exactly. The host holds the multicast lock of its platform while it serves, so that an Android
 * host answers the discovery of the other players. The run advances its own time, so the same conditions give the
 * same result.
 * </p>
 *
 * <p>
 * Over a real network the host's transport is {@code UdpTransport.open(UdpTransport.DEFAULT_PORT)}, the guest's
 * {@code UdpTransport.open(UdpTransport.EPHEMERAL_PORT)}, every session reads {@code System::nanoTime}, and the
 * platform is the game's.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlatformerExample
{
    /** Game id of the example. */
    public static final String GAME = "demo:hilltop";
    /** Game version of the example. */
    public static final int VERSION = 1;
    /** Steps per second. */
    public static final int STEPS_PER_SECOND = 60;
    /** Steps between two jumps of a player. */
    public static final int JUMP_STEPS = 45;
    /**
     * Conditions of a distant guest: 0.08 s of latency with 0.01 s of jitter each way and 10 % of the datagrams lost,
     * from a fixed seed.
     */
    public static final NetworkConditions DISTANT = new NetworkConditions(0.08, 0.01, 0.1, 0.0, 0.0, 29L);

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / STEPS_PER_SECOND);
    /** Duration of one step, in seconds. */
    static final double STEP_SECONDS = 1.0 / STEPS_PER_SECOND;
    /** Steps of the joining phase: 1 s. */
    private static final int JOIN_STEPS = 60;
    /** Steps of the play: 4 s. */
    private static final int PLAY_STEPS = 240;
    /** Steps at rest: 2 s. */
    private static final int REST_STEPS = 120;
    /** Steps the jump button is held at each jump. */
    private static final int HOLD_STEPS = 10;
    /** Seed offset of the guest's conditions. */
    private static final long GUEST_SEED = 1L;
    /** Network id of the host's jumper, created first. */
    private static final int HOST_JUMPER = 1;
    /** Network id of the guest's jumper. */
    private static final int GUEST_JUMPER = 2;
    /** Start of the host's jumper, in meters. */
    private static final double HOST_START = -3.0;
    /** Start of the guest's jumper, in meters. */
    private static final double GUEST_START = 3.0;
    /** The host's stick while playing. */
    private static final double HOST_STICK = 1.0;
    /** The guest's stick while playing. */
    private static final double GUEST_STICK = -0.5;

    /**
     * Runs the example.
     *
     * @param lan The conditions of the guest's "LAN" (never {@code null}).
     * @param platform The host's platform (never {@code null}), whose multicast lock is held while it serves.
     * @return The outcome.
     */
    public static PlatformerResult run(NetworkConditions lan, Platform platform)
    {
        final long[] now =
        {
            0L
        };
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport hostTransport = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final MulticastLock lock = platform.getCapability(MulticastLock.class);
        final NetworkConditions guestLan = new NetworkConditions(lan.latency(),
                                                                 lan.jitter(),
                                                                 lan.loss(),
                                                                 lan.duplication(),
                                                                 lan.reordering(),
                                                                 lan.seed() + GUEST_SEED);
        final PlatformerResult result;
        try (Hilltop host = new Hilltop(hostTransport, time, platform);
             Climber guest = new Climber(hostTransport.getLocalAddress(),
                                         host.getEpoch(),
                                         new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT),
                                                                  guestLan,
                                                                  time),
                                         time))
        {
            final boolean held = lock == null || lock.isHeld();
            final HilltopRound match = new HilltopRound(now, host, guest);
            match.steps(JOIN_STEPS);
            final long hostJumper = host.spawn(host.getPlayerId(), HOST_START);
            final long guestJumper = host.spawn(guest.getPlayerId(), GUEST_START);
            match.steps(JOIN_STEPS);
            final PlatformerResult played = play(match, host, guest, guestJumper, held);
            match.steps(REST_STEPS);
            final boolean converged = isConverged(host, guest, hostJumper, HOST_JUMPER)
                                      && isConverged(host, guest, guestJumper, GUEST_JUMPER);
            result = new PlatformerResult(played.guestResponse(),
                                          played.serverResponse(),
                                          host.getCorrections(),
                                          guest.getCorrections(),
                                          played.peak(),
                                          converged,
                                          held);
        }
        return new PlatformerResult(result.guestResponse(),
                                    result.serverResponse(),
                                    result.hostCorrections(),
                                    result.guestCorrections(),
                                    result.peak(),
                                    result.converged(),
                                    result.lockHeld() && (lock == null || !lock.isHeld()));
    }

    /**
     * Plays: the host runs right and the guest left, both jumping every {@value #JUMP_STEPS} steps.
     *
     * @param match The steps of the host and the guest.
     * @param host The host.
     * @param guest The guest.
     * @param guestJumper The guest's jumper on the server.
     * @param held {@code true} if the host held the multicast lock.
     * @return The responses and the peak; the other fields are filled later.
     */
    private static PlatformerResult play(HilltopRound match,
                                         Hilltop host,
                                         Climber guest,
                                         long guestJumper,
                                         boolean held)
    {
        int guestResponse = -1;
        int serverResponse = -1;
        double peak = 0.0;
        for (int i = 0; i < PLAY_STEPS; i++)
        {
            match.step(HOST_STICK, GUEST_STICK, i % JUMP_STEPS < HOLD_STEPS);
            if (guestResponse < 0 && guest.positionOf(GUEST_JUMPER).getX() < GUEST_START)
            {
                guestResponse = i;
            }
            final Transformable onServer = host.onServer(guestJumper);
            if (serverResponse < 0 && onServer.getX() < GUEST_START)
            {
                serverResponse = i;
            }
            peak = Math.max(peak, onServer.getY());
        }
        return new PlatformerResult(guestResponse, serverResponse, 0, 0, peak, false, held);
    }

    /**
     * Tells whether both clients hold a jumper at the server's position exactly.
     *
     * @param host The host.
     * @param guest The guest.
     * @param jumper The jumper on the server.
     * @param networkId Its network id.
     * @return {@code true} if both positions are equal to the server's.
     */
    private static boolean isConverged(Hilltop host, Climber guest, long jumper, int networkId)
    {
        final Transformable expected = host.onServer(jumper);
        return same(expected, host.onHost(networkId)) && same(expected, guest.positionOf(networkId));
    }

    /**
     * Tells whether two positions are equal exactly.
     *
     * @param expected The server position.
     * @param actual A client position.
     * @return {@code true} if equal.
     */
    private static boolean same(Transformable expected, Transformable actual)
    {
        return Double.compare(expected.getX(), actual.getX()) == 0
               && Double.compare(expected.getY(), actual.getY()) == 0;
    }

    /**
     * Private constructor.
     */
    private PlatformerExample()
    {
        throw new UnsupportedOperationException();
    }
}
