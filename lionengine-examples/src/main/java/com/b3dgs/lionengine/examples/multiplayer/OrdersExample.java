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
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * An RTS-style game: a dedicated server with {@value Barracks#UNITS_PER_PLAYER} units for each of two players, who
 * move groups of them with orders, game messages sent as commands, while every player sees every unit move
 * (REQ-MP-004, REQ-MP-006, REQ-MP-008, REQ-MP-009, REQ-MP-013, REQ-MP-014, ADR-0038, ADR-0130).
 *
 * <p>
 * The server ({@code Barracks}) is a dedicated server: a {@code ServerWorld} on its own {@code NetworkServer}, with no
 * host player and nothing rendered; on the headless platform it runs inside a scene of the game loop. Only the position
 * of a unit is replicated, with the standard codec: about 54 KB for the complete snapshot of 1,000 units, then deltas
 * holding only the units that moved. Each player ({@code Commander}) sends {@value #ORDERS} orders of
 * {@value #GROUP} units, one per second, then an order naming units it does not have, which the server refuses; the
 * server applies an order in the tick it receives it. Once every unit stands at its place, each player shows every
 * unit at the server's position exactly. The run is that of {@link ReplicationExample}: a "LAN"
 * {@link LoopbackNetwork} with {@link ConditionedTransport}, a time advanced by the run, the same result for the same
 * conditions.
 * </p>
 *
 * @since 11.0.0
 */
public final class OrdersExample
{
    /** Game id of the example. */
    public static final String GAME = "demo:barracks";
    /** Game version of the example. */
    public static final int VERSION = 1;
    /** Orders of each player. */
    public static final int ORDERS = 5;
    /** Units of each order. */
    public static final int GROUP = 100;

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / ReplicationExample.STEPS_PER_SECOND);
    /** Duration of one step, in seconds. */
    private static final double STEP_SECONDS = 1.0 / ReplicationExample.STEPS_PER_SECOND;
    /** Steps of the joining phase: 3 s, for the complete snapshots of the units. */
    private static final int JOIN_STEPS = 180;
    /** Steps between two orders: 1 s. */
    private static final int ORDER_STEPS = 60;
    /** Most steps waited for the units to settle: 30 s. */
    private static final int MAX_STEPS = 1800;
    /** Steps at rest after the last unit settled: 1 s. */
    private static final int REST_STEPS = 60;
    /** Distance between two orders of a player, in meters. */
    private static final double ORDER_GAP = 12.0;
    /** Row of the places of the orders, in meters. */
    private static final double ORDER_ROW = 70.0;

    /**
     * Runs the example.
     *
     * @param lan The conditions of the LAN (never {@code null}).
     * @return The outcome.
     */
    public static OrdersResult run(NetworkConditions lan)
    {
        final long[] now =
        {
            0L
        };
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverTransport = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final Barracks barracks = new Barracks(serverTransport, time);
        final Commander[] commanders = new Commander[Barracks.PLAYERS];
        for (int i = 0; i < commanders.length; i++)
        {
            commanders[i] = join(network, serverTransport.getLocalAddress(), lan, i + 1, time);
        }
        steps(now, barracks, commanders, JOIN_STEPS);
        for (int order = 0; order < ORDERS; order++)
        {
            for (int i = 0; i < commanders.length; i++)
            {
                final double x = i * ORDER_GAP * ORDERS + order * ORDER_GAP;
                commanders[i].order(order * GROUP, GROUP, x, ORDER_ROW);
            }
            steps(now, barracks, commanders, ORDER_STEPS);
        }
        commanders[1].order(Barracks.UNITS_PER_PLAYER - 1, 2, 0.0, 0.0);
        int settled = ORDERS * ORDER_STEPS;
        while (barracks.isMoving() && settled < MAX_STEPS)
        {
            steps(now, barracks, commanders, 1);
            settled++;
        }
        steps(now, barracks, commanders, REST_STEPS);
        final OrdersResult result = new OrdersResult(Math.min(commanders[0].getUnits(), commanders[1].getUnits()),
                                                     commanders[0].getSent() + commanders[1].getSent(),
                                                     barracks.getApplied(),
                                                     barracks.getRefused(),
                                                     settled,
                                                     isConverged(barracks, commanders));
        for (final Commander commander : commanders)
        {
            commander.close();
        }
        barracks.close();
        return result;
    }

    /**
     * Creates a player on the "LAN", under its conditions from a seed of its own, and connects it.
     *
     * @param network The "LAN".
     * @param server The address of the server.
     * @param lan The conditions of the "LAN".
     * @param number The number of the player, from {@code 1}, added to the seed of the conditions.
     * @param time The time.
     * @return The player, connecting.
     */
    private static Commander join(LoopbackNetwork network,
                                  NetAddress server,
                                  NetworkConditions lan,
                                  int number,
                                  NetworkTime time)
    {
        final NetworkConditions own = new NetworkConditions(lan.latency(),
                                                            lan.jitter(),
                                                            lan.loss(),
                                                            lan.duplication(),
                                                            lan.reordering(),
                                                            lan.seed() + number);
        final Transport transport = new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT), own, time);
        final Commander commander = new Commander(server, "Commander " + number, transport, time);
        commander.connect();
        return commander;
    }

    /**
     * Runs steps: the time, the server, then each player.
     *
     * @param now The current time, in nanoseconds, advanced.
     * @param barracks The server.
     * @param commanders The players.
     * @param count The steps.
     */
    private static void steps(long[] now, Barracks barracks, Commander[] commanders, int count)
    {
        for (int step = 0; step < count; step++)
        {
            now[0] += STEP_NANOS;
            barracks.update(STEP_SECONDS);
            for (final Commander commander : commanders)
            {
                commander.update(STEP_SECONDS);
            }
        }
    }

    /**
     * Tells whether every player shows every unit at the server's position exactly.
     *
     * @param barracks The server.
     * @param commanders The players.
     * @return {@code true} if every position is equal.
     */
    private static boolean isConverged(Barracks barracks, Commander[] commanders)
    {
        boolean converged = true;
        for (final Commander commander : commanders)
        {
            converged &= isConverged(barracks, commander);
        }
        return converged;
    }

    /**
     * Tells whether a player shows every unit at the server's position exactly.
     *
     * @param barracks The server.
     * @param commander The player.
     * @return {@code true} if every position is equal.
     */
    private static boolean isConverged(Barracks barracks, Commander commander)
    {
        boolean converged = true;
        for (int unit = 0; unit < Barracks.PLAYERS * Barracks.UNITS_PER_PLAYER; unit++)
        {
            final int slot = unit / Barracks.UNITS_PER_PLAYER;
            final int index = unit % Barracks.UNITS_PER_PLAYER;
            converged &= same(barracks.positionOf(slot, index),
                              commander.positionOf(barracks.networkIdOf(slot, index)));
        }
        return converged;
    }

    /**
     * Tells whether a player shows a unit at the server's position exactly.
     *
     * @param expected The position on the server.
     * @param actual The position the player shows, {@code null} if it does not see the unit.
     * @return {@code true} if equal.
     */
    private static boolean same(Transformable expected, Transformable actual)
    {
        return actual != null
               && Double.compare(expected.getX(), actual.getX()) == 0
               && Double.compare(expected.getY(), actual.getY()) == 0;
    }

    /**
     * Runs the example over the LAN conditions and logs its outcome. A Java 25 launch entry point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        final OrdersResult result = run(ReplicationExample.LAN);
        log.log(LogLevel.INFO, "Units seen by each player:", result.units());
        log.log(LogLevel.INFO, "Orders sent:", result.sent());
        log.log(LogLevel.INFO, "Orders applied:", result.applied());
        log.log(LogLevel.INFO, "Orders refused:", result.refused());
        log.log(LogLevel.INFO, "Steps until every unit settled:", result.settled());
        log.log(LogLevel.INFO, "Every player shows every unit at the server's position: " + result.converged());
    }

    /**
     * Private constructor.
     */
    private OrdersExample()
    {
        throw new UnsupportedOperationException();
    }
}
