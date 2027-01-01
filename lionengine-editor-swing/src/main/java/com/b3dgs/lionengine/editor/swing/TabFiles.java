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
import java.util.function.Function;
import java.util.function.Supplier;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.WorkspaceChange;
import com.b3dgs.lionengine.editor.WorkspaceListener;

/**
 * The files the tabs of the shell change: a tab changes its own file, and those the tools of the game opened in it
 * ({@link TabHistory}, ADR-0631). Undo, Redo, Save, Close and the star of the title are of them all.
 */
final class TabFiles implements WorkspaceListener
{
    /** The tabs. */
    private final DocumentTabs tabs;
    /** Gives the workspace opened. */
    private final Supplier<Workspace> source;

    /**
     * Creates the files of the tabs.
     *
     * @param tabs The tabs.
     * @param source Gives the workspace opened.
     */
    TabFiles(DocumentTabs tabs, Supplier<Workspace> source)
    {
        super();

        this.tabs = tabs;
        this.source = source;
    }

    /**
     * Tells whether a change of a tab can be undone.
     *
     * @param file The file of the tab, opened as a document.
     * @return {@code true} if one of its files has a group to undo.
     */
    boolean canUndo(File file)
    {
        final TabHistory history = getHistory(file);
        return history == null ? source.get().getDocument(file).canUndo() : history.canUndo();
    }

    /**
     * Tells whether a change of a tab can be redone.
     *
     * @param file The file of the tab, opened as a document.
     * @return {@code true} if one of its files has a group to redo.
     */
    boolean canRedo(File file)
    {
        final TabHistory history = getHistory(file);
        return history == null ? source.get().getDocument(file).canRedo() : history.canRedo();
    }

    /**
     * Undoes the last change of a tab.
     *
     * @param file The file of the tab, opened as a document.
     */
    void undo(File file)
    {
        final TabHistory history = getHistory(file);
        if (history == null)
        {
            source.get().undo(file);
        }
        else
        {
            history.undo();
        }
    }

    /**
     * Redoes the last change undone in a tab.
     *
     * @param file The file of the tab, opened as a document.
     */
    void redo(File file)
    {
        final TabHistory history = getHistory(file);
        if (history == null)
        {
            source.get().redo(file);
        }
        else
        {
            history.redo();
        }
    }

    /**
     * Tells whether a tab has changes to save.
     *
     * @param file The file of the tab, opened as a document.
     * @return {@code true} if one of its documents differs from its file.
     */
    boolean isChanged(File file)
    {
        return !getChanged(file).isEmpty();
    }

    /**
     * Returns the files a save of a tab writes.
     *
     * @param file The file of the tab.
     * @return The files of the tab whose document differs from them; empty for none.
     */
    List<File> getChanged(File file)
    {
        final List<File> changed = new ArrayList<>();
        for (final File one : getFiles(file))
        {
            if (source.get().isChanged(one))
            {
                changed.add(one);
            }
        }
        return changed;
    }

    /**
     * Closes the document of a tab and those its tools opened, without those that have a tab of their own.
     *
     * @param file The file of the tab.
     */
    void close(File file)
    {
        for (final File one : getFiles(file))
        {
            if (one.equals(file) || !tabs.contains(one))
            {
                source.get().close(one);
            }
        }
    }

    /**
     * Shows in the title of a tab the change of a file its tools changed; nothing for another file.
     *
     * @param file The file of the tab.
     * @param other The file changed or saved.
     * @param title Gives the title of a file.
     */
    void showTitle(File file, File other, Function<File, String> title)
    {
        final TabHistory history = getHistory(file);
        if (history != null && history.contains(other) && source.get().getDocument(file) != null)
        {
            tabs.setTitle(file, title.apply(file));
        }
    }

    /**
     * Returns the files of a tab.
     *
     * @param file The file of the tab.
     * @return Its file first, then those its tools changed, each opened as a document.
     */
    private List<File> getFiles(File file)
    {
        final TabHistory history = getHistory(file);
        final List<File> files = new ArrayList<>(history == null ? List.of(file) : history.getFiles());
        files.removeIf(one -> source.get().getDocument(one) == null);
        return files;
    }

    /**
     * Returns the files a tab changes, with the order of their changes.
     *
     * @param file The file of the tab.
     * @return The history, {@code null} when the tab changes its file alone.
     */
    private TabHistory getHistory(File file)
    {
        final PreviewTab tab = tabs.contains(file) ? TabContents.getTab(tabs.getContent(file)) : null;
        return tab == null ? null : tab.getHistory();
    }

    @Override
    public void notifyWorkspaceChanged(WorkspaceChange change, File file)
    {
        for (final File shown : tabs.getFiles())
        {
            final TabHistory history = getHistory(shown);
            if (history != null)
            {
                history.notifyWorkspaceChanged(change, file);
            }
        }
    }
}
