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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.FakeWorkerPool;

/**
 * Test {@link WebSocketSessionExample}: a client over UDP and one over WebSocket join the same server, each greeting arriving
 * once (REQ-NET-021, ADR-0580).
 */
final class WebSocketSessionExampleTest
{
    /**
     * Both greetings arrive, whatever their order.
     */
    @Test
    void testRun()
    {
        final List<String> greetings = WebSocketSessionExample.run(new FakeWorkerPool(0));

        assertEquals(2, greetings.size());
        assertEquals(1, greetings.stream().filter(("Hello from " + WebSocketSessionExample.UDP_PLAYER)::equals).count());
        assertEquals(1, greetings.stream().filter(("Hello from " + WebSocketSessionExample.WEB_PLAYER)::equals).count());
    }
}
