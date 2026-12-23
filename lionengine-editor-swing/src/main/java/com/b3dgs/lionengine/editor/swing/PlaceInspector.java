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

import java.awt.GridLayout;
import java.io.File;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.editor.view.level.LevelLinks;
import com.b3dgs.lionengine.editor.view.level.PlaceChanges;
import com.b3dgs.lionengine.editor.view.level.PlaceItem;
import com.b3dgs.lionengine.editor.view.level.PlaceTools;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.Transition;

/**
 * The inspector of the entry, the checkpoint or the exit selected in the level tab (REQ-EDIT-015, ADR-0436): its name;
 * the order of a checkpoint; the target level of an exit, among the level files of the project, its entry, among the
 * entries of the target read from its file, and its transition. A field committed is one group of the level document;
 * a refused one (an entry name or a checkpoint order already used, a name not valid) shows its refusal at the field,
 * changing nothing. Thread: the Swing event thread.
 */
final class PlaceInspector
{
    /** The name of the field of the name. */
    static final String NAME_NAME = "placeName";
    /** The name of the field of the order. */
    static final String NAME_ORDER = "placeOrder";
    /** The name of the choice of the target level. */
    static final String NAME_LEVEL = "placeLevel";
    /** The name of the choice of the entry. */
    static final String NAME_ENTRY = "placeEntry";
    /** The name of the choice of the transition. */
    static final String NAME_TRANSITION = "placeTransition";
    /** The name of the label of the refusal. */
    static final String NAME_REFUSAL = "placeRefusal";
    /** The text of a refusal, followed by its field and its message. */
    static final String REFUSED = "Refused ";
    /** The field of the order in a refusal. */
    static final String FIELD_ORDER = "order";
    /** The separator of the field and the message of a refusal. */
    private static final String SEPARATOR = ": ";
    /** The field of the name in a refusal. */
    private static final String FIELD_NAME = "name";
    /** The field of the level in a refusal. */
    private static final String FIELD_LEVEL = "level";
    /** The field of the entry in a refusal. */
    private static final String FIELD_ENTRY = "entry";
    /** The field of the transition in a refusal. */
    private static final String FIELD_TRANSITION = "transition";
    /** The columns of the layout. */
    private static final int COLUMNS = 2;

    /**
     * Creates the inspector of the places of a level file, its fields bound: an exit leads to the levels of the project
     * and to their entries ({@link LevelLinks}).
     *
     * @param apply Applies an edit, returning the message of its refusal or {@code null}.
     * @param workspace The workspace.
     * @param file The level file.
     * @return The inspector.
     */
    static PlaceInspector create(Function<LevelEdit, String> apply, Workspace workspace, File file)
    {
        final LevelLinks links = new LevelLinks(workspace, file);
        return new PlaceInspector(apply, links::getLevels, links::getEntries).bind();
    }

    /** Applies an edit, returning its refusal. */
    private final Function<LevelEdit, String> apply;
    /** The keys of the level files of the project. */
    private final Supplier<List<String>> levels;
    /** The entries of a level file, by its key. */
    private final Function<String, List<String>> entries;
    /** The panel. */
    private final JPanel panel = new JPanel(new GridLayout(0, COLUMNS));
    /** The kind shown. */
    private final JLabel kind = new JLabel();
    /** The name. */
    private final JTextField name = new JTextField();
    /** The order of a checkpoint. */
    private final JTextField order = new JTextField();
    /** The target level of an exit. */
    private final JComboBox<String> level = new JComboBox<>();
    /** The entry of an exit. */
    private final JComboBox<String> entry = new JComboBox<>();
    /** The transition of an exit. */
    private final JComboBox<Transition> transition = new JComboBox<>(Transition.values());
    /** The refusal of the last field committed. */
    private final JLabel refusal = new JLabel();
    /** The place shown, {@code null} for none. */
    private PlaceItem item;
    /** The level shown. */
    private Level shown;
    /** {@code true} while the fields are filled. */
    private boolean filling;

