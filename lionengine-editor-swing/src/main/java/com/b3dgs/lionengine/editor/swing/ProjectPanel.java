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

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;

import com.b3dgs.lionengine.editor.FormatData;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.ProjectPaths;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * The project panel of the window (desktop-editor.md, "The project panel", ADR-0630): a search field, the filter of
 * the kinds of files, the grouping by folder or by kind, the file tree, and the number of files shown. The kinds
 * hidden and the grouping are kept in the editor's state.
 */
final class ProjectPanel
{
    /** The name of the search field. */
    static final String NAME_SEARCH = "searchFiles";
    /** The name of the button of the filter. */
    static final String NAME_FILTER = "filterKinds";
    /** The name of the toggle of the grouping. */
    static final String NAME_GROUP = "groupKinds";
    /** The name of the number of files shown. */
    static final String NAME_COUNT = "countFiles";
    /** The gap around the parts, in pixels. */
    private static final int GAP = 4;

    /** The editor's state. */
    private final EditorState state;
    /** The pictures of the files. */
    private final Thumbnails thumbnails;
    /** What is shown. */
    private final ProjectFilter filter = new ProjectFilter();
    /** The tree. */
    private final ProjectTree tree;
    /** The search field. */
    private final JTextField search = Widgets.search(NAME_SEARCH, "Search files");
    /** The toggle of the grouping. */
    private final JToggleButton group;
    /** The number of files shown. */
    private final JLabel count = new JLabel(" ");
    /** The panel. */
    private final JPanel panel;
    /** The project, {@code null} for none. */
    private Workspace workspace;
    /** The files listed last, {@code null} for none. */
    private List<ProjectFile> listed;

    /**
     * Creates the panel, without a project.
     *
     * @param state The editor's state.
     * @param thumbnails The pictures of the files.
     * @param opener Opens a data file chosen.
     */
    ProjectPanel(EditorState state, Thumbnails thumbnails, Consumer<File> opener)
    {
        super();
        this.state = state;
        this.thumbnails = thumbnails;
        tree = new ProjectTree(opener);
        tree.getComponent().setCellRenderer(new TreeCells(file -> thumbnails.get(workspace, file), this::getFormat));
        group = Widgets.toggle(NAME_GROUP, EditorIcon.GROUP, "Group the files by kind", state.isGrouped());
        count.setName(NAME_COUNT);
        count.setBorder(BorderFactory.createEmptyBorder(GAP, GAP * 2, GAP, GAP));
        panel = Panes.stack(createHeader(), Panes.scroll(tree.getComponent()), count);
    }

    /**
     * Binds the actions of the panel.
     *
     * @return The panel.
     */
    ProjectPanel bind()
    {
        Widgets.onText(search, this::searched);
        group.addActionListener(event ->
        {
            state.setGrouped(group.isSelected());
            update();
        });
        return this;
    }

    /**
     * Shows a project.
     *
     * @param shown The workspace, {@code null} for none.
     */
    void setProject(Workspace shown)
    {
        workspace = shown;
        listed = null;
        search.setText("");
        filter.getWords().setText("");
        thumbnails.clear();
        tree.clear();
        refresh();
    }

    /**
     * Shows the files of the project again when their list, a format or a problem changed.
     */
    void refresh()
    {
        if (workspace != null && !workspace.getFiles().equals(listed))
        {
            listed = new ArrayList<>(workspace.getFiles());
            update();
        }
    }

    /**
     * Shows the files the filter accepts.
     */
    void update()
    {
        if (workspace != null)
        {
            filter.setHidden(state.getHiddenKinds());
            final FormatData formats = workspace.getRegistry().getFormatData();
            final List<File> folders = workspace.getFolders();
            final List<ProjectFile> shown = new ArrayList<>();
            for (final ProjectFile file : workspace.getFiles())
            {
                if (filter.accepts(file, ProjectPaths.getName(folders, file.file()), formats))
                {
                    shown.add(file);
                }
            }
            tree.setFiles(new TreeNodes(folders, formats), shown, state.isGrouped(), filter.getWords().isSearching());
            final int all = workspace.getFiles().size();
            final int left = all - shown.size();
            count.setText(shown.size() + (shown.size() == 1 ? " file" : " files")
                          + (left == 0 ? "" : ", " + left + " hidden by the filter"));
        }
    }

    /**
     * Shows the files of one kind only, or of every kind but the technical ones.
     *
     * @param kind The kind, {@code null} for every kind.
     */
    void showKind(FormatKind kind)
    {
        for (final FormatKind each : FormatKind.values())
        {
            state.setHidden(each, kind == null ? each == FormatKind.TECHNICAL : each != kind);
        }
        update();
    }

    /**
     * Puts the focus in the search field, its text selected.
     */
    void focusSearch()
    {
        search.requestFocusInWindow();
        search.selectAll();
    }

    /**
     * Counts the files of each kind of the project.
     *
     * @return The number of files, by kind that has one.
     */
    Map<FormatKind, Integer> countKinds()
    {
        return KindsMenu.count(workspace);
    }

    /**
     * Returns the file tree.
     *
     * @return The tree.
     */
    ProjectTree getTree()
    {
        return tree;
    }

    /**
     * Returns the search field.
     *
     * @return The field.
     */
    JTextField getSearch()
    {
        return search;
    }

    /**
     * Returns the text of the number of files shown.
     *
     * @return The text.
     */
    String getCount()
    {
        return count.getText();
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
     * Returns the name of the format of a file.
     *
     * @param file The file.
     * @return The name.
     */
    private String getFormat(ProjectFile file)
    {
        return workspace.getRegistry().getFormatData().getLabel(file.format());
    }

    /**
     * Shows the files that match the text typed.
     */
    private void searched()
    {
        if (filter.getWords().setText(search.getText()))
        {
            update();
        }
    }

    /**
     * Creates the search field and the buttons above the tree.
     *
     * @return The header.
     */
    private JComponent createHeader()
    {
        final JButton kinds = Widgets.button(NAME_FILTER, EditorIcon.FILTER, "Choose the kinds of files shown");
        kinds.addActionListener(event -> KindsMenu.create(this, state).show(kinds, 0, kinds.getHeight()));
        final JButton expand = Widgets.button("expandFiles", EditorIcon.EXPAND, "Unfold every folder");
        expand.addActionListener(event -> tree.expandAll());
        final JButton collapse = Widgets.button("collapseFiles", EditorIcon.COLLAPSE, "Fold every folder");
        collapse.addActionListener(event -> tree.collapseAll());
        return Panes.line(search, Panes.bar(kinds, group, expand, collapse));
    }
}
