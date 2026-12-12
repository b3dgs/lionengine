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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.inspector.RowKind;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The list of the traits of the object tab (object-editors.md "Traits", decision 13, ADR-0375): the trait ids of the
 * file in their order, {@code Add} and {@code Remove} below them, and the refusal of the last one. {@code Add} asks a
 * trait id among those of the registry the file does not name ({@link InspectorRow#getKeyChoices()}) and posts one
 * group adding the entry with the values the inspector model builds (its required members, a question where no value
 * can be built); {@code Remove} posts the {@code remove} of the entry of the selected trait. Each is one group of the
 * {@link InspectorModel} of the document, applied through the workspace, so the reader of the format checks it and one
 * undo takes it back; a group the document refuses changes nothing and its message is shown below the list. No
 * reordering. Thread: the Swing event thread.
 */
final class TraitList
{
    /** The name of the list. */
    static final String NAME_TRAITS = "traits";
    /** The name of the add button. */
    static final String NAME_ADD = "addTrait";
    /** The name of the remove button. */
    static final String NAME_REMOVE = "removeTrait";
    /** The name of the label of the refusal. */
    static final String NAME_REFUSAL = "traitRefusal";
    /** The question of the trait id to add. */
    static final String ASK_TRAIT = "Trait to add";
    /** The text before the message of a group the document refused. */
    static final String NOT_APPLIED = SheetTab.NOT_APPLIED;

    /** The model of the document, which posts the groups. */
    private final InspectorModel model;
    /** The questions: the trait id, the values no value can be built for. */
    private final InspectorDialogs dialogs;
    /** The trait ids. */
    private final DefaultListModel<String> ids = new DefaultListModel<>();
    /** The list. */
    private final JList<String> list = new JList<>(ids);
    /** The add button. */
    private final JButton addButton = ViewControls.button(NAME_ADD, "Add");
    /** The remove button. */
    private final JButton removeButton = ViewControls.button(NAME_REMOVE, "Remove");
    /** The label of the refusal. */
    private final JLabel refusal = new JLabel();
    /** The component: the list, its buttons and the refusal. */
    private final JPanel panel = new JPanel(new BorderLayout());

    /**
     * Creates the list of the traits of a document; {@link #bind()} binds its buttons.
     *
     * @param model The model of the object document (never {@code null}).
     * @param dialogs The questions (never {@code null}).
     */
    TraitList(InspectorModel model, InspectorDialogs dialogs)
    {
        super();
        this.model = model;
        this.dialogs = dialogs;
        list.setName(NAME_TRAITS);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        addButton.setToolTipText("Add a trait the file does not name");
        removeButton.setToolTipText("Remove the selected trait");
        refusal.setName(NAME_REFUSAL);
        refusal.setVisible(false);
        final JPanel buttons = new JPanel(new GridLayout(1, 2));
        buttons.add(addButton);
        buttons.add(removeButton);
        final JPanel south = new JPanel(new BorderLayout());
        south.add(buttons, BorderLayout.NORTH);
        south.add(refusal, BorderLayout.SOUTH);
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        panel.add(south, BorderLayout.SOUTH);
        show();
    }

    /**
     * Binds the buttons and the selection.
     *
     * @return The list.
     */
    TraitList bind()
    {
        addButton.addActionListener(event -> add());
        removeButton.addActionListener(event -> remove(list.getSelectedValue()));
        list.addListSelectionListener(event -> removeButton.setEnabled(list.getSelectedValue() != null));
        return this;
    }

    /**
     * Asks a trait id the file does not name, then posts the group adding its entry.
     *
     * @return {@code true} if a group was applied, {@code false} if cancelled, none is left or the document refused
     *         it (the refusal shown).
     */
    boolean add()
    {
        final InspectorRow traits = getTraits();
        final List<String> offered = traits == null ? List.of() : traits.getKeyChoices();
        final String id = offered.isEmpty() ? null : dialogs.choose(ASK_TRAIT, offered);
        boolean applied = false;
        if (id != null)
        {
            applied = post(id, () -> model.put(traits, id, dialogs));
        }
        return applied;
    }

    /**
     * Posts the group removing a trait of the file.
     *
     * @param id The trait id, {@code null} for none.
     * @return {@code true} if a group was applied, {@code false} if the file does not name it or the document refused
     *         it (the refusal shown).
     */
    boolean remove(String id)
    {
        final InspectorRow entry = getEntry(id);
        boolean applied = false;
        if (entry != null)
        {
            applied = post(id, () -> model.remove(entry));
        }
        return applied;
    }

    /**
     * Shows the traits of the document as it is now, the selected one kept when the file still names it, and hides the
     * refusal.
     */
    void show()
    {
        model.refresh();
        final InspectorRow traits = getTraits();
        final List<String> shown = new ArrayList<>();
        if (traits != null)
        {
            for (final InspectorRow entry : traits.getRows())
            {
                shown.add(entry.getKey());
            }
        }
        final String selected = list.getSelectedValue();
        if (!shown.equals(Collections.list(ids.elements())))
        {
            ids.clear();
            ids.addAll(shown);
            list.setSelectedValue(selected, true);
        }
        addButton.setEnabled(traits != null && !traits.getKeyChoices().isEmpty());
        removeButton.setEnabled(list.getSelectedValue() != null);
        showRefusal(null);
    }

    /**
     * Returns the list.
     *
     * @return The list of the trait ids.
     */
    JList<String> getList()
    {
        return list;
    }

    /**
     * Returns the label of the refusal.
     *
     * @return The label, shown while the last group posted is refused.
     */
    JLabel getRefusal()
    {
        return refusal;
    }

    /**
     * Returns the component of the list.
     *
     * @return The list, its buttons and the refusal.
     */
    JComponent getComponent()
    {
        return panel;
    }

    /**
     * Posts a group of the model; a refusal is shown below the list.
     *
     * @param id The trait id of the group.
     * @param edit The edit, returning the group recorded, {@code null} if a question was cancelled.
     * @return {@code true} if the document took it.
     */
    private boolean post(String id, Supplier<OperationGroup> edit)
    {
        boolean applied = false;
        try
        {
            applied = edit.get() != null;
            show();
            list.setSelectedValue(id, true);
        }
        catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            refuse(exception);
        }
        return applied;
    }

    /**
     * Returns the row of the traits of the document.
     *
     * @return The map of the traits, {@code null} if the schema has none.
     */
    private InspectorRow getTraits()
    {
        InspectorRow traits = null;
        for (final InspectorRow row : model.getRows())
        {
            if (row.getKind() == RowKind.MAP && ObjectDefinition.TRAITS.equals(row.getName()))
            {
                traits = row;
            }
        }
        return traits;
    }

    /**
     * Returns the row of the entry of a trait.
     *
     * @param id The trait id, {@code null} for none.
     * @return The entry, {@code null} if the file does not name it.
     */
    private InspectorRow getEntry(String id)
    {
        final InspectorRow traits = getTraits();
        InspectorRow found = null;
        if (traits != null && id != null)
        {
            for (final InspectorRow entry : traits.getRows())
            {
                if (id.equals(entry.getKey()))
                {
                    found = entry;
                }
            }
        }
        return found;
    }

    /**
     * Shows below the list the refusal of a group, until the next one or the next reload.
     *
     * @param refused The refusal of the document.
     */
    private void refuse(RuntimeException refused)
    {
        showRefusal(NOT_APPLIED + refused.getMessage());
    }

    /**
     * Shows a refusal below the list, or hides it.
     *
     * @param message The message, {@code null} to hide the label.
     */
    private void showRefusal(String message)
    {
        refusal.setText(message == null ? "" : message);
        refusal.setVisible(message != null);
    }
}
