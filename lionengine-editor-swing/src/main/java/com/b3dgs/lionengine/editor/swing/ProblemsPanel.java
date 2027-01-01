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

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.ProjectPaths;
import com.formdev.flatlaf.util.UIScale;

/**
 * The problems panel of the window (desktop-editor.md, "The window"): one row per problem that {@code validate}
 * reports, with its file, line, column, path and message; a double click opens the file.
 */
final class ProblemsPanel
{
    /** The columns. */
    private static final String[] COLUMNS =
    {
        "File", "Line", "Column", "Path", "Message"
    };
    /** The widths of the columns, in pixels at scale 1, shared in proportion. */
    private static final int[] WIDTHS =
    {
        240, 45, 55, 160, 700
    };
    /** The clicks of a double click. */
    private static final int DOUBLE_CLICK = 2;

    /**
     * Returns the text of a line or a column.
     *
     * @param number The number, {@link DefinitionException#UNKNOWN} when unknown.
     * @return The number, empty when unknown.
     */
    private static String getNumber(int number)
    {
        return number == DefinitionException.UNKNOWN ? "" : Integer.toString(number);
    }

    /** The problems shown, by row. */
    private final List<Problem> problems = new ArrayList<>();
    /** The model of the table. */
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0);
    /** The table. */
    private final JTable table = new JTable(model);
    /** The scroll pane of the table. */
    private final JScrollPane scroll = new JScrollPane(table);
    /** Opens a file. */
    private final Consumer<File> opener;

    /**
     * Creates an empty panel.
     *
     * @param opener Opens the file of a problem chosen (never {@code null}).
     */
    ProblemsPanel(Consumer<File> opener)
    {
        super();
        this.opener = opener;
        table.setName("problems");
        table.setDefaultEditor(Object.class, null);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowGrid(false);
        table.setFillsViewportHeight(true);
        for (int i = 0; i < WIDTHS.length; i++)
        {
            table.getColumnModel().getColumn(i).setPreferredWidth(UIScale.scale(WIDTHS[i]));
        }
        table.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent event)
            {
                if (event.getClickCount() == DOUBLE_CLICK)
                {
                    open(table.getSelectedRow());
                }
            }
        });
    }

    /**
     * Shows the problems of the project, then the others.
     *
     * @param folders The folders of the project, to name the files.
     * @param list The problems of the project.
     * @param others The problems that follow: the groups skipped or refused by a game (ADR-0404).
     */
    void setProblems(List<File> folders, List<Problem> list, List<Problem> others)
    {
        final List<Problem> all = new ArrayList<>(list);
        all.addAll(others);
        setProblems(folders, all);
    }

    /**
     * Shows the problems of a project.
     *
     * @param folders The folders of the project, to name the files.
     * @param list The problems.
     */
    void setProblems(List<File> folders, List<Problem> list)
    {
        problems.clear();
        problems.addAll(list);
        model.setRowCount(0);
        for (final Problem problem : list)
        {
            model.addRow(new Object[]
            {
                ProjectPaths.getName(folders, problem.file()),
                getNumber(problem.line()),
                getNumber(problem.column()),
                problem.path() == null ? "" : problem.path(),
                problem.message()
            });
        }
    }

    /**
     * Opens the file of a problem.
     *
     * @param row The row of the problem, ignored when not a row.
     */
    void open(int row)
    {
        if (row >= 0 && row < problems.size())
        {
            opener.accept(problems.get(row).file());
        }
    }

    /**
     * Returns the table.
     *
     * @return The table.
     */
    JTable getTable()
    {
        return table;
    }

    /**
     * Returns the component.
     *
     * @return The scroll pane of the table.
     */
    JComponent getComponent()
    {
        return scroll;
    }
}
