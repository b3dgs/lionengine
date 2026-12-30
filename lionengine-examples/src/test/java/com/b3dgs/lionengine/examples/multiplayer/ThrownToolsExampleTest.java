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
package com.b3dgs.lionengine.examples.multiplayer;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Test {@link ThrownToolsExample}: the client receives the shapes it does not know, and the tools at rest are those of
 * the server (REQ-MP-013, REQ-DYN-006, ADR-0624).
 */
final class ThrownToolsExampleTest
{
    /**
     * The hammer has its three shapes, the wedge its three vertices, and both are exactly those of the server.
     */
    @Test
    void testRun()
    {
        assertEquals(new ThrownToolsResult(3, 3, true, true, true), ThrownToolsExample.run());
    }

    /**
     * The main entry runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> ThrownToolsExample.main(new String[0]));
    }
}
