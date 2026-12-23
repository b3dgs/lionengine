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

import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.ProjectPaths;

/**
 * The file tree of the window (desktop-editor.md, "The window"): the folders of the project, each data file with its
 * format and a mark when it has a problem; a double click or Enter on a file opens it.
 */
final class ProjectTree
{
    /** The label of a file of no known format. */
    static final String NO_FORMAT = "no format";
    /** The mark of a file with a problem. */
    static final String INVALID = " - invalid";
    /** The clicks of a double click. */
    private static final int DOUBLE_CLICK = 2;
    /** The name of the action of Enter. */
    private static final String OPEN = "open";

    /**
     * Returns the label of a data file.
     *
     * @param file The data file.
     * @return Its name, its format in parentheses, and the mark of a problem.
     */
    static String getLabel(ProjectFile file)
    {
        final String format = file.hasFormat() ? file.format() : NO_FORMAT;
        final String mark = file.hasProblem() ? INVALID : "";
        return file.file().getName() + " (" + format + ")" + mark;
    }

    /** The root, hidden. */
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode();
    /** The model. */
    private final DefaultTreeModel model = new DefaultTreeModel(root);
    /** The tree. */
    private final JTree tree = new JTree(model);
    /** Opens a file. */
    private final Consumer<File> opener;

    /**
     * Creates an empty tree.
     *
     * @param opener Opens a data file chosen (never {@code null}).
     */
    ProjectTree(Consumer<File> opener)
    {
        super();
        this.opener = opener;
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setName("tree");
        tree.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent event)
            {
                if (event.getClickCount() == DOUBLE_CLICK)
                {
                    openSelected();
                }
            }
        });
        tree.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), OPEN);
        tree.getActionMap().put(OPEN, new SwingAction(this::openSelected));
    }

    /**
     * Shows the files of a project.
     *
     * @param folders The folders of the project.
     * @param files The data files, in the order of the workspace.
     */
    void setFiles(List<File> folders, List<ProjectFile> files)
    {
        root.removeAllChildren();
        final Map<File, DefaultMutableTreeNode> nodes = new HashMap<>();
        for (final File folder : folders)
        {
            final DefaultMutableTreeNode node = new DefaultMutableTreeNode(new Entry(folder, folder.getName(), false));
            root.add(node);
            nodes.put(folder, node);
        }
        for (final ProjectFile file : files)
        {
            final File folder = ProjectPaths.getFolder(folders, file.file());
            if (folder != null)
            {
                final DefaultMutableTreeNode parent = getFolderNode(nodes, file.file().getParentFile());
                parent.add(new DefaultMutableTreeNode(new Entry(file.file(), getLabel(file), true)));
            }
        }
        model.reload();
        for (int i = 0; i < tree.getRowCount(); i++)
        {
            tree.expandRow(i);
        }
    }

    /**
     * Removes the files shown.
     */
    void clear()
    {
        root.removeAllChildren();
        model.reload();
    }

    /**
     * Selects a file and opens it, as a double click does.
     *
     * @param file The data file.
     * @return {@code true} if the file is in the tree.
     */
    boolean open(File file)
    {
        final DefaultMutableTreeNode node = find(file);
        if (node != null)
        {
            tree.setSelectionPath(new TreePath(node.getPath()));
            openSelected();
        }
        return node != null;
    }

    /**
     * Returns the labels of the tree, depth first, each indented by two spaces per level.
     *
     * @return The labels.
     */
    String getText()
    {
        final StringBuilder text = new StringBuilder();
        final var nodes = root.preorderEnumeration();
        while (nodes.hasMoreElements())
        {
            final DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            if (node != root)
            {
                text.append("  ".repeat(node.getLevel() - 1)).append(node.getUserObject()).append('\n');
            }
        }
        return text.toString();
    }

    /**
     * Returns the component.
     *
     * @return The tree.
     */
    JTree getComponent()
    {
        return tree;
    }

    /**
     * Opens the data file selected.
     */
    private void openSelected()
    {
        final TreePath path = tree.getSelectionPath();
        if (path != null
            && path.getLastPathComponent() instanceof final DefaultMutableTreeNode node
            && node.getUserObject() instanceof final Entry entry
            && entry.dataFile())
        {
            opener.accept(entry.file());
        }
    }

    /**
     * Finds the node of a data file.
     *
     * @param file The file.
     * @return The node, {@code null} if none.
     */
    private DefaultMutableTreeNode find(File file)
    {
        DefaultMutableTreeNode found = null;
        final var nodes = root.preorderEnumeration();
        while (found == null && nodes.hasMoreElements())
        {
            final DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            if (node.getUserObject() instanceof final Entry entry && entry.dataFile() && entry.file().equals(file))
            {
                found = node;
            }
        }
        return found;
    }

    /**
     * Returns the node of a folder, created with the nodes of its parents below the node of its project folder.
     *
     * @param nodes The nodes of the folders, by folder.
     * @param folder The folder, below a folder of the project.
     * @return The node.
     */
    private static DefaultMutableTreeNode getFolderNode(Map<File, DefaultMutableTreeNode> nodes, File folder)
    {
        final List<File> missing = new ArrayList<>();
        File known = folder;
        while (!nodes.containsKey(known))
        {
            missing.add(known);
            known = known.getParentFile();
        }
        DefaultMutableTreeNode node = nodes.get(known);
        for (int i = missing.size() - 1; i >= 0; i--)
        {
            final File add = missing.get(i);
            final DefaultMutableTreeNode child = new DefaultMutableTreeNode(new Entry(add, add.getName(), false));
            node.add(child);
            nodes.put(add, child);
            node = child;
        }
        return node;
    }

    /**
     * An entry of the tree.
     *
     * @param file The folder or the data file.
     * @param label The label shown.
     * @param dataFile {@code true} for a data file, {@code false} for a folder.
     */
    record Entry(File file, String label, boolean dataFile)
    {
        @Override
        public String toString()
        {
            return label;
        }
    }
}
