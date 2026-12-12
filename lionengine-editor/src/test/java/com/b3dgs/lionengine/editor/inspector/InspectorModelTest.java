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
package com.b3dgs.lionengine.editor.inspector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Tests of the {@link InspectorModel}: the rows by kind of a document, their values, the group of a change of each
 * kind accepted by the document, a value refused with its field, a gesture merged into one undo step, the
 * {@code basic} filter and the inspectors of the extensions (desktop-editor.md batch 3, ADR-0362).
 */
final class InspectorModelTest
{
    /**
     * Reads a JSON value.
     *
     * @param text The text, with apostrophes for quotes.
     * @return The value.
     */
    static JsonValue json(String text)
    {
        final byte[] bytes = ("[" + text.replace('\'', '"') + "]").getBytes(StandardCharsets.UTF_8);
        return new JsonReader().read(bytes, "test").asArray().get(0);
    }

    /**
     * Returns the kinds of rows.
     *
     * @param rows The rows.
     * @return Their kinds, in order.
     */
    private static List<RowKind> kinds(List<InspectorRow> rows)
    {
        final List<RowKind> kinds = new ArrayList<>();
        for (final InspectorRow row : rows)
        {
            kinds.add(row.getKind());
        }
        return kinds;
    }

    /**
     * Returns the names of rows.
     *
     * @param rows The rows.
     * @return Their names, in order.
     */
    private static List<String> names(List<InspectorRow> rows)
    {
        final List<String> names = new ArrayList<>();
        for (final InspectorRow row : rows)
        {
            names.add(row.getName());
        }
        return names;
    }

