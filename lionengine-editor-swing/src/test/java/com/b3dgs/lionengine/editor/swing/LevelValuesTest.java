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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JTextField;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * Test the inspector of the selected object of the level tab without display (level-format.md "The level tab",
 * decisions 8 and 22, ADR-0391): the values of an object of a registry id and of an object file in rows built from the
 * schema of its definition; a value changed, written only when it changes, and reset, each one group; a value the
 * definition refuses not applied; the position typed.
 */
final class LevelValuesTest
{
    /** The path of the points of a coin. */
    private static final String POINTS = "/points";
    /** The path of the trigger of the collidable of the crate. */
    private static final String TRIGGER = "/lionengine:collidable/trigger";
    /** The path of the width of the collidable of the crate. */
    private static final String WIDTH = "/lionengine:collidable/width";
    /** Precision of the positions, in meters. */
    private static final double EPSILON = 1.0E-9;

    /**
     * Returns the values of an object of the object layer of a level document.
     *
     * @param root The root of the document.
     * @param index The index of the object.
     * @return The values, {@code null} if none.
     */
    private static JsonObject values(JsonObject root, int index)
    {
        final JsonObject object = LevelObjectsTest.object(root, index);
        return object.has("values") ? object.get("values").asObject() : null;
    }

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The shell. */
    private final EditorShell shell = new EditorShell(LevelFiles.registry(), new EditorState(), dialogs);
    /** The level file. */
    private File level;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the meadow level of a copy of the examples in the shell.
     *
     * @param temp The folder of the copy.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp) throws IOException
    {
        level = LevelFiles.copyMeadow(temp);
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> new FakeInspectorDialogs());
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(level);
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(level));
        assertNotNull(tab, dialogs.getCalls()::toString);
        return tab;
    }

    /**
     * Returns the root of the document of the meadow.
     *
     * @return The root.
     */
    private JsonObject root()
    {
        return shell.getWorkspace().getDocument(level).getRoot();
    }

    /**
     * Test the values of a coin, an object of a registry id: the row of its schema with the value written; a change
     * written only when it changes the text, one group; a value its schema refuses not applied; the reset, one group,
     * the default of the schema shown again.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testRegistryValues(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getSides().getTools().select(new LevelItem(LevelObjectsTest.THINGS, false, LevelObjectsTest.COIN));
        final ObjectInspector inspector = tab.getSides().getObject();
        final ObjectValues.Row row = inspector.getValues().get(0);
        assertEquals(POINTS, row.path());
        assertTrue(row.isWritten());
        assertEquals("10", row.getText());

        assertFalse(inspector.setValue(POINTS, "10"));
        assertTrue(inspector.setValue(POINTS, "12"));
        assertEquals(12, values(root(), LevelObjectsTest.COIN).get("points").asInt());
        assertEquals("12", inspector.getValues().get(0).getText());

        assertFalse(inspector.setValue(POINTS, "0"));
        assertTrue(tab.getRefusal().getText().startsWith(LevelTab.NOT_APPLIED), tab.getRefusal().getText());
        assertEquals(12, values(root(), LevelObjectsTest.COIN).get("points").asInt());

        assertTrue(inspector.reset(POINTS));
        assertNull(values(root(), LevelObjectsTest.COIN));
        assertEquals("1", inspector.getValues().get(0).getText());
        assertFalse(inspector.getValues().get(0).isWritten());
        assertFalse(inspector.reset(POINTS));
        shell.undo();
        assertEquals(12, values(root(), LevelObjectsTest.COIN).get("points").asInt());
        assertFalse(inspector.setValue("/unknown", "1"));
    }

    /**
     * Test the values of the crate, an object file: the rows of the traits its file names, the value of the file
     * shown when not written; a value of the file written over it, the reset of a value written, each one group; the
     * fields and the buttons of the rows.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFileValues(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getSides().getTools().select(new LevelItem(LevelObjectsTest.THINGS, false, LevelObjectsTest.CRATE));
        final ObjectInspector inspector = tab.getSides().getObject();
        final ObjectValues.Row width = find(inspector, WIDTH);
        assertFalse(width.isWritten());
        assertEquals("1.0", width.getText());
        assertTrue(find(inspector, TRIGGER).isWritten());
        assertEquals("false", find(inspector, TRIGGER).getText());

        final JTextField field = (JTextField) KindsFile.find(inspector.getComponent(), WIDTH);
        field.setText("2.0");
        field.postActionEvent();
        assertEquals(2.0, values(root(), LevelObjectsTest.CRATE).get("lionengine:collidable").asObject().get("width")
                                                               .asDouble(),
                     EPSILON);
        ((JButton) KindsFile.find(inspector.getComponent(), TRIGGER + ObjectInspector.NAME_RESET)).doClick();
        assertFalse(values(root(), LevelObjectsTest.CRATE).get("lionengine:collidable").asObject().has("trigger"));
        assertFalse(KindsFile.find(inspector.getComponent(), TRIGGER + ObjectInspector.NAME_RESET).isEnabled());
        shell.undo();
        shell.undo();
        assertEquals("false", find(inspector, TRIGGER).getText());
        assertEquals("1.0", find(inspector, WIDTH).getText());
    }

    /**
     * Test the position typed: the object moved, one group; a text that is not a number not applied; the inspector of
     * the level shown again without selection.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPosition(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getSides().getTools().select(new LevelItem(LevelObjectsTest.THINGS, false, LevelObjectsTest.COIN));
        final ObjectInspector inspector = tab.getSides().getObject();
        final JTextField x = (JTextField) KindsFile.find(inspector.getComponent(), ObjectInspector.NAME_X);
        assertEquals("3.5", x.getText());
        x.setText("4.0");
        x.postActionEvent();
        assertEquals(4.0, LevelObjectsTest.object(root(), LevelObjectsTest.COIN).get("x").asDouble(), EPSILON);

        assertFalse(inspector.move("four", "2.0"));
        assertTrue(tab.getRefusal().getText().contains(ObjectInspector.ERROR_POSITION), tab.getRefusal().getText());

        tab.getSides().getTools().select(new LevelItem(LevelObjectsTest.THINGS, true, 0));
        assertFalse(tab.getSides().isObjectShown());
        assertTrue(inspector.getValues().isEmpty());
        assertFalse(inspector.move("1.0", "1.0"));
    }

    /**
     * Test the conversion of a text typed to a value: a text, a choice, a key, an id and a color as a JSON string, any
     * other value read as JSON; the default of a color as its text.
     */
    @Test
    void testText()
    {
        final Schema schema = new Schema();
        final Parameter<String> label = schema.text("label").description("A label.").optional();
        final Parameter<String> kind = schema.choice("kind", "a", "b").description("A kind.").optional();
        final Parameter<Integer> tint = schema.color("tint")
                                              .description("A tint.")
                                              .defaultValue(Integer.valueOf(0x80FF0000));
        final Parameter<Integer> count = schema.integer("count").description("A count.").optional();
        assertTrue(ObjectValues.isText(label));
        assertTrue(ObjectValues.isText(kind));
        assertTrue(ObjectValues.isText(tint));
        assertFalse(ObjectValues.isText(count));
        assertEquals("a b", ObjectValues.toValue(label, "a b").asString());
        assertEquals(2, ObjectValues.toValue(count, " 2 ").asInt());
        assertEquals("#80FF0000", new ObjectValues.Row("/tint", tint, null, null).getText());
        assertEquals("", new ObjectValues.Row("/count", count, null, null).getText());
    }

    /**
     * Returns a row of the inspector.
     *
     * @param inspector The inspector.
     * @param path The path of the value.
     * @return The row.
     */
    private static ObjectValues.Row find(ObjectInspector inspector, String path)
    {
        ObjectValues.Row found = null;
        for (final ObjectValues.Row row : inspector.getValues())
        {
            if (row.path().equals(path))
            {
                found = row;
            }
        }
        assertNotNull(found, path);
        return found;
    }
}
