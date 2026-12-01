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
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.multiplayer.ClientWorld;
import com.b3dgs.lionengine.multiplayer.InputFrame;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Steers a car over the network with the same game code as a local game: input frames, the input of a player on the
 * server, and a command (REQ-MP-009, ADR-0116).
 *
 * <p>
 * The player's devices ({@code Cockpit}) tap the space bar every {@value #TAP_STEPS} steps and push the left stick
 * right along half a slow wave. The client world takes them as its input source
 * ({@link ClientWorld#setInputSource}): at each update it quantizes their action states into the {@link InputFrame} of
 * its tick and sends the frames the server has not acknowledged. The server ({@code Circuit}) applies the frame of each
 * tick to the {@link InputState} of the player ({@link ServerWorld#inputOf(int)}), and its driving system reads it with
 * the very code a local game runs on the device state ({@code Driver}): the jumps are the same, the positions differ
 * by the quantization of the stick only. Then the player sends a home order, a reliable game message the server
 * applies in the tick it receives it, and the next snapshot brings the car home on the client. The run is that of
 * {@link ReplicationExample}: a "LAN" {@link LoopbackNetwork} with {@link ConditionedTransport}, a time advanced by the
 * run, the same result for the same conditions.
 * </p>
 *
 * @since 11.0.0
 */
public final class NetworkInputExample
{
    /** Steps per second of the run. */
    public static final int STEPS_PER_SECOND = 60;
    /** Game id of the example. */
    public static final String GAME = "demo:circuit";
    /** Game version of the example. */
    public static final int VERSION = 1;
    /** Steps between two taps of the space bar. */
    public static final int TAP_STEPS = 45;
    /** The position of the home order, in meters. */
    public static final double HOME = -5.0;
    /** A LAN with some latency, jitter and loss, both ways. */
    public static final NetworkConditions LAN = new NetworkConditions(0.03, 0.005, 0.05, 0.0, 0.0, 13L);

    /** Steps of the joining phase: 1 s. */
    private static final int JOIN_STEPS = 60;
    /** Steps of the driving phase: 5 s. */
    private static final int DRIVE_STEPS = 300;
    /** Steps of the other phases: 1 s. */
    private static final int REST_STEPS = 60;
    /** Seed offset of the client's conditions. */
    private static final long CLIENT_SEED = 1L;

    /**
     * Runs the example.
     *
     * @param lan The conditions of the LAN (never {@code null}).
     * @return The outcome.
     */
    public static NetworkInputResult run(NetworkConditions lan)
    {
        final DrivingRun run = new DrivingRun();
        final NetworkTime time = run::getTime;
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverTransport = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final Circuit circuit = new Circuit(serverTransport, time);
        circuit.open();
        final NetworkConditions clientLan = new NetworkConditions(lan.latency(),
                                                                  lan.jitter(),
                                                                  lan.loss(),
                                                                  lan.duplication(),
                                                                  lan.reordering(),
                                                                  lan.seed() + CLIENT_SEED);
        final Cockpit cockpit = new Cockpit(serverTransport.getLocalAddress(),
                                            new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT),
                                                                     clientLan,
                                                                     time),
                                            time);
        cockpit.connect();
        run.start(circuit, cockpit);
        run.steps(JOIN_STEPS, false);
        run.steps(DRIVE_STEPS, true);
        run.steps(REST_STEPS, false);
        run.stop();
        cockpit.order(HOME);
        run.steps(REST_STEPS, false);
        final NetworkInputResult result = run.result();
        cockpit.close();
        circuit.close();
        return result;
    }

    /**
     * Runs the example over the LAN conditions and logs its outcome. A Java 25 launch entry point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        final NetworkInputResult result = run(LAN);
        log.log(LogLevel.INFO, "Jumps in the local game:", result.localJumps());
        log.log(LogLevel.INFO, "Jumps on the server:", result.serverJumps());
        log.log(LogLevel.INFO, "Local position:", result.localX());
        log.log(LogLevel.INFO, "Server position:", result.serverX());
        log.log(LogLevel.INFO, "Frames applied as sent, of compared:", result.framesEqual(), result.framesCompared());
        log.log(LogLevel.INFO, "Position after the home order:", result.homeX());
    }

    /**
     * Private constructor.
     */
    private NetworkInputExample()
    {
        throw new UnsupportedOperationException();
    }
}
