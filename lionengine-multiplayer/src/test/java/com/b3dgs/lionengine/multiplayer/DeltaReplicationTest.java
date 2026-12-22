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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Test the deltas between a server world and two client worlds over a loopback network: deltas once a snapshot is
 * acknowledged, the fallback to a complete snapshot, removal by absence, the relevance filter, snapshots cut into
 * fragments, the snapshot limit with its listener, and a new client world on a session whose baseline it lacks
 * (REQ-MP-006, REQ-MP-007, REQ-MP-012, ADR-0115).
 */
final class DeltaReplicationTest
{
    /** Steps that deliver a snapshot and its acknowledgement over the loopback network. */
    private static final int SETTLE = 9;
    /** Steps longer than the history of the server: 64 snapshots and some. */
    private static final int BEYOND_HISTORY = 210;
    /** Balls of the fragmented snapshots: about 3 fragments at the default datagram size. */
    private static final int MANY = 60;
    /** Bytes of the test codec of a transform: six {@code double} values. */
    private static final int TRANSFORM_BYTES = 48;
    /** The region relevant to Ann: the balls whose position is below it. */
    private static final double REGION = 10.0;

    /** Rig. */
    private ReplicationRig rig;
    /** Server side. */
    private ReplicationRig.ServerSide server;
    /** First client. */
    private ReplicationRig.ClientSide ann;
    /** Second client. */
    private ReplicationRig.ClientSide bob;

    /**
     * Joins two clients.
     */
    @BeforeEach
    void before()
    {
        rig = new ReplicationRig();
        server = rig.getServer();
        ann = rig.join("Ann");
        bob = rig.join("Bob");
    }

    /**
     * Closes the rig.
     */
    @AfterEach
    void after()
    {
        rig.close();
    }

