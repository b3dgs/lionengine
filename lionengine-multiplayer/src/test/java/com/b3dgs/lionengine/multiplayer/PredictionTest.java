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
package com.b3dgs.lionengine.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test the prediction of a client world: the predicted objects, the byte comparison at each snapshot, the replay of
 * the ticks after a wrong prediction with the recorded frames, the snap of a snapshot outside the history, the history
 * cleared at a jump of the client tick, and a predicted avatar ending at the server position under the conditions of
 * the convergence suite (REQ-MP-011, ADR-0038 section 5, ADR-0128).
 */
final class PredictionTest
{
    /** Latency of each way of a link without loss, in seconds. */
    private static final double LATENCY = 0.05;
    /** Most steps before the client tick starts. */
    private static final int START = 600;
    /** Steps that settle the tick alignment. */
    private static final int SETTLE = 400;
    /** Steps of a run. */
    private static final int RUN = 600;
    /** Steps of a stall that makes the client tick jump. */
    private static final int STALL = 90;
    /**
     * Steps of a server stall that leaves the client ahead of the next snapshot by more than the history but not
     * enough to jump: about 10 ticks ahead at {@link #LATENCY}, plus the stall.
     */
    private static final int SHORT_STALL = 56;
    /** Steps of the scripted play under the conditions of the convergence suite. */
    private static final int PLAY = 1500;
    /** Steps at rest at the end of a play. */
    private static final int REST = 300;
    /** Most steps until an expected event. */
    private static final int WAIT = 120;

    /** The script of the local player. */
    private final TestInputs.Script script = new TestInputs.Script(11, 40, 20, 13);
    /** The rig. */
    private ReplicationRig rig;
    /** The server. */
    private ReplicationRig.ServerSide server;
    /** The client. */
    private ReplicationRig.ClientSide client;
    /** The avatars of the server. */
    private AvatarSystem serverAvatars;
    /** The avatars of the client. */
    private AvatarSystem clientAvatars;
    /** The crate of the local player, on the server. */
    private long crate;

    /**
     * Closes the rig.
     */
    @AfterEach
    void after()
    {
        if (rig != null)
        {
            rig.close();
        }
    }

    /**
     * Only the objects of a predicted type owned by the local player are predicted: they do not carry
     * {@link NetProxy}, the marker following a change of owner, and the interpolation leaves them as they are.
     */
    @Test
    void testPredictedObjects()
    {
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY);
        server = rig.getServer();
        client = rig.join("Ann");
        final int local = client.session.getPlayerId();
        final long other = server.replica.create(TestTraits.CRATE, 0);
        server.transforms.add(other).setPosition(0.0, 0.0);
        final long ball = server.ball(local, 0.0, 0.0);
        crate = server.replica.create(TestTraits.CRATE, local);
        server.transforms.add(crate).setPosition(2.0, 0.0);
        rig.run(WAIT);

        final long mine = client.replica.findObject(networkId(crate));
        assertNotEquals(World.NO_OBJECT, mine);
        assertFalse(client.replica.getProxies().has(mine));
        assertTrue(client.replica.getProxies().has(client.replica.findObject(networkId(other))));
        assertTrue(client.replica.getProxies().has(client.replica.findObject(networkId(ball))));
        assertEquals(2.0, client.transforms.get(mine).getX());

        final int corrections = client.replica.getStats().getCorrections();
        server.replicated.get(crate).setOwner(0);
        server.replicated.get(other).setOwner(local);
        rig.run(WAIT);