    /**
     * Test the rows of the document: one per parameter, of the kind of its type, the header left out, the group of
     * alternatives at the place of its first member.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testRows(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = Kinds.model(temp);

        assertEquals(List.of(RowKind.INTEGER, RowKind.LONG, RowKind.REAL, RowKind.REAL, RowKind.REAL, RowKind.REAL,
                             RowKind.RANGE, RowKind.BOOLEAN, RowKind.CHOICE, RowKind.TEXT, RowKind.RESOURCE_KEY,
                             RowKind.REGISTRY_ID, RowKind.COLOR, RowKind.GROUP, RowKind.LIST, RowKind.LIST,
                             RowKind.MAP, RowKind.UNION, RowKind.VALUE, RowKind.ALTERNATIVES),
                     kinds(model.getRows()));
        assertEquals(List.of("count", "total", "speed", "drag", "low", "high", "spread", "loop", "mode", "title",
                             "image", "target", "tint", "factor", "layers", "points", "weights", "icon", "data",
                             "shape"),
                     names(model.getRows()));
        assertEquals(List.of("factor.x", "factor.y"), names(Kinds.row(model, "factor").getRows()));
        assertEquals(List.of("sky", "sea"), names(Kinds.row(model, "layers").getRows()));
        assertEquals(List.of("name", "factor"), names(Kinds.row(model, "sky").getRows()));
        assertEquals(List.of("points.0", "points.1"), names(Kinds.row(model, "points").getRows()));
        assertEquals(List.of("a"), names(Kinds.row(model, "weights").getRows()));
        assertEquals(List.of("spread.min", "spread.max"), names(Kinds.row(model, "spread").getRows()));
        assertEquals(List.of(RowKind.TEXT), kinds(Kinds.row(model, "icon").getRows()));
        assertEquals(List.of("radius"), names(Kinds.row(model, "shape").getRows()));
        assertEquals(List.of("circle", "box"), Kinds.row(model, "shape").getChoices());
        assertEquals(0, Kinds.row(model, "shape").getForm());
        assertEquals(List.of("TEXT", "OBJECT"), Kinds.row(model, "icon").getChoices());
        assertEquals(List.of("a", "b"), Kinds.row(model, "mode").getChoices());
        assertEquals(0, model.getRevision());
        assertNull(model.getInspector());
    }

    /**
     * Test the values and what a row declares: written or default, bounds, steps (decision 6), hints and flags.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testValues(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = Kinds.model(temp);
        final InspectorRow count = Kinds.row(model, "count");
        final InspectorRow total = Kinds.row(model, "total");

        assertEquals(4L, count.getValue().asLong());
        assertFalse(count.isDefault());
        assertTrue(total.isDefault());
        assertEquals(Long.valueOf(5L), total.getDefault());
        assertEquals(Integer.valueOf(10), count.getMax());
        assertEquals(BigDecimal.ONE, count.getStep());
        assertEquals(new BigDecimal("0.02"), Kinds.row(model, "speed").getStep());
        assertEquals(new BigDecimal("0.01"), Kinds.row(model, "drag").getStep());
        assertEquals(new BigDecimal("0.1"), Kinds.row(model, "spread").getStep());
        assertEquals(Double.valueOf(0.0), Kinds.row(model, "spread").getMin());
        assertEquals(Unit.NONE, Kinds.row(model, "spread").getUnit());
        assertEquals(1.5, Kinds.row(model, "spread.max").getValue().asDouble());
        assertEquals("low", Kinds.row(model, "high").getNotBelow());
        assertNull(count.getSameCount());
        assertEquals("Count.", count.getDescription());
        assertEquals("Layers.", Kinds.row(model, "sky").getDescription());
        assertTrue(count.isBasic());
        assertFalse(count.isRequired());
        assertFalse(Kinds.row(model, "shape").isBasic());
        assertFalse(Kinds.row(model, "shape").isRequired());
        assertEquals("Shape.", Kinds.row(model, "shape").getDescription());
        assertEquals("/factor/y", Kinds.row(model, "factor.y").getPointer());
        assertEquals(Parameter.Type.RESOURCE_KEY, Kinds.row(model, "image").getParameter().getType());
        assertNull(Kinds.row(model, "shape").getParameter());
    }

    /**
     * The changes of a value of each kind: the row, the new value, the operations expected.
     *
     * @return The cases.
     */
    static Stream<Arguments> changes()
    {
        return Stream.of(Arguments.of("count", Integer.valueOf(7), List.of("replace /count 7")),
                         Arguments.of("total", Long.valueOf(9L), List.of("add /total 9")),
                         Arguments.of("speed", Double.valueOf(0.1234), List.of("replace /speed 0.12")),
                         Arguments.of("drag", Double.valueOf(0.126), List.of("add /drag 0.13")),
                         Arguments.of("spread", Double.valueOf(1.74), List.of("replace /spread 1.7")),
                         Arguments.of("loop", Boolean.TRUE, List.of("add /loop true")),
                         Arguments.of("mode", "b", List.of("add /mode \"b\"")),
                         Arguments.of("title", "hello", List.of("add /title \"hello\"")),
                         Arguments.of("image", "a.png", List.of("add /image \"a.png\"")),
                         Arguments.of("target", "game:x", List.of("add /target \"game:x\"")),
                         Arguments.of("tint", "#80FF0000", List.of("add /tint \"#80FF0000\"")),
                         Arguments.of("factor.y", Double.valueOf(0.3), List.of("add /factor/y 0.3")),
                         Arguments.of("factor.x", json("0.4"), List.of("replace /factor/x 0.4")),
                         Arguments.of("points.1", Integer.valueOf(5), List.of("replace /points/1 5")),
                         Arguments.of("a", Double.valueOf(2.5), List.of("replace /weights/a 2.5")),
                         Arguments.of("icon", "moon", List.of("replace /icon \"moon\"")),
                         Arguments.of("data", json("{'k': [1, true]}"), List.of("add /data {\"k\":[1,true]}")),
                         Arguments.of("radius", Double.valueOf(3.0), List.of("replace /radius 3.0")));
    }

