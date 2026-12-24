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
package com.b3dgs.lionengine.graphics.skeleton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of {@link SkeletonPicture}: its values, the pivot of its sheet and its refusals (REQ-SKEL-001).
 */
final class SkeletonPictureTest
{
    /** A sheet. */
    private static final ResourceKey SHEET = new ResourceKey("sheets/parts.json");

    /**
     * An attachment keeps its values; without pivot it takes the one of its sheet, and two such are equal.
     */
    @Test
    void testValues()
    {
        final SkeletonPicture picture = new SkeletonPicture(SHEET, 3, -4.0, 20.5);
        final SkeletonPicture plain = new SkeletonPicture(SHEET, 0);

        assertEquals(SHEET, picture.sheet());
        assertEquals(3, picture.frame());
        assertEquals(-4.0, picture.pivotX());
        assertEquals(20.5, picture.pivotY());
        assertTrue(Double.isNaN(plain.pivotX()));
        assertTrue(Double.isNaN(plain.pivotY()));
        assertEquals(new SkeletonPicture(SHEET, 0), plain);
    }

    /**
     * No sheet, a negative frame and an infinite pivot are refused.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new SkeletonPicture(null, 0));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonPicture(SHEET, -1));
        assertThrows(IllegalArgumentException.class,
                     () -> new SkeletonPicture(SHEET, 0, Double.POSITIVE_INFINITY, 0.0));
        assertThrows(IllegalArgumentException.class,
                     () -> new SkeletonPicture(SHEET, 0, 0.0, Double.NEGATIVE_INFINITY));
    }
}
