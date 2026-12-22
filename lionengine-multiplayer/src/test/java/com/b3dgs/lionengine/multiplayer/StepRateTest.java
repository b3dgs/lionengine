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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.network.ClientConfig;
import com.b3dgs.lionengine.network.ConnectionState;
import com.b3dgs.lionengine.network.NetworkClient;
import com.b3dgs.lionengine.network.UdpTransport;

/**
 * Test the step rate check of {@link ClientWorld}: a client whose loop runs at another step rate than its server is
 * told so once per connection, and goes on (ADR-0474).
 */
final class StepRateTest
{
    /** Steps that are enough for a join. */
    private static final int STEPS = 10;
    /** A step at 50 Hz, in seconds. */
    private static final double OTHER_STEP = 1.0 / 50.0;

    /** Rig, whose server announces 60 Hz. */
    private final ReplicationRig rig = new ReplicationRig();
    /** Messages logged. */
    private final List<String> messages = new ArrayList<>();
    /** Schema of the client. */
    private final ReplicationSchema schema = new Side().schema;
    /** Session of the client. */
    private final NetworkClient session;
    /** Client world tested. */
    private final ClientWorld replica;

    /**
     * Creates the client world, not connected.
     */
    StepRateTest()
    {
        final ClientConfig config = new ClientConfig(rig.getAddress(), "Ann", ReplicationRig.GAME, ReplicationRig.VERSION);
        session = new NetworkClient(schema.configure(config),
                                    rig.getNetwork().open(UdpTransport.EPHEMERAL_PORT),
                                    rig.getTime());
        replica = new ClientWorld(new World(),
                                  session,
                                  schema,
                                  ServerWorld.FIRST_EPOCH,
                                  new Log((level, message, error) -> messages.add(message.toString())));
    }

    /**
     * Closes the sessions.
     */
    @AfterEach
    void after()
    {
        session.close();
        rig.close();
    }

    /**
     * Runs steps of the server then of the client.
     *
     * @param step The step of the client, in seconds.
     */
    private void run(double step)
    {
        for (int i = 0; i < STEPS; i++)
        {
            rig.step();
            replica.update(step);
        }
    }

    /**
     * At the rate of the server, or within 1 % of it, nothing is told.
     */
    @Test
    void testSameRate()
    {
        session.connect();
        run(ReplicationRig.STEP);
        assertEquals(ConnectionState.CONNECTED, session.getState());
        assertFalse(replica.hasStepRateMismatch());

        run(ReplicationRig.STEP * 1.009);
        assertFalse(replica.hasStepRateMismatch());
        assertEquals(List.of(), messages);
    }

    /**
     * Before the join nothing is known; from the first update after it the mismatch is told, logged once, and the
     * client goes on.
     */
    @Test
    void testOtherRate()
    {
        run(OTHER_STEP);
        assertFalse(replica.hasStepRateMismatch());

        session.connect();
        for (int i = 0; i < STEPS && session.getState() != ConnectionState.CONNECTED; i++)
        {
            assertFalse(replica.hasStepRateMismatch());
            rig.step();
            replica.update(OTHER_STEP);
        }
        assertEquals(ConnectionState.CONNECTED, session.getState());
        assertTrue(replica.hasStepRateMismatch());

        run(OTHER_STEP);
        assertTrue(replica.hasStepRateMismatch());
        run(ReplicationRig.STEP);
        assertFalse(replica.hasStepRateMismatch());
        run(OTHER_STEP);
        assertTrue(replica.hasStepRateMismatch());
        assertEquals(1, messages.size());
        assertTrue(messages.get(0).endsWith(" 60 50"), () -> messages.get(0));
        assertEquals(ConnectionState.CONNECTED, session.getState());
    }

    /**
     * A client that leaves is not told anymore, and is told again when it joins again.
     */
    @Test
    void testJoinAgain()
    {
        session.connect();
        run(OTHER_STEP);
        session.disconnect();
        run(OTHER_STEP);
        assertFalse(replica.hasStepRateMismatch());

        session.connect();
        run(OTHER_STEP);
        assertTrue(replica.hasStepRateMismatch());
        assertEquals(2, messages.size());
    }

    /**
     * A missing log is refused.
     */
    @Test
    void testMissingLog()
    {
        final World world = new World();

        assertThrows(IllegalArgumentException.class,
                     () -> new ClientWorld(world, session, schema, ServerWorld.FIRST_EPOCH, null));
    }
}
