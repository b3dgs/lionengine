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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Test the inspector of the values of an object placed in a level (ADR-0480): the values written over those of the
 * definition, a change that writes the values that differ only, a reset, the structures.
 */
final class InspectorObjectTest
{
    /** The object file, with a value of one trait. */
    private static final String CRATE = """
        {"format": "lionengine.object", "version": 1,
         "traits": {"lionengine:transformable": {}, "lionengine:collidable": {"width": 1.0, "height": 2.0}}}
        """;
    /** The level: an object of the file, one of a kind. */
    private static final String LEVEL = """
        {"format": "lionengine.level", "version": 1, "width": 4, "height": 4, "layers": [
          {"name": "things", "objects": [
            {"file": "crate.json", "x": 1.0, "y": 1.0, "values": {"lionengine:collidable": {"height": 3.0}}},
            {"id": "game:chest", "x": 2.0, "y": 1.0}]}]}
        """;
    /** The start of the pointers of the collidable. */
    private static final String COLLIDABLE = "/values/lionengine:collidable/";
    /** The start of the pointers of the chest. */
    private static final String CHEST = "/values/game:chest/";

    /** The workspace. */
    private Workspace workspace;
    /** The level file. */
    private File level;
    /** The object file. */
    private File crate;

    /**
     * Opens the level.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @BeforeEach
    void open(@TempDir Path folder) throws IOException
    {
        crate = write(folder, "crate.json", CRATE);
        level = write(folder, "level.json", LEVEL);
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Schema stack = new Schema();
        stack.text("item").description("The item.").defaultValue("coin");
        stack.integer("count").description("The count.").defaultValue(Integer.valueOf(1));
        final Schema chest = new Schema();
        chest.bool("locked").description("Locked.").defaultValue(Boolean.FALSE);
        chest.object("items", stack).list().description("The items.").defaultValue(List.of());
        final Registry<Object> kinds = new Registry<>();
        kinds.register("game:chest", chest, InspectorObjectTest::refuse);
        registry.getLevels().setObjects(kinds);
        workspace = new Workspace(registry, List.of(folder.toFile()));
        workspace.open(level);
    }

    /**
     * Writes a file.
     *
     * @param folder The folder.
     * @param name The name.
     * @param text The content.
     * @return The file.
     * @throws IOException If it cannot be written.
     */
    private static File write(Path folder, String name, String text) throws IOException
    {
        return Files.writeString(folder.resolve(name), text, StandardCharsets.UTF_8).toFile();
    }

    /**
     * The factory of the chests, never called by the editor.
     *
     * @param values The values.
     * @return Never.
     */
    private static Object refuse(Configuration values)
    {
        throw new UnsupportedOperationException("Not built by the editor");
    }

    /**
     * Finds a row.
     *
     * @param rows The rows, searched with those below them.
     * @param pointer The pointer.
     * @return The row, {@code null} if none.
     */
    private static InspectorRow find(List<InspectorRow> rows, String pointer)
    {
        InspectorRow found = null;
        for (int i = 0; i < rows.size() && found == null; i++)
        {
            found = rows.get(i).getPointer().equals(pointer) ? rows.get(i) : find(rows.get(i).getRows(), pointer);
        }
        return found;
    }

    /**
     * Returns the values written in an object of the level.
     *
     * @param index The index of the object.
     * @return The values on one line, {@code null} if none.
     */
    private String values(int index)
    {
        final JsonObject layer = workspace.getDocument(level).getRoot().get("layers").asArray().get(0).asObject();
        final JsonObject object = layer.get("objects").asArray().get(index).asObject();
        return object.has("values")
            ? new String(JsonWriter.compact().value(object.get("values")).toBytes(), StandardCharsets.UTF_8)
            : null;
    }

    /**
     * The rows of an object file: one per trait of the file, a value of the file told as a default, a value of the
     * level as written.
     */
    @Test
    void testFileRows()
    {
        final InspectorModel model = InspectorModel.ofObject(workspace, level, 0, 0);

        assertEquals(List.of("lionengine:transformable", "lionengine:collidable"),
                     model.getRows().stream().map(InspectorRow::getName).toList());
        assertEquals(RowKind.REGISTERED, model.getRows().get(1).getKind());
        assertNull(model.getInspector());
        final InspectorRow width = find(model.getRows(), COLLIDABLE + "width");
        assertEquals("width", width.getName());
        assertEquals(1.0, width.getValue().asDouble());
        assertTrue(width.isDefault());
        assertFalse(width.canReset());
        final InspectorRow height = find(model.getRows(), COLLIDABLE + "height");
        assertEquals(3.0, height.getValue().asDouble());
        assertFalse(height.isDefault());
        assertTrue(height.canReset());
        assertThrows(IllegalStateException.class, () -> model.reset(width));
        final InspectorRow trait = model.getRows().get(1);
        assertThrows(IllegalStateException.class, () -> model.remove(trait), "a trait of the file is not removed");
    }

