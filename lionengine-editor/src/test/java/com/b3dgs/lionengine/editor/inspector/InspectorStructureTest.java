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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Tests of the structural edits of the {@link InspectorModel} (decision 5): elements of a list added, removed and
 * moved, entries of a map added, removed and renamed, the form of a union and the alternative of a group changed, a
 * range split and joined, a member reset; and the values created (decision 6) (desktop-editor.md batch 3, ADR-0362).
 */
final class InspectorStructureTest
{
    /** The schema of the values built. */
    private static final Schema BUILT = new Schema();
    /** The schema holding the object of the values built. */
    private static final Schema HOLDER = new Schema();
    /** The object of the values built. */
    private static final Parameter<Configuration> ALL;
    /** A color with a default. */
    private static final Parameter<Integer> TINT;
    /** A range with a default. */
    private static final Parameter<List<Double>> SPAN;

    static
    {
        BUILT.integer("a").description("A.").min(3).required();
        BUILT.integer("b").description("B.").max(-2).required();
        BUILT.real("c").description("C.").required();
        BUILT.bool("d").description("D.").required();
        BUILT.choice("e", "x", "y").description("E.").required();
        BUILT.color("f").description("F.").required();
        BUILT.text("g").description("G.").required();
        BUILT.text("h").description("H.").minLength(2).required();
        BUILT.integer("i").list().minCount(2).description("I.").required();
        BUILT.real("r").min(1.5).orRange().description("R.").required();
        BUILT.integer("m").map(Parameter.Type.TEXT).description("M.").required();
        BUILT.object("o", Kinds.FACTOR).description("O.").required();
        BUILT.object("l", Kinds.LAYER).description("L.").required();
        BUILT.integer("optional").description("Optional.").defaultValue(Integer.valueOf(1));
        final Parameter<Long> number = BUILT.longInteger("u").form();
        final Parameter<String> text = BUILT.text("u").form();
        BUILT.union("u", number, text).description("U.").required();
        TINT = BUILT.color("t").description("T.").defaultValue(Integer.valueOf(0x8010_2030));
        SPAN = BUILT.real("s").description("S.").orRange().defaultValue(List.of(Double.valueOf(1.0), Double.valueOf(2.0)));
        ALL = HOLDER.object("all", BUILT).description("All.").required();
        HOLDER.close();
    }

    /**
     * Opens the model of the file of the format.
     *
     * @param temp The folder.
     * @return The model.
     * @throws IOException If the file cannot be written or read.
     */
    private static InspectorModel model(Path temp) throws IOException
    {
        return Kinds.model(temp);
    }

