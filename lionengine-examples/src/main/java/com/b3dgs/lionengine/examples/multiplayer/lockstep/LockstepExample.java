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
package com.b3dgs.lionengine.examples.multiplayer.lockstep;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.multiplayer.lockstep.LockstepClient;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Two players and two hundred units in lockstep (REQ-MP-016, REQ-MP-017, ADR-0562): the network carries the orders, a
 * few bytes each, and each machine runs the whole {@link Skirmish}.
 *
 * <p>
 * The server joins the orders of both players step after step; it knows nothing of the units. Each machine gives the
 * hash of its world, so that the server finds the first step where two worlds differ. The match is recorded, and
 * {@link SkirmishReplay#run} runs it again without network. The run uses a {@link LoopbackNetwork} with some latency
 * and loss and a time of its own; a real game opens a {@link UdpTransport}, and runs the server on the machine of a
 * player with {@link com.b3dgs.lionengine.multiplayer.Host}, without attaching a world.
 * </p>
 *
 * @since 11.0.0
 */
public final class LockstepExample
{
    /** Steps per second. */
    public static final int STEP_RATE = 20;
    /** Step, in seconds. */
    static final double STEP = 1.0 / STEP_RATE;
    /** Latency, jitter and loss of the players, each way. */
    public static final NetworkConditions INTERNET = new NetworkConditions(0.03, 0.01, 0.05, 0.0, 0.0, 5L);

    /** Nanoseconds of a step. */
    private static final long STEP_NANOS = 1_000_000_000L / STEP_RATE;
    /** Steps to join. */
    private static final int JOIN = 40;
    /** Steps between two orders. */
    private static final int ORDERS = 50;
    /** Orders of each player. */
    private static final int ORDER_COUNT = 6;
    /** Distance between two points ordered, in meters. */
    private static final double MOVE = 7.0;

    /**
     * Plays a match.
     *
     * @param conditions The network of the players, each way.
     * @return What came out.
     */
    public static LockstepResult run(NetworkConditions conditions)
    {
        final long[] now = new long[1];
        final Clock time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        try (Referee referee = new Referee(network.open(UdpTransport.DEFAULT_PORT), time);
             Commander one = new Commander(referee.invite("One"),
                                           new ConditionedTransport(network.open(0), conditions, time),
                                           time);
             Commander two = new Commander(referee.invite("Two"),
                                           new ConditionedTransport(network.open(0), conditions.withSeed(0L), time),
                                           time))
        {
            for (int step = 0; step < JOIN + ORDERS * (ORDER_COUNT + 1); step++)
            {
                now[0] += STEP_NANOS;
                referee.update();
                if (step == JOIN)
                {
                    referee.start();
                }
                one.update();
                two.update();
                final int order = (step - JOIN) / ORDERS;
                if (step > JOIN && (step - JOIN) % ORDERS == 0 && order <= ORDER_COUNT)
                {
                    one.order(MOVE * order, 0.0);
                    two.order(0.0, MOVE * order);
                }
            }
            final LockstepClient match = one.getLockstep();
            return new LockstepResult(match.getStep() + 1,
                                      two.getLockstep().getStep() + 1,
                                      one.getWorld().getX(0, 0),
                                      two.getWorld().getX(0, 0),
                                      match.getDivergence(),
                                      two.getRecorder().toReplay());
        }
    }

    /**
     * Private constructor.
     */
    private LockstepExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Plays a match and logs its result.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        final LockstepResult result = run(INTERNET);
        log.log(LogLevel.INFO, result.toString());
        log.log(LogLevel.INFO, "Replay differs at step " + SkirmishReplay.run(result.replay()));
    }
}
