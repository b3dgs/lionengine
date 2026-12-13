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
package com.b3dgs.lionengine.examples.platform;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Runs {@link PlatformSupportExample} (REQ-DOC-001, ADR-0154).
 */
final class PlatformSupportExampleTest
{
    /**
     * The focus loss reaches its listener, the first close request is vetoed and the second accepted.
     */
    @Test
    void testEvents()
    {
        assertEquals(List.of("focus false", "close asked", "close vetoed", "close asked", "closed"),
                     PlatformSupportExample.deliverEvents());
    }

    /**
     * The task runs on a worker thread of the engine.
     */
    @Test
    void testWorker()
    {
        assertEquals("lionengine-worker-1", PlatformSupportExample.loadOnWorker());
    }

    /**
     * The example runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> PlatformSupportExample.main(new String[0]));
    }
}
