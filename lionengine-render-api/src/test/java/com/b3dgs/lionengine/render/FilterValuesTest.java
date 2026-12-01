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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link FilterValues} (REQ-FILTER-005, ADR-0131).
 */
final class FilterValuesTest
{
    /** First parameter. */
    private static final FilterParameter STRENGTH = new FilterParameter("strength", 0.5F, 0.0F, 1.0F);
    /** Second parameter. */
    private static final FilterParameter OFFSET = new FilterParameter("offset", -1.0F, -2.0F, 2.0F);

    /**
     * The values start at the defaults, in the declaration order, and keep the parameters as a copy that cannot be
     * modified.
     */
    @Test
    void testDefaults()
    {
        final List<FilterParameter> declared = new ArrayList<>(List.of(STRENGTH, OFFSET));
        final FilterValues values = new FilterValues(declared);
        declared.clear();

        assertEquals(List.of(STRENGTH, OFFSET), values.getParameters());
        assertEquals(0, values.indexOf("strength"));
        assertEquals(1, values.indexOf("offset"));
        assertEquals(-1, values.indexOf("unknown"));
        assertEquals(-1, values.indexOf(null));
        assertEquals(0.5F, values.getValue(0));
        assertEquals(-1.0F, values.getValue("offset"));
        final List<FilterParameter> parameters = values.getParameters();
        assertThrows(UnsupportedOperationException.class, parameters::clear);
        assertTrue(values.toString().contains("[0.5, -1.0]"), values::toString);
    }

    /**
     * A value within the range is kept; outside it, {@code NaN} or under an unknown name it is refused without change.
     */
    @Test
    void testSet()
    {
        final FilterValues values = new FilterValues(List.of(STRENGTH, OFFSET));

        values.setValue("offset", 2.0F);
        values.setValue("strength", 0.0F);

        assertEquals(2.0F, values.getValue("offset"));
        assertEquals(0.0F, values.getValue(0));
        assertThrows(IllegalArgumentException.class, () -> values.setValue("offset", 2.5F));
        assertThrows(IllegalArgumentException.class, () -> values.setValue("offset", Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> values.setValue("unknown", 0.0F));
        assertThrows(IllegalArgumentException.class, () -> values.setValue(null, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> values.getValue("unknown"));
        assertThrows(IndexOutOfBoundsException.class, () -> values.getValue(2));
        assertEquals(2.0F, values.getValue("offset"));
    }

    /**
     * A {@code null} list, a {@code null} parameter or a name declared twice is refused; the shared empty values have
     * no parameter.
     */
    @Test
    void testInvalid()
    {
        final List<FilterParameter> withNull = Arrays.asList(STRENGTH, null);
        final List<FilterParameter> twice = List.of(STRENGTH, new FilterParameter("strength", 0.0F, 0.0F, 0.0F));

        assertThrows(IllegalArgumentException.class, () -> new FilterValues(null));
        assertThrows(IllegalArgumentException.class, () -> new FilterValues(withNull));
        assertThrows(IllegalArgumentException.class, () -> new FilterValues(twice));
        assertEquals(List.of(), FilterValues.NONE.getParameters());
        assertThrows(IllegalArgumentException.class, () -> FilterValues.NONE.setValue("strength", 0.0F));
    }
}
