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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.ecs.World;

/**
 * Test the client structural rule: game code that creates or removes a replicated object, or removes a replicated trait
 * from one, fails at the flush with {@link IllegalStateException}; client-only traits and objects stay free
 * (REQ-MP-008, ADR-0038 section 10, ADR-0113).
 */
final class StructuralRuleTest
{
    /** Steps that deliver a snapshot over the loopback network. */
    private static final int SETTLE = 6;

    /**
     * A change game code records on a client world.
     */
    @FunctionalInterface
    interface Change
    {
        /**
         * Records the change.
         *
         * @param client The client.
         * @param proxy A proxy of the client.
         */
        void make(ReplicationRig.ClientSide client, long proxy);
    }

    /**
     * Returns the refused changes.
     *
     * @return The name and the change of each case.
     */
    static Stream<Arguments> refused()
    {
        return Stream.of(Arguments.of("create a replicated object",
                                      (Change) (client, proxy) -> client.replicated.add(client.world.create())),
                         Arguments.of("mark a client-only object as proxy",
                                      (Change) (client, proxy) -> client.replica.getProxies()
                                                                                .add(client.world.create())),
                         Arguments.of("remove a proxy", (Change) (client, proxy) -> client.world.remove(proxy)),
                         Arguments.of("remove Replicated", (Change) (client, proxy) -> client.replicated.remove(proxy)),
                         Arguments.of("remove NetProxy",
                                      (Change) (client, proxy) -> client.replica.getProxies().remove(proxy)),
                         Arguments.of("replace Replicated", (Change) (client, proxy) -> client.replicated.add(proxy)),
                         Arguments.of("remove a replicated trait",
                                      (Change) (client, proxy) -> client.transforms.remove(proxy)));
    }

    /** Rig. */
    private ReplicationRig rig;
    /** The client. */
    private ReplicationRig.ClientSide ann;
    /** The ball of the server. */
    private long ball;
    /** The proxy of the ball. */
    private long proxy;

    /**
     * Joins a client and replicates one ball to it.
     */
    @BeforeEach
    void before()
    {
        rig = new ReplicationRig();
        ann = rig.join("Ann");
        // Without delay the proxies present the newest snapshot applied: its values exactly (ADR-0123).
        ann.replica.setInterpolationDelay(0.0);
        ball = rig.getServer().ball(0, 1.0, 0.0);
        rig.run(SETTLE);
        proxy = ann.replica.findObject(1);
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
     * Each refused change fails at the next flush of the client world, in its update.
     *
     * @param name The case.
     * @param change The change.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("refused")
    void testRefusedAtUpdate(String name, Change change)
    {
        change.make(ann, proxy);
        final ClientWorld replica = ann.replica;

        assertThrows(IllegalStateException.class, () -> replica.update(ReplicationRig.STEP), name);
    }

    /**
     * Each refused change fails at a flush the game code makes itself between two updates.
     *
     * @param name The case.
     * @param change The change.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("refused")
    void testRefusedAtFlush(String name, Change change)
    {
        change.make(ann, proxy);
        final World world = ann.world;

        assertThrows(IllegalStateException.class, world::flush, name);
    }

    /**
     * Client-only traits come and go on a proxy, and client-only objects, with replicated trait types included, are
     * created and removed freely; snapshots go on applying.
     */
    @Test
    void testClientOnlyAllowed()
    {
        ann.tags.remove(proxy);
        final long local = ann.world.create();
        ann.transforms.add(local);
        ann.moves.add(local);
        ann.world.flush();
        ann.transforms.remove(local);
        ann.world.flush();
        ann.world.remove(local);
        ann.tags.add(proxy).owner = 2;
        final int tick = ann.replica.getSnapshotTick();
        rig.getServer().transforms.get(ball).setPosition(3.0, 4.0);
        rig.run(SETTLE);

        assertTrue(ann.replica.getSnapshotTick() > tick);
        assertFalse(ann.world.isAlive(local));
        assertEquals(2, ann.tags.get(proxy).owner);
        assertEquals(rig.getServer().state(), ann.state());
    }

    /**
     * Once the client world is closed, the rule no longer applies: the game discards its world as it likes.
     */
    @Test
    void testClosedFree()
    {
        ann.replica.close();
        ann.world.remove(proxy);
        ann.world.flush();

        assertFalse(ann.world.isAlive(proxy));
    }
}
