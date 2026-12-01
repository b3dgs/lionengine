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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test the defaults of {@link CustomFilter} and {@link CpuFilter} (REQ-FILTER-005, REQ-FILTER-006, REQ-FILTER-007,
 * ADR-0131, ADR-0135).
 */
final class CustomFilterTest
{
    /**
     * A filter that does not override them has no vertex shader, no parameter and no pass, and its CPU implementation
     * ignores a parameter value.
     */
    @Test
    void testDefaults()
    {
        final int[] target = new int[1];
        final CpuFilter cpu = (source, sw, sh, output, tw, th) -> output[0] = source[0];
        final CustomFilter filter = new CustomFilter()
        {
            @Override
            public OutputFilter getFilter()
            {
                return new OutputFilter("game:plain", FilterKind.POST);
            }

            @Override
            public ResourceKey getFragmentShader()
            {
                return new ResourceKey("shaders/plain.frag");
            }

            @Override
            public CpuFilter getCpuFilter()
            {
                return cpu;
            }
        };

        filter.getCpuFilter().setParameter("strength", 1.0F);
        filter.getCpuFilter().apply(new int[]
        {
            0xFF102030
        }, 1, 1, target, 1, 1);

        assertNull(filter.getVertexShader());
        assertEquals(Collections.emptyList(), filter.getParameters());
        assertEquals(Collections.emptyList(), filter.getPasses());
        assertEquals(Collections.emptyList(), FilterPass.check(filter));
        assertArrayEquals(new int[]
        {
            0xFF102030
        }, target);
    }
}
