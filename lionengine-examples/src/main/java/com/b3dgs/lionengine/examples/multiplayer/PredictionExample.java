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
import com.b3dgs.lionengine.multiplayer.ClientWorldStats;
import com.b3dgs.lionengine.multiplayer.ReplicationSchemaBuilder;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * The local player's own object responds at once while the server stays the reference: a sprinter predicted by its
 * client, corrected when the server disagrees (REQ-MP-011, ADR-0038 section 5, ADR-0128).
 *
 * <p>
 * The schema declares the sprinter type predicted ({@link ReplicationSchemaBuilder#addPredictedObjectType}), and the
 * server ({@code Stadium}) gives the sprinter to the player who joins: on that player's client it carries no
 * {@code NetProxy}, so the client's running system moves it with the client world's input in the very update the stick
 * moves, while the server sees the same input a few ticks later. Both sides run the same game code ({@code Sprinter}).
 * At each snapshot the client world compares the bytes of the sprinter with those it predicted for that tick: equal,
 * nothing happens. Then a gust of wind, a rule only the server knows, pushes the sprinter by {@value Stadium#GUST} m:
 * the next snapshot differs, the client world writes the server position and runs the ticks since that snapshot again
 * with the frames it recorded ({@link ClientWorldStats#getCorrections()}), the client's running system playing the jump
 * sound only while {@link ClientWorld#isReplaying()} is {@code false}, so that no jump sounds twice. The first
 * snapshots after the client tick starts are older than its first predicted tick and are taken as they are
 * ({@link ClientWorldStats#getSnaps()}). At rest, the client and the server hold the same position. The run is that of
 * {@link ReplicationExample}: a "LAN" {@link LoopbackNetwork} with {@link ConditionedTransport}, a time advanced by the
 * run, the same result for the same conditions.
 * </p>
 *
 * @since 11.0.0
 */
public final class PredictionExample
{
    /** Game id of the example. */
    public static final String GAME = "demo:stadium";
    /** Game version of the example. */
    public static final int VERSION = 1;
    /** Steps between two taps of the space bar. */
    public static final int TAP_STEPS = 30;
    /** The stick while running. */
    public static final double STICK = 0.5;

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / ReplicationExample.STEPS_PER_SECOND);
    /** Duration of one step, in seconds. */
    private static final double STEP_SECONDS = 1.0 / ReplicationExample.STEPS_PER_SECOND;
    /** Steps of the joining phase: 1 s. */
    private static final int JOIN_STEPS = 60;
    /** Steps of the running phase: 3 s. */
    private static final int RUN_STEPS = 180;
    /** Steps at rest: 1 s. */
    private static final int REST_STEPS = 60;
    /** Seed offset of the client's conditions. */
    private static final long CLIENT_SEED = 1L;

    /**
     * Runs the example.
     *
     * @param lan The conditions of the LAN (never {@code null}).
     * @return The outcome.
     */
    public static PredictionResult run(NetworkConditions lan)
    {
        final long[] now =
        {
            0L
        };
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverTransport = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final Stadium stadium = new Stadium(serverTransport, time);
        final NetworkConditions own = new NetworkConditions(lan.latency(),
                                                            lan.jitter(),
                                                            lan.loss(),
                                                            lan.duplication(),
                                                            lan.reordering(),
                                                            lan.seed() + CLIENT_SEED);
        final Lane lane = new Lane(serverTransport.getLocalAddress(),
                                   new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT), own, time),
                                   time);
        lane.connect();
        for (int i = 0; i < JOIN_STEPS; i++)
        {
            step(now, stadium, lane, false, 0.0);
        }
        int clientResponse = -1;
        int serverResponse = -1;
        for (int i = 0; i < RUN_STEPS; i++)
        {
            step(now, stadium, lane, i % TAP_STEPS == TAP_STEPS - 1, STICK);
            if (clientResponse < 0 && Double.compare(lane.getX(), 0.0) != 0)
            {
                clientResponse = i;
            }
            if (serverResponse < 0 && Double.compare(stadium.getX(), 0.0) != 0)
            {
                serverResponse = i;
            }
        }
        for (int i = 0; i < REST_STEPS; i++)
        {
            step(now, stadium, lane, false, 0.0);
        }
        final PredictionResult result = new PredictionResult(clientResponse,
                                                             serverResponse,
                                                             lane.getCorrections(),
                                                             lane.getSnaps(),
                                                             lane.getSounds(),
                                                             stadium.getJumps(),
                                                             lane.getX(),
                                                             stadium.getX());
        lane.close();
        stadium.close();
        return result;
    }

    /**
     * Runs one step: the time, the devices, the server world, then the client world.
     *
     * @param now The current time, in nanoseconds, advanced.
     * @param stadium The server side.
     * @param lane The client side.
     * @param tap {@code true} to tap the space bar.
     * @param stick The stick.
     */
    private static void step(long[] now, Stadium stadium, Lane lane, boolean tap, double stick)
    {
        now[0] += STEP_NANOS;
        lane.play(tap, stick);
        stadium.update(STEP_SECONDS);
        lane.update(STEP_SECONDS);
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
        final PredictionResult result = run(ReplicationExample.LAN);
        log.log(LogLevel.INFO, "Steps until the sprinter moves on the client:", result.clientResponse());
        log.log(LogLevel.INFO, "Steps until the sprinter moves on the server:", result.serverResponse());
        log.log(LogLevel.INFO, "Corrections:", result.corrections());
        log.log(LogLevel.INFO, "Snaps:", result.snaps());
        log.log(LogLevel.INFO, "Jump sounds on the client:", result.sounds());
        log.log(LogLevel.INFO, "Jumps on the server:", result.serverJumps());
        log.log(LogLevel.INFO, "Client position:", result.clientX());
        log.log(LogLevel.INFO, "Server position:", result.serverX());
    }

    /**
     * Private constructor.
     */
    private PredictionExample()
    {
        throw new UnsupportedOperationException();
    }
}
