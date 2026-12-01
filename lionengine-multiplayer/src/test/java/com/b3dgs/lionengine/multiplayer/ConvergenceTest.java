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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.ServerConfig;
import com.b3dgs.lionengine.traits.MovementSystem;

/**
 * The convergence suite: a server world and two client worlds over a network that loses, duplicates, reorders and
 * delays datagrams, for {@value #TICKS} ticks of objects created, moved, given and deprived of traits, and removed;
 * after every snapshot a client applies, its replicated objects and their encoded traits equal those of the server at
 * the tick of that snapshot, among the objects relevant to it (REQ-MP-006, REQ-MP-007, REQ-MP-012, ADR-0038 section 3,
 * ADR-0115).
 *
 * <p>
 * Conditions of the integration test of the feature page: latency 0.1 s, jitter 0.03 s, loss 0.2, duplication 0.05,
 * reordering 0.1, each transport with its own fixed seed.
 * </p>
 */
final class ConvergenceTest
{
    /** Ticks of the scenario. */
    private static final int TICKS = 3000;
    /** One-way latency, in seconds. */
    private static final double LATENCY = 0.1;
    /** Jitter, in seconds. */
    private static final double JITTER = 0.03;
    /** Loss probability. */
    private static final double LOSS = 0.2;
    /** Duplication probability. */
    private static final double DUPLICATION = 0.05;
    /** Reordering probability. */
    private static final double REORDERING = 0.1;
    /** Balls at the start. */
    private static final int BALLS = 12;
    /** Ticks between two creations. */
    private static final int CREATE_PERIOD = 37;
    /** Ticks between two removals. */
    private static final int REMOVE_PERIOD = 53;
    /** Ticks between two trait changes. */
    private static final int TRAIT_PERIOD = 29;
    /** Width of the arena: a ball beyond it turns back. */
    private static final double ARENA = 40.0;
    /** Half width of the region relevant to the first client. */
    private static final double REGION = 15.0;
    /** Fewest snapshots each client applies: a third of those sent. */
    private static final int MIN_APPLIED = TICKS / ServerConfig.DEFAULT_SNAPSHOT_INTERVAL / 3;

    /** Rig. */
    private ReplicationRig rig;
    /** Server side. */
    private ReplicationRig.ServerSide server;
    /** The clients. */
    private final List<ReplicationRig.ClientSide> clients = new ArrayList<>();
    /** The encoded server state relevant to each client, by client then by snapshot tick. */
    private final List<Map<Integer, Map<Integer, String>>> expected = new ArrayList<>();
    /** The snapshots applied by each client. */
    private int[] applied;
    /** The balls of the server, oldest first. */
    private final List<Long> balls = new ArrayList<>();
    /** {@code true} to limit the first client to a region. */
    private boolean regional;
    /** The first tick of the scenario, after the joins. */
    private int firstTick;
    /** The network ids the first client held at its last snapshot. */
    private final Set<Integer> held = new HashSet<>();
    /** The network ids the first client ever held. */
    private final Set<Integer> seen = new HashSet<>();
    /** The objects that left the first client while the server kept them. */
    private int left;
    /** The objects that came back to the first client. */
    private int returned;

    /**
     * Tells whether a ball is relevant to a player: the first client only sees the balls near the center when the
     * scenario is regional, the second client sees everything.
     *
     * @param playerId The player.
     * @param objectId The ball.
     * @return {@code true} if relevant.
     */
    private boolean isRelevant(int playerId, long objectId)
    {
        return !regional
               || playerId != clients.get(0).session.getPlayerId()
               || Math.abs(server.transforms.get(objectId).getX()) < REGION;
    }

    /**
     * Joins two clients under the conditions of a seed and starts the server systems and the balls.
     *
     * @param seed The seed of the conditions.
     */
    private void start(long seed)
    {
        final NetworkConditions conditions = new NetworkConditions(LATENCY,
                                                                   JITTER,
                                                                   LOSS,
                                                                   DUPLICATION,
                                                                   REORDERING,
                                                                   seed);
        rig = new ReplicationRig(ServerConfig.DEFAULT_SNAPSHOT_INTERVAL, conditions);
        server = rig.getServer();
        clients.add(rig.join("Ann"));
        clients.add(rig.join("Bob"));
        applied = new int[clients.size()];
        for (int i = 0; i < clients.size(); i++)
        {
            // Without delay the proxies present the newest snapshot applied: its values exactly (ADR-0123).
            clients.get(i).replica.setInterpolationDelay(0.0);
            expected.add(new HashMap<>());
        }
        server.world.addSystem(new MovementSystem(server.world, server.transforms, server.moves), MovementSystem.SLOT);
        server.replica.setRelevanceFilter(this::isRelevant);
        for (int i = 0; i < BALLS; i++)
        {
            balls.add(Long.valueOf(server.ball(i % 3, i - BALLS / 2.0, (i % 5 - 2) * 3.0)));
        }
        server.world.flush();
        firstTick = server.replica.getTick();
    }

