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

import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import com.b3dgs.lionengine.editor.FormatKind;

/**
 * What the middle of the window shows while no file is open (desktop-editor.md, "The window", ADR-0630): without a
 * project, how to open one and the recent projects; with a project, how to open a file and the kinds of its files.
 */
final class WelcomePage
{
    /** The name of the page. */
    static final String NAME = "welcome";
    /** The name of the button that opens a project. */
    static final String NAME_OPEN = "welcomeOpen";
    /** The prefix of the name of the button of a recent project, followed by its index. */
    static final String NAME_RECENT = "welcomeRecent";
    /** The prefix of the name of the button of a kind, followed by the name of the kind. */
    static final String NAME_KIND = "welcomeKind";
    /** The enlargement of the title. */
    private static final double TITLE = 1.6;
    /** The gap between the lines, in pixels. */
    private static final int GAP = 3;
    /** The gap under a title, in pixels. */
    private static final int LARGE_GAP = 14;

    /** The lines. */
    private final JPanel lines = new JPanel(new GridBagLayout());
    /** The page. */
    private final JPanel page = new JPanel(new GridBagLayout());

    /**
     * Creates an empty page.
     */
    WelcomePage()
    {
        super();
        page.setName(NAME);
        page.add(lines);
    }

    /**
     * Shows how to open a project.
     *
     * @param recent The recent projects.
     * @param choose Asks for the folders of a project.
     * @param open Opens a recent project.
     */
    void showProjects(List<List<File>> recent, Runnable choose, Consumer<List<File>> open)
    {
        lines.removeAll();
        title("LionEngine Editor");
        text("Open the folder that holds the data of a game to edit its levels, its sprites and its objects.");
        button(NAME_OPEN, EditorIcon.OPEN, "Open a project...", choose);
        if (!recent.isEmpty())
        {
            text("Recent projects");
        }
        for (int i = 0; i < recent.size(); i++)
        {
            final List<File> folders = recent.get(i);
            final String path = folders.get(0).getPath() + (folders.size() > 1 ? "..." : "");
            button(NAME_RECENT + i, EditorIcon.FOLDER, path, () -> open.accept(folders));
        }
        page.revalidate();
        page.repaint();
    }

    /**
     * Shows how to open a file of the project.
     *
     * @param name The name of the project.
     * @param kinds The number of files, by kind.
     * @param show Shows the files of a kind.
     */
    void showFiles(String name, Map<FormatKind, Integer> kinds, Consumer<FormatKind> show)
    {
        lines.removeAll();
        title(name);
        text("Choose a file at the left, or find one by its name with the magnifier of the tool bar.");
        for (final Map.Entry<FormatKind, Integer> kind : kinds.entrySet())
        {
            final FormatKind each = kind.getKey();
            if (each != FormatKind.TECHNICAL)
            {
                button(NAME_KIND + each.name(),
                       TreeCells.getIcon(each),
                       each.getLabel() + " (" + kind.getValue() + ")",
                       () -> show.accept(each));
            }
        }
        page.revalidate();
        page.repaint();
    }

    /**
     * Returns the component.
     *
     * @return The page.
     */
    JComponent getComponent()
    {
        return page;
    }

    /**
     * Adds a title.
     *
     * @param text The text.
     */
    private void title(String text)
    {
        final JLabel title = new JLabel(text);
        title.setFont(title.getFont().deriveFont(Font.BOLD, (float) (title.getFont().getSize() * TITLE)));
        add(title, LARGE_GAP);
    }

    /**
     * Adds a text.
     *
     * @param text The text.
     */
    private void text(String text)
    {
        add(new JLabel(text), LARGE_GAP);
    }

    /**
     * Adds a button.
     *
     * @param name Its name.
     * @param icon Its icon.
     * @param text Its text.
     * @param task What it does.
     */
    private void button(String name, Icon icon, String text, Runnable task)
    {
        final JButton button = Widgets.action(name, icon, text, null);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.addActionListener(event -> task.run());
        add(button, GAP);
    }

    /**
     * Adds a line.
     *
     * @param component The line.
     * @param gap The gap under it, in pixels.
     */
    private void add(JComponent component, int gap)
    {
        final GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(GAP, 0, gap, 0);
        lines.add(component, constraints);
    }
}