    /**
     * Runs steps of the server and of Bob only, Ann not updated.
     *
     * @param steps The number of steps.
     */
    private void runWithoutAnn(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            server.replica.update(ReplicationRig.STEP);
            bob.replica.update(ReplicationRig.STEP);
        }
    }

    /**
     * Once a client acknowledged a snapshot, it is its baseline and the next snapshots are deltas holding only what
     * changed: a ball at rest is left out, and of the moving ball only its position.
     */
    @Test
    void testDeltasAfterAcknowledgement()
    {
        final long moving = server.ball(0, 0.0, 0.0);
        server.ball(0, 5.0, 0.0);
        rig.run(SETTLE);
        final int complete = ann.kinds.getComplete();
        final int delta = ann.kinds.getDelta();

        for (int i = 0; i < SETTLE; i++)
        {
            server.transforms.get(moving).setPosition(i, 0.0);
            rig.step();
        }

        assertNotEquals(PlayerBaseline.NONE, server.replica.getBaseline(ann.session.getPlayerId()));
        assertNotEquals(PlayerBaseline.NONE, server.replica.getBaseline(bob.session.getPlayerId()));
        assertEquals(complete, ann.kinds.getComplete());
        assertEquals(delta + SETTLE / 3, ann.kinds.getDelta());
        assertTrue(ann.kinds.getLast() < 2 * TRANSFORM_BYTES, () -> "Delta of " + ann.kinds.getLast() + " bytes");
        rig.run(SETTLE);
        assertEquals(server.state(), ann.state());
        assertEquals(server.state(), bob.state());
        assertEquals(PlayerBaseline.NONE, server.replica.getBaseline(0));
    }

    /**
     * A client that acknowledges nothing for longer than the history receives a complete snapshot again, and converges
     * on it.
     */
    @Test
    void testFallbackToComplete()
    {
        final long ball = server.ball(0, 0.0, 0.0);
        rig.run(SETTLE);
        final int complete = ann.kinds.getComplete();
        server.transforms.get(ball).setPosition(3.0, 4.0);

        runWithoutAnn(BEYOND_HISTORY);
        assertEquals(PlayerBaseline.NONE, server.replica.getBaseline(ann.session.getPlayerId()));
        rig.run(SETTLE);

        assertTrue(ann.kinds.getComplete() > complete);
        assertEquals(server.state(), ann.state());
        assertNotEquals(PlayerBaseline.NONE, server.replica.getBaseline(ann.session.getPlayerId()));
    }

    /**
     * An object removed from the server world, or no longer replicated, is removed from the clients by the next delta.
     */
    @Test
    void testRemovalByAbsence()
    {
        final long first = server.ball(0, 1.0, 0.0);
        final long second = server.ball(0, 2.0, 0.0);
        server.ball(0, 3.0, 0.0);
        rig.run(SETTLE);
        final int complete = ann.kinds.getComplete();
        assertEquals(3, ann.query.getCount());

        server.world.remove(first);
        server.replica.getReplicated().remove(second);
        rig.run(SETTLE);

        assertEquals(complete, ann.kinds.getComplete());
        assertEquals(1, ann.query.getCount());
        assertEquals(World.NO_OBJECT, ann.replica.findObject(1));
        assertEquals(World.NO_OBJECT, ann.replica.findObject(2));
        assertEquals(server.state(), ann.state());
        assertEquals(server.state(), bob.state());
    }

    /**
     * With a filter relevant to Ann only below a position, a ball moving away disappears from Ann and stays on Bob;
     * coming back, it is created again on Ann by its factory; without filter, every ball is relevant again.
     */
    @Test
    void testRelevance()
    {
        final int annId = ann.session.getPlayerId();
        final long ball = server.ball(0, 0.0, 0.0);
        server.ball(0, REGION + 1.0, 0.0);
        server.world.flush();
        server.replica.setRelevanceFilter((playerId, objectId) -> playerId != annId
                                                                  || server.transforms.get(objectId).getX() < REGION);
        rig.run(SETTLE);
        assertEquals(1, ann.query.getCount());
        assertEquals(2, bob.query.getCount());

        server.transforms.get(ball).setPosition(REGION * 2, 0.0);
        rig.run(SETTLE);
        assertEquals(0, ann.query.getCount());
        assertEquals(World.NO_OBJECT, ann.replica.findObject(1));
        assertEquals(2, bob.query.getCount());

        server.transforms.get(ball).setPosition(1.0, 0.0);
        rig.run(SETTLE);
        assertEquals(1, ann.query.getCount());
        assertNotEquals(World.NO_OBJECT, ann.replica.findObject(1));
        assertEquals(2, ann.balls.getCreated());
        assertEquals(1.0, ann.transforms.get(ann.replica.findObject(1)).getX());

        server.replica.setRelevanceFilter(null);
        rig.run(SETTLE);
        assertEquals(server.state(), ann.state());
        assertEquals(1, bob.balls.getCreated() - 1);
    }

    /**
     * A snapshot larger than one datagram is cut into fragments and applied whole.
     */
    @Test
    void testFragmented()
    {
        for (int i = 0; i < MANY; i++)
        {
            server.ball(i % 4, i, -i);
        }
        rig.run(SETTLE);

        assertTrue(ann.kinds.getLargest() > server.session.getMaxFragmentedSize(ann.session.getPlayerId(), 1));
        assertEquals(MANY, ann.query.getCount());
        assertEquals(server.state(), ann.state());
        assertEquals(0, server.replica.getOversizedSnapshots());
    }

    /**
     * Above the snapshot limit, the snapshot of a player is not sent, counted and reported once per player and
     * snapshot with its size and the limit in bytes; a client with a baseline keeps receiving its small deltas.
     */
    @Test
    void testLimitAndListener()
    {
        final List<String> reports = new ArrayList<>();
        server.replica.setOversizedListener((playerId, tick, size, maxSize) -> reports.add(playerId + ":" + maxSize));
        for (int i = 0; i < MANY; i++)
        {
            server.ball(0, i, 0.0);
        }
        rig.run(SETTLE);
        final int annId = ann.session.getPlayerId();
        server.replica.setMaxSnapshotFragments(2);
        final ReplicationRig.ClientSide cat = rig.join("Cat", UdpTransport.DEFAULT_MAX_PAYLOAD);
        final int catId = cat.session.getPlayerId();
        reports.clear();
        final int before = server.replica.getOversizedSnapshots();
        rig.run(SETTLE);

        assertEquals(ClientWorld.NO_SNAPSHOT, cat.replica.getSnapshotTick());
        assertEquals(SETTLE / 3, server.replica.getOversizedSnapshots() - before);
        assertEquals(SETTLE / 3, reports.size());
        assertEquals(catId + ":" + server.session.getMaxFragmentedSize(catId, 2), reports.get(0));
        assertEquals(server.state(), ann.state());
        assertNotEquals(PlayerBaseline.NONE, server.replica.getBaseline(annId));
        assertEquals(2, server.replica.getMaxSnapshotFragments());

        server.replica.setMaxSnapshotFragments(ServerWorld.DEFAULT_SNAPSHOT_FRAGMENTS);
        server.replica.setOversizedListener(null);
        rig.run(SETTLE);
        assertEquals(server.state(), cat.state());
        assertEquals(SETTLE / 3, reports.size());
    }

    /**
     * The listener may kick the player whose snapshot is too large, and others: each player left is told once, none is
     * skipped, and the update goes on (ADR-0466).
     *
     * @param all {@code true} to kick every player at the first report, {@code false} to kick the player reported.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testKickFromListener(boolean all)
    {
        rig.join("Cat");
        final List<Integer> reports = new ArrayList<>();
        final List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < server.session.getPlayers().size(); i++)
        {
            ids.add(Integer.valueOf(server.session.getPlayers().get(i).getId()));
        }
        server.replica.setMaxSnapshotFragments(1);
        server.replica.setOversizedListener((playerId, tick, size, maxSize) ->
        {
            reports.add(Integer.valueOf(playerId));
            assertTrue(size > maxSize);
            for (final Integer id : ids)
            {
                if (all || id.intValue() == playerId)
                {
                    server.session.kick(id.intValue(), "Too slow");
                }
            }
        });
        for (int i = 0; i < MANY; i++)
        {
            server.ball(0, i, 0.0);
        }
        rig.run(SETTLE);

        assertEquals(all ? ids.subList(0, 1) : ids, reports);
        assertEquals(ids.size(), server.replica.getOversizedSnapshots());
        assertEquals(0, server.session.getPlayers().size());
    }

    /**
     * The limit is in [1, 255] and 64 by default; the setters fail once the server world is closed.
     */
    @Test
    void testServerChecks()
    {
        final ServerWorld replica = server.replica;

        assertEquals(ServerWorld.DEFAULT_SNAPSHOT_FRAGMENTS, replica.getMaxSnapshotFragments());
        assertEquals(64, ServerWorld.DEFAULT_SNAPSHOT_FRAGMENTS);
        assertEquals(255, ServerWorld.MAX_SNAPSHOT_FRAGMENTS);
        assertThrows(IllegalArgumentException.class, () -> replica.setMaxSnapshotFragments(0));
        assertThrows(IllegalArgumentException.class, () -> replica.setMaxSnapshotFragments(256));
        replica.setMaxSnapshotFragments(1);
        replica.setMaxSnapshotFragments(ServerWorld.MAX_SNAPSHOT_FRAGMENTS);
        assertEquals(ServerWorld.MAX_SNAPSHOT_FRAGMENTS, replica.getMaxSnapshotFragments());
        replica.setRelevanceFilter(null);
        replica.setOversizedListener(null);
        replica.close();
        replica.close();

        assertThrows(IllegalStateException.class, () -> replica.setMaxSnapshotFragments(1));
        assertThrows(IllegalStateException.class, () -> replica.setRelevanceFilter(null));
        assertThrows(IllegalStateException.class, () -> replica.setOversizedListener(null));
    }

    /**
     * A new client world on Ann's session receives the deltas meant for the previous one: it drops them until its reset
     * reaches the server, then converges on a complete snapshot.
     */
    @Test
    void testNewClientWorld()
    {
        server.ball(0, 1.0, 0.0);
        rig.run(SETTLE);
        ann.replica.close();
        server.ball(0, 2.0, 0.0);
        runWithoutAnn(SETTLE);

        final Side next = new Side();
        final ClientWorld replica = new ClientWorld(next.world, ann.session, next.schema);
        next.bind(replica::register, replica.getReplicated());
        for (int i = 0; i < SETTLE; i++)
        {
            rig.getTime().advance(ReplicationRig.STEP_NANOS);
            server.replica.update(ReplicationRig.STEP);
            replica.update(ReplicationRig.STEP);
            bob.replica.update(ReplicationRig.STEP);
        }

        assertTrue(replica.getStats().getDroppedSnapshots() > 0);
        assertEquals(server.state(), next.state());
        assertEquals(0, ann.replica.getStats().getDroppedSnapshots());
    }
}
