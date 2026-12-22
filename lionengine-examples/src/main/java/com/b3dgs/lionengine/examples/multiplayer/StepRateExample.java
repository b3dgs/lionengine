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
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Joins a server with a loop that may run at another step rate, and leaves it in that case (ADR-0474).
 *
 * <p>
 * The server of {@link ReplicationExample} runs {@value ReplicationExample#STEPS_PER_SECOND} steps per second and
 * announces it at the join. A guest whose loop runs at another rate would time its proxies and its inputs wrongly: at
 * the first update after the join {@link ClientWorld#hasStepRateMismatch()} is {@code true} and a warning goes to the
 * log given to the {@link ClientWorld}. The engine goes on; this game chooses to leave.
 * </p>
 *
 * @since 11.0.0
 */
public final class StepRateExample
{
    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Another step rate than the one of the server, in Hz. */
    private static final int OTHER_RATE = 50;
    /** Steps of the run. */
    private static final int STEPS = 60;

    /**
     * Joins the server and plays, or leaves.
     *
     * @param guestRate The step rate of the loop of the guest, in Hz.
     * @param log The log of the guest (never {@code null}).
     * @return {@code true} if the guest still plays at the end, {@code false} if it left.
     */
    public static boolean run(int guestRate, Log log)
    {
        final long[] now = new long[1];
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
        final Arena arena = new Arena(transport, time);
        final Guest guest = new Guest("Player",
                                      transport.getLocalAddress(),
                                      network.open(UdpTransport.EPHEMERAL_PORT),
                                      time,
                                      log);
        guest.connect();
        boolean left = false;
        for (int i = 0; i < STEPS && !left; i++)
        {
            now[0] += Math.round(NANOS_PER_SECOND / ReplicationExample.STEPS_PER_SECOND);
            arena.update(1.0 / ReplicationExample.STEPS_PER_SECOND);
            guest.update(1.0 / guestRate);
            left = guest.leaveOtherRate();
        }
        final boolean playing = guest.isConnected();
        guest.close();
        arena.close();
        return playing;
    }

    /**
     * Runs the example at the rate of the server, then at another one, and logs whether the guest plays.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        log.log(LogLevel.INFO, "Guest at the server rate plays: " + run(ReplicationExample.STEPS_PER_SECOND, log));
        log.log(LogLevel.INFO, "Guest at another rate plays: " + run(OTHER_RATE, log));
    }

    /**
     * Private constructor.
     */
    private StepRateExample()
    {
        throw new UnsupportedOperationException();
    }
}
