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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.function.Function;

import javax.swing.Icon;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;

import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ProjectFile;

/**
 * Draws the entries of the file tree: the picture of a file or the icon of its kind, a folder, a kind; a file with a
 * problem in red with a mark; its path, its format and its problem in its tool tip.
 */
@SuppressWarnings("serial")
final class TreeCells extends DefaultTreeCellRenderer
{
    /** Gives the picture of a data file, {@code null} for none. */
    private final transient Function<ProjectFile, Icon> pictures;
    /** Gives the name of the format of a data file. */
    private final transient Function<ProjectFile, String> formats;
    /** Whether the file drawn has a problem. */
    private boolean problem;

    /**
     * Creates the renderer.
     *
     * @param pictures Gives the picture of a data file, {@code null} for none.
     * @param formats Gives the name of the format of a data file.
     */
    TreeCells(Function<ProjectFile, Icon> pictures, Function<ProjectFile, String> formats)
    {
        super();
        this.pictures = pictures;
        this.formats = formats;
    }

    /**
     * Returns the icon of a kind of files.
     *
     * @param kind The kind.
     * @return The icon.
     */
    static EditorIcon getIcon(FormatKind kind)
    {
        return EditorIcon.valueOf(kind.name());
    }

    /**
     * Returns the tool tip of an entry.
     *
     * @param entry The entry.
     * @return The path, the format and the problem of a data file, {@code null} for a kind.
     */
    String getTip(TreeEntry entry)
    {
        final StringBuilder tip = new StringBuilder();
        if (entry.file() != null)
        {
            tip.append("<html>").append(escape(entry.file().getPath()));
        }
        if (entry.isData())
        {
            tip.append("<br>").append(escape(formats.apply(entry.data())));
        }
        if (entry.isData() && entry.data().hasProblem())
        {
            tip.append("<br><b>").append(escape(entry.data().problem().message())).append("</b>");
        }
        return tip.isEmpty() ? null : tip.toString();
    }

    /**
     * Writes a text in HTML.
     *
     * @param text The text, {@code null} for none.
     * @return The text, its signs escaped.
     */
    private static String escape(String text)
    {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;");
    }

    /**
     * Shows an entry.
     *
     * @param entry The entry.
     * @param selected {@code true} if selected.
     */
    private void show(TreeEntry entry, boolean selected)
    {
        final Icon icon;
        if (entry.isData())
        {
            final Icon picture = pictures.apply(entry.data());
            icon = picture == null ? getIcon(entry.kind()) : picture;
        }
        else
        {
            icon = entry.kind() == null ? EditorIcon.FOLDER : getIcon(entry.kind());
        }
        setIcon(icon);
        setToolTipText(getTip(entry));
        problem = entry.isData() && entry.data().hasProblem();
        if (problem && !selected)
        {
            setForeground(EditorIcon.ERROR.getColor(true));
        }
        getAccessibleContext().setAccessibleName(problem ? entry.label() + ", with a problem" : entry.label());
    }

    @Override
    public Component getTreeCellRendererComponent(JTree tree,
                                                  Object value,
                                                  boolean selected,
                                                  boolean expanded,
                                                  boolean leaf,
                                                  int row,
                                                  boolean focused)
    {
        super.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, focused);
        if (value instanceof final DefaultMutableTreeNode node && node.getUserObject() instanceof final TreeEntry entry)
        {
            show(entry, selected);
        }
        return this;
    }

    @Override
    protected void paintComponent(Graphics graphics)
    {
        super.paintComponent(graphics);
        if (problem)
        {
            final int half = EditorIcon.ERROR.getIconWidth() / 2;
            final Graphics mark = graphics.create();
            mark.translate(half, half);
            ((Graphics2D) mark).scale(1.0 / 2.0, 1.0 / 2.0);
            EditorIcon.ERROR.paintIcon(this, mark, 0, 0);
            mark.dispose();
        }
    }
}
