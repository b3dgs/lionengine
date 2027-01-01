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

import java.awt.BorderLayout;
import java.io.IOException;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;

/**
 * The components of the values typed as text: a {@code TEXT} (its length and bounds shown), a {@code RESOURCE_KEY}
 * (and a button listing the files under the resource root of the document), a {@code REGISTRY_ID}, a {@code COLOR} (a
 * swatch opening the color chooser, with alpha unless opaque, and its text) and a free {@code VALUE} (a multi-line
 * JSON text read when confirmed or left, a reading error shown at its line, nothing posted). A text is posted when
 * confirmed or left, and only when it differs from the value shown (desktop-editor.md, "Widgets by kind").
 */
final class TextEditors
{
    /** The suffix of the name of the button of a resource key. */
    static final String CHOOSE = "#choose";
    /** The suffix of the name of the swatch of a color. */
    static final String SWATCH = "#swatch";
    /** The columns of a text field. */
    private static final int COLUMNS = 16;
    /** The rows of a free value. */
    private static final int ROWS = 3;
    /** The opaque black, the color of a color without value. */
    private static final int BLACK = 0xFF00_0000;

    /**
     * Creates the component of a value typed as text.
     *
     * @param panel The inspector.
     * @param row The row, of kind {@code TEXT}, {@code RESOURCE_KEY}, {@code REGISTRY_ID}, {@code COLOR} or
     *            {@code VALUE}.
     * @return The component.
     */
    static JComponent create(InspectorPanel panel, InspectorRow row)
    {
        return switch (row.getKind())
        {
            case RESOURCE_KEY -> createResourceKey(panel, row);
            case COLOR -> createColor(panel, row);
            case VALUE -> createValue(panel, row);
            default -> createText(panel, row);
        };
    }

    /**
     * Returns the text shown by a row.
     *
     * @param row The row.
     * @return The text written, else its default, else empty.
     */
    static String getText(InspectorRow row)
    {
        final JsonValue value = row.getValue();
        final String text;
        if (value != null)
        {
            text = ValueText.label(value);
        }
        else if (row.getDefault() instanceof final JsonValue json)
        {
            text = ValueText.label(json);
        }
        else
        {
            text = row.getDefault() == null ? "" : String.valueOf(row.getDefault());
        }
        return text;
    }

    /**
     * Returns the color shown by a row.
     *
     * @param row The row of a color.
     * @return The color written, else its default, else opaque black, packed {@code 0xAARRGGBB}.
     */
    static int getColor(InspectorRow row)
    {
        final Integer color;
        if (row.getValue() != null)
        {
            color = ValueText.color(ValueText.label(row.getValue()));
        }
        else if (row.getDefault() instanceof final Integer packed)
        {
            color = packed;
        }
        else
        {
            color = null;
        }
        return color == null ? BLACK : color.intValue();
    }

    /**
     * Creates the field of a text, a registry id or a resource key, its length shown when bounded.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The component.
     */
    private static JComponent createText(InspectorPanel panel, InspectorRow row)
    {
        final JTextField field = createField(panel, row, getText(row));
        final Parameter<?> parameter = row.getParameter();
        final JComponent component;
        if (parameter.getMinLength() > 0 || parameter.getMaxLength() < Integer.MAX_VALUE)
        {
            final JPanel bounded = new JPanel(new BorderLayout());
            bounded.add(field, BorderLayout.CENTER);
            bounded.add(LengthLabel.create(field, parameter.getMinLength(), parameter.getMaxLength()),
                        BorderLayout.EAST);
            component = bounded;
        }
        else
        {
            component = field;
        }
        return component;
    }

    /**
     * Creates a text field, posting its text when confirmed or left and changed.
     *
     * @param panel The inspector.
     * @param row The row.
     * @param shown The text shown.
     * @return The field, named by the key of the row.
     */
    private static JTextField createField(InspectorPanel panel, InspectorRow row, String shown)
    {
        final JTextField field = new JTextField(shown, COLUMNS);
        field.setName(InspectorPanel.key(row));
        Commit.install(field, () ->
        {
            if (!field.getText().equals(shown))
            {
                panel.postValue(row, field.getText());
            }
        });
        return field;
    }

