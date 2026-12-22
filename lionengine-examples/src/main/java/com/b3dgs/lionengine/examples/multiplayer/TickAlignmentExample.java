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
import com.b3dgs.lionengine.multiplayer.ClientWorldStats;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Keeps the inputs of a client arriving just before the server needs them: a guest first plays with a wide input
 * lead, then lowers it for less input latency, and the client gets there by itself (REQ-MP-010, ADR-0038 section 7,
 * ADR-0125).
 *
 * <p>
 * The server of {@link ReplicationExample} runs over a "LAN" with latency, jitter and loss. The guest sets
 * {@code setTargetInputLead(10)} before it joins: its client tick starts 10 ticks ahead of where its frames would
 * arrive just in time, and the server reports with each snapshot a lead of about that much
 * ({@link ClientWorldStats#getInputLead()}, the smallest number of ticks by which its frames arrived early since the
 * previous snapshot). Two seconds later the guest sets the target to {@code 0}: the lead is now above the target plus
 * 3, so an update runs no world tick every 10 updates ({@link ClientWorldStats#getSkippedUpdates()}) until the lead is
 * back between 1 and 3; the guest's presses then reach the server one to three ticks before their tick instead of ten.
 * A frame coming late would make an update run two ticks instead ({@link ClientWorldStats#getDoubleUpdates()}), and a
 * client more than 60 ticks off would jump ({@link ClientWorldStats#getJumps()}); neither happens on this LAN.
 * </p>
 *
 * <p>
 * A game keeps the default target of 2 ticks unless its players' links are worse (a larger target, more input
 * latency, fewer late frames) or it wants the least latency on a clean link (a smaller one). Nothing else is called:
 * the alignment runs inside {@code update}.
 * </p>
 *
 * @since 11.0.0
 */
public final class TickAlignmentExample
{
    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / ReplicationExample.STEPS_PER_SECOND);
    /** Duration of one step, in seconds. */
    private static final double STEP_SECONDS = 1.0 / ReplicationExample.STEPS_PER_SECOND;
    /** Steps with the wide target: 2 s. */
    private static final int WIDE_STEPS = 120;
    /** Steps with the tight target: 3 s. */
    private static final int TIGHT_STEPS = 180;
    /** The wide target, in ticks. */
    private static final int WIDE = 10;
    /** The tight target, in ticks. */
    private static final int TIGHT = 0;

    /**
     * Runs the example.
     *
     * @param lan The conditions of the LAN (never {@code null}).
     * @return The outcome.
     */
    public static TickAlignmentResult run(NetworkConditions lan)
    {
        final long[] now =
        {
            0L
        };
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverTransport = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final Arena arena = new Arena(serverTransport, time);
        final NetworkConditions own = new NetworkConditions(lan.latency(),
                                                            lan.jitter(),
                                                            lan.loss(),
                                                            lan.duplication(),
                                                            lan.reordering(),
                                                            lan.seed() + 1L);
        final Guest guest = new Guest("Player",
                                      serverTransport.getLocalAddress(),
                                      new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT), own, time),
                                      time);
        guest.setTargetInputLead(WIDE);
        guest.connect();
        arena.spawn(0, 0.0, 1.0, 0.0);
        steps(now, arena, guest, WIDE_STEPS);
        final int wideLead = guest.getInputLead();
        guest.setTargetInputLead(TIGHT);
        steps(now, arena, guest, TIGHT_STEPS);
        final TickAlignmentResult result = new TickAlignmentResult(wideLead,
                                                                   guest.getSkippedUpdates(),
                                                                   guest.getInputLead(),
                                                                   guest.getDoubleUpdates(),
                                                                   guest.getJumps());
        guest.close();
        arena.close();
        return result;
    }

    /**
     * Runs steps: the time, the server world, then the client world.
     *
     * @param now The current time, in nanoseconds, advanced.
     * @param arena The server side.
     * @param guest The client side.
     * @param count The number of steps.
     */
    private static void steps(long[] now, Arena arena, Guest guest, int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += STEP_NANOS;
            arena.update(STEP_SECONDS);
            guest.update(STEP_SECONDS);
        }
    }

    /**
     * Runs the example over the LAN conditions and logs its outcome.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        final TickAlignmentResult result = run(ReplicationExample.LAN);
        log.log(LogLevel.INFO, "Input lead with a target of 10 ticks:", result.wideLead());
        log.log(LogLevel.INFO, "Updates without tick after lowering the target to 0:", result.skipped());
        log.log(LogLevel.INFO, "Input lead with a target of 0 ticks:", result.tightLead());
        log.log(LogLevel.INFO, "Updates of two ticks:", result.doubles());
        log.log(LogLevel.INFO, "Jumps:", result.jumps());
    }

    /**
     * Private constructor.
     */
    private TickAlignmentExample()
    {
        throw new UnsupportedOperationException();
    }
}
