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

import java.awt.Component;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

/**
 * Chooses a value in a long list (desktop-editor.md, "Widgets by kind"): a search field over the values that hold every
 * word typed, the first one selected; the arrows move the selection, Enter or a double click takes it, Escape leaves.
 */
final class ListChoice
{
    /** The name of the field. */
    static final String NAME_FIELD = "choiceSearch";
    /** The name of the list. */
    static final String NAME_LIST = "choiceValues";
    /** The width of the window, in pixels at scale 1. */
    private static final int WIDTH = 560;
    /** The height of the window, in pixels at scale 1. */
    private static final int HEIGHT = 420;
    /** The number of clicks that take a value. */
    private static final int CLICKS = 2;

    /**
     * Asks a value over a component.
     *
     * @param parent The component.
     * @param title The title of the window.
     * @param values The values.
     * @return The value chosen, {@code null} if cancelled.
     */
    static String ask(Component parent, String title, List<String> values)
    {
        final JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), title);
        dialog.setModal(true);
        final ListChoice choice = new ListChoice(values, dialog::dispose);
        dialog.add(choice.getComponent());
        dialog.setSize(UIScale.scale(WIDTH), UIScale.scale(HEIGHT));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
        return choice.getChosen();
    }

    /** The values. */
    private final List<String> values;
    /** Leaves the choice. */
    private final Runnable leave;
    /** The words. */
    private final SearchWords words = new SearchWords();
    /** The field. */
    private final JTextField field = Widgets.search(NAME_FIELD, "Words of the value");
    /** The values listed. */
    private final DefaultListModel<String> model = new DefaultListModel<>();
    /** The list. */
    private final JList<String> list = new JList<>(model);
    /** The panel. */
    private final JPanel panel = Panes.stack(field, Panes.scroll(list), null);
    /** The value chosen, {@code null} for none. */
    private String chosen;

    /**
     * Creates the choice.
     *
     * @param values The values.
     * @param leave Leaves the choice.
     */
    ListChoice(List<String> values, Runnable leave)
    {
        super();
        this.values = List.copyOf(values);
        this.leave = leave;
        list.setName(NAME_LIST);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFocusable(false);
        Widgets.onText(field, this::update);
        Widgets.onKey(field, KeyEvent.VK_DOWN, () -> move(1));
        Widgets.onKey(field, KeyEvent.VK_UP, () -> move(-1));
        Widgets.onKey(field, KeyEvent.VK_ENTER, this::choose);
        Widgets.onKey(field, KeyEvent.VK_ESCAPE, leave);
        list.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent event)
            {
                if (event.getClickCount() == CLICKS)
                {
                    choose();
                }
            }
        });
        update();
    }

    /**
     * Moves the selection.
     *
     * @param delta The number of values.
     */
    void move(int delta)
    {
        if (!model.isEmpty())
        {
            final int index = Math.clamp(list.getSelectedIndex() + (long) delta, 0, model.size() - 1);
            list.setSelectedIndex(index);
            list.ensureIndexIsVisible(index);
        }
    }

    /**
     * Takes the value selected and leaves, if any.
     */
    void choose()
    {
        if (list.getSelectedValue() != null)
        {
            chosen = list.getSelectedValue();
            leave.run();
        }
    }

    /**
     * Returns the value chosen.
     *
     * @return The value, {@code null} for none.
     */
    String getChosen()
    {
        return chosen;
    }

    /**
     * Returns the values listed.
     *
     * @return The list.
     */
    JList<String> getList()
    {
        return list;
    }

    /**
     * Returns the field.
     *
     * @return The field.
     */
    JTextField getField()
    {
        return field;
    }

    /**
     * Returns the component.
     *
     * @return The panel.
     */
    JComponent getComponent()
    {
        return panel;
    }

    /**
     * Lists the values that hold the words typed.
     */
    private void update()
    {
        words.setText(field.getText());
        model.clear();
        model.addAll(values.stream().filter(words::matches).toList());
        list.setSelectedIndex(0);
    }
}
