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

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.JComponent;
import javax.swing.JTextArea;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.editor.Workspace;
import com.formdev.flatlaf.FlatClientProperties;

/**
 * Test the {@link TabContents}: the labels of the inspector of a document, until the inspector components, and a file
 * shown as text; and the {@link DocumentTabs} closed by their close button.
 */
final class TabContentsTest
{
    /** The client property of the close button of a tab. */
    private static final String CALLBACK = FlatClientProperties.TABBED_PANE_TAB_CLOSE_CALLBACK;

    /**
     * Test the text of each kind of value.
     */
    @Test
    void testText()
    {
        final JsonObject root = new JsonReader().read("""
            {"s": "text", "l": 2, "d": 0.5, "b": true, "o": {"a": 1}, "a": [1, 2, 3], "n": null}""", "test")
                                                .asObject();

        assertEquals("text", TabContents.getText(root.get("s")));
        assertEquals("2", TabContents.getText(root.get("l")));
        assertEquals("0.5", TabContents.getText(root.get("d")));
        assertEquals("true", TabContents.getText(root.get("b")));
        assertEquals("{1 members}", TabContents.getText(root.get("o")));
        assertEquals("[3 elements]", TabContents.getText(root.get("a")));
        assertEquals("null", TabContents.getText(root.get("n")));
    }

    /**
     * Test the value of a parameter written, absent with a default, absent without one.
     */
    @Test
    void testValue()
    {
        final Schema schema = new Schema();
        schema.integer("written").description("Written").defaultValue(Integer.valueOf(1));
        schema.integer("default").description("Default").defaultValue(Integer.valueOf(3));
        schema.integer("absent").description("Absent").optional();
        schema.close();
        final JsonObject root = new JsonReader().read("{\"written\": 2}", "test").asObject();

        assertEquals("2", TabContents.getValue(root, schema.get(0)));
        assertEquals(TabContents.DEFAULT + "3", TabContents.getValue(root, schema.get(1)));
        assertEquals(TabContents.ABSENT, TabContents.getValue(root, schema.get(2)));
    }

    /**
     * Test the inspector of a document: its format and version, the names and values of its parameters, the format
     * and version members left out.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or read.
     */
    @Test
    void testInspector(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = new Workspace(Projects.engine(), List.of(temp.toFile()));

        final JComponent inspector = TabContents.createInspector(workspace.open(dust));
        final String labels = EditorShellTest.getLabels(inspector);

        assertEquals(TabContents.INSPECTOR, inspector.getName());
        assertTrue(labels.startsWith("lionengine.particles, version 1\n"));
        assertTrue(labels.contains("rate\n8\n"));
        assertFalse(labels.contains("format\n"));
    }

    /**
     * Test a file shown as text, its caret at the start of a line, the first line when outside the text.
     */
    @Test
    void testCreateText()
    {
        final JTextArea first = EditorShellTest.find(TabContents.createText("a\nb\nc", 0), JTextArea.class);
        final JTextArea last = EditorShellTest.find(TabContents.createText("a\nb\nc", 3), JTextArea.class);

        assertEquals(0, first.getCaretPosition());
        assertEquals(4, last.getCaretPosition());
        assertEquals(TabContents.TEXT, last.getName());
        assertFalse(last.isEditable());
    }

    /**
     * Test the tabs: added, updated, removed, and closed by the close button of FlatLaf, which asks to close their
     * file.
     */
    @Test
    void testTabs()
    {
        final List<File> closed = new ArrayList<>();
        final DocumentTabs tabs = new DocumentTabs(closed::add);
        final File a = new File("a.json");
        final File b = new File("b.json");
        tabs.add(a, "a", "a.json", new JTextArea());
        tabs.add(b, "b", "b.json", new JTextArea());
        tabs.update(a, "*a", new JTextArea());
        tabs.select(a);

        @SuppressWarnings("unchecked")
        final BiConsumer<Object, Integer> close = (BiConsumer<Object, Integer>) tabs.getComponent()
                                                                                .getClientProperty(CALLBACK);
        close.accept(tabs.getComponent(), Integer.valueOf(1));

        assertEquals(List.of(b), closed);
        assertEquals("*a", tabs.getTitle(a));
        assertEquals(a, tabs.getShown());
        tabs.remove(a);
        tabs.remove(a);
        assertEquals(List.of(b), tabs.getFiles());
        tabs.clear();
        assertNull(tabs.getShown());
    }
}