    /**
     * Test the group of a change of each kind: a {@code replace} of the pointer when written, the {@code add} of the
     * first level not written otherwise, a real rounded to the decimals of the step; the document accepts it and the
     * rows are built again at the new revision.
     *
     * @param name The name of the row.
     * @param value The new value.
     * @param expected The operations expected.
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @ParameterizedTest
    @MethodSource("changes")
    void testChange(String name, Object value, List<String> expected, @TempDir Path temp) throws IOException
    {
        final InspectorModel model = Kinds.model(temp);

        final OperationGroup group = model.change(Kinds.row(model, name), value);

        assertEquals(expected, Kinds.operations(group));
        assertEquals(name, group.getLabel());
        assertEquals(1, model.getRevision());
        assertFalse(Kinds.row(model, name).isDefault());
    }

    /**
     * Test the change of a member of a group not written in an element of a list of groups: the {@code add} of the
     * group holding it, the names of the element starting from its members.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testChangeInElement(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = Kinds.model(temp);
        final InspectorRow sky = Kinds.row(model, "sky");
        final InspectorRow x = Kinds.row(Kinds.row(sky.getRows(), "factor").getRows(), "factor.x");

        final OperationGroup group = model.change(x, Double.valueOf(0.25));

        assertEquals(List.of("add /layers/0/factor {\"x\":0.25}"), Kinds.operations(group));
        assertEquals("factor.x", group.getLabel());
        assertEquals(0.25, Kinds.row(Kinds.row(model, "sky").getRows(), "factor.x").getValue().asDouble());
    }

    /**
     * Test a value out of range: refused by the document, which names the field and the rule; nothing changes.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testRefused(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = Kinds.model(temp);
        final InspectorRow count = Kinds.row(model, "count");
        final Long value = Long.valueOf(11L);

        final DefinitionException error = assertThrows(DefinitionException.class, () -> model.change(count, value));

        assertEquals("count", error.getParameter());
        assertEquals("$.count", error.getPath());
        assertTrue(error.getMessage().contains("Above the maximum"), error.getMessage());
        assertEquals(0, model.getRevision());
        assertEquals(4L, Kinds.row(model, "count").getValue().asLong());
        final InspectorRow shape = Kinds.row(model, "shape");
        assertThrows(IllegalStateException.class, () -> model.change(shape, value));
    }

    /**
     * Test a held gesture: the first change of a member not written is an {@code add}, an undo step of its own; the
     * next ones join one step until the gesture ends.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testGesture(@TempDir Path temp) throws IOException
    {
        final Workspace workspace = Kinds.open(temp, Kinds.registry(), Kinds.FILE, Kinds.TEXT);
        final File file = Kinds.file(temp, Kinds.FILE);
        final InspectorModel model = new InspectorModel(workspace, file);

        model.drag(Kinds.row(model, "drag"), Double.valueOf(0.6));
        model.drag(Kinds.row(model, "drag"), Double.valueOf(0.7));
        model.drag(Kinds.row(model, "drag"), Double.valueOf(0.8));
        model.endGesture();
        model.drag(Kinds.row(model, "drag"), Double.valueOf(0.9));
        assertEquals(0.9, Kinds.row(model, "drag").getValue().asDouble());

        workspace.undo(file);
        assertTrue(model.refresh());
        assertFalse(model.refresh());
        assertEquals(0.8, Kinds.row(model, "drag").getValue().asDouble());
        workspace.undo(file);
        model.refresh();
        assertEquals(0.6, Kinds.row(model, "drag").getValue().asDouble());
        workspace.undo(file);
        model.refresh();
        assertTrue(Kinds.row(model, "drag").isDefault());
    }

    /**
     * Test the {@code basic} filter: the basic members of the file, a basic group with all its members.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testBasicOnly(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = Kinds.model(temp);

        model.setBasicOnly(true);

        assertTrue(model.isBasicOnly());
        assertEquals(List.of("count", "factor"), names(model.getRows()));
        assertEquals(List.of("factor.x", "factor.y"), names(Kinds.row(model, "factor").getRows()));
        model.setBasicOnly(false);
        assertFalse(model.isBasicOnly());
        assertEquals(20, model.getRows().size());
    }

    /**
     * Test the inspectors of an extension: a type and a schema shown by one row of kind {@code CUSTOM} naming the
     * inspector, changed as a whole.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testCustomInspectors(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = Kinds.registry();
        registry.addInspector(Parameter.Type.COLOR, "test:swatch");
        registry.addInspector(Kinds.FACTOR, "test:factor");
        registry.addInspector(Kinds.SCHEMA, "test:kinds");
        final InspectorModel model = Kinds.model(temp, registry, Kinds.TEXT);
        final InspectorRow factor = Kinds.row(model, "factor");

        assertEquals("test:kinds", model.getInspector());
        assertEquals(RowKind.CUSTOM, Kinds.row(model, "tint").getKind());
        assertEquals("test:swatch", Kinds.row(model, "tint").getInspector());
        assertEquals(RowKind.CUSTOM, factor.getKind());
        assertEquals("test:factor", factor.getInspector());
        assertEquals(List.of(), factor.getRows());
        assertEquals(RowKind.CUSTOM, Kinds.row(Kinds.row(model, "sea").getRows(), "factor").getKind());
        assertEquals(List.of("replace /factor {\"y\":0.5}"),
                     Kinds.operations(model.change(factor, json("{'y': 0.5}"))));
        assertThrows(IllegalArgumentException.class, () -> registry.addInspector(Kinds.FACTOR, "test:other"));
        assertThrows(IllegalArgumentException.class, () -> registry.addInspector(Parameter.Type.COLOR, "test:other"));
        assertThrows(IllegalArgumentException.class, () -> registry.addInspector(Parameter.Type.TEXT, ""));
        assertNull(registry.getInspector(Parameter.Type.TEXT));
    }
}