    /**
     * Creates the component of a resource key: its text field and the button of the files under the resource root.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The component.
     */
    private static JComponent createResourceKey(InspectorPanel panel, InspectorRow row)
    {
        final JPanel component = new JPanel(new BorderLayout());
        component.add(createText(panel, row), BorderLayout.CENTER);
        final JButton choose = Widgets.button(InspectorPanel.key(row) + CHOOSE, EditorIcon.BROWSE, "Choose a file");
        choose.addActionListener(event -> chooseKey(panel, row));
        component.add(choose, BorderLayout.EAST);
        return component;
    }

    /**
     * Asks a file a resource key can name, then posts its key.
     *
     * @param panel The inspector.
     * @param row The row.
     */
    static void chooseKey(InspectorPanel panel, InspectorRow row)
    {
        try
        {
            final String key = askKey(panel, row.getPointer());
            if (key != null)
            {
                panel.postValue(row, key);
            }
        }
        catch (final IllegalArgumentException exception)
        {
            panel.refuse(row, exception, null);
        }
    }

    /**
     * Asks a file a resource key can name.
     *
     * @param panel The inspector.
     * @param pointer The pointer of the value.
     * @return The key, {@code null} if cancelled.
     * @throws IllegalArgumentException If there is no file to choose.
     */
    static String askKey(InspectorPanel panel, String pointer)
    {
        final List<String> keys;
        try
        {
            keys = panel.getModel().getResourceKeys(pointer);
        }
        catch (final IOException exception)
        {
            throw new IllegalArgumentException(exception.getMessage(), exception);
        }
        if (keys.isEmpty())
        {
            throw new IllegalArgumentException("No file to choose under the resource root of the document.");
        }
        return panel.getDialogs().choose("Choose a file for " + pointer, keys);
    }

    /**
     * Creates the component of a color: its swatch, which opens the color chooser, and its text.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The component.
     */
    private static JComponent createColor(InspectorPanel panel, InspectorRow row)
    {
        final int color = getColor(row);
        final boolean opaque = row.getParameter().isOpaque();
        final JButton swatch = new JButton(new ColorIcon(color));
        swatch.setName(InspectorPanel.key(row) + SWATCH);
        Widgets.describe(swatch, "Choose the color");
        swatch.addActionListener(event ->
        {
            final Integer chosen = panel.getDialogs().chooseColor(color, !opaque);
            if (chosen != null)
            {
                panel.postValue(row, ValueText.color(chosen.intValue(), opaque));
            }
        });
        final JPanel component = new JPanel(new BorderLayout());
        component.add(swatch, BorderLayout.WEST);
        final String text = row.getValue() == null ? ValueText.color(color, opaque) : getText(row);
        component.add(createField(panel, row, text), BorderLayout.CENTER);
        return component;
    }

    /**
     * Creates the component of a free value: a multi-line JSON text, read when confirmed or left.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The component.
     */
    private static JComponent createValue(InspectorPanel panel, InspectorRow row)
    {
        final String shown = row.getValue() == null ? "" : ValueText.of(row.getValue());
        final String draft = panel.getDraft(row);
        final JTextArea area = new JTextArea(draft == null ? shown : draft, ROWS, COLUMNS);
        area.setName(InspectorPanel.key(row));
        Commit.install(area, () -> commitValue(panel, row, area.getText(), shown));
        return area;
    }

    /**
     * Reads a free value typed and posts it when it differs from the value shown; a reading error is shown at its
     * line, the text kept, nothing posted.
     *
     * @param panel The inspector.
     * @param row The row.
     * @param text The text typed.
     * @param shown The text shown.
     */
    static void commitValue(InspectorPanel panel, InspectorRow row, String text, String shown)
    {
        if (!text.equals(shown))
        {
            try
            {
                final JsonValue value = ValueText.read(text);
                panel.postValue(row, value);
            }
            catch (final DefinitionException exception)
            {
                panel.refuse(row, exception, text);
            }
        }
    }

    /**
     * Private constructor.
     */
    private TextEditors()
    {
        throw new UnsupportedOperationException();
    }
}
