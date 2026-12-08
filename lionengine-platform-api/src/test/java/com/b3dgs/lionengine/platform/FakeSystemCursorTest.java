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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Binds {@link SystemCursorContract} to {@link FakeSystemCursor}, and tests the requests it records (REQ-PLATFORM-004,
 * ADR-0045, ADR-0277).
 */
final class FakeSystemCursorTest extends SystemCursorContract
{
    @Override
    protected SystemCursor createCursor()
    {
        return new FakeSystemCursor();
    }

    /**
     * Every request is recorded in order, a repeated value included, and the list given is a copy.
     */
    @Test
    void testRequests()
    {
        final FakeSystemCursor cursor = new FakeSystemCursor();
        assertTrue(cursor.getRequests().isEmpty());

        cursor.setVisible(false);
        cursor.setVisible(false);
        cursor.setVisible(true);
        cursor.getRequests().clear();

        assertEquals(List.of(Boolean.FALSE, Boolean.FALSE, Boolean.TRUE), cursor.getRequests());
    }
}
