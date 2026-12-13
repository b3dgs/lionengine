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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.List;
import java.util.function.Predicate;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The inspector of the selected object of the level tab (level-format.md "The level tab", decision 22, ADR-0391), in
 * place of the inspector of the level while an object is selected: its definition (its file or its registry id) and
 * its name, its position in meters, and its values in rows built from the schema of its definition
 * ({@link ObjectValues}). A value typed and confirmed by Enter is written over the definition only when it changes
 * the text shown, one group ({@code LevelEdits.setValue}); the reset of a value written removes it, one group
 * ({@code LevelEdits.resetValue}), the object then taking the value of its definition again; a position typed moves
 * the object, one group. A group the document refuses is shown by the tab as {@value LevelTab#NOT_APPLIED}. Thread:
 * the Swing event thread.
 */
final class ObjectInspector
{
    /** The name of the inspector. */
    static final String NAME_OBJECT = "objectInspector";
    /** The name of the field of the horizontal position. */
    static final String NAME_X = "objectX";
    /** The name of the field of the vertical position. */
    static final String NAME_Y = "objectY";
    /** The suffix of the name of the button resetting the value of a path. */
    static final String NAME_RESET = "#reset";
    /** The text after the label of a value written over the definition. */
    static final String WRITTEN = " (written)";
    /** The error start of a position that is not a number. */
    static final String ERROR_POSITION = "Invalid position, number of meters expected: ";
    /** The text before the name of an object. */
    private static final String NAMED = ", name ";
    /** The row of the first value, below the definition and the position. */
    private static final int FIRST_VALUE = 3;

    /**
     * Returns a position typed.
     *
     * @param text The text.
     * @return The position, in meters.
     * @throws IllegalArgumentException If the text is not a number.
     */
    private static double parse(String text)
    {
        try
        {
            return Double.parseDouble(text.strip());
        }
        catch (final NumberFormatException exception)
        {
            throw new IllegalArgumentException(ERROR_POSITION + text, exception);
        }
    }

    /** The registry of the editor. */
    private final EditorRegistry registry;
    /** The resources of the level file. */
    private final Resources resources;
    /** Applies the group of a gesture, {@code true} if the document took it. */
    private final Predicate<LevelEdit> post;
    /** The rows. */
    private final JPanel rows = new JPanel(new GridBagLayout());
    /** The rows in a scroll pane. */
    private final JScrollPane scroll = new JScrollPane(rows);
    /** The object shown, {@code null} if none. */
    private LevelItem item;
    /** The values shown. */
    private List<ObjectValues.Row> values = List.of();

    /**
     * Creates the inspector, without object.
     *
     * @param registry The registry of the editor (never {@code null}).
     * @param resources The resources of the level file (never {@code null}).
     * @param post Applies the group of a gesture through the workspace, {@code true} if the document took it (never
     *            {@code null}).
     */
    ObjectInspector(EditorRegistry registry, Resources resources, Predicate<LevelEdit> post)
    {
        super();

        this.registry = registry;
        this.resources = resources;
        this.post = post;
        scroll.setName(NAME_OBJECT);
    }

    /**
     * Shows an object of the level shown.
     *
     * @param shown The selected item, {@code null} or a shape for none.
     * @param level The level shown, {@code null} if none.
     * @return {@code true} if an object is shown.
     */
    boolean show(LevelItem shown, Level level)
    {
        rows.removeAll();
        final LevelObject object = shown == null ? null : shown.getObject(level);
        item = object == null ? null : shown;
        values = List.of();
        if (object != null)
        {
            final String name = object.name() == null ? "" : NAMED + object.name();
            final String definition = object.file() == null ? object.id() : object.file().path();
            add(new JLabel(definition + name), 0, 0);
            addField(NAME_X, "x (m)", Double.toString(object.x()), 1).addActionListener(event -> move());
            addField(NAME_Y, "y (m)", Double.toString(object.y()), 2).addActionListener(event -> move());
            showValues(object);
        }
        rows.revalidate();
        rows.repaint();
        return item != null;
    }

    /**
     * Writes a value of the object shown over its definition, when it changes the text shown.
     *
     * @param path The path of the value in the values of the object.
     * @param text The text typed.
     * @return {@code true} if the document took the group.
     */
    boolean setValue(String path, String text)
    {
        final LevelItem shown = item;
        final ObjectValues.Row row = find(path);
        return shown != null
               && row != null
               && !row.getText().equals(text)
               && post.test(edits -> edits.setValue(shown.layer(),
                                                    shown.index(),
                                                    path,
                                                    ObjectValues.toValue(row.parameter(), text)));
    }

    /**
     * Removes a value written over the definition of the object shown.
     *
     * @param path The path of the value in the values of the object.
     * @return {@code true} if the document took the group.
     */
    boolean reset(String path)
    {
        final LevelItem shown = item;
        final ObjectValues.Row row = find(path);
        return shown != null
               && row != null
               && row.isWritten()
               && post.test(edits -> edits.resetValue(shown.layer(), shown.index(), path));
    }

    /**
     * Moves the object shown to a position typed.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return {@code true} if the document took the group.
     */
    boolean move(String x, String y)
    {
        final LevelItem shown = item;
        return shown != null && post.test(edits -> edits.moveObject(shown.layer(), shown.index(), parse(x), parse(y)));
    }

    /**
     * Returns the values shown.
     *
     * @return The rows of the values of the object shown, empty without object.
     */
    List<ObjectValues.Row> getValues()
    {
        return values;
    }

    /**
     * Returns the inspector.
     *
     * @return The component, named {@link #NAME_OBJECT}.
     */
    JComponent getComponent()
    {
        return scroll;
    }

    /**
     * Shows the rows of the values of an object, or the refusal of its definition file.
     *
     * @param object The object.
     */
    private void showValues(LevelObject object)
    {
        try
        {
            values = ObjectValues.of(registry, resources, object);
        }
        catch (final DefinitionException | ResourceException exception)
        {
            showRefusal(exception);
        }
        for (int i = 0; i < values.size(); i++)
        {
            final ObjectValues.Row row = values.get(i);
            final String path = row.path();
            final String label = path.substring(1) + (row.isWritten() ? WRITTEN : "");
            final JTextField field = addField(path, label, row.getText(), FIRST_VALUE + i);
            field.setToolTipText(row.parameter().getDescription());
            field.addActionListener(event -> setValue(path, field.getText()));
            final JButton reset = ViewControls.button(path + NAME_RESET, "Reset");
            reset.setToolTipText("Remove the value written: the object takes the value of its definition");
            reset.setEnabled(row.isWritten());
            reset.addActionListener(event -> reset(path));
            add(reset, 2, FIRST_VALUE + i);
        }
    }

    /**
     * Moves the object to the position of its fields.
     */
    private void move()
    {
        move(((JTextField) findComponent(NAME_X)).getText(), ((JTextField) findComponent(NAME_Y)).getText());
    }

    /**
     * Shows the refusal of the definition of the object in place of its values.
     *
     * @param refusal The refusal of its definition file.
     */
    private void showRefusal(RuntimeException refusal)
    {
        add(new JLabel(refusal.getMessage()), 0, FIRST_VALUE);
    }

    /**
     * Adds a row of a label and a field.
     *
     * @param name The name of the field.
     * @param label The label.
     * @param text The text of the field.
     * @param row The row of the grid.
     * @return The field.
     */
    private JTextField addField(String name, String label, String text, int row)
    {
        add(new JLabel(label), 0, row);
        final JTextField field = new JTextField(text);
        field.setName(name);
        add(field, 1, row);
        return field;
    }

    /**
     * Adds a component in a cell of the grid.
     *
     * @param component The component.
     * @param column The column.
     * @param row The row.
     */
    private void add(Component component, int column, int row)
    {
        final GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = column;
        constraints.gridy = row;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.fill = column == 1 ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        constraints.weightx = column == 1 ? 1.0 : 0.0;
        constraints.weighty = 0.0;
        rows.add(component, constraints);
    }

    /**
     * Returns a component of the rows by its name.
     *
     * @param name The name.
     * @return The component, {@code null} if none.
     */
    private Component findComponent(String name)
    {
        Component found = null;
        for (int i = 0; i < rows.getComponentCount() && found == null; i++)
        {
            if (name.equals(rows.getComponent(i).getName()))
            {
                found = rows.getComponent(i);
            }
        }
        return found;
    }

    /**
     * Returns the row of a path.
     *
     * @param path The path of the value.
     * @return The row, {@code null} if the object shown has no value of that path.
     */
    private ObjectValues.Row find(String path)
    {
        ObjectValues.Row found = null;
        for (int i = 0; i < values.size() && found == null; i++)
        {
            if (values.get(i).path().equals(path))
            {
                found = values.get(i);
            }
        }
        return found;
    }
}
