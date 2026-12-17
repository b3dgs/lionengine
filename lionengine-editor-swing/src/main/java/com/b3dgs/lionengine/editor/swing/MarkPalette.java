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

import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

/**
 * The palette of the marks tool of the level tab (REQ-EDIT-015, ADR-0436): the 32 marks of a cell, each by its number
 * and the name the game gives it ({@code EditorRegistry.setMarkNames}), by its number alone without one; the selected
 * mark is the one a drag adds or removes. Thread: the Swing event thread.
 */
final class MarkPalette
{
    /** The name of the list of the marks. */
    static final String NAME_MARKS = "marks";
    /** The number of marks of a cell. */
    static final int MARK_COUNT = Integer.SIZE;
    /** The label of a mark without name, followed by its number. */
    static final String MARK = "Mark ";

    /**
     * Returns the label of a mark.
     *
     * @param mark The mark, in {@code [0, MARK_COUNT)}.
     * @param names The names of the marks of the game.
     * @return Its number and its name, or its number alone.
     */
    static String label(int mark, List<String> names)
    {
        final String label;
        if (mark < names.size())
        {
            label = mark + " " + names.get(mark);
        }
        else
        {
            label = MARK + mark;
        }
        return label;
    }

    /** The labels of the marks. */
    private final DefaultListModel<String> labels = new DefaultListModel<>();
    /** The list of the marks. */
    private final JList<String> list = new JList<>(labels);
    /** The component. */
    private final JScrollPane component = new JScrollPane(list);

    /**
     * Creates the palette of the marks of a game.
     *
     * @param names The names of the marks of the game, the name of the mark {@code i} at index {@code i}.
     */
    MarkPalette(List<String> names)
    {
        super();

        for (int mark = 0; mark < MARK_COUNT; mark++)
        {
            labels.addElement(label(mark, names));
        }
        list.setName(NAME_MARKS);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setSelectedIndex(0);
    }

    /**
     * Returns the selected mark.
     *
     * @return The mark, in {@code [0, MARK_COUNT)}, {@code 0} when none is selected.
     */
    int getMark()
    {
        return Math.max(0, list.getSelectedIndex());
    }

    /**
     * Selects a mark.
     *
     * @param mark The mark, in {@code [0, MARK_COUNT)}.
     */
    void setMark(int mark)
    {
        list.setSelectedIndex(mark);
    }

    /**
     * Returns the labels of the marks.
     *
     * @return The labels, by mark; a view of the list.
     */
    DefaultListModel<String> getLabels()
    {
        return labels;
    }

    /**
     * Returns the component of the palette.
     *
     * @return The scroll pane of the list.
     */
    JComponent getComponent()
    {
        return component;
    }
}
