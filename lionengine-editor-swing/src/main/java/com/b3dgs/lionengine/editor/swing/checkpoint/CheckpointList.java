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
package com.b3dgs.lionengine.editor.swing.checkpoint;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;

import com.b3dgs.lionengine.editor.swing.EditorIcon;
import com.b3dgs.lionengine.level.LevelCheckpoint;

/**
 * The start and the checkpoints of the level, the first met first, with what adds, orders and removes them. A later
 * checkpoint is the one kept when the player comes back to an earlier one.
 */
// CHECKSTYLE OFF: ClassDataAbstractionCoupling
final class CheckpointList
// CHECKSTYLE ON: ClassDataAbstractionCoupling
{
    /** Space around the parts. */
    private static final int GAP = 6;

    /** The panel. */
    private final JPanel component = new JPanel(new BorderLayout(0, GAP));
    /** Adds checkpoints. */
    private final JToggleButton adding = new JToggleButton("Add checkpoints", EditorIcon.ADD);
    /** The places. */
    private final JList<String> list = new JList<>();
    /** What to do now. */
    private final JLabel hint = new JLabel();
    /** {@code true} if the first line is the start. */
    private boolean started;
    /** {@code true} while the list is changed, not by the user. */
    private boolean changing;

    /**
     * Create the list.
     * 
     * @param tool The tool.
     */
    CheckpointList(CheckpointTool tool)
    {
        super();
        adding.setToolTipText("Then click in the level, Escape to stop");
        adding.addActionListener(event -> tell());
        list.setName("checkpoints");
        list.getAccessibleContext().setAccessibleName("Checkpoints");
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.addListSelectionListener(event ->
        {
            if (!changing && !event.getValueIsAdjusting() && list.getSelectedIndex() >= 0)
            {
                tool.select(list.getSelectedIndex() - (started ? 1 : 0));
                tool.go();
            }
        });
        final JPanel buttons = new JPanel(new GridLayout(0, 2, GAP, GAP));
        buttons.add(createButton(EditorIcon.UP, "Earlier", "Met before the one over it", () -> tool.reorder(-1)));
        buttons.add(createButton(EditorIcon.DOWN, "Later", "Met after the one under it", () -> tool.reorder(1)));
        buttons.add(createButton(EditorIcon.RESTART,
                                 "Sort by distance",
                                 "From the start to the other side of the level",
                                 tool::sort));
        buttons.add(createButton(EditorIcon.REMOVE, "Remove", "Delete key over the level", tool::remove));
        final JPanel bottom = new JPanel(new BorderLayout(0, GAP));
        bottom.add(buttons, BorderLayout.NORTH);
        bottom.add(hint, BorderLayout.SOUTH);
        component.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        component.add(adding, BorderLayout.NORTH);
        component.add(new JScrollPane(list), BorderLayout.CENTER);
        component.add(bottom, BorderLayout.SOUTH);
        tell();
    }

    /**
     * Create a button.
     * 
     * @param icon The icon.
     * @param text The text.
     * @param tip The tool tip.
     * @param action What it does.
     * @return The button.
     */
    private static JButton createButton(Icon icon, String text, String tip, Runnable action)
    {
        final JButton button = new JButton(text, icon);
        button.setToolTipText(tip);
        button.addActionListener(event -> action.run());
        return button;
    }

    /**
     * Show the places.
     * 
     * @param places The places.
     * @param selected The index of the selected checkpoint, -1 for the start, lower for none.
     */
    void show(LevelPlaces places, int selected)
    {
        final List<String> names = new ArrayList<>();
        started = places.getStart() != null;
        if (started)
        {
            names.add(String.format(Locale.ROOT, "Start, column %.0f", Math.floor(places.getStart().x())));
        }
        for (final LevelCheckpoint checkpoint : places.getCheckpoints())
        {
            final int number = names.size() + (started ? 0 : 1);
            names.add(String.format(Locale.ROOT,
                                    "%d. %s, column %.0f",
                                    number,
                                    checkpoint.name(),
                                    Math.floor(checkpoint.restartX())));
        }
        changing = true;
        list.setListData(names.toArray(String[]::new));
        final int line = selected + (started ? 1 : 0);
        if (selected >= -1 && line >= 0 && line < names.size())
        {
            list.setSelectedIndex(line);
            list.ensureIndexIsVisible(line);
        }
        changing = false;
        adding.setEnabled(places.isUsable());
        tell();
    }

    /**
     * Tell what to do now.
     */
    private void tell()
    {
        final String text;
        if (!adding.isEnabled())
        {
            text = "The level has no object layer: add one with the cube over the layers.";
        }
        else if (adding.isSelected())
        {
            text = "Click in the level: the restart lands on the ground under the pointer. Escape to stop.";
        }
        else
        {
            text = "Drag a checkpoint to move it, its point to move the restart alone.";
        }
        hint.setText("<html>" + text + "</html>");
    }

    /**
     * Tell whether a click adds a checkpoint.
     * 
     * @return {@code true} if it does.
     */
    boolean isAdding()
    {
        return adding.isSelected();
    }

    /**
     * Set whether a click adds a checkpoint.
     * 
     * @param added {@code true} if it does.
     */
    void setAdding(boolean added)
    {
        adding.setSelected(added);
        tell();
    }

    /**
     * Get the component.
     * 
     * @return The component.
     */
    JComponent getComponent()
    {
        return component;
    }

    /**
     * Get the lines.
     * 
     * @return The list.
     */
    JList<String> getLines()
    {
        return list;
    }
}
