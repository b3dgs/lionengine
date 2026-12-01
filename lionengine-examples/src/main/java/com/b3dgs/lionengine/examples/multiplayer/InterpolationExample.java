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
import com.b3dgs.lionengine.multiplayer.TraitCodec;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Shows a replicated ball smoothly between the snapshots: two guests watch the same ball, one with the default
 * interpolation delay, one without delay (REQ-MP-008, ADR-0038 section 5, ADR-0123).
 *
 * <p>
 * The server of {@link ReplicationExample} moves one ball at 1 m/s and sends a snapshot every third step (20 per
 * second at 60 steps per second), over a "LAN" with latency, jitter and loss. The first guest keeps the default delay
 * of {@link ClientWorld}, two snapshot intervals (0.1 s): its proxy is shown at
 * {@link ClientWorld#getPresentationTick()}, which advances one tick per update, between the two snapshots around it,
 * with the {@code interpolate} method of the position codec ({@link TraitCodec}); it moves by 1/60 m at most steps
 * whatever snapshot was lost (a snapshot arriving a step earlier or later than the one before, by jitter, makes the
 * presentation tick hold for one step or move by two). The second guest sets {@code setInterpolationDelay(0.0)}: it
 * shows the newest snapshot, so its proxy stands still for two steps and jumps at the third, further after a lost
 * snapshot. When the server stops
 * the ball, both proxies hold its position exactly.
 * </p>
 *
 * <p>
 * A game keeps the default delay unless it must show the server state sooner (a smaller delay, less margin against
 * loss and jitter) or hide a worse network (a larger delay, up to 1 s). The values the systems of a client see on the
 * proxies are the presented values, except in the update that applies a snapshot, before its last step.
 * </p>
 *
 * @since 11.0.0
 */
public final class InterpolationExample
{
    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / ReplicationExample.STEPS_PER_SECOND);
    /** Duration of one step, in seconds. */
    private static final double STEP_SECONDS = 1.0 / ReplicationExample.STEPS_PER_SECOND;
    /** Steps before the measure: 1 s. */
    private static final int SETTLE_STEPS = 60;
    /** Steps measured while the ball moves: 4 s. */
    private static final int MOVING_STEPS = 240;
    /** Steps after the ball stops: 1 s. */
    private static final int STOPPED_STEPS = 60;
    /** Speed of the ball, in meters per second. */
    private static final double SPEED = 1.0;

    /** Row of the position at the previous step, in the moves. */
    private static final int PREVIOUS = 0;
    /** Row of the largest move between two steps, in the moves. */
    private static final int LARGEST = 1;
    /** Row of the steps moving by the distance of one tick, in the moves. */
    private static final int STEADY = 2;
    /** Tolerance of a steady move, in meters. */
    private static final double EPSILON = 1E-9;

    /**
     * Runs the example.
     *
     * @param lan The conditions of the LAN (never {@code null}).
     * @return The outcome.
     */
    public static InterpolationResult run(NetworkConditions lan)
    {
        final long[] now =
        {
            0L
        };
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverTransport = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final Arena arena = new Arena(serverTransport, time);
        final Guest smooth = guest("Smooth", network, serverTransport, lan, 1L, time);
        final Guest raw = guest("Raw", network, serverTransport, lan, 2L, time);
        raw.setInterpolationDelay(0.0);
        arena.spawn(0, 0.0, SPEED, 0.0);
        final Guest[] guests =
        {
            smooth, raw
        };
        steps(now, arena, guests, SETTLE_STEPS, null);
        final double[][] moves = new double[STEADY + 1][guests.length];
        for (int i = 0; i < guests.length; i++)
        {
            moves[PREVIOUS][i] = guests[i].getFirstX();
        }
        steps(now, arena, guests, MOVING_STEPS, moves);
        final double lag = smooth.getSnapshotTick() - smooth.getPresentationTick();
        arena.stop();
        steps(now, arena, guests, STOPPED_STEPS, null);
        final InterpolationResult result = new InterpolationResult(smooth.getInterpolationDelay(),
                                                                   lag,
                                                                   moves[LARGEST][0],
                                                                   (int) moves[STEADY][0],
                                                                   moves[LARGEST][1],
                                                                   (int) moves[STEADY][1],
                                                                   smooth.matches(arena) && raw.matches(arena));
        smooth.close();
        raw.close();
        arena.close();
        return result;
    }

    /**
     * Creates a guest and starts joining.
     *
     * @param name The player name.
     * @param network The network.
     * @param serverTransport The transport of the server.
     * @param lan The conditions of the LAN.
     * @param seedOffset The offset of the seed of its conditions.
     * @param time The time.
     * @return The guest.
     */
    private static Guest guest(String name,
                               LoopbackNetwork network,
                               Transport serverTransport,
                               NetworkConditions lan,
                               long seedOffset,
                               NetworkTime time)
    {
        final NetworkConditions own = new NetworkConditions(lan.latency(),
                                                            lan.jitter(),
                                                            lan.loss(),
                                                            lan.duplication(),
                                                            lan.reordering(),
                                                            lan.seed() + seedOffset);
        final Guest guest = new Guest(name,
                                      serverTransport.getLocalAddress(),
                                      new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT), own, time),
                                      time);
        guest.connect();
        return guest;
    }

    /**
     * Runs steps: the time, the server world, then each client world, and measures the moves of the first proxy of
     * each guest.
     *
     * @param now The current time, in nanoseconds, advanced.
     * @param arena The server side.
     * @param guests The client sides.
     * @param count The number of steps.
     * @param moves The previous position, the largest move and the steady steps of each guest, {@code null} for none.
     */
    private static void steps(long[] now, Arena arena, Guest[] guests, int count, double[][] moves)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += STEP_NANOS;
            arena.update(STEP_SECONDS);
            for (final Guest guest : guests)
            {
                guest.update(STEP_SECONDS);
            }
            if (moves != null)
            {
                measure(guests, moves);
            }
        }
    }

    /**
     * Measures the move of the first proxy of each guest since the previous step.
     *
     * @param guests The client sides.
     * @param moves The previous position, the largest move and the steady steps of each guest, updated.
     */
    private static void measure(Guest[] guests, double[][] moves)
    {
        for (int i = 0; i < guests.length; i++)
        {
            final double x = guests[i].getFirstX();
            final double move = x - moves[PREVIOUS][i];
            moves[LARGEST][i] = Math.max(moves[LARGEST][i], move);
            if (Math.abs(move - SPEED * STEP_SECONDS) < EPSILON)
            {
                moves[STEADY][i]++;
            }
            moves[PREVIOUS][i] = x;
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
        final InterpolationResult result = run(ReplicationExample.LAN);
        log.log(LogLevel.INFO, "Interpolation delay (s):", result.delay());
        log.log(LogLevel.INFO, "Ticks behind the newest snapshot:", result.lag());
        log.log(LogLevel.INFO, "Interpolated steps moving by 1/60 m:", result.smoothSteady());
        log.log(LogLevel.INFO, "Largest interpolated move per step (m):", result.smoothLargest());
        log.log(LogLevel.INFO, "Steps moving by 1/60 m without delay:", result.rawSteady());
        log.log(LogLevel.INFO, "Largest move per step without delay (m):", result.rawLargest());
        log.log(LogLevel.INFO, result.held() ? "Proxies at the stopped ball" : "Proxies differ");
    }

    /**
     * Private constructor.
     */
    private InterpolationExample()
    {
        throw new UnsupportedOperationException();
    }
}
