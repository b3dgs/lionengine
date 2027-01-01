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

import javax.swing.JLabel;

/**
 * The line of a tab that tells what was refused, hidden while there is nothing to tell: a document its preview cannot
 * show ({@link #showPreview(String)}), a change the document did not take ({@link #NOT_APPLIED}). Thread: the Swing
 * event thread.
 */
final class RefusalLine
{
    /** The name of the label in a tab with a preview. */
    static final String NAME = "refusal";
    /** The text before the refusal of a preview. */
    static final String NOT_SHOWN = "Not shown by the preview: ";
    /** The text before the refusal of a change by the document. */
    static final String NOT_APPLIED = "Not applied: ";

    /** The label. */
    private final JLabel label = new JLabel();
    /** Why the view of the tab stopped, {@code null} while it runs. */
    private String stopped;

    /**
     * Creates the line, hidden.
     *
     * @param name The name of the label.
     */
    RefusalLine(String name)
    {
        super();

        label.setName(name);
        label.setVisible(false);
    }

    /**
     * Shows a message, or hides the line.
     *
     * @param message The message, {@code null} for none.
     */
    void show(String message)
    {
        label.setText(message == null ? "" : message);
        label.setVisible(message != null);
    }

    /**
     * Shows the refusal of the preview of the tab, or hides the line.
     *
     * @param refusal The refusal, {@code null} when the preview shows the document.
     */
    void showPreview(String refusal)
    {
        show(refusal == null ? stopped : NOT_SHOWN + refusal);
    }

    /**
     * Shows that the view of the tab stopped, from now on.
     *
     * @param message The message.
     */
    void stop(String message)
    {
        stopped = message;
        show(message);
    }

    /**
     * Returns the label.
     *
     * @return The label, visible while there is a message.
     */
    JLabel getLabel()
    {
        return label;
    }
}