    /**
     * Changes the server world before a tick: the turn of the balls going out of the arena, trait changes, removals and
     * creations.
     *
     * @param tick The index of the tick in the scenario.
     */
    private void script(int tick)
    {
        for (int i = 0; i < balls.size(); i++)
        {
            final long ball = balls.get(i).longValue();
            final double x = server.transforms.get(ball).getX();
            final double velocity = server.moves.get(ball).getVelocityX();
            if (Math.abs(x) > ARENA && x * velocity > 0.0)
            {
                server.moves.get(ball).setVelocity(-velocity, 0.0);
            }
        }
        if (tick % TRAIT_PERIOD == 0 && !balls.isEmpty())
        {
            final long ball = balls.get(tick % balls.size()).longValue();
            if (server.gravities.has(ball))
            {
                server.gravities.remove(ball);
            }
            else
            {
                server.gravities.add(ball).setAcceleration(-tick * 0.01);
            }
        }
        if (tick % REMOVE_PERIOD == 0 && !balls.isEmpty())
        {
            server.world.remove(balls.remove(tick % balls.size()).longValue());
        }
        if (tick % CREATE_PERIOD == 0)
        {
            balls.add(Long.valueOf(server.ball(tick % 4, tick % 7 - 3.0, (tick % 9 - 4) * 2.0)));
        }
    }

    /**
     * Runs one tick: the server, the record of its state at a snapshot tick, then each client checked if it applied a
     * new snapshot.
     */
    private void tick()
    {
        final int tick = server.replica.getTick();
        final int[] before = new int[clients.size()];
        for (int i = 0; i < clients.size(); i++)
        {
            before[i] = clients.get(i).replica.getSnapshotTick();
        }
        rig.getTime().advance(ReplicationRig.STEP_NANOS);
        server.replica.update(ReplicationRig.STEP);
        if (tick % ServerConfig.DEFAULT_SNAPSHOT_INTERVAL == 0)
        {
            recordState(tick);
        }
        for (int i = 0; i < clients.size(); i++)
        {
            final ReplicationRig.ClientSide client = clients.get(i);
            client.replica.update(ReplicationRig.STEP);
            final int applies = client.replica.getSnapshotTick();
            if (applies != before[i])
            {
                assertTrue(applies > before[i]);
                final Map<Integer, String> state = client.state();
                assertEquals(expectedAt(i, applies), state, () -> "Tick " + applies);
                applied[i]++;
                if (i == 0)
                {
                    follow(state.keySet(), applies);
                }
            }
        }
    }

    /**
     * Counts the objects that left the first client while the server kept them, and those that came back.
     *
     * @param ids The network ids the first client holds after a snapshot.
     * @param tick The tick of the snapshot.
     */
    private void follow(Set<Integer> ids, int tick)
    {
        final Map<Integer, String> all = expectedAt(1, tick);
        for (final Integer id : held)
        {
            if (!ids.contains(id) && all.containsKey(id))
            {
                left++;
            }
        }
        for (final Integer id : ids)
        {
            if (!held.contains(id) && seen.contains(id))
            {
                returned++;
            }
        }
        held.clear();
        held.addAll(ids);
        seen.addAll(ids);
    }

    /**
     * Returns the encoded server state relevant to a client at a snapshot tick: empty before the scenario (the joins).
     *
     * @param client The index of the client.
     * @param tick The snapshot tick.
     * @return The state.
     */
    private Map<Integer, String> expectedAt(int client, int tick)
    {
        final Map<Integer, String> state;
        if (tick < firstTick)
        {
            state = Map.of();
        }
        else
        {
            state = expected.get(client).get(Integer.valueOf(tick));
        }
        return state;
    }

    /**
     * Records the encoded server state relevant to each client at a snapshot tick.
     *
     * @param tick The tick.
     */
    private void recordState(int tick)
    {
        final Map<Integer, String> state = server.state();
        for (int i = 0; i < clients.size(); i++)
        {
            final int playerId = clients.get(i).session.getPlayerId();
            final Map<Integer, String> relevant = new TreeMap<>();
            for (int j = 0; j < server.query.getCount(); j++)
            {
                final long objectId = server.query.getId(j);
                if (isRelevant(playerId, objectId))
                {
                    final Integer networkId = Integer.valueOf(server.replicated.get(objectId).getNetworkId());
                    relevant.put(networkId, state.get(networkId));
                }
            }
            expected.get(i).put(Integer.valueOf(tick), relevant);
        }
    }

    /**
     * Runs the scenario and checks the counts: each client applied many snapshots, most of them deltas, and none was
     * dropped or too large.
     */
    private void run()
    {
        try
        {
            for (int i = 0; i < TICKS; i++)
            {
                script(i);
                tick();
            }
            for (int i = 0; i < clients.size(); i++)
            {
                final ReplicationRig.ClientSide client = clients.get(i);
                final int count = applied[i];
                assertTrue(count > MIN_APPLIED, () -> "Applied: " + count);
                assertTrue(client.kinds.getDelta() > client.kinds.getComplete());
                assertEquals(0, client.replica.getDroppedSnapshots());
            }
            assertEquals(0, server.replica.getOversizedSnapshots());
        }
        finally
        {
            rig.close();
        }
    }

    /**
     * Every object relevant to every client: each client holds, after every snapshot it applies, the objects and
     * values of the server at the tick of that snapshot.
     *
     * @param seed The seed of the conditions.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        11L, 23L, 47L
    })
    void testConvergence(long seed)
    {
        start(seed);
        run();
    }

    /**
     * The first client sees only the balls near the center: balls leave and enter its region, so that they disappear
     * from it and appear again, while the second client sees every ball; each client converges on its own view.
     *
     * @param seed The seed of the conditions.
     */
    @ParameterizedTest
    @ValueSource(longs =
    {
        5L, 31L
    })
    void testConvergenceWithRelevance(long seed)
    {
        regional = true;
        start(seed);
        run();
        assertTrue(left > 0, () -> "Left: " + left);
        assertTrue(returned > 0, () -> "Returned: " + returned);
        assertTrue(clients.get(0).balls.getCreated() > clients.get(0).state().size() + returned);
    }
}
