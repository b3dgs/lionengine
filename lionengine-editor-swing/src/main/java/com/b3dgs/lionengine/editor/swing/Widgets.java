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

import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.FlatClientProperties;

/**
 * The small components of the editor (desktop-editor.md, "Icons", ADR-0630): the buttons that show an icon alone, each
 * with a tool tip and an accessible name, and the search fields.
 */
final class Widgets
{
    /**
     * Creates a button that shows an icon alone.
     *
     * @param name The name of the component.
     * @param icon The icon.
     * @param text What the button does: its tool tip and its accessible name.
     * @return The button.
     */
    static JButton button(String name, Icon icon, String text)
    {
        final JButton button = new JButton(icon);
        style(button, name, text);
        return button;
    }

    /**
     * Creates a button that shows an icon and a text.
     *
     * @param name The name of the component.
     * @param icon The icon.
     * @param text The text.
     * @param tip The tool tip.
     * @return The button.
     */
    static JButton action(String name, Icon icon, String text, String tip)
    {
        final JButton button = button(name, icon, tip);
        button.setText(text);
        button.getAccessibleContext().setAccessibleName(text);
        return button;
    }

    /**
     * Creates a toggle that shows an icon alone.
     *
     * @param name The name of the component.
     * @param icon The icon.
     * @param text What the toggle shows or selects: its tool tip and its accessible name.
     * @param selected {@code true} if on at first.
     * @return The toggle.
     */
    static JToggleButton toggle(String name, Icon icon, String text, boolean selected)
    {
        final JToggleButton toggle = new JToggleButton(icon, selected);
        style(toggle, name, text);
        return toggle;
    }

    /**
     * Sets what a button that shows an icon alone does.
     *
     * @param button The button.
     * @param text Its tool tip and its accessible name.
     */
    static void describe(AbstractButton button, String text)
    {
        button.setToolTipText(text);
        button.getAccessibleContext().setAccessibleName(text);
    }

    /**
     * Creates a search field: a magnifying glass, a hint while it is empty, a button that empties it.
     *
     * @param name The name of the component.
     * @param hint The hint, its accessible name too.
     * @return The field.
     */
    static JTextField search(String name, String hint)
    {
        final JTextField field = new JTextField();
        field.setName(name);
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, hint);
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, EditorIcon.SEARCH);
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, Boolean.TRUE);
        field.getAccessibleContext().setAccessibleName(hint);
        return field;
    }

    /**
     * Runs a task after each change of the text of a field.
     *
     * @param field The field.
     * @param task The task.
     */
    static void onText(JTextField field, Runnable task)
    {
        field.getDocument().addDocumentListener(new TextListener(task));
    }

    /**
     * Runs a task when a key is pressed in a component that has the focus.
     *
     * @param component The component.
     * @param code The code of the key.
     * @param task The task.
     */
    static void onKey(JComponent component, int code, Runnable task)
    {
        final KeyStroke stroke = KeyStroke.getKeyStroke(code, 0);
        component.getInputMap().put(stroke, stroke);
        component.getActionMap().put(stroke, new SwingAction(task));
    }

    /**
     * Gives a button the look of the button of a tool bar.
     *
     * @param button The button.
     * @param name The name of the component.
     * @param text Its tool tip and its accessible name.
     */
    private static void style(AbstractButton button, String name, String text)
    {
        button.setName(name);
        button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        describe(button, text);
    }

    /**
     * Private constructor.
     */
    private Widgets()
    {
        throw new UnsupportedOperationException();
    }
}
