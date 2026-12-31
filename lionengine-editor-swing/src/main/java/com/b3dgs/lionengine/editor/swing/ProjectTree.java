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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.ToolTipManager;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

import com.b3dgs.lionengine.editor.ProjectFile;

/**
 * The file tree of the project panel (desktop-editor.md, "The project panel"): the data files shown under their
 * folders or their kinds, each with its picture or the icon of its kind and a mark when it has a problem; a double
 * click or Enter on a file opens it. The entries folded stay folded when the files are shown again.
 */
final class ProjectTree
{
    /** The files above which the tree starts folded. */
    static final int UNFOLDED = 60;
    /** The clicks of a double click. */
    private static final int DOUBLE_CLICK = 2;
    /** The name of the action of Enter. */
    private static final String OPEN = "open";

    /** The root, hidden. */
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode();
    /** The model. */
    private final DefaultTreeModel model = new DefaultTreeModel(root);
    /** The tree. */
    private final JTree tree = new JTree(model);
    /** Opens a file. */
    private final Consumer<File> opener;
    /** The keys of the entries unfolded, {@code null} before the first files of a project. */
    private Set<Object> unfoldedKeys;
    /** Whether every entry is unfolded for a search, the entries unfolded before it kept. */
    private boolean searching;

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
        tree.getAccessibleContext().setAccessibleName("Files of the project");
        ToolTipManager.sharedInstance().registerComponent(tree);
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
     * Shows the files of a project, the entries folded and the selection kept.
     *
     * @param nodes The builder of the nodes.
     * @param files The data files shown, in the order of the workspace.
     * @param byKind {@code true} to show them under their kinds, {@code false} under their folders.
     * @param search {@code true} while a text is searched: every entry is unfolded.
     */
    void setFiles(TreeNodes nodes, List<ProjectFile> files, boolean byKind, boolean search)
    {
        if (unfoldedKeys != null && !searching)
        {
            unfoldedKeys = getUnfolded();
        }
        final Object selected = getSelectedKey();
        root.removeAllChildren();
        if (byKind)
        {
            nodes.addByKind(root, files);
        }
        else
        {
            nodes.addByFolder(root, files);
        }
        model.reload();
        searching = search;
        unfoldKept(byKind ? 0 : 1, files.size());
        selectKey(selected);
    }

    /**
     * Forgets the entries unfolded: another project is shown next.
     */
    void clear()
    {
        unfoldedKeys = null;
        searching = false;
        root.removeAllChildren();
        model.reload();
    }

    /**
     * Unfolds every entry.
     */
    void expandAll()
    {
        for (int i = 0; i < tree.getRowCount(); i++)
        {
            tree.expandRow(i);
        }
    }

    /**
     * Folds every entry.
     */
    void collapseAll()
    {
        for (int i = tree.getRowCount() - 1; i >= 0; i--)
        {
            tree.collapseRow(i);
        }
    }

    /**
     * Selects a file, its folders unfolded.
     *
     * @param file The data file.
     * @return {@code true} if the file is in the tree.
     */
    boolean select(File file)
    {
        final DefaultMutableTreeNode node = find(file);
        if (node != null)
        {
            final TreePath path = new TreePath(node.getPath());
            tree.setSelectionPath(path);
            tree.scrollPathToVisible(path);
        }
        return node != null;
    }

    /**
     * Selects a file and opens it, as a double click does.
     *
     * @param file The data file.
     * @return {@code true} if the file is in the tree.
     */
    boolean open(File file)
    {
        final boolean found = select(file);
        if (found)
        {
            openSelected();
        }
        return found;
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
     * Returns the data file selected.
     *
     * @return The file, {@code null} if none.
     */
    File getSelected()
    {
        final TreePath path = tree.getSelectionPath();
        final TreeEntry entry = path == null ? null : getEntry(path);
        return entry == null || !entry.isData() ? null : entry.file();
    }

    /**
     * Opens the data file selected.
     */
    void openSelected()
    {
        final File selected = getSelected();
        if (selected != null)
        {
            opener.accept(selected);
        }
    }

    /**
     * Returns the entry of a path.
     *
     * @param path The path.
     * @return Its last entry.
     */
    private static TreeEntry getEntry(TreePath path)
    {
        return (TreeEntry) ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
    }

    /**
     * Returns the key of the entry selected.
     *
     * @return The key, {@code null} for none.
     */
    private Object getSelectedKey()
    {
        final TreePath selection = tree.getSelectionPath();
        return selection == null ? null : getEntry(selection).key();
    }

    /**
     * Selects an entry, if it is shown.
     *
     * @param key The key of the entry, {@code null} for none.
     */
    private void selectKey(Object key)
    {
        final DefaultMutableTreeNode node = key == null ? null : find(key);
        if (node != null)
        {
            tree.setSelectionPath(new TreePath(node.getPath()));
        }
    }

    /**
     * Unfolds the entries: each one while a text is searched and for a small project, else those unfolded before.
     *
     * @param depth The depth of the entries unfolded in a project shown first.
     * @param count The number of files.
     */
    private void unfoldKept(int depth, int count)
    {
        if (searching || unfoldedKeys == null && count <= UNFOLDED)
        {
            expandAll();
        }
        else
        {
            unfold(depth);
        }
        if (unfoldedKeys == null)
        {
            unfoldedKeys = getUnfolded();
        }
    }

    /**
     * Returns the keys of the entries unfolded.
     *
     * @return The keys.
     */
    private Set<Object> getUnfolded()
    {
        final Set<Object> keys = new HashSet<>();
        for (int i = 0; i < tree.getRowCount(); i++)
        {
            if (tree.isExpanded(i))
            {
                keys.add(getEntry(tree.getPathForRow(i)).key());
            }
        }
        return keys;
    }

    /**
     * Unfolds the entries unfolded before, or the first ones of a project shown for the first time.
     *
     * @param depth The number of levels unfolded the first time.
     */
    private void unfold(int depth)
    {
        for (int i = 0; i < tree.getRowCount(); i++)
        {
            final TreePath path = tree.getPathForRow(i);
            if (unfoldedKeys == null ? path.getPathCount() <= depth + 1 : unfoldedKeys.contains(getEntry(path).key()))
            {
                tree.expandRow(i);
            }
        }
    }

    /**
     * Finds the node of an entry.
     *
     * @param key The key of the entry ({@link TreeEntry#key()}).
     * @return The node, {@code null} if none.
     */
    private DefaultMutableTreeNode find(Object key)
    {
        DefaultMutableTreeNode found = null;
        final var nodes = root.preorderEnumeration();
        while (found == null && nodes.hasMoreElements())
        {
            final DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
            if (node.getUserObject() instanceof final TreeEntry entry && key.equals(entry.key()))
            {
                found = node;
            }
        }
        return found;
    }
}
