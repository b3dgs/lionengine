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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link PassScale} (REQ-FILTER-007, ADR-0135).
 */
final class PassScaleTest
{
    /**
     * A size relative to the source or to the output is the factor times that size, truncated, at least one pixel; an
     * absolute size is the factor.
     */
    @Test
    void testSizes()
    {
        final PassScale mixed = new PassScale(PassScale.Type.SOURCE, 1.5F, PassScale.Type.OUTPUT, 0.5F);

        assertEquals(480, mixed.width(320, 1000));
        assertEquals(300, mixed.height(240, 600));
        assertEquals(1, mixed.height(240, 1));
        assertEquals(106, PassScale.source(1.0F / 3.0F).width(320, 960));
        assertEquals(1, PassScale.source(0.001F).width(320, 960));
        assertEquals(960, PassScale.OUTPUT_SIZE.width(320, 960));
        assertEquals(720, PassScale.OUTPUT_SIZE.height(240, 720));
        assertEquals(320, PassScale.SOURCE_SIZE.width(320, 960));
        assertEquals(240, PassScale.SOURCE_SIZE.height(240, 720));
        assertEquals(64, PassScale.absolute(64, 32).width(320, 960));
        assertEquals(32, PassScale.absolute(64, 32).height(240, 720));
        assertEquals(Integer.MAX_VALUE, PassScale.source(1.0E10F).width(320, 960));
    }

    /**
     * The factories set both axes.
     */
    @Test
    void testFactories()
    {
        assertEquals(new PassScale(PassScale.Type.SOURCE, 2.0F, PassScale.Type.SOURCE, 2.0F), PassScale.source(2.0F));
        assertEquals(PassScale.OUTPUT_SIZE, new PassScale(PassScale.Type.OUTPUT, 1.0F, PassScale.Type.OUTPUT, 1.0F));
        assertEquals(PassScale.SOURCE_SIZE, new PassScale(PassScale.Type.SOURCE, 1.0F, PassScale.Type.SOURCE, 1.0F));
        assertEquals(new PassScale(PassScale.Type.ABSOLUTE, 3.0F, PassScale.Type.ABSOLUTE, 4.0F),
                     PassScale.absolute(3, 4));
    }

    /**
     * A relative factor that is not finite and positive is refused.
     *
     * @param factor The refused factor.
     */
    @ParameterizedTest
    @ValueSource(floats =
    {
        0.0F, -1.0F, Float.NaN, Float.POSITIVE_INFINITY
    })
    void testRefusedFactor(float factor)
    {
        assertThrows(IllegalArgumentException.class, () -> PassScale.source(factor));
        assertThrows(IllegalArgumentException.class, () -> PassScale.output(factor));
        assertThrows(IllegalArgumentException.class,
                     () -> new PassScale(PassScale.Type.SOURCE, 1.0F, PassScale.Type.OUTPUT, factor));
    }

    /**
     * An absolute size that is not a whole number of pixels from one is refused, as a missing type.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> PassScale.absolute(0, 1));
        assertThrows(IllegalArgumentException.class, () -> PassScale.absolute(1, -2));
        assertThrows(IllegalArgumentException.class,
                     () -> new PassScale(PassScale.Type.ABSOLUTE, 1.5F, PassScale.Type.ABSOLUTE, 1.0F));
        assertThrows(IllegalArgumentException.class,
                     () -> new PassScale(PassScale.Type.ABSOLUTE, 0.5F, PassScale.Type.SOURCE, 1.0F));
        assertThrows(IllegalArgumentException.class, () -> new PassScale(null, 1.0F, PassScale.Type.SOURCE, 1.0F));
        assertThrows(IllegalArgumentException.class, () -> new PassScale(PassScale.Type.SOURCE, 1.0F, null, 1.0F));
    }
}
