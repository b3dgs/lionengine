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
package com.b3dgs.lionengine.input.sdl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link NoPointer}: the identity, always inside (ADR-0121).
 */
final class NoPointerTest
{
    /**
     * Positions are kept and always inside.
     */
    @Test
    void testIdentity()
    {
        final NoPointer conversion = new NoPointer();

        assertTrue(conversion.contains(-1.5, 1E9));
        assertEquals(-1.5, conversion.toLogicalX(-1.5));
        assertEquals(42.25, conversion.toLogicalY(42.25));
    }
}
