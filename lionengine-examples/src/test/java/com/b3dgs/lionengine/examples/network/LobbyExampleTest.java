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
package com.b3dgs.lionengine.examples.network;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.RejectReason;

/**
 * Test {@link LobbyExample}: the host and two guests share one list with the host flag and the teams, the refusals
 * reach Bob alone, every change reaches Ann's lobby in order, the server name changes and Bob is kicked (REQ-NET-007,
 * REQ-NET-008, REQ-NET-009, ADR-0108).
 */
final class LobbyExampleTest
{
    /**
     * Over the LAN conditions: the list, the refusals, the events, the server name and the kick.
     */
    @Test
    void testLan()
    {
        final LobbyResult result = LobbyExample.run(LobbyExample.LAN);

        assertEquals(List.of("1 Host (host) team=red", "2 Ann team=blue ready=yes", "3 Robert team=red"),
                     result.players());
        assertTrue(result.identical());
        assertEquals(RejectReason.NAME_TAKEN, result.nameRefusal());
        assertEquals("Set by the host", result.propertyRefusal());
        assertEquals(List.of("Host joined (host)",
                             "Ann joined",
                             "Ann team = blue",
                             "Bob joined",
                             "Bob team = red",
                             "Ann ready = yes",
                             "Bob is now Robert",
                             "Robert left: KICKED (AFK)"),
                     result.events());
        assertEquals("Finals", result.serverName());
        assertEquals(DisconnectReason.KICKED, result.kicked());
    }

    /**
     * Over a perfect link the outcome is the same, and a run gives the same result each time.
     */
    @Test
    void testPerfect()
    {
        final NetworkConditions perfect = new NetworkConditions(0.0, 0.0, 0.0, 0.0, 0.0, 0L);

        assertEquals(LobbyExample.run(LobbyExample.LAN), LobbyExample.run(perfect));
        assertEquals(LobbyExample.run(perfect), LobbyExample.run(perfect));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> LobbyExample.main(new String[0]));
    }
}
