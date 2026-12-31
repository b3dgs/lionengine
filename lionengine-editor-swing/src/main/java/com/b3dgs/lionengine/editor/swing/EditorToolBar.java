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

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.AbstractButton;
import javax.swing.Box;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;

/**
 * The tool bar of the window (desktop-editor.md, "The window", ADR-0630): the usual items of the menus as icons, each
 * enabled as its item is and doing what it does, its tool tip the text of the item and its key.
 */
final class EditorToolBar
{
    /** The prefix of the name of a button, followed by the name of its item. */
    static final String BUTTON = "bar.";
    /** The items shown, a {@code null} for each separator. */
    private static final String[] ITEMS =
    {
        EditorMenus.OPEN, EditorMenus.SAVE, EditorMenus.SAVE_ALL, null, EditorMenus.UNDO, EditorMenus.REDO, null,
        EditorMenus.QUICK_OPEN, EditorMenus.STAGE_MAP, null, EditorMenus.PLAY_FROM, EditorMenus.ATTACH
    };

    /**
     * Returns the text of a key.
     *
     * @param key The key.
     * @return The key, such as {@code Ctrl+Shift+S}.
     */
    static String getText(KeyStroke key)
    {
        final String modifiers = InputEvent.getModifiersExText(key.getModifiers());
        final String code = KeyEvent.getKeyText(key.getKeyCode());
        return modifiers.isEmpty() ? code : modifiers + "+" + code;
    }

    /** The menus. */
    private final EditorMenus menus;
    /** The buttons, by name of item. */
    private final Map<String, JButton> buttons = new LinkedHashMap<>();
    /** The bar. */
    private final JToolBar bar = new JToolBar();

    /**
     * Creates the bar.
     *
     * @param menus The menus.
     */
    EditorToolBar(EditorMenus menus)
    {
        super();
        this.menus = menus;
        bar.setFloatable(false);
        for (final String item : ITEMS)
        {
            if (item == null)
            {
                bar.addSeparator();
            }
            else
            {
                add(item);
            }
        }
        bar.add(Box.createHorizontalGlue());
        add(EditorMenus.THEME);
        update();
    }

    /**
     * Enables the buttons as their items are.
     */
    void update()
    {
        for (final Map.Entry<String, JButton> button : buttons.entrySet())
        {
            button.getValue().setEnabled(menus.getItem(button.getKey()).isEnabled());
        }
    }

    /**
     * Returns the button of an item.
     *
     * @param item The name of the item.
     * @return The button.
     */
    JButton getButton(String item)
    {
        return buttons.get(item);
    }

    /**
     * Returns the component.
     *
     * @return The bar.
     */
    JComponent getComponent()
    {
        return bar;
    }

    /**
     * Adds the button of an item.
     *
     * @param name The name of the item.
     */
    private void add(String name)
    {
        final AbstractButton item = menus.getItem(name);
        final KeyStroke key = menus.getKey(name);
        final String text = item.getText().replace("...", "") + (key == null ? "" : " (" + getText(key) + ")");
        final Icon icon = item.getIcon();
        final JButton button = Widgets.button(BUTTON + name, icon, text);
        button.addActionListener(event -> item.doClick(0));
        buttons.put(name, button);
        bar.add(button);
    }
}
