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

import com.b3dgs.lionengine.network.NetworkConditions;

/**
 * Test {@link ChatExample}: the host and two guests share one list, every guest shows the chat in the same order with
 * the filtered word, private messages reach their target and sender, the emote is stamped and relayed, the rate limit
 * drops two of Bob's messages and tells him, and Ann sees Bob's last cursor (REQ-NET-007, REQ-NET-010, REQ-NET-011,
 * ADR-0109).
 */
final class ChatExampleTest
{
    /**
     * Over the LAN conditions: the list, the chat of each guest, the rate limit and the cursor.
     */
    @Test
    void testLan()
    {
        final ChatResult result = ChatExample.run(ChatExample.LAN);

        assertEquals(List.of("1 Host (host)", "2 Ann", "3 Bob"), result.players());
        assertTrue(result.identical());
        assertEquals(List.of("[all] Ann: Hello all",
                             "[private] Bob: Psst, **** lag",
                             "[all] Example host: Match starts soon",
                             "[all] Bob: spam 1",
                             "[all] Bob: spam 2",
                             "[all] Bob: spam 3",
                             "[all] Bob: spam 4",
                             "[all] Bob: spam 5"),
                     result.annLines());
        assertEquals(List.of("[all] Ann: Hello all",
                             "[to Ann] Bob: Psst, **** lag",
                             "[all] Example host: Match starts soon",
                             "Ann waves",
                             "[all] Bob: spam 1",
                             "[all] Bob: spam 2",
                             "[all] Bob: spam 3",
                             "[all] Bob: spam 4",
                             "[all] Bob: spam 5"),
                     result.bobLines());
        assertEquals(2, result.limited());
        assertEquals("Bob at 120,60", result.annCursor());
    }

    /**
     * Over a perfect link the outcome is the same, and a run gives the same result each time.
     */
    @Test
    void testPerfect()
    {
        final NetworkConditions perfect = new NetworkConditions(0.0, 0.0, 0.0, 0.0, 0.0, 0L);

        assertEquals(ChatExample.run(ChatExample.LAN), ChatExample.run(perfect));
        assertEquals(ChatExample.run(perfect), ChatExample.run(perfect));
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> ChatExample.main(new String[0]));
    }
}