    /**
     * Creates the inspector.
     *
     * @param apply Applies an edit, returning the message of its refusal or {@code null}.
     * @param levels The keys of the level files of the project.
     * @param entries The names of the entries of a level file, by its key; empty if it cannot be read.
     */
    private PlaceInspector(Function<LevelEdit, String> apply,
                           Supplier<List<String>> levels,
                           Function<String, List<String>> entries)
    {
        super();

        this.apply = apply;
        this.levels = levels;
        this.entries = entries;
        name.setName(NAME_NAME);
        order.setName(NAME_ORDER);
        level.setName(NAME_LEVEL);
        entry.setName(NAME_ENTRY);
        transition.setName(NAME_TRANSITION);
        refusal.setName(NAME_REFUSAL);
        panel.setName("place");
    }

    /**
     * Binds the commits of the fields.
     *
     * @return The inspector.
     */
    private PlaceInspector bind()
    {
        name.addActionListener(event -> commitName());
        order.addActionListener(event -> commitOrder());
        level.addActionListener(event -> commitLevel());
        entry.addActionListener(event -> commitEntry());
        transition.addActionListener(event -> commitTransition());
        return this;
    }

    /**
     * Shows a place of a level.
     *
     * @param place The place, {@code null} for none.
     * @param current The level shown, may be {@code null}.
     * @return {@code true} if a place is shown.
     */
    boolean show(PlaceItem place, Level current)
    {
        item = place != null && place.exists(current) ? place : null;
        shown = current;
        panel.removeAll();
        refusal.setText("");
        if (item != null)
        {
            filling = true;
            fill();
            filling = false;
        }
        panel.revalidate();
        return item != null;
    }

    /**
     * Returns the component of the inspector.
     *
     * @return The panel.
     */
    JComponent getComponent()
    {
        return panel;
    }

    /**
     * Returns the label of the refusal.
     *
     * @return The label.
     */
    JLabel getRefusal()
    {
        return refusal;
    }

    /**
     * Returns the field of the name.
     *
     * @return The field.
     */
    JTextField getNameField()
    {
        return name;
    }

    /**
     * Returns the field of the order.
     *
     * @return The field.
     */
    JTextField getOrderField()
    {
        return order;
    }

    /**
     * Returns the choice of the target level.
     *
     * @return The choice.
     */
    JComboBox<String> getLevelChoice()
    {
        return level;
    }

    /**
     * Returns the choice of the entry.
     *
     * @return The choice.
     */
    JComboBox<String> getEntryChoice()
    {
        return entry;
    }

    /**
     * Returns the choice of the transition.
     *
     * @return The choice.
     */
    JComboBox<Transition> getTransitionChoice()
    {
        return transition;
    }

    /**
     * Fills the fields of the place shown.
     */
    private void fill()
    {
        add(new JLabel("Kind"), kind);
        add(new JLabel(PlaceTools.PLACE_NAME), name);
        add(new JLabel(""), refusal);
        final LevelCheckpoint checkpoint = item.getCheckpoint(shown);
        final LevelExit exit = item.getExit(shown);
        kind.setText(item.kind().toString());
        if (checkpoint != null)
        {
            name.setText(checkpoint.name());
            order.setText(Integer.toString(checkpoint.order()));
            add(new JLabel("Order"), order);
        }
        else if (exit != null)
        {
            name.setText(exit.name());
            fillExit(exit);
        }
        else
        {
            name.setText(item.getEntry(shown).name());
        }
    }

    /**
     * Fills the fields of an exit.
     *
     * @param exit The exit.
     */
    private void fillExit(LevelExit exit)
    {
        level.removeAllItems();
        final List<String> keys = levels.get();
        for (int i = 0; i < keys.size(); i++)
        {
            level.addItem(keys.get(i));
        }
        if (!keys.contains(exit.level().path()))
        {
            level.addItem(exit.level().path());
        }
        level.setSelectedItem(exit.level().path());
        fillEntries(exit.level().path(), exit.entry());
        transition.setSelectedItem(exit.transition());
        add(new JLabel("Level"), level);
        add(new JLabel("Entry"), entry);
        add(new JLabel("Transition"), transition);
    }

    /**
     * Fills the entries of a target.
     *
     * @param key The key of the target level.
     * @param selected The entry selected.
     */
    private void fillEntries(String key, String selected)
    {
        entry.removeAllItems();
        final List<String> names = entries.apply(key);
        for (int i = 0; i < names.size(); i++)
        {
            entry.addItem(names.get(i));
        }
        if (!names.contains(selected))
        {
            entry.addItem(selected);
        }
        entry.setSelectedItem(selected);
    }

