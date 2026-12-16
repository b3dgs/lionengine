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

/**
 * Test {@link StreamTransportExample}: a client over UDP and one over TCP join the same server, each greeting arriving
 * once (REQ-NET-018, ADR-0400).
 */
final class StreamTransportExampleTest
{
    /**
     * Both greetings arrive, whatever their order.
     */
    @Test
    void testRun()
    {
        final List<String> greetings = StreamTransportExample.run();

        assertEquals(2, greetings.size());
        assertEquals(1, greetings.stream().filter(("Hello from " + StreamTransportExample.UDP_PLAYER)::equals).count());
        assertEquals(1, greetings.stream().filter(("Hello from " + StreamTransportExample.TCP_PLAYER)::equals).count());
    }
}
