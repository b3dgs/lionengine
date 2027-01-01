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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.WorkspaceChange;
import com.b3dgs.lionengine.editor.WorkspaceListener;

/**
 * The files a level tab changes, the level first, and the order of their changes: Undo and Redo of the tab take the
 * last change whatever its file (ADR-0631). The shell tells it the changes of the workspace before it shows them.
 */
final class TabHistory implements WorkspaceListener
{
    /** The workspace. */
    private final Workspace workspace;
    /** The files of the tab, its own first. */
    private final List<File> files = new ArrayList<>();
    /** The number of groups each file could undo at its last change. */
    private final Map<File, Integer> counts = new HashMap<>();
    /** The file of each group that can be undone, in the order of the changes. */
    private final List<File> done = new ArrayList<>();
    /** The file of each group that can be redone, the next one last. */
    private final List<File> undone = new ArrayList<>();
    /** {@code true} while a group is redone. */
    private boolean redoing;

    /**
     * Creates the history of a tab.
     *
     * @param workspace The workspace (never {@code null}).
     * @param file The file of the tab, opened (never {@code null}).
     */
    TabHistory(Workspace workspace, File file)
    {
        super();

        this.workspace = workspace;
        add(file);
    }

    /**
     * Adds a file changed by a tool of the tab; nothing for a file already there.
     *
     * @param file The file, opened as a document.
     */
    void add(File file)
    {
        if (!contains(file))
        {
            files.add(file);
            final int count = getCount(file);
            counts.put(file, Integer.valueOf(count));
            for (int i = 0; i < count; i++)
            {
                done.add(0, file);
            }
        }
    }

    /**
     * Tells whether a file is one of the tab.
     *
     * @param file The file.
     * @return {@code true} for the file of the tab and those its tools changed.
     */
    boolean contains(File file)
    {
        return counts.containsKey(file);
    }

    /**
     * Returns the files of the tab.
     *
     * @return The view of the files, the one of the tab first.
     */
    List<File> getFiles()
    {
        return Collections.unmodifiableList(files);
    }

    /**
     * Tells whether a file of the tab is changed.
     *
     * @return {@code true} if a document differs from its file.
     */
    boolean isChanged()
    {
        boolean changed = false;
        for (int i = 0; i < files.size(); i++)
        {
            changed = changed || workspace.getDocument(files.get(i)) != null && workspace.isChanged(files.get(i));
        }
        return changed;
    }

    /**
     * Tells whether a change can be undone.
     *
     * @return {@code true} if a file has a group to undo.
     */
    boolean canUndo()
    {
        return !done.isEmpty();
    }

    /**
     * Tells whether a change can be redone.
     *
     * @return {@code true} if a file has a group to redo.
     */
    boolean canRedo()
    {
        return !undone.isEmpty();
    }

    /**
     * Undoes the last change of the tab; nothing without one.
     */
    void undo()
    {
        if (canUndo())
        {
            workspace.undo(done.get(done.size() - 1));
        }
    }

    /**
     * Redoes the last change undone; nothing without one.
     */
    void redo()
    {
        if (canRedo())
        {
            redoing = true;
            try
            {
                workspace.redo(undone.get(undone.size() - 1));
            }
            finally
            {
                redoing = false;
            }
        }
    }

    /**
     * Returns the number of groups a file can undo.
     *
     * @param file The file.
     * @return The number, {@code 0} for a file without a document.
     */
    private int getCount(File file)
    {
        final EditDocument document = workspace.getDocument(file);
        return document == null ? 0 : document.getUndoCount();
    }

    /**
     * Forgets the groups of a file whose document was opened again or closed.
     *
     * @param file The file.
     */
    private void forget(File file)
    {
        done.removeIf(file::equals);
        undone.removeIf(file::equals);
        counts.put(file, Integer.valueOf(0));
    }

    /**
     * Follows a change of a file of the tab: a group added, undone or redone; a group merged in the last one, such as a
     * held gesture, changes no order.
     *
     * @param file The file.
     */
    private void follow(File file)
    {
        final int before = counts.get(file).intValue();
        final int count = getCount(file);
        counts.put(file, Integer.valueOf(count));
        if (count < before)
        {
            done.remove(done.lastIndexOf(file));
            undone.add(file);
        }
        else if (redoing)
        {
            done.add(file);
            undone.remove(undone.size() - 1);
        }
        else
        {
            undone.clear();
            if (count > before)
            {
                done.add(file);
            }
        }
    }

    @Override
    public void notifyWorkspaceChanged(WorkspaceChange change, File file)
    {
        if (contains(file))
        {
            if (change == WorkspaceChange.CHANGED)
            {
                follow(file);
            }
            else if (change == WorkspaceChange.RELOADED || change == WorkspaceChange.CLOSED)
            {
                forget(file);
            }
        }
    }
}
