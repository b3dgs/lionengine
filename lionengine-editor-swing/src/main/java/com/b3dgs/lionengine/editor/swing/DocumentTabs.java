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
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JTabbedPane;

import com.formdev.flatlaf.FlatClientProperties;

/**
 * The tabs of the documents of the window: one tab per file, its icon the kind of the file, its title the file name,
 * marked by a leading {@code *} when its document is changed; the close button of a tab asks the shell to close it.
 */
final class DocumentTabs
{
    /** The mark of a changed document. */
    static final String CHANGED = "*";

    /** The tabs. */
    private final JTabbedPane pane = new JTabbedPane();
    /** The file of each tab, by index. */
    private final List<File> files = new ArrayList<>();

    /**
     * Creates the tabs.
     *
     * @param closer Asks to close the file of a tab (never {@code null}).
     */
    DocumentTabs(Consumer<File> closer)
    {
        super();
        pane.setName("tabs");
        pane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_CLOSABLE, Boolean.TRUE);
        pane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_CLOSE_TOOLTIPTEXT, "Close");
        pane.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        final BiConsumer<JTabbedPane, Integer> close = (tabs, index) -> closer.accept(files.get(index.intValue()));
        pane.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_CLOSE_CALLBACK, close);
    }

    /**
     * Adds the tab of a file and selects it.
     *
     * @param file The file, not shown yet.
     * @param title The title.
     * @param tooltip The tooltip.
     * @param content The content.
     */
    void add(File file, String title, String tooltip, JComponent content)
    {
        files.add(file);
        pane.addTab(title, null, content, tooltip);
        pane.setSelectedIndex(files.size() - 1);
    }

    /**
     * Tells whether a file is shown in a tab.
     *
     * @param file The file.
     * @return {@code true} if it has a tab.
     */
    boolean contains(File file)
    {
        return indexOf(file) >= 0;
    }

    /**
     * Selects the tab of a file.
     *
     * @param file A file shown.
     */
    void select(File file)
    {
        pane.setSelectedIndex(indexOf(file));
    }

    /**
     * Sets the title of the tab of a file.
     *
     * @param file A file shown.
     * @param title The title.
     */
    void setTitle(File file, String title)
    {
        pane.setTitleAt(indexOf(file), title);
    }

    /**
     * Sets the icon of the tab of a file.
     *
     * @param file A file shown.
     * @param icon The icon.
     */
    void setIcon(File file, Icon icon)
    {
        pane.setIconAt(indexOf(file), icon);
    }

    /**
     * Sets the title and the content of the tab of a file.
     *
     * @param file A file shown.
     * @param title The title.
     * @param content The content.
     */
    void update(File file, String title, JComponent content)
    {
        final int index = indexOf(file);
        pane.setTitleAt(index, title);
        pane.setComponentAt(index, content);
    }

    /**
     * Removes the tab of a file, if any.
     *
     * @param file The file.
     */
    void remove(File file)
    {
        final int index = indexOf(file);
        if (index >= 0)
        {
            files.remove(index);
            pane.removeTabAt(index);
        }
    }

    /**
     * Removes every tab.
     */
    void clear()
    {
        files.clear();
        pane.removeAll();
    }

    /**
     * Returns the file of the tab shown.
     *
     * @return The file, {@code null} when no tab is shown.
     */
    File getShown()
    {
        final int index = pane.getSelectedIndex();
        return index < 0 ? null : files.get(index);
    }

    /**
     * Returns the files shown, in the order of the tabs.
     *
     * @return The files (a copy).
     */
    List<File> getFiles()
    {
        return new ArrayList<>(files);
    }

    /**
     * Returns the title of the tab of a file.
     *
     * @param file A file shown.
     * @return The title.
     */
    String getTitle(File file)
    {
        return pane.getTitleAt(indexOf(file));
    }

    /**
     * Returns the content of the tab of a file.
     *
     * @param file A file shown.
     * @return The content.
     */
    JComponent getContent(File file)
    {
        return (JComponent) pane.getComponentAt(indexOf(file));
    }

    /**
     * Returns the component.
     *
     * @return The tabbed pane.
     */
    JTabbedPane getComponent()
    {
        return pane;
    }

    /**
     * Returns the index of the tab of a file.
     *
     * @param file The file.
     * @return The index, {@code -1} if none.
     */
    private int indexOf(File file)
    {
        int index = -1;
        for (int i = 0; i < files.size() && index < 0; i++)
        {
            if (files.get(i).equals(file))
            {
                index = i;
            }
        }
        return index;
    }
}
