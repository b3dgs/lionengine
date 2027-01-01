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

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * The commit of a typed value (desktop-editor.md, "Widgets by kind"): when the field is confirmed (Enter in a text
 * field, Ctrl Enter in a multi-line text) or left. A field left tells the rows which one receives the focus, so that it
 * keeps it when they are built again.
 */
final class Commit extends FocusAdapter implements ActionListener
{
    /** The name of the action of the commit of a multi-line text. */
    static final String ACTION = "commit";

    /**
     * Commits a text field when confirmed or left.
     *
     * @param field The field.
     * @param task The commit.
     */
    static void install(JTextField field, Runnable task)
    {
        final Commit commit = new Commit(task);
        field.addActionListener(commit);
        field.addFocusListener(commit);
    }

    /**
     * Commits a multi-line text when confirmed by Ctrl Enter or left.
     *
     * @param area The text.
     * @param task The commit.
     */
    static void install(JTextArea area, Runnable task)
    {
        area.addFocusListener(new Commit(task));
        area.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), ACTION);
        area.getActionMap().put(ACTION, new SwingAction(task));
    }

    /** The commit. */
    private final Runnable task;

    /**
     * Creates a commit.
     *
     * @param task The commit.
     */
    private Commit(Runnable task)
    {
        super();
        this.task = task;
    }

    @Override
    public void focusLost(FocusEvent event)
    {
        if (!event.isTemporary())
        {
            final RowsPanel rows = (RowsPanel) SwingUtilities.getAncestorOfClass(RowsPanel.class, event.getComponent());
            if (rows == null)
            {
                task.run();
            }
            else
            {
                rows.setNext(event.getOppositeComponent());
                task.run();
                rows.setNext(null);
            }
        }
    }

    @Override
    public void actionPerformed(ActionEvent event)
    {
        task.run();
    }
}
