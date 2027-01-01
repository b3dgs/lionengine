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
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JTextField;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Test the structural edits and the values chosen of the {@link InspectorPanel} (desktop-editor.md, "Widgets by kind"
 * and "Inspector model"): a color, a union form, a list element added, removed and moved, a map entry added, renamed
 * and removed, an alternative, a range split, a reset, a resource key and a choice, each the group of the model, one
 * undo step. Headless.
 */
final class InspectorStructureEditTest
{
    /** The key of the points. */
    private static final String POINTS = "/points";
    /** The key of the weights. */
    private static final String WEIGHTS = "/weights";

    /** The folder of the file. */
    @TempDir
    Path temp;
    /** The questions. */
    private final FakeInspectorDialogs dialogs = new FakeInspectorDialogs();
    /** The workspace. */
    private Workspace workspace;
    /** The file. */
    private File file;
    /** The inspector. */
    private InspectorPanel panel;

    /**
     * Opens the file and its inspector.
     *
     * @throws IOException If the file cannot be written or read.
     */
    @BeforeEach
    void open() throws IOException
    {
        workspace = KindsFile.open(temp, KindsFile.registry(), KindsFile.TEXT);
        file = KindsFile.file(temp);
        panel = KindsFile.panel(workspace, temp, dialogs, Map.of());
    }

    /**
     * Returns the root of the document.
     *
     * @return The root.
     */
    private JsonObject root()
    {
        return workspace.getDocument(file).getRoot();
    }

    /**
     * Clicks a button of the inspector.
     *
     * @param name The name of the button.
     */
    private void click(String name)
    {
        KindsFile.get(panel, name, JButton.class).doClick();
    }

    /**
     * Returns the numbers of an array of the document.
     *
     * @param name The member of the array.
     * @return Its numbers.
     */
    private List<Long> numbers(String name)
    {
        final JsonArray array = root().get(name).asArray();
        final Long[] numbers = new Long[array.size()];
        for (int i = 0; i < numbers.length; i++)
        {
            numbers[i] = Long.valueOf(array.get(i).asLong());
        }
        return List.of(numbers);
    }

    /**
     * Test a color chosen with its alpha, a choice, a boolean and a resource key chosen in the files of the resource
     * root.
     */
    @Test
    void testChosen()
    {
        dialogs.setColor(Integer.valueOf(0x80FF_0000));
        click("/tint" + TextEditors.SWATCH);
        assertEquals("#80FF0000", root().get("tint").asString());
        assertEquals("color ff102030 true", dialogs.getQuestions().get(0));

        dialogs.setColor(null);
        click("/tint" + TextEditors.SWATCH);
        assertEquals("#80FF0000", root().get("tint").asString());

        KindsFile.get(panel, "/mode", JComboBox.class).setSelectedItem("b");
        assertEquals("b", root().get("mode").asString());
        KindsFile.get(panel, "/loop", JCheckBox.class).doClick();
        assertTrue(root().get("loop").asBoolean());

        dialogs.setChosen(null);
        click("/image" + TextEditors.CHOOSE);
        assertEquals(KindsFile.FILE, root().get("image").asString());
        assertEquals(KindsFile.FILE, KindsFile.get(panel, "/image", JTextField.class).getText());
    }

    /**
     * Test the questions of a value added: a resource key is chosen in the files, another value is typed.
     */
    @Test
    void testPrompt()
    {
        final Schema schema = new Schema();
        final Parameter<String> key = schema.resourceKey("key").description("Key.").required();
        final Parameter<String> text = schema.text("text").description("Text.").required();
        dialogs.setChosen(null);
        dialogs.setValue(ValueText.string("typed"));

        assertEquals(KindsFile.FILE, panel.getPrompt().ask("/image", key).asString());
        assertEquals("typed", panel.getPrompt().ask("/image", text).asString());
        dialogs.setChosen("none");
        dialogs.setAnswers((String) null);
        assertNull(panel.getPrompt().ask("/image", key));
    }

    /**
     * Test the form of a union changed: one group, the value of the new form built.
     */
    @Test
    void testUnion()
    {
        KindsFile.get(panel, "/icon", JComboBox.class).setSelectedIndex(1);

        assertEquals(JsonValue.Kind.OBJECT, root().get("icon").getKind());
        assertNotNull(KindsFile.find(panel.getComponent(), "/icon#form" + StructureEditors.FOLD));
        workspace.undo(file);
        assertEquals("star", root().get("icon").asString());
    }