    /**
     * Test the elements of a list: added with the value asked, cancelled, removed, moved; the maximum count.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testListElements(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = model(temp);
        final List<String> asked = new ArrayList<>();

        assertNull(model.add(Kinds.row(model, "layers"), (pointer, parameter) -> null));
        assertEquals(0, model.getRevision());
        assertNull(model.add(Kinds.row(model, "layers"), null));
        assertEquals(List.of("add /layers/2 {\"name\":\"new\"}"),
                     Kinds.operations(model.add(Kinds.row(model, "layers"), (pointer, parameter) ->
                     {
                         asked.add(pointer + " " + parameter.getName());
                         return InspectorModelTest.json("'new'");
                     })));
        assertEquals(List.of("/layers/2/name name"), asked);
        assertFalse(Kinds.row(model, "layers").canAdd());
        assertTrue(Kinds.row(model, "layers").canRemove());

        assertEquals(List.of("remove /layers/0"), Kinds.operations(model.remove(Kinds.row(model, "sky"))));
        assertEquals(List.of("move /layers/0 from /layers/1"),
                     Kinds.operations(model.move(Kinds.row(model, "new"), 0)));
        assertEquals(List.of("new", "sea"), names(Kinds.row(model, "layers").getRows()));
        assertEquals(List.of("add /points/2 0"), Kinds.operations(model.add(Kinds.row(model, "points"), null)));
        final InspectorRow sea = Kinds.row(model, "sea");
        assertThrows(IllegalArgumentException.class, () -> model.move(sea, 2));
        final InspectorRow count = Kinds.row(model, "count");
        assertThrows(IllegalStateException.class, () -> model.add(count, null));
        assertThrows(IllegalStateException.class, () -> model.remove(count));
        assertThrows(IllegalStateException.class, () -> model.move(count, 0));
    }

    /**
     * Test a list not written: no element, an element added writes the list.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testListNotWritten(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = Kinds.model(temp,
                                                 Kinds.registry(),
                                                 Kinds.TEXT.replace("\"points\": [1, 2],", ""));

        assertEquals(List.of(), Kinds.row(model, "points").getRows());
        assertTrue(Kinds.row(model, "points").isDefault());
        assertEquals(List.of("add /points [0]"), Kinds.operations(model.add(Kinds.row(model, "points"), null)));
        assertEquals(List.of("points.0"), names(Kinds.row(model, "points").getRows()));
    }

    /**
     * Test the entries of a map: added, renamed (a {@code move}), removed; a key already written refused.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testMapEntries(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = model(temp);

        assertEquals(List.of("add /weights/b 0.0"), Kinds.operations(model.put(Kinds.row(model, "weights"), "b", null)));
        assertEquals(List.of("move /weights/c from /weights/a"),
                     Kinds.operations(model.rename(Kinds.row(model, "a"), "c")));
        assertEquals(List.of("b", "c"), names(Kinds.row(model, "weights").getRows()));
        assertEquals(List.of("remove /weights/b"), Kinds.operations(model.remove(Kinds.row(model, "b"))));
        final InspectorRow weights = Kinds.row(model, "weights");
        final InspectorRow entry = Kinds.row(model, "c");
        final InspectorRow count = Kinds.row(model, "count");
        assertTrue(weights.canAdd());
        assertTrue(weights.canRemove());
        assertThrows(IllegalArgumentException.class, () -> model.put(weights, "c", null));
        assertThrows(IllegalArgumentException.class, () -> model.put(weights, null, null));
        assertThrows(IllegalArgumentException.class, () -> model.rename(entry, "c"));
        assertThrows(IllegalStateException.class, () -> model.rename(count, "d"));
        assertThrows(IllegalStateException.class, () -> model.put(count, "d", null));
    }

    /**
     * Test the form of a union changed: one {@code replace} with a value of the new form, asked when none can be
     * built.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testUnionForm(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = model(temp);

        assertEquals(List.of("replace /icon {}"), Kinds.operations(model.setForm(Kinds.row(model, "icon"), 1, null)));
        assertEquals(1, Kinds.row(model, "icon").getForm());
        final InspectorRow form = Kinds.row(model, "icon").getRows().get(0);
        assertEquals(RowKind.GROUP, form.getKind());
        assertEquals(List.of("icon.x", "icon.y"), names(form.getRows()));
        assertEquals(List.of("add /icon/y 0.4"), Kinds.operations(model.change(form.getRows().get(1), Double.valueOf(0.4))));
        assertEquals(List.of("replace /icon \"sun\""),
                     Kinds.operations(model.setForm(Kinds.row(model, "icon"),
                                                    0,
                                                    (pointer, parameter) -> InspectorModelTest.json("'sun'"))));
        final InspectorRow icon = Kinds.row(model, "icon");
        assertThrows(IllegalArgumentException.class, () -> model.setForm(icon, 2, null));
    }

    /**
     * Test the alternative of a group changed: one group, the {@code remove} of the members of the old one and the
     * {@code add} of the required members of the new one.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testAlternatives(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = model(temp);

        assertNull(model.setAlternative(Kinds.row(model, "shape"), 0, null));
        assertEquals(List.of("remove /radius", "add /width 0.0", "add /height 0.0"),
                     Kinds.operations(model.setAlternative(Kinds.row(model, "shape"), 1, null)));
        assertEquals(1, Kinds.row(model, "shape").getForm());
        assertEquals(List.of("width", "height"), names(Kinds.row(model, "shape").getRows()));
        assertEquals(List.of("remove /width", "remove /height", "add /radius 0.0"),
                     Kinds.operations(model.setAlternative(Kinds.row(model, "shape"), 0, null)));
        final InspectorRow shape = Kinds.row(model, "shape");
        assertThrows(IllegalArgumentException.class, () -> model.setAlternative(shape, 2, null));
    }

    /**
     * Test a range split into two numbers, an item changed, and joined into one number.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testRange(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = model(temp);

        assertNull(model.setRange(Kinds.row(model, "spread"), false));
        assertEquals(List.of("replace /spread [1.5,1.5]"),
                     Kinds.operations(model.setRange(Kinds.row(model, "spread"), true)));
        assertNull(model.setRange(Kinds.row(model, "spread"), true));
        assertEquals(List.of("replace /spread/1 1.8"),
                     Kinds.operations(model.change(Kinds.row(model, "spread.max"), Double.valueOf(1.8))));
        assertEquals(List.of("replace /spread 1.5"),
                     Kinds.operations(model.setRange(Kinds.row(model, "spread"), false)));
        final InspectorRow count = Kinds.row(model, "count");
        assertThrows(IllegalStateException.class, () -> model.setRange(count, true));
    }

    /**
     * Test a member reset: an optional member written removed; a required or absent one refused.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testReset(@TempDir Path temp) throws IOException
    {
        final InspectorModel model = model(temp);

        assertTrue(Kinds.row(model, "count").canReset());
        assertEquals(List.of("remove /count"), Kinds.operations(model.reset(Kinds.row(model, "count"))));
        assertTrue(Kinds.row(model, "count").isDefault());
        final InspectorRow count = Kinds.row(model, "count");
        final InspectorRow radius = Kinds.row(model, "radius");
        final InspectorRow point = Kinds.row(model, "points.0");
        assertThrows(IllegalStateException.class, () -> model.reset(count));
        assertThrows(IllegalStateException.class, () -> model.reset(radius));
        assertThrows(IllegalStateException.class, () -> model.reset(point));
    }

    /**
     * Test the values built (decision 6): defaults, the smallest valid value of each kind, the required members of a
     * group, the value asked where none can be built; a prompt that cancels cancels the value.
     */
    @Test
    void testValuesBuilt()
    {
        final Values values = new Values(Kinds.registry(), (pointer, parameter) -> InspectorModelTest.json("'" + pointer
                                                                                                         + "'"));

        assertEquals("{\"a\":3,\"b\":-2,\"c\":0.0,\"d\":false,\"e\":\"x\",\"f\":\"#000000\",\"g\":\"\","
                     + "\"h\":\"/all/h\",\"i\":[0,0],\"r\":1.5,\"m\":{},\"o\":{},\"l\":{\"name\":\"/all/l/name\"},"
                     + "\"u\":0}",
                     Kinds.json(values.create(ALL, "/all", null)));
        assertEquals("\"#80102030\"", Kinds.json(values.create(TINT, "/t", null)));
        assertEquals("[1.0,2.0]", Kinds.json(values.create(SPAN, "/s", null)));
        assertNull(new Values(Kinds.registry(), null).create(ALL, "/all", null));
        assertEquals("#102030", Values.color(0xFF10_2030));
        assertEquals("#80FF0000", Values.color(0x80FF_0000));
    }

