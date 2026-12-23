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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.io.File;
import java.util.function.Predicate;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.editor.view.level.LevelItem;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The inspector of the selected object of the level tab (level-format.md "The level tab", decision 22, ADR-0391,
 * ADR-0480), in place of the inspector of the level while an object is selected: its position in meters, over the rows
 * of its values ({@link InspectorModel#ofObject}) in the same {@link InspectorPanel} as a document, titled by its
 * definition (its file or its registry id) and its name. A change of a value is one group, its refusal shown at its
 * row; a position typed moves the object, one group, its refusal shown by the tab as {@value LevelTab#NOT_APPLIED}.
 * Thread: the Swing event thread.
 */
final class ObjectInspector
{
    /** The name of the inspector. */
    static final String NAME_OBJECT = "objectInspector";
    /** The name of the field of the horizontal position. */
    static final String NAME_X = "objectX";
    /** The name of the field of the vertical position. */
    static final String NAME_Y = "objectY";
    /** The start of the refusal of a position that is not a number. */
    static final String ERROR_POSITION = "Invalid position, number of meters expected: ";
    /** Between the definition and the name of the object. */
    private static final String NAMED = ", name ";
    /** The columns of the position fields. */
    private static final int COLUMNS = 8;

    /**
     * Reads a position typed.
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

    /**
     * Returns the title of an object.
     *
     * @param object The object.
     * @return Its definition, then its name if it has one.
     */
    private static String getTitle(LevelObject object)
    {
        final String definition = object.file() == null ? object.id() : object.file().path();
        return object.name() == null ? definition : definition + NAMED + object.name();
    }

    /** The inspector of the level, whose components and questions the one of the object uses. */
    private final InspectorPanel level;
    /** The workspace. */
    private final Workspace workspace;
    /** The level file. */
    private final File file;
    /** Applies the group of a move, {@code true} if the document took it. */
    private final Predicate<LevelEdit> post;
    /** The field of the horizontal position. */
    private final JTextField x = new JTextField(COLUMNS);
    /** The field of the vertical position. */
    private final JTextField y = new JTextField(COLUMNS);
    /** The values, or why they are not shown. */
    private final JPanel values = new JPanel(new BorderLayout());
    /** The component. */
    private final JPanel component = new JPanel(new BorderLayout());
    /** The object shown, {@code null} if none. */
    private LevelItem item;
    /** The title of the object shown. */
    private String title;
    /** The inspector of its values, {@code null} if none or if its definition cannot be read. */
    private InspectorPanel panel;

    /**
     * Creates the inspector, showing no object.
     *
     * @param level The inspector of the level document (never {@code null}).
     * @param workspace The workspace (never {@code null}).
     * @param file The level file, opened (never {@code null}).
     * @param post Applies the group of a move through the workspace, {@code true} if the document took it (never
     *            {@code null}).
     */
    ObjectInspector(InspectorPanel level, Workspace workspace, File file, Predicate<LevelEdit> post)
    {
        super();

        this.level = level;
        this.workspace = workspace;
        this.file = file;
        this.post = post;
        component.setName(NAME_OBJECT);
        final JPanel position = new JPanel(new GridBagLayout());
        addField(position, x, NAME_X, "x (m)", 0);
        addField(position, y, NAME_Y, "y (m)", 1);
        component.add(position, BorderLayout.NORTH);
        component.add(values, BorderLayout.CENTER);
    }

    /**
     * Shows an object of a level: the rows of the object already shown are refreshed, so that a group folded stays
     * folded and a slider dragged goes on.
     *
     * @param shown The selected item, {@code null} for none.
     * @param shownLevel The level shown, {@code null} for none.
     * @return {@code true} if the item is an object of the level, {@code false} for a shape or no selection.
     */
    boolean show(LevelItem shown, Level shownLevel)
    {
        final LevelObject object = shown == null ? null : shown.getObject(shownLevel);
        if (object == null)
        {
            item = null;
            panel = null;
            values.removeAll();
        }
        else
        {
            x.setText(Double.toString(object.x()));
            y.setText(Double.toString(object.y()));
            showValues(shown, getTitle(object));
        }
        return item != null;
    }

    /**
     * Moves the object shown to a position typed.
     *
     * @param typedX The horizontal position, in meters.
     * @param typedY The vertical position, in meters.
     * @return {@code true} if the document took the move.
     */
    boolean move(String typedX, String typedY)
    {
        final LevelItem moved = item;
        return moved != null
               && post.test(edits -> edits.moveObject(moved.layer(), moved.index(), parse(typedX), parse(typedY)));
    }

    /**
     * Returns the inspector of the values of the object shown.
     *
     * @return The inspector, {@code null} if no object is shown or if its definition cannot be read.
     */
    InspectorPanel getPanel()
    {
        return panel;
    }

    /**
     * Returns the component.
     *
     * @return The component.
     */
    JComponent getComponent()
    {
        return component;
    }

    /**
     * Shows the values of an object.
     *
     * @param shown The object.
     * @param shownTitle Its title.
     */
    private void showValues(LevelItem shown, String shownTitle)
    {
        final boolean same = panel != null && shown.equals(item) && shownTitle.equals(title);
        item = shown;
        title = shownTitle;
        try
        {
            if (same)
            {
                panel.refresh();
            }
            else
            {
                panel = level.open(InspectorModel.ofObject(workspace, file, shown.layer(), shown.index()), shownTitle);
                setValues(panel.getComponent());
            }
        }
        catch (final DefinitionException | ResourceException exception)
        {
            panel = null;
            setValues(new JLabel(shownTitle + ": " + Problem.describe(exception)));
        }
    }

    /**
     * Replaces what is shown below the position.
     *
     * @param shown The component.
     */
    private void setValues(JComponent shown)
    {
        values.removeAll();
        values.add(shown, BorderLayout.CENTER);
        values.revalidate();
        values.repaint();
    }

    /**
     * Adds a field of the position, which moves the object when confirmed.
     *
     * @param position The panel receiving it.
     * @param field The field.
     * @param name Its name.
     * @param label Its label.
     * @param row Its row.
     */
    private void addField(JPanel position, JTextField field, String name, String label, int row)
    {
        field.setName(name);
        field.addActionListener(event -> move(x.getText(), y.getText()));
        final GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridy = row;
        constraints.anchor = GridBagConstraints.WEST;
        position.add(new JLabel(label), constraints);
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.weightx = 1.0;
        position.add(field, constraints);
    }
}
