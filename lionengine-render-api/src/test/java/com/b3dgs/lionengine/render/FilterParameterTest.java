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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link FilterParameter} (REQ-FILTER-005, ADR-0131).
 */
final class FilterParameterTest
{
    /**
     * The standard CRT declares its four parameters, whose defaults are the look of ADR-0127 without grille; every other
     * filter declares none.
     */
    @Test
    void testStandard()
    {
        assertEquals(List.of(FilterParameter.CRT_SCANLINE,
                             FilterParameter.CRT_MASK,
                             FilterParameter.CRT_CURVATURE,
                             FilterParameter.CRT_VIGNETTE),
                     FilterParameter.standard(OutputFilter.CRT));
        assertEquals(FilterParameter.CRT_SCANLINE, new FilterParameter("scanline", 0.3F, 0.0F, 1.0F));
        assertEquals(FilterParameter.CRT_MASK, new FilterParameter("mask", 0.0F, 0.0F, 1.0F));
        assertEquals(FilterParameter.CRT_CURVATURE, new FilterParameter("curvature", 0.03F, 0.0F, 0.25F));
        assertEquals(FilterParameter.CRT_VIGNETTE, new FilterParameter("vignette", 0.2F, 0.0F, 1.0F));
        assertEquals(Collections.emptyList(), FilterParameter.standard(OutputFilter.NONE));
        assertEquals(Collections.emptyList(), FilterParameter.standard(OutputFilter.HQ2X));
        assertEquals(Collections.emptyList(),
                     FilterParameter.standard(new OutputFilter("lionengine:crt", FilterKind.SCALING)));
        assertThrows(IllegalArgumentException.class, () -> FilterParameter.standard(null));
        final List<FilterParameter> crt = FilterParameter.standard(OutputFilter.CRT);
        assertThrows(UnsupportedOperationException.class, crt::clear);
    }

    /**
     * A value is accepted from the minimum to the maximum included; {@code NaN} and the infinities never.
     */
    @Test
    void testAccepts()
    {
        final FilterParameter parameter = new FilterParameter("gain", 1.0F, -1.0F, 2.0F);

        assertTrue(parameter.accepts(-1.0F));
        assertTrue(parameter.accepts(2.0F));
        assertTrue(parameter.accepts(0.0F));
        assertFalse(parameter.accepts(-1.0001F));
        assertFalse(parameter.accepts(2.0001F));
        assertFalse(parameter.accepts(Float.NaN));
        assertFalse(parameter.accepts(Float.POSITIVE_INFINITY));
        assertTrue(new FilterParameter("fixed", 0.5F, 0.5F, 0.5F).accepts(0.5F));
    }

    /**
     * Valid names are GLSL identifiers outside the prefixes of GLSL and the engine.
     *
     * @param name The name.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "x", "CURVATURE", "scan_line2", "maskDark", "un_used", "gl"
    })
    void testValidName(String name)
    {
        assertEquals(name, new FilterParameter(name, 0.0F, 0.0F, 1.0F).name());
    }

    /**
     * Invalid names are refused: empty, not starting with a letter, other characters, a reserved prefix, a double
     * underscore, a non-ASCII letter.
     *
     * @param name The name.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "2x", "_x", "scan line", "scan-line", "gl_x", "u_time", "a_position", "v_texCoord", "scan__line", "x\u03b1"
    })
    void testInvalidName(String name)
    {
        assertThrows(IllegalArgumentException.class, () -> new FilterParameter(name, 0.0F, 0.0F, 1.0F));
    }

    /**
     * A name of the longest length is accepted, one more character is not; a {@code null} name is refused.
     */
    @Test
    void testNameLength()
    {
        final String longest = "a" + "b".repeat(FilterParameter.MAX_NAME - 1);

        assertEquals(longest, new FilterParameter(longest, 0.0F, 0.0F, 1.0F).name());
        assertThrows(IllegalArgumentException.class, () -> new FilterParameter(longest + "c", 0.0F, 0.0F, 1.0F));
        assertThrows(IllegalArgumentException.class, () -> new FilterParameter(null, 0.0F, 0.0F, 1.0F));
    }

    /**
     * A range that is not finite or reversed, or a default outside it, is refused.
     */
    @Test
    void testInvalidRange()
    {
        assertThrows(IllegalArgumentException.class, () -> new FilterParameter("x", 0.0F, 1.0F, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> new FilterParameter("x", 2.0F, 0.0F, 1.0F));
        assertThrows(IllegalArgumentException.class, () -> new FilterParameter("x", -1.0F, 0.0F, 1.0F));
        assertThrows(IllegalArgumentException.class, () -> new FilterParameter("x", Float.NaN, 0.0F, 1.0F));
        assertThrows(IllegalArgumentException.class, () -> new FilterParameter("x", 0.0F, Float.NaN, 1.0F));
        assertThrows(IllegalArgumentException.class,
                     () -> new FilterParameter("x", 0.0F, Float.NEGATIVE_INFINITY, 1.0F));
        assertThrows(IllegalArgumentException.class,
                     () -> new FilterParameter("x", 0.0F, 0.0F, Float.POSITIVE_INFINITY));
    }
}
