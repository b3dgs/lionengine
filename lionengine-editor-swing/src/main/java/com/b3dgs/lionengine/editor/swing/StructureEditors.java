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
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JPanel;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.inspector.RowKind;

/**
 * The components of the structures (decision 5): the fold of a group or a registered object, the add of a list or a
 * map, the range toggle of a range, and the actions of a row (reset of an optional member written; remove, move up
 * and down of an element of a list, disabled at the minimum count and the ends; remove and rename of an entry of a
 * map). Each structural edit is one group of the model.
 */
final class StructureEditors
{
    /** The suffix of the name of the fold button. */
    static final String FOLD = "#fold";
    /** The suffix of the name of the add button. */
    static final String ADD = "#add";
    /** The suffix of the name of the range toggle. */
    static final String RANGE = "#range";
    /** The suffix of the name of the reset button. */
    static final String RESET = "#reset";
    /** The suffix of the name of the remove button. */
    static final String REMOVE = "#remove";
    /** The suffix of the name of the move up button. */
    static final String UP = "#up";
    /** The suffix of the name of the move down button. */
    static final String DOWN = "#down";
    /** The suffix of the name of the rename button. */
    static final String RENAME = "#rename";
    /** The text of the remove button. */
    private static final String REMOVE_TEXT = "Remove";
    /** The question of the key of an entry. */
    private static final String KEY = "Key of the entry of ";

    /**
     * Creates the fold button of a group or a registered object.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The button.
     */
    static JComponent createFold(InspectorPanel panel, InspectorRow row)
    {
        final JButton fold = button(row, panel.isFolded(row) ? "Unfold" : "Fold", FOLD);
        fold.addActionListener(event -> panel.toggle(row));
        return fold;
    }

    /**
     * Creates the add button of a list or a map.
     *
     * @param panel The inspector.
     * @param row The row of kind {@link RowKind#LIST} or {@link RowKind#MAP}.
     * @return The button, disabled at the maximum count of a list.
     */
    static JComponent createAdd(InspectorPanel panel, InspectorRow row)
    {
        final JButton add = button(row, "Add", ADD);
        add.setEnabled(row.canAdd());
        if (row.getKind() == RowKind.LIST)
        {
            add.addActionListener(event -> panel.post(row, model -> model.add(row, panel.getDialogs())));
        }
        else
        {
            add.addActionListener(event -> put(panel, row));
        }
        return add;
    }

    /**
     * Creates the component of a range: one number and the range toggle when written as one number, the toggle only
     * when written as two (its items shown below).
     *
     * @param panel The inspector.
     * @param row The row of kind {@link RowKind#RANGE}.
     * @return The component.
     */
    static JComponent createRange(InspectorPanel panel, InspectorRow row)
    {
        final boolean split = isSplit(row);
        final JPanel component = new JPanel(new BorderLayout());
        if (!split)
        {
            component.add(NumberEditor.create(panel, row), BorderLayout.CENTER);
        }
        final JCheckBox toggle = new JCheckBox("range", split);
        toggle.setName(InspectorPanel.key(row) + RANGE);
        toggle.addActionListener(event -> panel.post(row, model -> model.setRange(row, toggle.isSelected())));
        component.add(toggle, BorderLayout.EAST);
        return component;
    }

    /**
     * Tells whether a range is shown as two numbers.
     *
     * @param row The row of a range.
     * @return {@code true} if written as an array, or not written with a default of two numbers.
     */
    static boolean isSplit(InspectorRow row)
    {
        final JsonValue value = row.getValue();
        return value == null ? row.getDefault() instanceof List : value.getKind() == JsonValue.Kind.ARRAY;
    }

    /**
     * Creates the actions of a row.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The panel of its buttons, empty if none.
     */
    static JComponent createActions(InspectorPanel panel, InspectorRow row)
    {
        final JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        if (row.canReset())
        {
            actions.add(action(panel, row, "Reset", RESET, model -> model.reset(row)));
        }
        final InspectorRow parent = row.getParent();
        final boolean written = parent != null && row.getValue() != null;
        if (written && parent.getKind() == RowKind.LIST && row.getIndex() >= 0)
        {
            final int index = row.getIndex();
            final JButton remove = action(panel, row, REMOVE_TEXT, REMOVE, model -> model.remove(row));
            remove.setEnabled(parent.canRemove());
            actions.add(remove);
            actions.add(action(panel, row, "Up", UP, model -> model.move(row, index - 1))).setEnabled(index > 0);
            final boolean last = index == parent.getRows().size() - 1;
            actions.add(action(panel, row, "Down", DOWN, model -> model.move(row, index + 1))).setEnabled(!last);
        }
        else if (written && parent.getKind() == RowKind.MAP && row.getKey() != null)
        {
            actions.add(action(panel, row, REMOVE_TEXT, REMOVE, model -> model.remove(row)));
            final JButton rename = button(row, "Rename", RENAME);
            rename.addActionListener(event -> renameEntry(panel, row));
            actions.add(rename);
        }
        return actions;
    }

    /**
     * Asks the key of a new entry of a map (among the keys offered not written, else typed), then adds it.
     *
     * @param panel The inspector.
     * @param map The row of the map.
     */
    static void put(InspectorPanel panel, InspectorRow map)
    {
        final Set<String> written = new HashSet<>();
        for (final InspectorRow entry : map.getRows())
        {
            written.add(entry.getKey());
        }
        final List<String> offered = new ArrayList<>();
        for (final String choice : map.getChoices())
        {
            if (!written.contains(choice))
            {
                offered.add(choice);
            }
        }
        final String key;
        if (offered.isEmpty())
        {
            key = panel.getDialogs().askText(KEY + map.getName(), "");
        }
        else
        {
            key = panel.getDialogs().choose(KEY + map.getName(), offered);
        }
        if (key != null)
        {
            panel.post(map, model -> model.put(map, key, panel.getDialogs()));
        }
    }

    /**
     * Asks the new key of an entry of a map, then renames it.
     *
     * @param panel The inspector.
     * @param entry The row of the entry.
     */
    static void renameEntry(InspectorPanel panel, InspectorRow entry)
    {
        final String key = panel.getDialogs().askText(KEY + entry.getParent().getName(), entry.getKey());
        if (key != null && !key.equals(entry.getKey()))
        {
            panel.post(entry, model -> model.rename(entry, key));
        }
    }

    /**
     * Creates the button of a structural edit.
     *
     * @param panel The inspector.
     * @param row The row.
     * @param text The text of the button.
     * @param suffix The suffix of its name.
     * @param edit The edit.
     * @return The button.
     */
    private static JButton action(InspectorPanel panel,
                                  InspectorRow row,
                                  String text,
                                  String suffix,
                                  Function<InspectorModel, OperationGroup> edit)
    {
        final JButton button = button(row, text, suffix);
        button.addActionListener(event -> panel.post(row, edit));
        return button;
    }

    /**
     * Creates a button of a row.
     *
     * @param row The row.
     * @param text The text of the button.
     * @param suffix The suffix of its name.
     * @return The button, named by the key of the row and the suffix.
     */
    private static JButton button(InspectorRow row, String text, String suffix)
    {
        final JButton button = new JButton(text);
        button.setName(InspectorPanel.key(row) + suffix);
        return button;
    }

    /**
     * Private constructor.
     */
    private StructureEditors()
    {
        throw new UnsupportedOperationException();
    }
}
