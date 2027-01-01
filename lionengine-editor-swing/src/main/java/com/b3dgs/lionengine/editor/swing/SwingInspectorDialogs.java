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

import java.awt.Color;
import java.awt.Component;
import java.util.List;
import java.util.function.Function;

import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JOptionPane;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;

/**
 * The questions of the inspector components shown with the dialogs of Swing, modal over the inspector.
 */
final class SwingInspectorDialogs implements InspectorDialogs
{
    /** The title of the dialogs. */
    private static final String TITLE = "Inspector";
    /** The most values shown without a search field. */
    private static final int SHORT = 12;

    /**
     * Tells whether a value of a parameter is typed as a text, not as JSON.
     *
     * @param parameter The parameter.
     * @return {@code true} for a text, a resource key, a registry id, a choice or a color.
     */
    static boolean isText(Parameter<?> parameter)
    {
        return switch (parameter.getType())
        {
            case TEXT, RESOURCE_KEY, REGISTRY_ID, CHOICE, COLOR -> true;
            default -> false;
        };
    }

    /** Creates the dialogs of the inspectors of the window, over each inspector. */
    static final Function<JComponent, InspectorDialogs> FACTORY = SwingInspectorDialogs::new;

    /** The component the dialogs are shown over. */
    private final Component parent;

    /**
     * Creates the dialogs of an inspector.
     *
     * @param parent The component the dialogs are shown over (never {@code null}).
     */
    SwingInspectorDialogs(Component parent)
    {
        super();
        this.parent = parent;
    }

    @Override
    public JsonValue ask(String pointer, Parameter<?> parameter)
    {
        final boolean text = isText(parameter);
        final String question = "Value of " + pointer + (text ? "" : " (JSON)") + ": " + parameter.getDescription();
        final String typed = JOptionPane.showInputDialog(parent, question, TITLE, JOptionPane.QUESTION_MESSAGE);
        JsonValue value = null;
        if (typed != null)
        {
            try
            {
                value = text ? ValueText.string(typed) : ValueText.read(typed);
            }
            catch (final DefinitionException exception)
            {
                showError(exception);
            }
        }
        return value;
    }

    /**
     * Shows an error.
     *
     * @param error The error.
     */
    private void showError(Exception error)
    {
        JOptionPane.showMessageDialog(parent, error.getMessage(), TITLE, JOptionPane.ERROR_MESSAGE);
    }

    @Override
    public String choose(String title, List<String> values)
    {
        if (values.size() > SHORT)
        {
            return ListChoice.ask(parent, title, values);
        }
        final Object chosen = JOptionPane.showInputDialog(parent,
                                                          title,
                                                          TITLE,
                                                          JOptionPane.QUESTION_MESSAGE,
                                                          null,
                                                          values.toArray(),
                                                          values.get(0));
        return chosen == null ? null : chosen.toString();
    }

    @Override
    public String askText(String title, String text)
    {
        final Object typed = JOptionPane.showInputDialog(parent,
                                                         title,
                                                         TITLE,
                                                         JOptionPane.QUESTION_MESSAGE,
                                                         null,
                                                         null,
                                                         text);
        return typed == null ? null : typed.toString();
    }

    @Override
    public Integer chooseColor(int argb, boolean alpha)
    {
        final Color chosen = JColorChooser.showDialog(parent, TITLE, new Color(argb, alpha), alpha);
        return chosen == null ? null : Integer.valueOf(chosen.getRGB());
    }
}
