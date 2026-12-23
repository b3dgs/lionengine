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
package com.b3dgs.lionengine.examples.render;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Runs {@link RenderCommandExample} (REQ-DOC-001, ADR-0156, ADR-0485).
 */
final class RenderCommandExampleTest
{
    /**
     * The entries are read by layer, then in the order added, each with its viewport.
     */
    @Test
    void testReadFrame()
    {
        assertEquals(List.of("layer 0 texture 1 at 0.0,0.0 in 0,0 320x240",
                             "layer 0 texture 3 at 4.0,4.0 in 8,8 64x48",
                             "layer 1 texture 2 at 160.0,120.0 in 0,0 320x240"),
                     RenderCommandExample.readFrame());
    }

    /**
     * The first entry added is read whatever its layer, its viewport moved right by the guard.
     */
    @Test
    void testReadFirst()
    {
        assertEquals("320x240 texture 2 from 16 guard 16", RenderCommandExample.readFirst());
    }

    /**
     * The example runs.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> RenderCommandExample.main(new String[0]));
    }
}