    /**
     * A change writes the value that differs, no other; the value shown posts nothing; a reset takes the empty objects
     * away; a gesture is one undo step.
     */
    @Test
    void testFileChanges()
    {
        final InspectorModel model = InspectorModel.ofObject(workspace, level, 0, 0);
        assertNull(model.change(find(model.getRows(), COLLIDABLE + "width"), Double.valueOf(1.0)));
        final OperationGroup group = model.change(find(model.getRows(), COLLIDABLE + "width"), Double.valueOf(2.5));
        assertEquals("width", group.getLabel());
        assertEquals("{\"lionengine:collidable\":{\"height\":3.0,\"width\":2.5}}", values(0));

        model.reset(find(model.getRows(), COLLIDABLE + "width"));
        model.reset(find(model.getRows(), COLLIDABLE + "height"));
        assertNull(values(0));
        assertEquals(2.0, find(model.getRows(), COLLIDABLE + "height").getValue().asDouble());

        model.change(find(model.getRows(), COLLIDABLE + "height"), Double.valueOf(4.0));
        model.drag(find(model.getRows(), COLLIDABLE + "height"), Double.valueOf(5.0));
        model.drag(find(model.getRows(), COLLIDABLE + "height"), Double.valueOf(6.0));
        model.endGesture();
        assertEquals("{\"lionengine:collidable\":{\"height\":6.0}}", values(0));
        workspace.undo(level);
        assertTrue(model.refresh());
        assertEquals(4.0, find(model.getRows(), COLLIDABLE + "height").getValue().asDouble());
    }

    /**
     * The definition is read as edited in the workspace.
     *
     * @throws IOException If the file cannot be opened.
     */
    @Test
    void testDefinitionEdited() throws IOException
    {
        workspace.open(crate);
        final Operation wider = Operation.replace("/traits/lionengine:collidable/width", 7.0);
        workspace.apply(crate, new OperationGroup(List.of(wider)));

        final InspectorModel model = InspectorModel.ofObject(workspace, level, 0, 0);

        assertEquals(7.0, find(model.getRows(), COLLIDABLE + "width").getValue().asDouble());
    }

    /**
     * The rows of an object of a kind: those of its schema, a check box and a list written in the level as a structure
     * created, changed below and emptied.
     */
    @Test
    void testKind()
    {
        final InspectorModel model = InspectorModel.ofObject(workspace, level, 0, 1);
        assertEquals(List.of("locked", "items"), model.getRows().stream().map(InspectorRow::getName).toList());
        assertTrue(find(model.getRows(), CHEST + "locked").isDefault());

        model.change(find(model.getRows(), CHEST + "locked"), Boolean.TRUE);
        assertEquals("{\"locked\":true}", values(1));
        model.add(find(model.getRows(), CHEST + "items"), null);
        final InspectorRow count = find(model.getRows(), CHEST + "items/0/count");
        assertNotNull(count);
        model.change(count, Integer.valueOf(4));
        assertEquals("{\"locked\":true,\"items\":[{\"count\":4}]}", values(1));
        final InspectorRow locked = find(model.getRows(), CHEST + "locked");
        assertThrows(DefinitionException.class, () -> model.change(locked, "yes"));
        assertEquals("{\"locked\":true,\"items\":[{\"count\":4}]}", values(1));
        model.reset(find(model.getRows(), CHEST + "items"));
        assertEquals("{\"locked\":true}", values(1));
    }

    /**
     * An object the level does not have has no inspector.
     */
    @Test
    void testMissing()
    {
        assertThrows(IllegalStateException.class, () -> InspectorModel.ofObject(workspace, level, 0, 2));
        assertThrows(IllegalStateException.class, () -> InspectorModel.ofObject(workspace, level, 1, 0));
        assertThrows(IllegalStateException.class, () -> InspectorModel.ofObject(workspace, level, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> InspectorModel.ofObject(workspace, crate, 0, 0));
    }

    /**
     * A change of an object whose level was closed is refused as a document no longer opened, a value that differs or
     * not.
     */
    @Test
    void testClosed()
    {
        final InspectorModel model = InspectorModel.ofObject(workspace, level, 0, 0);
        final InspectorRow width = find(model.getRows(), COLLIDABLE + "width");
        final Double other = Double.valueOf(2.5);
        final Double same = Double.valueOf(1.0);
        workspace.close(level);

        assertThrows(IllegalStateException.class, () -> model.change(width, other));
        assertThrows(IllegalStateException.class, () -> model.change(width, same));
        assertNull(model.getInspector());
    }
}
