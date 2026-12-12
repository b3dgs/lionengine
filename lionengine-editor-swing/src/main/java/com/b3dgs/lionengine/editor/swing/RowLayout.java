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
import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.util.List;
import java.util.Locale;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;

/**
 * The layout of the rows of an inspector in a grid: per row, its label (indented by its depth), its component and its
 * actions, then the refusal of its last change, then its rows below when shown.
 */
final class RowLayout
{
    /** The suffix of the name of the label of a row. */
    static final String LABEL = "#label";
    /** The suffix of the name of the refusal of a row. */
    static final String ERROR = "#error";
    /** The suffix of the label of a member not written. */
    static final String DEFAULT = " (default)";
    /** The indent of a depth, in pixels. */
    private static final int INDENT = 16;
    /** The gap between the cells, in pixels. */
    private static final int GAP = 4;
    /** The columns of a line. */
    private static final int COLUMNS = 3;

    /**
     * Returns the text of the label of a row.
     *
     * @param row The row.
     * @return Its name, its unit when not {@link Unit#NONE}, and {@link #DEFAULT} for a member not written.
     */
    static String getLabel(InspectorRow row)
    {
        final StringBuilder label = new StringBuilder(row.getName());
        if (row.getUnit() != Unit.NONE)
        {
            label.append(" (").append(row.getUnit().name().toLowerCase(Locale.ROOT).replace('_', ' ')).append(')');
        }
        if (row.getParameter() != null && row.isDefault())
        {
            label.append(DEFAULT);
        }
        return label.toString();
    }

    /**
     * Returns the tooltip of a row: its description and the hints of the checks across members.
     *
     * @param row The row.
     * @return The tooltip, {@code null} if empty.
     */
    static String getTooltip(InspectorRow row)
    {
        final StringBuilder tooltip = new StringBuilder(row.getDescription());
        if (row.getNotBelow() != null)
        {
            tooltip.append(" Not below ").append(row.getNotBelow()).append('.');
        }
        if (row.getSameCount() != null)
        {
            tooltip.append(" As many elements as ").append(row.getSameCount()).append('.');
        }
        final String text = tooltip.toString().trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * Tells whether the rows below a row are shown.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return {@code true} for a group or a registered object unfolded, a list, a map, a union, a group of
     *         alternatives, a range written as two numbers.
     */
    static boolean showsRows(InspectorPanel panel, InspectorRow row)
    {
        return switch (row.getKind())
        {
            case GROUP, REGISTERED -> !panel.isFolded(row);
            case LIST, MAP, UNION, ALTERNATIVES -> true;
            case RANGE -> StructureEditors.isSplit(row);
            default -> false;
        };
    }

    /**
     * Sets a tooltip on a component and its children that have none.
     *
     * @param component The component.
     * @param tooltip The tooltip, {@code null} if none.
     */
    private static void setTooltip(JComponent component, String tooltip)
    {
        if (component.getToolTipText() == null)
        {
            component.setToolTipText(tooltip);
        }
        for (final Component child : component.getComponents())
        {
            if (child instanceof final JComponent inner)
            {
                setTooltip(inner, tooltip);
            }
        }
    }

    /** The inspector. */
    private final InspectorPanel panel;
    /** The panel of the grid. */
    private final JPanel grid;
    /** The next line. */
    private int line;

    /**
     * Creates the layout of a grid.
     *
     * @param panel The inspector.
     * @param grid The panel of the grid, of a grid bag layout, empty.
     */
    RowLayout(InspectorPanel panel, JPanel grid)
    {
        super();
        this.panel = panel;
        this.grid = grid;
    }

    /**
     * Adds the header: the title and the filter.
     *
     * @param title The title.
     * @param filter The filter.
     */
    void addHeader(JComponent title, JComponent filter)
    {
        add(title, 0, 0, 2);
        add(filter, 2, 0, 1);
        line++;
    }

    /**
     * Adds a component on a whole line.
     *
     * @param component The component.
     */
    void addWhole(JComponent component)
    {
        add(component, 0, 0, COLUMNS);
        line++;
    }

    /**
     * Adds rows and the rows below them.
     *
     * @param rows The rows.
     * @param depth Their depth, {@code 0} for the rows of the file.
     */
    void addRows(List<InspectorRow> rows, int depth)
    {
        for (final InspectorRow row : rows)
        {
            addRow(row, depth);
        }
    }

    /**
     * Adds a row and the rows below it.
     *
     * @param row The row.
     * @param depth Its depth.
     */
    private void addRow(InspectorRow row, int depth)
    {
        final String tooltip = getTooltip(row);
        final JLabel label = new JLabel(getLabel(row));
        label.setName(InspectorPanel.key(row) + LABEL);
        label.setToolTipText(tooltip);
        final JComponent editor = RowEditors.create(panel, row, tooltip);
        setTooltip(editor, tooltip);
        add(label, 0, depth * INDENT, 1);
        add(editor, 1, 0, 1);
        add(StructureEditors.createActions(panel, row), 2, 0, 1);
        line++;
        final String error = panel.getError(row);
        if (error != null)
        {
            final JLabel refusal = new JLabel(error);
            refusal.setName(InspectorPanel.key(row) + ERROR);
            refusal.setForeground(Color.RED);
            add(refusal, 1, 0, 2);
            line++;
        }
        if (showsRows(panel, row))
        {
            addRows(row.getRows(), depth + 1);
        }
    }

    /**
     * Adds a component in a cell of the current line.
     *
     * @param component The component.
     * @param column The column.
     * @param indent The indent, in pixels.
     * @param width The number of columns.
     */
    private void add(JComponent component, int column, int indent, int width)
    {
        final GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = column;
        constraints.gridy = line;
        constraints.gridwidth = width;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.fill = column == 1 ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        constraints.weightx = column == 1 ? 1.0 : 0.0;
        constraints.insets = new Insets(GAP / 2, indent + GAP, GAP / 2, GAP);
        grid.add(component, constraints);
    }
}
