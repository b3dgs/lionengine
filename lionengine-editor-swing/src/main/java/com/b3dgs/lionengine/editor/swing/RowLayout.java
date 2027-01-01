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
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.formdev.flatlaf.util.UIScale;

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
    /** The indent of a depth, in pixels. */
    private static final int INDENT = 10;
    /** The gap between the cells, in pixels. */
    private static final int GAP = 4;
    /** The room kept at the left of a label that has no fold button, in pixels. */
    private static final int FOLD_WIDTH = 20;
    /** The widest label, in pixels at scale 1: a longer one ends with an ellipsis. */
    private static final int LABEL_WIDTH = 180;
    /** The narrowest component of a value, in pixels at scale 1. */
    private static final int EDITOR_WIDTH = 90;
    /** The columns of a line. */
    private static final int COLUMNS = 3;

    /**
     * Tells whether the rows below a row are shown.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return {@code true} for a group, a registered object, a list or a map unfolded, a union, a group of
     *         alternatives, a range written as two numbers.
     */
    static boolean showsRows(InspectorPanel panel, InspectorRow row)
    {
        return switch (row.getKind())
        {
            case GROUP, REGISTERED, LIST, MAP -> !panel.isFolded(row);
            case UNION, ALTERNATIVES -> true;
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
     * Adds a component on a whole line, as wide as the inspector.
     *
     * @param component The component.
     */
    void addWhole(JComponent component)
    {
        final GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridy = line;
        constraints.gridwidth = COLUMNS;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.weightx = 1.0;
        grid.add(component, constraints);
        line++;
    }

    /**
     * Ends the grid: the room left stays under the rows.
     */
    void end()
    {
        final GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridy = line;
        constraints.weighty = 1.0;
        grid.add(Box.createVerticalGlue(), constraints);
    }

    /**
     * Adds rows and the rows below them, those that hold the text searched.
     *
     * @param rows The rows.
     * @param depth Their depth, {@code 0} for the rows of the file.
     */
    void addRows(List<InspectorRow> rows, int depth)
    {
        for (final InspectorRow row : rows)
        {
            if (panel.isFound(row))
            {
                addRow(row, depth);
            }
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
        final String tooltip = RowText.getTooltip(row);
        final JComponent editor = RowEditors.create(panel, row, tooltip);
        setTooltip(editor, tooltip);
        final Dimension size = editor.getPreferredSize();
        editor.setMinimumSize(new Dimension(Math.min(size.width, UIScale.scale(EDITOR_WIDTH)), size.height));
        if (RowFolds.canFold(row))
        {
            add(createHead(row, tooltip, depth), 0, depth * INDENT, 1);
        }
        else
        {
            add(createLabel(row, tooltip, depth), 0, depth * INDENT + FOLD_WIDTH, 1);
        }
        add(editor, 1, 0, 1);
        add(StructureEditors.createActions(panel, row), 2, 0, 1);
        line++;
        final String error = panel.getError(row);
        if (error != null)
        {
            final JLabel refusal = new JLabel(error);
            refusal.setName(InspectorPanel.key(row) + ERROR);
            refusal.setToolTipText(error);
            refusal.setIcon(EditorIcon.ERROR);
            refusal.setForeground(EditorIcon.ERROR.getColor(true));
            refusal.setMinimumSize(new Dimension(0, refusal.getPreferredSize().height));
            add(refusal, 1, 0, 2);
            line++;
        }
        if (showsRows(panel, row))
        {
            addRows(row.getRows(), depth + 1);
        }
    }

    /**
     * Creates the fold button of a structure and its label, which folds it too.
     *
     * @param row The row of the structure.
     * @param tooltip Its tooltip, {@code null} if none.
     * @param depth Its depth.
     * @return The button and the label.
     */
    private JComponent createHead(InspectorRow row, String tooltip, int depth)
    {
        final JLabel label = createLabel(row, tooltip, depth);
        label.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent event)
            {
                panel.toggle(row);
            }
        });
        final JPanel head = new JPanel(new BorderLayout());
        head.add(StructureEditors.createFold(panel, row), BorderLayout.LINE_START);
        head.add(label, BorderLayout.CENTER);
        return head;
    }

    /**
     * Creates the label of a row, bold when the file holds a value in place of the default.
     *
     * @param row The row.
     * @param tooltip Its tooltip, {@code null} if none.
     * @param depth Its depth, which leaves less room to a deep label.
     * @return The label, its size limited.
     */
    private static JLabel createLabel(InspectorRow row, String tooltip, int depth)
    {
        final JLabel label = new JLabel(RowText.getLabel(row));
        label.setName(InspectorPanel.key(row) + LABEL);
        label.setToolTipText(tooltip == null ? label.getText() : tooltip);
        label.getAccessibleContext().setAccessibleName(RowText.getAccessibleName(row));
        if (row.canReset())
        {
            label.setFont(label.getFont().deriveFont(Font.BOLD));
        }
        final Dimension size = label.getPreferredSize();
        final Dimension limited = new Dimension(Math.min(size.width, UIScale.scale(LABEL_WIDTH) - depth * INDENT),
                                                size.height);
        label.setPreferredSize(limited);
        label.setMinimumSize(limited);
        return label;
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