        assertEquals(mine, client.replica.findObject(networkId(crate)));
        assertTrue(client.replica.getProxies().has(mine));
        assertFalse(client.replica.getProxies().has(client.replica.findObject(networkId(other))));
        assertEquals(corrections + 1, client.replica.getStats().getCorrections());
    }

    /**
     * On a link without loss, the server applies the frames the client predicted with: every snapshot equals the
     * prediction of its tick, nothing is corrected or replayed, and the client position of each tick is the server
     * position of that tick.
     */
    @Test
    void testRightPrediction()
    {
        start(new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY));
        play(SETTLE);
        final int corrections = client.replica.getStats().getCorrections();
        final int snaps = client.replica.getStats().getSnaps();
        final int replays = clientAvatars.getReplays();
        final int first = server.replica.getTick();
        play(RUN);

        assertEquals(corrections, client.replica.getStats().getCorrections());
        assertEquals(snaps, client.replica.getStats().getSnaps());
        assertEquals(replays, clientAvatars.getReplays());
        checkPositions(first);
        rest();
        assertEquals(serverAvatars.getEffects(), clientAvatars.getEffects());
        assertTrue(serverAvatars.getEffects() > (SETTLE + RUN) / 11 - 2);
    }

    /**
     * A push of the server the client does not know makes the next snapshot differ from the prediction: the server
     * state is written and the ticks after the snapshot up to the last tick run are replayed once each with
     * {@link ClientWorld#isReplaying()}, after which the client positions are the server positions again; the effects
     * of the replayed ticks are not repeated.
     */
    @Test
    void testCorrection()
    {
        start(new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY));
        play(SETTLE);
        final int corrections = client.replica.getStats().getCorrections();
        final int replays = clientAvatars.getReplays();
        clientAvatars.takeReplayed();
        final int pushTick = server.replica.getTick() + 2;
        serverAvatars.pushAt(pushTick);
        int last = client.replica.getFrame().getTick();
        for (int i = 0; i < WAIT && client.replica.getStats().getCorrections() == corrections; i++)
        {
            last = client.replica.getFrame().getTick();
            script.step();
            rig.step();
        }

        assertEquals(corrections + 1, client.replica.getStats().getCorrections());
        final int tick = client.replica.getSnapshotTick();
        assertTrue(tick >= pushTick);
        assertTrue(last > tick);
        final StringBuilder expected = new StringBuilder();
        for (int replayed = tick + 1; replayed <= last; replayed++)
        {
            expected.append(replayed).append(' ');
        }
        assertEquals(expected.toString().trim(), clientAvatars.takeReplayed());
        assertEquals(replays + last - tick, clientAvatars.getReplays());
        assertFalse(client.replica.isReplaying());

        play(RUN);
        assertEquals(corrections + 1, client.replica.getStats().getCorrections());
        checkPositions(tick + 1);
        rest();
        assertEquals(serverAvatars.getEffects(), clientAvatars.getEffects());
    }

    /**
     * A server stalled 56 steps leaves the client ahead of the next snapshot by more than the history, but not enough
     * to jump: the server state is taken without replay and counted as a snap.
     */
    @Test
    void testSnapBeyondHistory()
    {
        start(new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY));
        play(SETTLE);
        for (int i = 0; i < SHORT_STALL; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            script.step();
            client.replica.update(ReplicationRig.STEP);
        }
        final int corrections = client.replica.getStats().getCorrections();
        final int snaps = client.replica.getStats().getSnaps();
        final int replays = clientAvatars.getReplays();
        final int applied = client.replica.getSnapshotTick();
        int last = client.replica.getFrame().getTick();
        for (int i = 0; i < WAIT && client.replica.getSnapshotTick() == applied; i++)
        {
            last = client.replica.getFrame().getTick();
            play(1);
        }

        assertTrue(last - client.replica.getSnapshotTick() >= ClientWorld.PREDICTION_HISTORY);
        assertEquals(0, client.replica.getStats().getJumps());
        assertEquals(snaps + 1, client.replica.getStats().getSnaps());
        assertEquals(corrections, client.replica.getStats().getCorrections());
        assertEquals(replays, clientAvatars.getReplays());
    }

    /**
     * A client stalled 90 steps jumps forward: the history is cleared and the snapshot of the jump is a snap, without
     * replay.
     */
    @Test
    void testJumpForward()
    {
        start(new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY));
        play(SETTLE);
        for (int i = 0; i < STALL; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            server.replica.update(ReplicationRig.STEP);
        }
        checkJumpSnap(true);
    }

    /**
     * A server stalled 90 steps leaves the client far ahead: it jumps back, the history is cleared and the snapshot
     * of the jump is a snap, without replay.
     */
    @Test
    void testJumpBack()
    {
        start(new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, LATENCY));
        play(SETTLE);
        for (int i = 0; i < STALL; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            script.step();
            client.replica.update(ReplicationRig.STEP);
        }
        checkJumpSnap(false);
    }

    /**
     * Under the conditions of the convergence suite, the server applies other frames than the client predicted with
     * (missing and late ones): the prediction is corrected, and once the player rests the predicted avatar ends at the
     * server position exactly.
     *
     * @param seed The seed of the conditions.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        3L, 17L, 42L
    })
    void testConvergence(long seed)
    {
        final NetworkConditions conditions = new NetworkConditions(0.1, 0.03, 0.2, 0.05, 0.1, seed);
        start(new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, conditions));
        play(PLAY);

        assertTrue(client.replica.getStats().getCorrections() > 0);
        rest();
        final Transformable expected = server.transforms.get(crate);
        final Transformable actual = client.transforms.get(client.replica.findObject(networkId(crate)));
        assertEquals(expected.getX(), actual.getX());
        assertEquals(expected.getY(), actual.getY());
        assertTrue(Math.abs(expected.getX()) > 1.0);
    }

    /**
     * Starts a rig: joins a client, adds the avatar systems, creates the crate of the client, and runs until the client
     * tick starts.
     *
     * @param created The rig.
     */
    private void start(ReplicationRig created)
    {
        rig = created;
        server = rig.getServer();
        client = rig.join("Ann");
        serverAvatars = AvatarSystem.server(server);
        clientAvatars = AvatarSystem.client(client);
        crate = server.replica.create(TestTraits.CRATE, client.session.getPlayerId());
        server.transforms.add(crate).setPosition(0.0, 0.0);
        client.replica.setInputSource(script.getState());
        for (int i = 0; i < START && client.replica.getFrame().getTick() == InputFrame.NO_TICK; i++)
        {
            rig.step();
        }
        assertNotEquals(InputFrame.NO_TICK, client.replica.getFrame().getTick());
    }

    /**
     * Runs scripted steps.
     *
     * @param steps The number of steps.
     */
    private void play(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            script.step();
            rig.step();
        }
    }

    /**
     * Rests the script and runs until every frame reached the server.
     */
    private void rest()
    {
        script.rest();
        play(REST);
    }

    /**
     * Checks that the client position of each tick from a tick to the last tick run by the server is the server
     * position of that tick.
     *
     * @param from The first tick checked.
     */
    private void checkPositions(int from)
    {
        final int to = server.replica.getTick() - 1;
        assertTrue(to - from > RUN / 2);
        for (int tick = from; tick <= to; tick++)
        {
            final Double expected = serverAvatars.positionAt(tick);
            assertNotNull(expected);
            assertEquals(expected, clientAvatars.positionAt(tick), "Tick " + tick);
        }
    }

    /**
     * Steps until the client tick jumps, then checks that the snapshot of the jump was a snap without replay.
     *
     * @param forward {@code true} for a jump forward.
     */
    private void checkJumpSnap(boolean forward)
    {
        int corrections = 0;
        int snaps = 0;
        int replays = 0;
        int before = 0;
        for (int i = 0; i < WAIT && client.replica.getStats().getJumps() == 0; i++)
        {
            corrections = client.replica.getStats().getCorrections();
            snaps = client.replica.getStats().getSnaps();
            replays = clientAvatars.getReplays();
            before = client.replica.getFrame().getTick();
            play(1);
        }

        assertEquals(1, client.replica.getStats().getJumps());
        assertEquals(forward, client.replica.getFrame().getTick() > before);
        assertEquals(snaps + 1, client.replica.getStats().getSnaps());
        assertEquals(corrections, client.replica.getStats().getCorrections());
        assertEquals(replays, clientAvatars.getReplays());
    }

    /**
     * Returns the network id of a replicated object of the server.
     *
     * @param objectId The object.
     * @return The network id.
     */
    private int networkId(long objectId)
    {
        return server.replicated.get(objectId).getNetworkId();
    }
}
