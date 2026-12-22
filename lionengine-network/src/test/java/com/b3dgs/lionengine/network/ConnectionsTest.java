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
package com.b3dgs.lionengine.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Test {@link Connections}: a pending connection becomes the one of a player once.
 */
final class ConnectionsTest
{
    /**
     * A pending connection is confirmed after the players already there, the other pending ones kept in order; one
     * that is not pending is refused and nothing changes.
     */
    @Test
    void testConfirm()
    {
        final Connections connections = new Connections(3);
        final Connection first = new Connection();
        final Connection second = new Connection();
        final Connection third = new Connection();
        connections.add(first);
        connections.add(second);
        connections.add(third);

        connections.confirm(second);

        assertEquals(1, connections.size());
        assertSame(second, connections.get(0));
        assertEquals(2, connections.getPendingCount());
        assertSame(first, connections.getPending(0));
        assertSame(third, connections.getPending(1));
        assertThrows(IllegalStateException.class, () -> connections.confirm(second));
        assertEquals(1, connections.size());
        assertEquals(2, connections.getPendingCount());
    }
}
