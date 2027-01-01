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
import java.awt.FlowLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * The status bar of the window (desktop-editor.md, "The window", ADR-0630): the number of problems, on a button that
 * shows or hides their panel, the state of the attachment to a game, and the path of the file shown.
 */
final class StatusBar
{
    /** The name of the button of the problems. */
    static final String NAME_PROBLEMS = "problemsStatus";
    /** The name of the path. */
    static final String NAME_PATH = "pathStatus";
    /** The text without a problem. */
    static final String NO_PROBLEM = "No problem";
    /** The text of an empty label, which keeps its height. */
    private static final String EMPTY = " ";
    /** The gap between the parts, in pixels. */
    private static final int GAP = 8;

    /** The button of the problems. */
    private final JButton problems = Widgets.button(NAME_PROBLEMS, EditorIcon.VALID, "Show or hide the problems");
    /** The path of the file shown. */
    private final JLabel path = new JLabel(EMPTY);
    /** The bar. */
    private final JPanel bar = new JPanel(new BorderLayout());

    /**
     * Creates the bar.
     *
     * @param game The state of the attachment to a game.
     * @param toggle Shows or hides the problems.
     */
    StatusBar(JComponent game, Runnable toggle)
    {
        super();
        problems.addActionListener(event -> toggle.run());
        path.setName(NAME_PATH);
        final JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, GAP, 0));
        left.add(problems);
        left.add(game);
        bar.add(left, BorderLayout.WEST);
        bar.add(path, BorderLayout.EAST);
        bar.setBorder(BorderFactory.createEmptyBorder(1, 0, 1, GAP));
        setProblems(0);
    }

    /**
     * Shows the number of problems.
     *
     * @param count The number.
     */
    void setProblems(int count)
    {
        final String text = switch (count)
        {
            case 0 -> NO_PROBLEM;
            case 1 -> "1 problem";
            default -> count + " problems";
        };
        problems.setIcon(count == 0 ? EditorIcon.VALID : EditorIcon.ERROR);
        problems.setText(text);
        problems.getAccessibleContext().setAccessibleName(text + ", show or hide the problems");
    }

    /**
     * Shows the path of the file shown.
     *
     * @param shown The path, {@code null} for none.
     */
    void setPath(String shown)
    {
        path.setText(shown == null ? EMPTY : shown);
    }

    /**
     * Returns the text of the problems.
     *
     * @return The text.
     */
    String getProblems()
    {
        return problems.getText();
    }

    /**
     * Returns the component.
     *
     * @return The bar.
     */
    JComponent getComponent()
    {
        return bar;
    }
}
