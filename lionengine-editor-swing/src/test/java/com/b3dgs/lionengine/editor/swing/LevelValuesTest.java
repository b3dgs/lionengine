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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JTextField;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.inspector.RowKind;
import com.b3dgs.lionengine.editor.view.level.LevelItem;

/**
 * Test the inspector of the selected object of the level tab without display (level-format.md "The level tab",
 * decisions 8 and 22, ADR-0391): the values of an object of a registry id and of an object file in rows built from the
 * schema of its definition; a value changed, written only when it changes, and reset, each one group; a value the
 * definition refuses not applied; the position typed.
 */
final class LevelValuesTest
{
    /** The path of the points of a coin. */
    private static final String POINTS = "/values/examples:coin/points";
    /** The path of the trigger of the collidable of the crate. */
    private static final String TRIGGER = "/values/lionengine:collidable/trigger";
    /** The path of the width of the collidable of the crate. */
    private static final String WIDTH = "/values/lionengine:collidable/width";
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
     * Selects an item.
     *
     * @param tab The tab.
     * @param item The item.
     */
    private static void select(LevelTab tab, LevelItem item)
    {
        tab.getSides().getTools().getObjects().select(item);
    }

    /**
     * Test the values of a coin, an object of a registry id: the component of its number with the value written, no
     * other row; a value its schema refuses told at its row, the document unchanged; the reset, then an undo.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testRegistryValues(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        select(tab, new LevelItem(LevelObjectsTest.THINGS, false, LevelObjectsTest.COIN));
        final InspectorPanel panel = tab.getSides().getObject().getPanel();
        final InspectorRow row = find(panel, POINTS);
        assertEquals(RowKind.INTEGER, row.getKind());
        assertFalse(row.isDefault());

        panel.postValue(row, Integer.valueOf(12));
        assertEquals(12, values(root(), LevelObjectsTest.COIN).get("points").asInt());
        assertSame(panel, tab.getSides().getObject().getPanel(), "the rows refreshed, not created again");

        panel.postValue(find(panel, POINTS), Integer.valueOf(0));
        assertNotNull(KindsFile.find(panel.getComponent(), POINTS + RowLayout.ERROR));
        assertEquals(12, values(root(), LevelObjectsTest.COIN).get("points").asInt());

        ((JButton) KindsFile.find(panel.getComponent(), POINTS + StructureEditors.RESET)).doClick();
        assertNull(values(root(), LevelObjectsTest.COIN));
        assertTrue(find(panel, POINTS).isDefault());
        assertNull(KindsFile.find(panel.getComponent(), POINTS + StructureEditors.RESET));
        shell.undo();
        assertEquals(12, values(root(), LevelObjectsTest.COIN).get("points").asInt());
        assertFalse(find(panel, POINTS).isDefault());
    }

    /**
     * Test the values of the crate, an object file: a check box for a boolean, the value of the file shown as a default
     * when not written, written by a change and given back by a reset; another object has rows of its own.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFileValues(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        select(tab, new LevelItem(LevelObjectsTest.THINGS, false, LevelObjectsTest.CRATE));
        final InspectorPanel panel = tab.getSides().getObject().getPanel();
        final InspectorRow width = find(panel, WIDTH);
        assertTrue(width.isDefault());
        assertEquals(1.0, width.getValue().asDouble(), EPSILON);
        assertFalse(find(panel, TRIGGER).isDefault());

        panel.postValue(width, Double.valueOf(2.0));
        assertEquals(2.0, values(root(), LevelObjectsTest.CRATE).get("lionengine:collidable").asObject().get("width")
                                                               .asDouble(),
                     EPSILON);
        final JCheckBox trigger = (JCheckBox) KindsFile.find(panel.getComponent(), TRIGGER);
        assertFalse(trigger.isSelected());
        ((JButton) KindsFile.find(panel.getComponent(), TRIGGER + StructureEditors.RESET)).doClick();
        assertFalse(values(root(), LevelObjectsTest.CRATE).get("lionengine:collidable").asObject().has("trigger"));
        shell.undo();
        shell.undo();
        assertFalse(find(panel, TRIGGER).isDefault());
        assertTrue(find(panel, WIDTH).isDefault());

        select(tab, new LevelItem(LevelObjectsTest.THINGS, false, LevelObjectsTest.COIN));
        assertNotSame(panel, tab.getSides().getObject().getPanel());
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
        select(tab, new LevelItem(LevelObjectsTest.THINGS, false, LevelObjectsTest.COIN));
        final ObjectInspector inspector = tab.getSides().getObject();
        final JTextField x = (JTextField) KindsFile.find(inspector.getComponent(), ObjectInspector.NAME_X);
        assertEquals("3.5", x.getText());
        x.setText("4.0");
        x.postActionEvent();
        assertEquals(4.0, LevelObjectsTest.object(root(), LevelObjectsTest.COIN).get("x").asDouble(), EPSILON);

        assertFalse(inspector.move("four", "2.0"));
        assertTrue(tab.getRefusal().getText().contains(ObjectInspector.ERROR_POSITION), tab.getRefusal().getText());

        select(tab, new LevelItem(LevelObjectsTest.THINGS, true, 0));
        assertFalse(tab.getSides().isObjectShown());
        assertNull(inspector.getPanel());
        assertFalse(inspector.move("1.0", "1.0"));
    }

    /**
     * Returns a row of an inspector.
     *
     * @param panel The inspector.
     * @param pointer The pointer of the value.
     * @return The row.
     */
    private static InspectorRow find(InspectorPanel panel, String pointer)
    {
        final InspectorRow found = find(panel.getModel().getRows(), pointer);
        assertNotNull(found, pointer);
        return found;
    }

    /**
     * Finds a row.
     *
     * @param rows The rows, searched with those below them.
     * @param pointer The pointer of the value.
     * @return The row, {@code null} if none.
     */
    private static InspectorRow find(List<InspectorRow> rows, String pointer)
    {
        InspectorRow found = null;
        for (int i = 0; i < rows.size() && found == null; i++)
        {
            final InspectorRow row = rows.get(i);
            found = row.getPointer().equals(pointer) ? row : find(row.getRows(), pointer);
        }
        return found;
    }
}
