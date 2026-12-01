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
import com.b3dgs.lionengine.multiplayer.OversizedSnapshotListener;
import com.b3dgs.lionengine.multiplayer.RelevanceFilter;
import com.b3dgs.lionengine.multiplayer.ServerWorld;
import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.Delivery;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Replicates a field of balls to a viewer that sees only part of it: deltas, a relevance filter, the snapshot limit
 * and a large unreliable message (REQ-MP-006, REQ-MP-007, REQ-MP-012, REQ-NET-011, ADR-0114).
 *
 * <p>
 * The server side ({@code Field}) creates {@value #BALLS} balls bouncing in a field of 200 m by 100 m. Each snapshot is
 * a delta against the last one the viewer acknowledged: only the balls that moved are in it, a ball that leaves the
 * view is sent as removed. The server's {@link RelevanceFilter} gives the viewer the balls within
 * {@value #VIEW} m of the center of the field only, so that its proxies come and go, a ball entering again being
 * created again by its factory. Once per second the server sends to everyone a minimap of the whole field, a game
 * message of {@link Delivery#UNRELIABLE_FRAGMENTED} whose 2,048 bytes are cut into two fragments.
 * </p>
 *
 * <p>
 * Then every ball becomes relevant with a snapshot limit of one fragment ({@link ServerWorld#setMaxSnapshotFragments}):
 * the delta that brings the other balls is larger than one datagram, so that it is not sent, and each time the
 * {@link OversizedSnapshotListener} tells the size and the limit in bytes; the viewer keeps its view meanwhile. Back
 * to the default limit of {@value ServerWorld#DEFAULT_SNAPSHOT_FRAGMENTS} fragments, the next delta brings every ball,
 * cut into fragments; once the server stops the balls, the viewer holds each at its exact position. The run is that of
 * {@link ReplicationExample}: a "LAN" {@link LoopbackNetwork} with {@link ConditionedTransport}, a time advanced by the
 * run, the same result for the same conditions.
 * </p>
 *
 * @since 11.0.0
 */
public final class RelevanceExample
{
    /** Steps per second of the run. */
    public static final int STEPS_PER_SECOND = 60;
    /** Game id of the example. */
    public static final String GAME = "demo:field";
    /** Game version of the example. */
    public static final int VERSION = 1;
    /** Balls of the field. */
    public static final int BALLS = 100;
    /** Half size of the view of the viewer, in meters. */
    public static final double VIEW = 25.0;
    /** A LAN with some latency, jitter and loss, both ways. */
    public static final NetworkConditions LAN = new NetworkConditions(0.03, 0.005, 0.05, 0.0, 0.0, 9L);

    /** Nanoseconds per second. */
    private static final double NANOS_PER_SECOND = 1e9;
    /** Duration of one step, in nanoseconds. */
    private static final long STEP_NANOS = Math.round(NANOS_PER_SECOND / STEPS_PER_SECOND);
    /** Duration of one step, in seconds. */
    private static final double STEP_SECONDS = 1.0 / STEPS_PER_SECOND;
    /** Steps of the view phase: 4 s. */
    private static final int VIEW_STEPS = 240;
    /** Steps of the other phases: 2 s. */
    private static final int PHASE_STEPS = 120;
    /** Seed offset of the viewer's conditions. */
    private static final long VIEWER_SEED = 1L;
    /** Largest speed of a ball on each axis, in meters per second. */
    private static final int MAX_SPEED = 9;
    /** Spread of the horizontal start positions, in meters per ball. */
    private static final double SPREAD_X = 37.0;
    /** Spread of the vertical start positions, in meters per ball. */
    private static final double SPREAD_Y = 53.0;
    /** Spread of the vertical speeds, in speeds per ball. */
    private static final int SPREAD_SPEED = 7;

    /**
     * Runs the example.
     *
     * @param lan The conditions of the LAN (never {@code null}).
     * @return The outcome.
     */
    public static RelevanceResult run(NetworkConditions lan)
    {
        final long[] now =
        {
            0L
        };
        final NetworkTime time = () -> now[0];
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport serverTransport = new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), lan, time);
        final Field field = new Field(serverTransport, time);
        final NetworkConditions viewerLan = new NetworkConditions(lan.latency(),
                                                                  lan.jitter(),
                                                                  lan.loss(),
                                                                  lan.duplication(),
                                                                  lan.reordering(),
                                                                  lan.seed() + VIEWER_SEED);
        final Viewer viewer = new Viewer(serverTransport.getLocalAddress(),
                                         new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT),
                                                                  viewerLan,
                                                                  time),
                                         time);
        viewer.connect();
        final int speeds = 2 * MAX_SPEED + 1;
        for (int i = 0; i < BALLS; i++)
        {
            final double x = i * SPREAD_X % (2.0 * Field.HALF_WIDTH) - Field.HALF_WIDTH;
            final double y = i * SPREAD_Y % (2.0 * Field.HALF_HEIGHT) - Field.HALF_HEIGHT;
            final double velocityX = (double) (i % speeds) - MAX_SPEED;
            final double velocityY = (double) (i * SPREAD_SPEED % speeds) - MAX_SPEED;
            field.spawn(x, y, velocityX, velocityY);
        }
        steps(now, field, viewer, PHASE_STEPS / 2);
        field.watch(viewer.getPlayerId(), VIEW);
        steps(now, field, viewer, VIEW_STEPS);
        final int viewBalls = viewer.getProxies();
        final int ballsInView = field.countWithin(VIEW);
        field.showAll(1);
        steps(now, field, viewer, PHASE_STEPS);
        field.showAll(ServerWorld.DEFAULT_SNAPSHOT_FRAGMENTS);
        field.stop();
        steps(now, field, viewer, PHASE_STEPS);
        final RelevanceResult result = new RelevanceResult(field.getBalls(),
                                                           viewBalls,
                                                           ballsInView,
                                                           viewer.getCreated(),
                                                           field.getReported(),
                                                           field.getReportedLimit(),
                                                           viewer.getProxies(),
                                                           viewer.matches(field),
                                                           viewer.getMinimaps(),
                                                           viewer.getMinimapBalls(),
                                                           viewer.getDropped());
        viewer.close();
        field.close();
        return result;
    }

    /**
     * Runs steps: the time, the server world, then the client world.
     *
     * @param now The current time, in nanoseconds, advanced.
     * @param field The server side.
     * @param viewer The client side.
     * @param count The number of steps.
     */
    private static void steps(long[] now, Field field, Viewer viewer, int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += STEP_NANOS;
            field.update(STEP_SECONDS);
            viewer.update(STEP_SECONDS);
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
        final RelevanceResult result = run(LAN);
        log.log(LogLevel.INFO, "Balls on the server:", result.serverBalls());
        log.log(LogLevel.INFO, "Proxies in the view:", result.viewBalls());
        log.log(LogLevel.INFO, "Proxies created:", result.proxiesCreated());
        log.log(LogLevel.INFO, "Snapshots over one fragment:", result.reported());
        log.log(LogLevel.INFO, "Bytes of one fragment:", result.reportedLimit());
        log.log(LogLevel.INFO, "Balls on the last minimap:", result.minimapBalls());
        log.log(LogLevel.INFO, result.converged() ? "Every proxy at its ball" : "Proxies differ");
    }

    /**
     * Private constructor.
     */
    private RelevanceExample()
    {
        throw new UnsupportedOperationException();
    }
}