    /**
     * Adds a row.
     *
     * @param label The label.
     * @param field The field.
     */
    private void add(JComponent label, JComponent field)
    {
        panel.add(label);
        panel.add(field);
    }

    /**
     * Commits the name.
     */
    private void commitName()
    {
        final String text = name.getText().strip();
        final LevelEntry entryShown = item == null ? null : item.getEntry(shown);
        final LevelCheckpoint checkpoint = item == null ? null : item.getCheckpoint(shown);
        final LevelExit exit = item == null ? null : item.getExit(shown);
        if (entryShown != null)
        {
            commit(FIELD_NAME, () -> PlaceChanges.rename(entryShown, text));
        }
        else if (checkpoint != null)
        {
            commit(FIELD_NAME, () -> PlaceChanges.change(checkpoint, text, checkpoint.order()));
        }
        else if (exit != null)
        {
            commit(FIELD_NAME,
                   () -> PlaceChanges.change(exit, text, exit.level().path(), exit.entry(), exit.transition()));
        }
    }

    /**
     * Commits the order of a checkpoint.
     */
    private void commitOrder()
    {
        final LevelCheckpoint checkpoint = item == null ? null : item.getCheckpoint(shown);
        if (checkpoint != null)
        {
            commit(FIELD_ORDER,
                   () -> PlaceChanges.change(checkpoint, checkpoint.name(), Integer.parseInt(order.getText().strip())));
        }
    }

    /**
     * Commits the target level of an exit, its entry kept when the target has it, else its first entry.
     */
    private void commitLevel()
    {
        final LevelExit exit = item == null ? null : item.getExit(shown);
        final String key = (String) level.getSelectedItem();
        if (!filling && exit != null && key != null && !key.equals(exit.level().path()))
        {
            final List<String> names = entries.apply(key);
            final String kept = names.contains(exit.entry()) || names.isEmpty() ? exit.entry() : names.get(0);
            commit(FIELD_LEVEL, () -> PlaceChanges.change(exit, exit.name(), key, kept, exit.transition()));
        }
    }

    /**
     * Commits the entry of an exit.
     */
    private void commitEntry()
    {
        final LevelExit exit = item == null ? null : item.getExit(shown);
        final String target = (String) entry.getSelectedItem();
        if (!filling && exit != null && target != null && !target.equals(exit.entry()))
        {
            commit(FIELD_ENTRY,
                   () -> PlaceChanges.change(exit, exit.name(), exit.level().path(), target, exit.transition()));
        }
    }

    /**
     * Commits the transition of an exit.
     */
    private void commitTransition()
    {
        final LevelExit exit = item == null ? null : item.getExit(shown);
        final Transition chosen = (Transition) transition.getSelectedItem();
        if (!filling && exit != null && chosen != null && chosen != exit.transition())
        {
            commit(FIELD_TRANSITION,
                   () -> PlaceChanges.change(exit, exit.name(), exit.level().path(), exit.entry(), chosen));
        }
    }

    /**
     * Applies the change of the place shown, or shows its refusal at its field.
     *
     * @param field The name of the field.
     * @param changed Creates the changed place; may throw {@link IllegalArgumentException} for a value not valid.
     */
    private void commit(String field, Supplier<Object> changed)
    {
        final PlaceItem place = item;
        String refused;
        try
        {
            final Object value = changed.get();
            refused = apply.apply(edits -> set(edits, place, value));
        }
        catch (final IllegalArgumentException exception)
        {
            refused = Problem.describe(exception);
        }
        refusal.setText(refused == null || refused.isEmpty() ? "" : REFUSED + field + SEPARATOR + refused);
    }

    /**
     * Returns the group setting a place.
     *
     * @param edits The groups of the document.
     * @param place The place.
     * @param value The new place, of its kind.
     * @return The group.
     */
    private static OperationGroup set(LevelEdits edits, PlaceItem place, Object value)
    {
        return switch (value)
        {
            case LevelEntry changed -> edits.setEntry(place.layer(), place.index(), changed);
            case LevelCheckpoint changed -> edits.setCheckpoint(place.layer(), place.index(), changed);
            default -> edits.setExit(place.layer(), place.index(), (LevelExit) value);
        };
    }
}
