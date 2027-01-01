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

import java.awt.Component;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;

import com.b3dgs.lionengine.editor.FormatData;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.ProjectPaths;
import com.b3dgs.lionengine.editor.Workspace;
import com.formdev.flatlaf.util.UIScale;

/**
 * Finds a file of the project by its name and opens it (desktop-editor.md, "The window", ADR-0630): a search field over
 * the files that hold every word typed, the first one selected; the arrows move the selection, Enter opens it, Escape
 * leaves. The technical files are left out.
 */
final class QuickOpen
{
    /** The name of the field. */
    static final String NAME_FIELD = "quickSearch";
    /** The name of the list. */
    static final String NAME_LIST = "quickFiles";
    /** The most files listed. */
    static final int LIMIT = 100;
    /** The width of the window, in pixels at scale 1. */
    private static final int WIDTH = 640;
    /** The height of the window, in pixels at scale 1. */
    private static final int HEIGHT = 420;

    /**
     * Shows the search over a window until a file is chosen.
     *
     * @param shell The shell, with a project.
     */
    static void show(EditorShell shell)
    {
        final Component parent = shell.getLayout().getComponent();
        final JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), "Open a file");
        dialog.setModal(true);
        final QuickOpen search = new QuickOpen(shell.getWorkspace(), dialog::dispose);
        dialog.add(search.getComponent());
        dialog.setSize(UIScale.scale(WIDTH), UIScale.scale(HEIGHT));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
        if (search.getChosen() != null)
        {
            shell.openFile(search.getChosen());
        }
    }

    /** The workspace. */
    private final Workspace workspace;
    /** Leaves the search. */
    private final Runnable leave;
    /** The filter. */
    private final ProjectFilter filter = new ProjectFilter();
    /** The field. */
    private final JTextField field = Widgets.search(NAME_FIELD, "Name, folder or kind of the file");
    /** The files listed. */
    private final DefaultListModel<ProjectFile> model = new DefaultListModel<>();
    /** The list. */
    private final JList<ProjectFile> list = new JList<>(model);
    /** The panel. */
    private final JPanel panel = Panes.stack(field, Panes.scroll(list), null);
    /** The file chosen, {@code null} for none. */
    private File chosen;

    /**
     * Creates the search.
     *
     * @param workspace The workspace.
     * @param leave Leaves the search.
     */
    QuickOpen(Workspace workspace, Runnable leave)
    {
        super();
        this.workspace = workspace;
        this.leave = leave;
        list.setName(NAME_LIST);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFocusable(false);
        list.setCellRenderer(new FileCells(workspace));
        Widgets.onText(field, this::update);
        Widgets.onKey(field, KeyEvent.VK_DOWN, () -> move(1));
        Widgets.onKey(field, KeyEvent.VK_UP, () -> move(-1));
        Widgets.onKey(field, KeyEvent.VK_ENTER, this::choose);
        Widgets.onKey(field, KeyEvent.VK_ESCAPE, leave);
        list.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent event)
            {
                choose();
            }
        });
        update();
    }

    /**
     * Moves the selection.
     *
     * @param delta The number of files.
     */
    void move(int delta)
    {
        if (!model.isEmpty())
        {
            final int index = Math.clamp(list.getSelectedIndex() + (long) delta, 0, model.size() - 1);
            list.setSelectedIndex(index);
            list.ensureIndexIsVisible(index);
        }
    }

    /**
     * Chooses the file selected and leaves, if any.
     */
    void choose()
    {
        final ProjectFile selected = list.getSelectedValue();
        if (selected != null)
        {
            chosen = selected.file();
            leave.run();
        }
    }

    /**
     * Returns the file chosen.
     *
     * @return The file, {@code null} for none.
     */
    File getChosen()
    {
        return chosen;
    }

    /**
     * Returns the files listed.
     *
     * @return The list.
     */
    JList<ProjectFile> getList()
    {
        return list;
    }

    /**
     * Returns the field.
     *
     * @return The field.
     */
    JTextField getField()
    {
        return field;
    }

    /**
     * Returns the component.
     *
     * @return The panel.
     */
    JComponent getComponent()
    {
        return panel;
    }

    /**
     * Lists the files that hold the words typed.
     */
    private void update()
    {
        filter.getWords().setText(field.getText());
        model.clear();
        final FormatData formats = workspace.getRegistry().getFormatData();
        final List<ProjectFile> found = new ArrayList<>();
        for (final ProjectFile file : workspace.getFiles())
        {
            final String path = ProjectPaths.getName(workspace.getFolders(), file.file());
            if (formats.getKind(file.format()) != FormatKind.TECHNICAL && filter.accepts(file, path, formats))
            {
                found.add(file);
            }
        }
        found.sort(Comparator.comparing(file -> Boolean.valueOf(!filter.getWords()
                                                                       .matches(FileNames.getInFolder(file.file())))));
        model.addAll(found.subList(0, Math.min(LIMIT, found.size())));
        list.setSelectedIndex(0);
    }
}
