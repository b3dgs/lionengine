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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;

/**
 * Test the {@link ValueText}: a value written as JSON and read again, the text of a color both ways, and the
 * parameters whose prompt is typed as text.
 */
final class ValueTextTest
{
    /**
     * Test a value written as JSON and read again.
     */
    @Test
    void testJson()
    {
        final JsonValue value = ValueText.read("{\"a\": [1, 2.5, true, null, \"t\"], \"b\": {}}");
        final JsonValue again = ValueText.read(ValueText.of(value));

        assertEquals(ValueText.of(value), ValueText.of(again));
        assertEquals("", ValueText.of(null));
        assertEquals("t", ValueText.label(ValueText.string("t")));
        assertEquals("2", ValueText.label(ValueText.read("2")).trim());
    }

    /**
     * Test the text of a color both ways.
     */
    @Test
    void testColor()
    {
        assertEquals(Integer.valueOf(0xFF10_2030), ValueText.color("#102030"));
        assertEquals(Integer.valueOf(0x8010_2030), ValueText.color("#80102030"));
        assertNull(ValueText.color("#1020"));
        assertNull(ValueText.color("102030"));
        assertNull(ValueText.color("#10203G"));
        assertNull(ValueText.color(""));
        assertEquals("#102030", ValueText.color(0x8010_2030, true));
        assertEquals("#102030", ValueText.color(0xFF10_2030, false));
        assertEquals("#80102030", ValueText.color(0x8010_2030, false));
    }

    /**
     * Test the parameters whose prompt is typed as text.
     */
    @Test
    void testPromptText()
    {
        final Schema schema = new Schema();
        schema.text("name").description("Name.").required();
        schema.integer("count").description("Count.").required();
        schema.close();

        assertTrue(SwingInspectorDialogs.isText(schema.get(0)));
        assertFalse(SwingInspectorDialogs.isText(schema.get(1)));
    }
}
