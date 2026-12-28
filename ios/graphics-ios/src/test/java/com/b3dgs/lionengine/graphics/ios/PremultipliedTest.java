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
package com.b3dgs.lionengine.graphics.ios;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.PixelBuffer;

/**
 * Test the conversion to straight alpha on the JVM (REQ-SPRITE-009, ADR-0543).
 */
final class PremultipliedTest
{
    /**
     * An opaque pixel is exact, a translucent one divided by its alpha, a transparent one black.
     */
    @Test
    void testPixels()
    {
        final byte[] bytes =
        {
            0x12, (byte) 0x80, (byte) 0xFF, (byte) 0xFF,
            0x40, 0x20, 0, (byte) 0x80,
            0x10, 0x20, 0x30, 0,
            (byte) 0x90, 0, 0, (byte) 0x80
        };
        final PixelBuffer pixels = Premultiplied.toPixels(bytes, 2, 2);
        assertEquals(0xFF1280FF, pixels.getPixel(0, 0));
        assertEquals(0x80804000, pixels.getPixel(1, 0));
        assertEquals(0x00000000, pixels.getPixel(0, 1));
        assertEquals(0x80FF0000, pixels.getPixel(1, 1));
    }
}
