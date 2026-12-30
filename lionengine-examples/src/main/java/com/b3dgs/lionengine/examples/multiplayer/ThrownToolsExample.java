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

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Replicates rigid bodies of any shape: a server throws a hammer, a body of three shapes, and a wedge, a polygon, on
 * the floor of its workshop; a client that knows neither shape shows them tumble and come to rest (REQ-MP-013,
 * REQ-DYN-006, ADR-0624).
 *
 * <p>
 * Both sides add {@code DynamicsCodecs.RIGID_BODY} and {@code StandardCodecs.TRANSFORMABLE} to their schema: the shape
 * travels with the body, its mass and its inertia the same bit for bit. The server alone has a {@code DynamicsSystem};
 * a client that predicts bodies has its own, which excludes the proxies. A body that moves is sent whole, its shape
 * included, and one at rest costs nothing. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThrownToolsExample
{
    /** Game id of the example. */
    public static final String GAME = "demo:workshop";
    /** Game version of the example. */
    public static final int VERSION = 1;
    /** Steps per second of the run. */
    public static final int STEPS_PER_SECOND = 60;

    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(1e9 / STEPS_PER_SECOND);
    /** Steps to join: 1 s. */
    private static final int JOIN_STEPS = STEPS_PER_SECOND;
    /** Steps for the tools to come to rest: 8 s. */
    private static final int FALL_STEPS = 8 * STEPS_PER_SECOND;
    /** Height the tools fall from, in meters. */
    private static final double HEIGHT = 3.0;
    /** Angular velocity of the tools, in degrees per second. */
    private static final double SPIN = 200.0;
    /** Distance between the tools, in meters. */
    private static final double DISTANCE = 6.0;

    /**
     * Runs the example.
     *
     * @return The outcome.
     */
    public static ThrownToolsResult run()
    {
        final long[] now =
        {
            0L
        };
        final Clock time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport transport = network.open(UdpTransport.DEFAULT_PORT);
        final Workshop workshop = new Workshop(transport, time);
        final Visitor visitor = new Visitor(transport.getLocalAddress(),
                                            network.open(UdpTransport.EPHEMERAL_PORT),
                                            time);
        steps(JOIN_STEPS, now, workshop, visitor);
        final RigidBody hammer = workshop.launch(-DISTANCE, HEIGHT, SPIN);
        hammer.setShape(Tools.hammer());
        final RigidBody wedge = workshop.launch(0.0, HEIGHT, -SPIN);
        wedge.setShape(Tools.wedge());
        steps(FALL_STEPS, now, workshop, visitor);

        final RigidBody shownHammer = visitor.getBody(1);
        final RigidBody shownWedge = visitor.getBody(2);
        final ThrownToolsResult result = new ThrownToolsResult(shownHammer.getCompoundShape().getPartCount(),
                                                               shownWedge.getConvexShape().getVertexCount(),
                                                               isSame(hammer, shownHammer),
                                                               isSame(wedge, shownWedge),
                                                               shownHammer.isSleeping() && shownWedge.isSleeping());
        visitor.close();
        workshop.close();
        return result;
    }

    /**
     * Runs steps: the time, the server, then the client.
     *
     * @param count The number of steps.
     * @param now The current time, in nanoseconds, advanced.
     * @param workshop The server side.
     * @param visitor The client side.
     */
    private static void steps(int count, long[] now, Workshop workshop, Visitor visitor)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += STEP_NANOS;
            workshop.update(1.0 / STEPS_PER_SECOND);
            visitor.update(1.0 / STEPS_PER_SECOND);
        }
    }

    /**
     * Tells whether a body received is the one sent.
     *
     * @param sent The body of the server.
     * @param received The body of the client.
     * @return {@code true} if they have the same mass, inertia and angle, bit for bit.
     */
    private static boolean isSame(RigidBody sent, RigidBody received)
    {
        return Double.compare(sent.getMass(), received.getMass()) == 0
               && Double.compare(sent.getInertia(), received.getInertia()) == 0
               && Double.compare(sent.getAngle(), received.getAngle()) == 0;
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
        final ThrownToolsResult result = run();
        log.log(LogLevel.INFO, "Shapes of the hammer received:", result.hammerParts());
        log.log(LogLevel.INFO, "Vertices of the wedge received:", result.wedgeVertices());
        log.log(LogLevel.INFO, result.sameHammer() && result.sameWedge() ? "Same bodies" : "Bodies differ");
    }

    /**
     * Private constructor.
     */
    private ThrownToolsExample()
    {
        throw new UnsupportedOperationException();
    }
}
