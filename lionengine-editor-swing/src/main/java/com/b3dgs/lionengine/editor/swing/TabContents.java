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
import java.awt.GridLayout;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.text.BadLocationException;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;

/**
 * The contents of the tabs of the documents: the inspector of a document, and a file shown read-only as text.
 *
 * <p>
 * Until the inspector components (desktop-editor.md batch 6), the inspector of a document shows the parameters of the
 * schema of its format as labels, read-only: the name of each parameter (its description as tooltip) and its value at
 * the current revision of the document, or its default when the member is not written; its {@code format} and
 * {@code version} are left out, as in the in-game editor.
 * </p>
 */
final class TabContents
{
    /** The name of the inspector of a document. */
    static final String INSPECTOR = "inspector";
    /** The name of a file shown as text. */
    static final String TEXT = "text";
    /** The text of a parameter not written and without default. */
    static final String ABSENT = "(absent)";
    /** The prefix of the default of a parameter not written. */
    static final String DEFAULT = "(default) ";
    /** The member of the format, left out. */
    private static final String FORMAT = "format";
    /** The member of the version, left out. */
    private static final String VERSION = "version";
    /** The gap between the labels, in pixels. */
    private static final int GAP = 4;

    /**
     * Creates the inspector of a document, at its current revision.
     *
     * @param document The document.
     * @return The inspector.
     */
    static JComponent createInspector(EditDocument document)
    {
        final JPanel rows = new JPanel(new GridLayout(0, 2, GAP * 2, GAP));
        final Schema schema = document.getSchema();
        if (schema != null)
        {
            addRows(rows, schema, document.getRoot());
        }
        final JPanel top = new JPanel(new BorderLayout(GAP, GAP));
        top.add(new JLabel(document.getFormat() + ", version " + document.getVersion()), BorderLayout.NORTH);
        top.add(rows, BorderLayout.CENTER);
        final JPanel panel = new JPanel(new BorderLayout());
        panel.add(top, BorderLayout.NORTH);
        final JScrollPane scroll = new JScrollPane(panel);
        scroll.setName(INSPECTOR);
        return scroll;
    }

    /**
     * Adds the labels of the parameters of a schema, but its format and version.
     *
     * @param rows The panel of the rows.
     * @param schema The schema.
     * @param root The root of the document.
     */
    private static void addRows(JPanel rows, Schema schema, JsonObject root)
    {
        for (int i = 0; i < schema.getCount(); i++)
        {
            final Parameter<?> parameter = schema.get(i);
            final String name = parameter.getName();
            if (!FORMAT.equals(name) && !VERSION.equals(name))
            {
                final JLabel label = new JLabel(name);
                label.setToolTipText(parameter.getDescription());
                rows.add(label);
                rows.add(new JLabel(getValue(root, parameter)));
            }
        }
    }

    /**
     * Creates the view of a file shown read-only as text, its caret at the start of a line.
     *
     * @param text The content of the file.
     * @param line The line, from {@code 1}; the first line when outside the text.
     * @return The view.
     */
    static JComponent createText(String text, int line)
    {
        final JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setName(TEXT);
        try
        {
            area.setCaretPosition(area.getLineStartOffset(Math.clamp(line - 1L, 0, area.getLineCount() - 1)));
        }
        catch (final BadLocationException exception)
        {
            throw new IllegalStateException(exception);
        }
        return new JScrollPane(area);
    }

    /**
     * Returns the text of the value of a parameter in a document.
     *
     * @param root The root of the document.
     * @param parameter The parameter.
     * @return The value written, else its default marked as such, else {@link #ABSENT}.
     */
    static String getValue(JsonObject root, Parameter<?> parameter)
    {
        final JsonValue value = root.get(parameter.getName());
        final String text;
        if (value != null)
        {
            text = getText(value);
        }
        else if (parameter.getDefault() != null)
        {
            text = DEFAULT + parameter.getDefault();
        }
        else
        {
            text = ABSENT;
        }
        return text;
    }

    /**
     * Returns the text of a value.
     *
     * @param value The value.
     * @return The text of a string, a number or a boolean; a short form of an object or an array.
     */
    static String getText(JsonValue value)
    {
        return switch (value.getKind())
        {
            case STRING -> value.asString();
            case LONG -> Long.toString(value.asLong());
            case DOUBLE -> Double.toString(value.asDouble());
            case BOOLEAN -> Boolean.toString(value.asBoolean());
            case OBJECT -> "{" + value.asObject().size() + " members}";
            case ARRAY -> "[" + value.asArray().size() + " elements]";
            default -> "null";
        };
    }

    /**
     * Private constructor.
     */
    private TabContents()
    {
        throw new UnsupportedOperationException();
    }
}
