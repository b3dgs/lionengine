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
package com.b3dgs.lionengine.edit.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.FieldPath;

/**
 * Tests of the rule of the rows of {@link PageBuilder}: the rows of a group, a range and a list of fixed count, edited
 * by the widget of their type; the parameters that stay one read-only row (ADR-0354, nested parameters of
 * 2026-12-11).
 */
final class PageBuilderTest
{
    /** Name of the group. */
    private static final String GROUP = "group";

    /**
     * Returns the rows of each parameter of a schema.
     *
     * @param schema The schema.
     * @return The rows, in order.
     */
    private static List<FieldPath> rows(Schema schema)
    {
        final List<FieldPath> rows = new ArrayList<>();
        for (int i = 0; i < schema.getCount(); i++)
        {
            PageBuilder.expand(rows, new FieldPath("", schema.get(i)));
        }
        return rows;
    }

    /**
     * Tells whether the widget of a row edits its value.
     *
     * @param row The row.
     * @return {@code true} if editable.
     */
    private static boolean editable(FieldPath row)
    {
        return new ParameterWidget(row.getName(), row, null).isEditable();
    }

    /**
     * A group gives its members, a range in it its two items, a list of fixed count of booleans its items, each
     * edited; a text, a resource key, a registry id, a color, a map, a free value, a list of
     * variable count and a list of fixed count of texts stay one read-only row each.
     */
    @Test
    void testReadOnlyRule()
    {
        final Schema inner = new Schema();
        inner.real("range").min(0.0).orRange().description("Range.").defaultValue(List.of(1.0, 2.0));
        inner.choice("mode", "A", "B").description("Mode.").defaultValue("A");
        final Schema schema = new Schema();
        schema.object(GROUP, inner).description("Group.").optional();
        schema.bool("flags").list().minCount(2).maxCount(2).description("Flags.").defaultValue(List.of(true, false));
        schema.text("text").description("Text.").defaultValue("");
        schema.resourceKey("key").description("Key.").optional();
        schema.registryId("id").description("Id.").optional();
        schema.color("color").description("Color.").defaultValue(Integer.valueOf(0xFF000000));
        schema.real("map").map(Parameter.Type.TEXT).description("Map.").optional();
        schema.value("value").description("Value.").optional();
        schema.real("frames").list().description("Frames.").optional();
        schema.text("names").list().minCount(2).maxCount(2).description("Names.").optional();

        final List<FieldPath> rows = rows(schema);

        final String[] editable =
        {
            "group.range.min", "group.range.max", "group.mode", "flags.0", "flags.1"
        };
        final String[] readOnly =
        {
            "text", "key", "id", "color", "map", "value", "frames", "names"
        };
        assertEquals(editable.length + readOnly.length, rows.size());
        for (int i = 0; i < editable.length; i++)
        {
            assertEquals(editable[i], rows.get(i).getName());
            assertTrue(editable(rows.get(i)), editable[i]);
        }
        for (int i = 0; i < readOnly.length; i++)
        {
            final FieldPath row = rows.get(editable.length + i);
            assertEquals(readOnly[i], row.getName());
            assertFalse(editable(row), readOnly[i]);
        }
        assertEquals(Double.valueOf(2.0), rows.get(1).getDefault());
        assertEquals("/flags/1", rows.get(4).getPointer());
    }

    /**
     * A list whose element is a group with a schema has pages, of any count; its elements are counted in the document
     * and labeled by their {@code name}, or by {@code list.index} when the schema has no name or the element holds
     * none (ADR-0356).
     */
    @Test
    void testGroupList()
    {
        final Schema schema = new Schema();
        final Parameter<?> reals = schema.real("reals").list().description("Reals.").optional();
        schema.close();
        final JsonObject root = new JsonReader().read(LiveTesting.bytes(GroupLists.FILE), "test").asObject();
        final FieldPath layers = new FieldPath("", GroupLists.LAYERS);
        final FieldPath tiles = new FieldPath("", GroupLists.TILES);

        assertTrue(PageBuilder.isGroupList(GroupLists.LAYERS));
        assertTrue(PageBuilder.isGroupList(GroupLists.TILES));
        assertFalse(PageBuilder.isGroupList(reals));
        assertFalse(PageBuilder.isGroupList(GroupLists.LAYER.get(1)));
        assertEquals(2, PageBuilder.countOf(layers, root));
        assertEquals(0, PageBuilder.countOf(layers, null));
        assertEquals("plain", PageBuilder.labelOf(layers, 1, root));
        assertEquals("layers.2", PageBuilder.labelOf(layers, 2, root));
        assertEquals("tiles.0", PageBuilder.labelOf(tiles, 0, root));
    }
}
