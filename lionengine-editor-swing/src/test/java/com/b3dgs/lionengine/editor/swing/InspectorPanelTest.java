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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.event.HierarchyEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.inspector.RowKind;

/**
 * Test the {@link InspectorPanel} (desktop-editor.md, "Widgets by kind", ADR-0365): the component of every row of the
 * schema of every format the engine registers and of every standard trait (the rows of the contract test of the model),
 * the component of each kind, the labels and tooltips, the {@code basic} filter, the fold of a group and the components
 * of the extensions. Headless.
 */
final class InspectorPanelTest
{
    /** The format of the contract files. */
    private static final String CONTRACT = "test.contract";
    /** A file of the contract format that writes nothing. */
    private static final String EMPTY = "{\"format\": \"test.contract\", \"version\": 1}";
    /** The name of the inspector of an extension. */
    private static final String JSON = "json";
    /** The name of the component of an extension. */
    private static final String CUSTOM = "custom";

    /**
     * Returns the schemas of the formats of the engine and of its standard traits.
     *
     * @return The name of each schema and the schema.
     */
    static Stream<Object[]> schemas()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final List<Object[]> schemas = new ArrayList<>();
        for (final String format : registry.getFormats())
        {
            if (registry.getSchema(format) != null)
            {
                schemas.add(new Object[]
                {
                    format, registry.getSchema(format)
                });
            }
        }
        for (final String trait : registry.getTraits().getIds())
        {
            schemas.add(new Object[]
            {
                trait, registry.getTraits().getSchema(trait)
            });
        }
        return schemas.stream();
    }

    /**
     * Returns the name and the type of the component of a row.
     *
     * @param row The row.
     * @return The name of the component and its type.
     */
    private static Object[] expected(InspectorRow row)
    {
        final String key = InspectorPanel.key(row);
        return switch (row.getKind())
        {
            case INTEGER, LONG, REAL -> new Object[]
            {
                key, JSpinner.class
            };
            case RANGE -> new Object[]
            {
                key + StructureEditors.RANGE, JCheckBox.class
            };
            case BOOLEAN -> new Object[]
            {
                key, JCheckBox.class
            };
            case CHOICE, UNION -> new Object[]
            {
                key, JComboBox.class
            };
            case TEXT, RESOURCE_KEY, REGISTRY_ID, COLOR -> new Object[]
            {
                key, JTextField.class
            };
            case VALUE -> new Object[]
            {
                key, JTextArea.class
            };
            case GROUP, REGISTERED -> new Object[]
            {
                key + StructureEditors.FOLD, JButton.class
            };
            case LIST, MAP -> new Object[]
            {
                key + StructureEditors.ADD, JButton.class
            };
            case ALTERNATIVES -> new Object[]
            {
                key, JComboBox.class
            };
            default -> new Object[]
            {
                key, JLabel.class
            };
        };
    }

    /**
     * Checks the component of each row shown and of the rows below it, and the label of each row.
     *
     * @param panel The inspector.
     * @param rows The rows.
     * @return The number of rows checked.
     */
    private static int check(InspectorPanel panel, List<InspectorRow> rows)
    {
        int count = 0;
        for (final InspectorRow row : rows)
        {
            final Object[] expected = expected(row);
            final Component component = KindsFile.find(panel.getComponent(), (String) expected[0]);
            assertInstanceOf((Class<?>) expected[1], component, row.getName());
            assertNotNull(KindsFile.find(panel.getComponent(), InspectorPanel.key(row) + RowLayout.LABEL));
            count++;
            if (RowLayout.showsRows(panel, row))
            {
                count += check(panel, row.getRows());
            }
        }
        return count;
    }

    /**
     * Test the component of every row of the schema of a format of the engine or of a standard trait, the schema read
     * by a format of the test whose reader accepts every file.
     *
     * @param name The name of the format or the trait.
     * @param schema Its schema.
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @ParameterizedTest
    @MethodSource("schemas")
    void testContract(String name, Schema schema, @TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.addFormat(CONTRACT, schema, file ->
        {
            // Every file accepted: the components are checked, not the reader.
        });
        final Workspace workspace = KindsFile.open(temp, registry, """
            {"format": "test.contract", "version": 1}
            """);
        final InspectorPanel panel = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of());

        assertTrue(check(panel, panel.getModel().getRows()) > 0, name);
    }

    /**
     * Collects the kinds of rows and the rows below them.
     *
     * @param rows The rows.
     * @param kinds The kinds found.
     */
    private static void collect(List<InspectorRow> rows, List<RowKind> kinds)
    {
        for (final InspectorRow row : rows)
        {
            kinds.add(row.getKind());
            collect(row.getRows(), kinds);
        }
    }

    /**
     * Test the component of each kind of row of a file, every kind but the extensions' present.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testKinds(@TempDir Path temp) throws IOException
    {
        final Workspace workspace = KindsFile.open(temp, KindsFile.registry(), KindsFile.TEXT);
        final InspectorPanel panel = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of());
        final List<RowKind> kinds = new ArrayList<>();
        collect(panel.getModel().getRows(), kinds);

        for (final RowKind kind : RowKind.values())
        {
            assertEquals(kind != RowKind.CUSTOM && kind != RowKind.READ_ONLY && kind != RowKind.REGISTERED,
                         kinds.contains(kind),
                         kind.name());
        }
        assertTrue(check(panel, panel.getModel().getRows()) > RowKind.values().length);
        assertEquals(TabContents.INSPECTOR, panel.getComponent().getName());
        assertEquals(panel, InspectorPanel.of(panel.getComponent()));
        assertNull(InspectorPanel.of(new JLabel()));
    }

    /**
     * Test the components of numbers: the text with the decimals of the step, a slider with both bounds only.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testNumbers(@TempDir Path temp) throws IOException
    {
        final Workspace workspace = KindsFile.open(temp, KindsFile.registry(), KindsFile.TEXT);
        final InspectorPanel panel = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of());
        final JSpinner speed = KindsFile.get(panel, "/speed", JSpinner.class);

        assertEquals(Double.valueOf(0.5), speed.getValue());
        assertEquals("0.50", ((JSpinner.DefaultEditor) speed.getEditor()).getTextField().getText());
        assertEquals(Long.valueOf(4L), KindsFile.get(panel, "/count", JSpinner.class).getValue());
        assertEquals(4, KindsFile.get(panel, "/count" + NumberEditor.SLIDER, JSlider.class).getValue());
        assertEquals(25, KindsFile.get(panel, "/speed" + NumberEditor.SLIDER, JSlider.class).getValue());
        assertNull(KindsFile.find(panel.getComponent(), "/drag" + NumberEditor.SLIDER));
        assertEquals(Long.valueOf(5L), KindsFile.get(panel, "/total", JSpinner.class).getValue());
        assertEquals(Double.valueOf(1.5), KindsFile.get(panel, "/spread", JSpinner.class).getValue());
        assertFalse(KindsFile.get(panel, "/spread" + StructureEditors.RANGE, JCheckBox.class).isSelected());
    }

    /**
     * Test the labels: the unit, the mark of a default, the tooltip of the description and of the hints; the texts
     * of a color and a bounded text.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testLabels(@TempDir Path temp) throws IOException
    {
        final Workspace workspace = KindsFile.open(temp, KindsFile.registry(), KindsFile.TEXT);
        final InspectorPanel panel = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of());

        assertEquals("Count", KindsFile.get(panel, "/count" + RowLayout.LABEL, JLabel.class).getText());
        assertEquals("Total" + RowText.DEFAULT,
                     KindsFile.get(panel, "/total" + RowLayout.LABEL, JLabel.class)
                              .getAccessibleContext()
                              .getAccessibleName());
        assertEquals("High. Not below low.",
                     KindsFile.get(panel, "/high" + RowLayout.LABEL, JLabel.class).getToolTipText());
        assertEquals("High. Not below low.", KindsFile.get(panel, "/high", JSpinner.class).getToolTipText());
        assertEquals("#102030", KindsFile.get(panel, "/tint", JTextField.class).getText());
        assertNotNull(KindsFile.get(panel, "/tint" + TextEditors.SWATCH, JButton.class).getBackground());
        assertEquals("none", KindsFile.get(panel, "/title", JTextField.class).getText());
        assertEquals("4, max 8", KindsFile.get(panel, "/title" + LengthLabel.LENGTH, JLabel.class).getText());
        assertEquals("star", KindsFile.get(panel, "/icon#form", JTextField.class).getText());
        assertTrue(KindsFile.get(panel, "#shape", JComponent.class).isEnabled());
        assertEquals("1, min 1, max 2", LengthLabel.getText(1, 1, 2));
    }

    /**
     * Test the label of a unit.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testUnit(@TempDir Path temp) throws IOException
    {
        final Schema schema = new Schema();
        schema.real("velocity").unit(Unit.METERS_PER_SECOND).description("Velocity.").defaultValue(Double.valueOf(0.0));
        final EditorRegistry registry = new EditorRegistry();
        registry.addFormat(CONTRACT, schema, file ->
        {
            // Every file accepted.
        });
        final Workspace workspace = KindsFile.open(temp, registry, EMPTY);
        final InspectorRow row = new InspectorModel(workspace, KindsFile.file(temp)).getRows().get(0);

        assertEquals("Velocity (m/s)", RowText.getLabel(row));
        assertEquals("Velocity (m/s)" + RowText.DEFAULT, RowText.getAccessibleName(row));
    }

    /**
     * Test the {@code basic} filter and the fold of a group.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testBasicAndFold(@TempDir Path temp) throws IOException
    {
        final Workspace workspace = KindsFile.open(temp, KindsFile.registry(), KindsFile.TEXT);
        final InspectorPanel panel = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of());

        KindsFile.get(panel, "/factor" + StructureEditors.FOLD, JButton.class).doClick();

        assertNull(KindsFile.find(panel.getComponent(), "/factor/x"));
        assertEquals("Unfold Factor", KindsFile.get(panel, "/factor" + StructureEditors.FOLD, JButton.class).getToolTipText());
        KindsFile.get(panel, "/factor" + StructureEditors.FOLD, JButton.class).doClick();
        assertNotNull(KindsFile.find(panel.getComponent(), "/factor/x"));

        KindsFile.get(panel, InspectorPanel.BASIC, JCheckBox.class).doClick();

        assertTrue(panel.getModel().isBasicOnly());
        assertNotNull(KindsFile.find(panel.getComponent(), "/count"));
        assertNull(KindsFile.find(panel.getComponent(), "/speed"));
        assertNotNull(KindsFile.find(panel.getComponent(), "/factor/x"));
    }

    /**
     * Test the components of the extensions: a type bound, a type not bound shown as a label, and the inspector of
     * the schema of the file in place of the rows.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testCustom(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = KindsFile.registry();
        registry.addInspector(Parameter.Type.VALUE, JSON);
        registry.addInspector(Parameter.Type.COLOR, "unbound");
        final Workspace workspace = KindsFile.open(temp, registry, KindsFile.TEXT.replace("\"count\"", """
            "data": [1, 2],
              "tint": "#FF0000",
              "count\""""));
        final List<InspectorRow> rows = new ArrayList<>();
        final CustomInspector custom = (model, row) ->
        {
            rows.add(row);
            final JLabel label = new JLabel(String.valueOf(row.getValue().asArray().size()));
            label.setName(CUSTOM);
            return label;
        };
        final InspectorPanel panel = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of(JSON, custom));

        assertEquals("2", KindsFile.get(panel, CUSTOM, JLabel.class).getText());
        assertEquals("/data", rows.get(0).getPointer());
        assertEquals("#FF0000", KindsFile.get(panel, "/tint", JLabel.class).getText());
        assertTrue(KindsFile.get(panel, "/tint", JLabel.class).getToolTipText().startsWith(RowEditors.UNBOUND));
    }

    /**
     * Test the inspector of an extension registered for the schema of the format, in place of the rows.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testWholeDocument(@TempDir Path temp) throws IOException
    {
        final Schema schema = new Schema();
        schema.integer("count").description("Count.").defaultValue(Integer.valueOf(1));
        final EditorRegistry registry = new EditorRegistry();
        registry.addFormat(CONTRACT, schema, file ->
        {
            // Every file accepted.
        });
        registry.addInspector(schema, CUSTOM);
        final Workspace workspace = KindsFile.open(temp, registry, EMPTY);
        final CustomInspector whole = (model, row) -> new JLabel(row == null ? model.getInspector() : "row");
        final InspectorPanel panel = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of(CUSTOM, whole));

        assertTrue(EditorShellTest.getLabels(panel.getComponent()).contains(CUSTOM + "\n"));
        assertNull(KindsFile.find(panel.getComponent(), "/count"));
    }

    /**
     * Test the component an inspector keeps for a document: in place over the changes, as wide as the inspector.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testWholeDocumentKept(@TempDir Path temp) throws IOException
    {
        final Schema schema = new Schema();
        schema.integer("count").description("Count.").defaultValue(Integer.valueOf(1));
        final EditorRegistry registry = new EditorRegistry();
        registry.addFormat(CONTRACT, schema, file ->
        {
            // Every file accepted.
        });
        registry.addInspector(schema, CUSTOM);
        final Workspace workspace = KindsFile.open(temp, registry, EMPTY);
        final JLabel kept = new JLabel("0");
        final List<HierarchyEvent> moves = new ArrayList<>();
        final CustomInspector whole = (model, row) ->
        {
            kept.setText(String.valueOf(Integer.parseInt(kept.getText()) + 1));
            return kept;
        };
        final InspectorPanel panel = KindsFile.panel(workspace, temp, new FakeInspectorDialogs(), Map.of(CUSTOM, whole));
        final JComponent rows = (JComponent) kept.getParent();
        rows.setSize(500, 300);
        rows.doLayout();
        assertTrue(kept.getWidth() > 450, () -> "As wide as the inspector: " + kept.getWidth());

        final int shown = Integer.parseInt(kept.getText());
        kept.addHierarchyListener(moves::add);
        panel.show();
        assertEquals(shown + 1, Integer.parseInt(kept.getText()), "Brought up to date");
        assertSame(rows, kept.getParent());
        assertEquals(List.of(), moves, "Never taken out");
    }
}