    /**
     * Test a list: an element of groups added with the value asked, an element moved and removed, the buttons
     * disabled at the minimum count and the ends.
     */
    @Test
    void testList()
    {
        dialogs.setValue(ValueText.string("land"));
        click("/layers" + StructureEditors.ADD);

        assertEquals("land", root().get("layers").asArray().get(2).asObject().get("name").asString());
        assertEquals(List.of("ask /layers/2/name"), dialogs.getQuestions());
        assertFalse(KindsFile.get(panel, "/layers" + StructureEditors.ADD, JButton.class).isEnabled());

        click(POINTS + "/1" + StructureEditors.UP);
        assertEquals(List.of(Long.valueOf(2L), Long.valueOf(1L)), numbers("points"));
        assertFalse(KindsFile.get(panel, POINTS + "/0" + StructureEditors.UP, JButton.class).isEnabled());
        assertFalse(KindsFile.get(panel, POINTS + "/1" + StructureEditors.DOWN, JButton.class).isEnabled());

        click(POINTS + "/0" + StructureEditors.REMOVE);
        assertEquals(List.of(Long.valueOf(1L)), numbers("points"));
        assertFalse(KindsFile.get(panel, POINTS + "/0" + StructureEditors.REMOVE, JButton.class).isEnabled());

        click(POINTS + "/0" + StructureEditors.DOWN);
        assertEquals(List.of(Long.valueOf(1L)), numbers("points"));
    }

    /**
     * Test a map: an entry added with its key typed, renamed and removed; a key cancelled posts nothing.
     */
    @Test
    void testMap()
    {
        dialogs.setText(null);
        click(WEIGHTS + StructureEditors.ADD);
        assertEquals(1, root().get("weights").asObject().size());

        dialogs.setText("b");
        click(WEIGHTS + StructureEditors.ADD);
        assertEquals(0.0, root().get("weights").asObject().get("b").asDouble());

        dialogs.setText("c");
        click(WEIGHTS + "/b" + StructureEditors.RENAME);
        assertFalse(root().get("weights").asObject().has("b"));
        assertTrue(root().get("weights").asObject().has("c"));

        click(WEIGHTS + "/c" + StructureEditors.REMOVE);
        assertFalse(root().get("weights").asObject().has("c"));

        dialogs.setText("a");
        click(WEIGHTS + "/a" + StructureEditors.RENAME);
        click(WEIGHTS + StructureEditors.ADD);
        assertNotNull(KindsFile.find(panel.getComponent(), WEIGHTS + RowLayout.ERROR));
    }

    /**
     * Test an alternative chosen: one group, the members of the old alternative removed, those of the new added.
     */
    @Test
    void testAlternatives()
    {
        KindsFile.get(panel, "#shape", JComboBox.class).setSelectedIndex(1);

        assertNull(root().get("radius"));
        assertEquals(0.0, root().get("width").asDouble());
        assertEquals(1, KindsFile.get(panel, "#shape", JComboBox.class).getSelectedIndex());
        workspace.undo(file);
        assertEquals(2.0, root().get("radius").asDouble());
        assertNull(root().get("width"));
    }

    /**
     * Test a range split into two numbers, then joined; a member reset; a group folded kept folded.
     */
    @Test
    void testRangeAndReset()
    {
        KindsFile.get(panel, "/spread" + StructureEditors.RANGE, JCheckBox.class).doClick();

        assertEquals(JsonValue.Kind.ARRAY, root().get("spread").getKind());
        assertEquals(Double.valueOf(1.5), KindsFile.get(panel, "/spread/1", JSpinner.class).getValue());

        KindsFile.get(panel, "/spread" + StructureEditors.RANGE, JCheckBox.class).doClick();
        assertEquals(1.5, root().get("spread").asDouble());

        click("/speed" + StructureEditors.RESET);
        assertNull(root().get("speed"));
        assertNull(KindsFile.find(panel.getComponent(), "/speed" + StructureEditors.RESET));
        assertTrue(KindsFile.get(panel, "/speed" + RowLayout.LABEL, JLabel.class)
                            .getAccessibleContext()
                            .getAccessibleName()
                            .endsWith(RowText.DEFAULT));
    }

    /**
     * Test a value searched: only the rows that hold the text and the structures around them are shown, unfolded.
     */
    @Test
    void testSearch()
    {
        KindsFile.get(panel, InspectorPanel.SEARCH, JTextField.class).setText("factor");

        assertNotNull(KindsFile.find(panel.getComponent(), "/factor/x"));
        assertNull(KindsFile.find(panel.getComponent(), "/mode"));

        KindsFile.get(panel, InspectorPanel.SEARCH, JTextField.class).setText("");
        assertNotNull(KindsFile.find(panel.getComponent(), "/mode"));
    }

    /**
     * Test the names of the rows, in words.
     */
    @Test
    void testWords()
    {
        assertEquals("Frame duration", RowText.getWords("frameDuration"));
        assertEquals("game:body", RowText.getWords("game:body"));
        assertEquals("", RowText.getWords(""));
        assertEquals("Points", RowText.getLabel(KindsFile.row(panel, "points")));
        assertTrue(RowText.getSummary(KindsFile.row(panel, "points")).contains("element"));
        assertTrue(RowText.getSearched(KindsFile.row(panel, "high")).startsWith("high high"));
    }
}
