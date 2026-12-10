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
 * Test of {@link FakePointerCapture}, bound to {@link PointerCaptureContract}.
 */
final class FakePointerCaptureTest extends PointerCaptureContract
{
    @Override
    protected PointerCapture createCapture()
    {
        return new FakePointerCapture();
    }

    @Override
    protected void move(PointerCapture capture, double x, double y)
    {
        ((FakePointerCapture) capture).move(x, y);
    }

    /**
     * Every request is recorded in order, a repeated value included, and the list given is a copy.
     */
    @Test
    void testRequests()
    {
        final FakePointerCapture capture = new FakePointerCapture();
        assertTrue(capture.getRequests().isEmpty());

        capture.setCaptured(true);
        capture.setCaptured(true);
        capture.setCaptured(false);
        capture.getRequests().clear();

        assertEquals(List.of(Boolean.TRUE, Boolean.TRUE, Boolean.FALSE), capture.getRequests());
    }
}
