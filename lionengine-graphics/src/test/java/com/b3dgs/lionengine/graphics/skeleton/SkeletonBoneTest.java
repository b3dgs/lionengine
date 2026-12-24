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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link SkeletonBone}: its values and its refusals (REQ-SKEL-001).
 */
final class SkeletonBoneTest
{
    /**
     * A bone keeps its values; one without parent has none.
     */
    @Test
    void testValues()
    {
        final SkeletonBone bone = new SkeletonBone("arm", "torso", 1.0, -2.0, 400.0);

        assertEquals("arm", bone.name());
        assertEquals("torso", bone.parent());
        assertEquals(1.0, bone.x());
        assertEquals(-2.0, bone.y());
        assertEquals(400.0, bone.rotation());
        assertNull(new SkeletonBone("torso", null, 0.0, 0.0, 0.0).parent());
    }

    /**
     * A name that is not written and a number that is not finite are refused.
     */
    @Test
    void testRefused()
    {
        final String text = "arm";

        assertEquals("Bone name must not be null",
                     assertThrows(IllegalArgumentException.class, () -> new SkeletonBone(null, null, 0.0, 0.0, 0.0))
                             .getMessage());
        assertEquals("Bone name must not be empty",
                     assertThrows(IllegalArgumentException.class, () -> new SkeletonBone("", null, 0.0, 0.0, 0.0))
                             .getMessage());
        assertThrows(IllegalArgumentException.class, () -> new SkeletonBone(text, null, Double.NaN, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new SkeletonBone(text, null, 0.0, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class,
                     () -> new SkeletonBone(text, null, 0.0, 0.0, Double.POSITIVE_INFINITY));
    }
}
