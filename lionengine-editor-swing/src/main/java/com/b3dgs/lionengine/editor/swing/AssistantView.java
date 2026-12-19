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
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.ListSelectionModel;

/**
 * The components of the assistant of the brush ({@link BrushAssistant}, ADR-0447): the cell followed, the list of the
 * tiles offered with their pictures, the buttons {@code Put} and {@code Accept} and the toggle {@code Unseen pairs}
 * (on at first). Thread: the Swing event thread.
 */
final class AssistantView
{
    /** The name of the list of the tiles offered. */
    static final String NAME_CHOICES = "assistantChoices";
    /** The name of the button putting a tile. */
    static final String NAME_PUT = "assistantPut";
    /** The name of the button accepting the pairs of a cell. */
    static final String NAME_ACCEPT = "assistantAccept";
    /** The name of the toggle of the unseen pairs. */
    static final String NAME_UNSEEN = "assistantUnseen";

    /** The labels of the tiles offered. */
    private final DefaultListModel<String> labels = new DefaultListModel<>();
    /** The list of the tiles offered. */
    private final JList<String> list = new JList<>(labels);
    /** The renderer of the list, with the pictures of the tiles. */
    private final BrushPalette.IconRenderer renderer = new BrushPalette.IconRenderer();
    /** The cell followed. */
    private final JLabel cell;
    /** The button putting the selected tile. */
    private final JButton put = new JButton("Put");
    /** The button accepting the pairs of the cell. */
    private final JButton accept = new JButton("Accept");
    /** The toggle of the unseen pairs. */
    private final JCheckBox unseen = new JCheckBox("Unseen pairs", true);

    /**
     * Creates the components.
     *
     * @param text The text of the cell at first.
     */
    AssistantView(String text)
    {
        super();

        cell = new JLabel(text);
        list.setName(NAME_CHOICES);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(renderer);
        put.setName(NAME_PUT);
        put.setToolTipText("Put the selected tile on the cell");
        accept.setName(NAME_ACCEPT);
        accept.setToolTipText("Teach the pairs the tile of the cell makes with its neighbours");
        unseen.setName(NAME_UNSEEN);
        unseen.setToolTipText("Show in red the pairs of tiles never seen in the levels of the project");
    }

    /**
     * Binds the buttons and the toggle.
     *
     * @param putter Puts the selected tile.
     * @param accepter Accepts the pairs of the cell.
     * @param toggled Told when the toggle changes.
     */
    void bind(Runnable putter, Runnable accepter, Runnable toggled)
    {
        put.addActionListener(event -> putter.run());
        accept.addActionListener(event -> accepter.run());
        unseen.addActionListener(event -> toggled.run());
    }

    /**
     * Returns the brush palette with the components below it.
     *
     * @param palette The component of the brush palette.
     * @return The panel.
     */
    JComponent wrap(JComponent palette)
    {
        return AssistantLayout.wrap(palette, cell, list, new JComponent[]
        {
            put, accept, unseen
        });
    }

    /**
     * Shows the cell and the tiles offered, the selection dropped.
     *
     * @param text The text of the cell.
     * @param texts The labels of the tiles.
     * @param icons The pictures of the tiles, by row.
     */
    void show(String text, List<String> texts, List<Icon> icons)
    {
        cell.setText(text);
        labels.clear();
        for (final String label : texts)
        {
            labels.addElement(label);
        }
        renderer.setIcons(icons);
    }

    /**
     * Returns the index of the selected tile.
     *
     * @return The index, {@code -1} for none.
     */
    int getSelected()
    {
        return list.getSelectedIndex();
    }

    /**
     * Selects a tile.
     *
     * @param index The index, {@code -1} for none.
     */
    void setSelected(int index)
    {
        if (index < 0)
        {
            list.clearSelection();
        }
        else
        {
            list.setSelectedIndex(index);
        }
    }

    /**
     * Tells whether the unseen pairs are shown.
     *
     * @return {@code true} while the toggle is on.
     */
    boolean isUnseen()
    {
        return unseen.isSelected();
    }

    /**
     * Shows or hides the unseen pairs.
     *
     * @param shown {@code true} to show them.
     */
    void setUnseen(boolean shown)
    {
        unseen.setSelected(shown);
    }

    /**
     * Returns the labels of the tiles offered.
     *
     * @return The labels.
     */
    DefaultListModel<String> getLabels()
    {
        return labels;
    }

    /**
     * Returns the text of the cell followed.
     *
     * @return The text.
     */
    String getCellText()
    {
        return cell.getText();
    }
}
