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
package com.b3dgs.lionengine.examples.multiplayer.shooting;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.multiplayer.PlayerViewReader;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Judges the shots of a player by what it saw: a player on a slow connection shoots when the target on its screen
 * covers the sight, and the server, whose target is already further, reads it with a {@link PlayerViewReader}
 * (REQ-MP-018, ADR-0563).
 *
 * <p>
 * The run counts the shots that hit with this compensation and those that would have hit without it. The network is a
 * {@link LoopbackNetwork} with {@link ConditionedTransport} on a time advanced by the run: the same conditions give the
 * same result.
 * </p>
 *
 * @since 11.0.0
 */
public final class ShootingExample
{
    /** Steps per second of the run. */
    public static final int STEPS_PER_SECOND = 60;
    /** Game id of the example. */
    public static final String GAME = "demo:range";
    /** Game version of the example. */
    public static final int VERSION = 1;
    /** An Internet connection of 60 ms each way, without loss. */
    public static final NetworkConditions INTERNET = new NetworkConditions(0.06, 0.0, 0.0, 0.0, 0.0, 7L);

    /** Steps of the run: 20 s. */
    private static final int STEPS = 1200;
    /** Nanoseconds of a step. */
    private static final long STEP_NANOS = 1_000_000_000L / STEPS_PER_SECOND;
    /** Seconds of a step. */
    private static final double STEP_SECONDS = 1.0 / STEPS_PER_SECOND;

    /**
     * Runs the example.
     *
     * @param conditions The conditions of the network, both ways (never {@code null}).
     * @return The outcome.
     */
    public static ShootingResult run(NetworkConditions conditions)
    {
        final long[] now =
        {
            0L
        };
        final Clock time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport transport = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), conditions, time);
        final Range range = new Range(transport, time);
        final Shooter shooter = new Shooter(transport.getLocalAddress(),
                                            new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT),
                                                                     conditions,
                                                                     time),
                                            time);
        for (int i = 0; i < STEPS; i++)
        {
            now[0] += STEP_NANOS;
            range.update(STEP_SECONDS);
            shooter.update(STEP_SECONDS);
        }
        shooter.close();
        range.close();
        return range.getResult();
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
        final ShootingResult result = run(INTERNET);
        log.log(LogLevel.INFO, "Shots:", result.shots());
        log.log(LogLevel.INFO, "Hits on the target the player saw:", result.hits());
        log.log(LogLevel.INFO, "Hits on the target of the server:", result.presentHits());
        log.log(LogLevel.INFO, "Seconds between both:", result.rewind());
    }

    /**
     * Private constructor.
     */
    private ShootingExample()
    {
        throw new UnsupportedOperationException();
    }
}
