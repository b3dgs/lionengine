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
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.tree.DefaultMutableTreeNode;

import com.b3dgs.lionengine.editor.FormatData;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.ProjectPaths;

/**
 * Builds the nodes of the file tree (desktop-editor.md, "The project panel", ADR-0630): the files under their
 * folders, the folders first, a folder that holds one folder and nothing else joined with it; or the files under
 * their kind. A folder or a kind without a file shown is left out, but the folders of the project.
 */
final class TreeNodes
{
    /** The separator of the folders joined. */
    private static final String SEPARATOR = "/";

    /** The folders of the project. */
    private final List<File> folders;
    /** The kinds of the formats. */
    private final FormatData formats;

    /**
     * Creates the builder of the nodes of a project.
     *
     * @param folders The folders of the project.
     * @param formats The kinds of the formats.
     */
    TreeNodes(List<File> folders, FormatData formats)
    {
        super();
        this.folders = folders;
        this.formats = formats;
    }

    /**
     * Adds the files under their folders.
     *
     * @param root The root.
     * @param files The files shown, in the order of the workspace.
     */
    void addByFolder(DefaultMutableTreeNode root, List<ProjectFile> files)
    {
        final Map<File, DefaultMutableTreeNode> nodes = new HashMap<>();
        for (final File folder : folders)
        {
            final DefaultMutableTreeNode node = node(TreeEntry.ofFolder(folder, folder.getName()));
            root.add(node);
            nodes.put(folder, node);
        }
        for (final ProjectFile file : files)
        {
            if (ProjectPaths.getFolder(folders, file.file()) != null)
            {
                getFolderNode(nodes, file.file().getParentFile()).add(toNode(file, FileNames.getShort(file.file())));
            }
        }
        for (int i = 0; i < root.getChildCount(); i++)
        {
            arrange((DefaultMutableTreeNode) root.getChildAt(i));
        }
    }

    /**
     * Adds the files under their kinds, in the order of {@link FormatKind}, by name in each.
     *
     * @param root The root.
     * @param files The files shown.
     */
    void addByKind(DefaultMutableTreeNode root, List<ProjectFile> files)
    {
        final Map<FormatKind, List<ProjectFile>> kinds = new EnumMap<>(FormatKind.class);
        for (final ProjectFile file : files)
        {
            kinds.computeIfAbsent(formats.getKind(file.format()), kind -> new ArrayList<>()).add(file);
        }
        for (final Map.Entry<FormatKind, List<ProjectFile>> kind : kinds.entrySet())
        {
            final DefaultMutableTreeNode node = node(TreeEntry.ofKind(kind.getKey(), kind.getValue().size()));
            root.add(node);
            final List<DefaultMutableTreeNode> children = new ArrayList<>();
            for (final ProjectFile file : kind.getValue())
            {
                children.add(toNode(file, FileNames.getUnique(kind.getValue(), file.file())));
            }
            children.sort(Comparator.comparing(child -> child.toString().toLowerCase(Locale.ROOT)));
            children.forEach(node::add);
        }
    }

    /**
     * Puts the folders of a node before its files, and joins those that hold one folder and nothing else.
     *
     * @param node The node of a folder.
     */
    private static void arrange(DefaultMutableTreeNode node)
    {
        final List<DefaultMutableTreeNode> under = new ArrayList<>();
        final List<DefaultMutableTreeNode> files = new ArrayList<>();
        for (int i = 0; i < node.getChildCount(); i++)
        {
            final DefaultMutableTreeNode child = (DefaultMutableTreeNode) node.getChildAt(i);
            if (((TreeEntry) child.getUserObject()).isData())
            {
                files.add(child);
            }
            else
            {
                under.add(join(child));
            }
        }
        node.removeAllChildren();
        for (final DefaultMutableTreeNode folder : under)
        {
            arrange(folder);
            node.add(folder);
        }
        files.forEach(node::add);
    }

    /**
     * Joins a folder with the folder it holds, while it holds nothing else.
     *
     * @param folder The node of the folder.
     * @return The node of the last folder, its label the names joined.
     */
    private static DefaultMutableTreeNode join(DefaultMutableTreeNode folder)
    {
        DefaultMutableTreeNode last = folder;
        final StringBuilder label = new StringBuilder(folder.toString());
        while (last.getChildCount() == 1
               && last.getFirstChild() instanceof final DefaultMutableTreeNode only
               && !((TreeEntry) only.getUserObject()).isData())
        {
            label.append(SEPARATOR).append(only);
            last = only;
        }
        last.setUserObject(TreeEntry.ofFolder(((TreeEntry) last.getUserObject()).file(), label.toString()));
        return last;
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
        DefaultMutableTreeNode found = nodes.get(known);
        for (int i = missing.size() - 1; i >= 0; i--)
        {
            final File add = missing.get(i);
            final DefaultMutableTreeNode child = node(TreeEntry.ofFolder(add, add.getName()));
            found.add(child);
            nodes.put(add, child);
            found = child;
        }
        return found;
    }

    /**
     * Creates the node of a data file.
     *
     * @param file The file.
     * @param label Its label.
     * @return The node.
     */
    private DefaultMutableTreeNode toNode(ProjectFile file, String label)
    {
        return node(new TreeEntry(file.file(), formats.getKind(file.format()), file, label));
    }

    /**
     * Creates a node.
     *
     * @param entry The entry.
     * @return The node.
     */
    private static DefaultMutableTreeNode node(TreeEntry entry)
    {
        return new DefaultMutableTreeNode(entry);
    }
}