    /**
     * Test the keys offered to a resource key: the files under the resource root of the document, hidden ones left
     * out, in name order.
     *
     * @param temp The folder of the file.
     * @throws IOException If a file cannot be written or read.
     */
    @Test
    void testResourceKeys(@TempDir Path temp) throws IOException
    {
        Files.createDirectories(temp.resolve("sub"));
        Files.createDirectories(temp.resolve(".hidden"));
        Files.writeString(temp.resolve("sub/a.png"), "a", StandardCharsets.UTF_8);
        Files.writeString(temp.resolve(".hidden/b.png"), "b", StandardCharsets.UTF_8);
        final InspectorModel model = model(temp);

        assertEquals(List.of("kinds.json", "sub/a.png"), model.getResourceKeys());
    }

    /**
     * Test a model of a file not opened, and of a document closed.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testNotOpened(@TempDir Path temp) throws IOException
    {
        final Workspace workspace = Kinds.open(temp, Kinds.registry(), Kinds.FILE, Kinds.TEXT);
        final File file = Kinds.file(temp, Kinds.FILE);
        final File other = Kinds.file(temp, "other.json");
        final InspectorModel model = new InspectorModel(workspace, file);

        assertEquals(file, model.getFile());
        assertThrows(IllegalArgumentException.class, () -> new InspectorModel(workspace, other));
        assertThrows(IllegalArgumentException.class, () -> new InspectorModel(null, file));
        workspace.close(file);
        assertThrows(IllegalStateException.class, model::refresh);
    }

    /**
     * Test every change of a model whose document was closed: refused as a document no longer opened, while the
     * inspector of its schema stays the one of the rows shown.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testClosed(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = Kinds.registry();
        registry.addInspector(Kinds.SCHEMA, "test:kinds");
        final String text = Kinds.TEXT.replace("\"points\": [1, 2],", "");
        final Workspace workspace = Kinds.open(temp, registry, Kinds.FILE, text);
        final File file = Kinds.file(temp, Kinds.FILE);
        final InspectorModel model = new InspectorModel(workspace, file);
        final Integer value = Integer.valueOf(5);
        final InspectorRow count = Kinds.row(model, "count");
        final InspectorRow points = Kinds.row(model, "points");
        final InspectorRow weights = Kinds.row(model, "weights");
        final InspectorRow icon = Kinds.row(model, "icon");
        final InspectorRow shape = Kinds.row(model, "shape");
        final InspectorRow spread = Kinds.row(model, "spread");
        workspace.close(file);

        assertThrows(IllegalStateException.class, () -> model.change(count, value));
        assertThrows(IllegalStateException.class, () -> model.drag(count, value));
        assertThrows(IllegalStateException.class, () -> model.add(points, null));
        assertThrows(IllegalStateException.class, () -> model.put(weights, "b", null));
        assertThrows(IllegalStateException.class, () -> model.setForm(icon, 1, null));
        assertThrows(IllegalStateException.class, () -> model.setAlternative(shape, 1, null));
        assertThrows(IllegalStateException.class, () -> model.setRange(spread, true));
        assertThrows(IllegalStateException.class, () -> model.setBasicOnly(true));
        assertEquals("test:kinds", model.getInspector());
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
}
