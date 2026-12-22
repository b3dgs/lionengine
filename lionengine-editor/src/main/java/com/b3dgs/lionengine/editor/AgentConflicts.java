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
package com.b3dgs.lionengine.editor;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The files changed on the disk under the edits of an agent (ADR-0416 decision 5, ADR-0469): marked in the list of the
 * files until their document is saved, reloaded or closed, and named in the result of the call that found them.
 */
final class AgentConflicts implements WorkspaceListener
{
    /** The files in conflict. */
    private final Set<File> marked = new HashSet<>();
    /** The files in conflict found by the current call, in order. */
    private final List<File> found = new ArrayList<>();

    /**
     * Creates the conflicts of a session, none at first.
     */
    AgentConflicts()
    {
        super();
    }

    /**
     * Starts a call: it has found no conflict yet.
     */
    void begin()
    {
        found.clear();
    }

    /**
     * Tells whether a file is in conflict.
     *
     * @param file The file.
     * @return {@code true} if it changed on the disk under edits neither saved nor dropped since.
     */
    boolean isMarked(File file)
    {
        return marked.contains(file);
    }

    /**
     * Returns the files the current call found in conflict.
     *
     * @return The files, in the order found.
     */
    List<File> getFound()
    {
        return List.copyOf(found);
    }

    @Override
    public void notifyWorkspaceChanged(WorkspaceChange change, File file)
    {
        if (change == WorkspaceChange.CONFLICT)
        {
            marked.add(file);
            found.add(file);
        }
        else if (change == WorkspaceChange.SAVED
                 || change == WorkspaceChange.RELOADED
                 || change == WorkspaceChange.CLOSED)
        {
            marked.remove(file);
            found.removeIf(file::equals);
        }
    }
}
