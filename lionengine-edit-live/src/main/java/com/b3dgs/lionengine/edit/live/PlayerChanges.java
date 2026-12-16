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
package com.b3dgs.lionengine.edit.live;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.b3dgs.lionengine.edit.JournalGroup;

/**
 * The changes a player made to one document since the player editor opened it, as its patch will hold them: the groups
 * of the patch kept when the document was opened, then the groups applied, an undo taking its groups out and a redo
 * putting them back, so that the patch never holds the group of an undo (ADR-0335 decision 5, ADR-0411). Runtime
 * thread only.
 *
 * <p>
 * An undo restores the document to the state before its step, whose hash is the base of the first group of that step:
 * the groups from the last one whose base is the hash after the undo are taken out, and their replay from that state
 * still gives the state the redo restores. When no group matches (a step older than the opening of the document), the
 * group of the undo is kept as any group.
 * </p>
 */
final class PlayerChanges
{
    /** The groups of the patch, in order. */
    private final List<JournalGroup> groups;
    /** The groups taken out by each undo, the last undo first. */
    private final Deque<List<JournalGroup>> undone = new ArrayDeque<>();
    /** {@code true} when the groups changed since the last save. */
    private boolean changed;

    /**
     * Creates the changes of a document.
     *
     * @param kept The groups of its patch that applied when it was opened; copied.
     */
    PlayerChanges(List<JournalGroup> kept)
    {
        groups = new ArrayList<>(kept);
    }

    /**
     * Records a group applied: the steps undone can no longer be redone.
     *
     * @param group The group, as journaled.
     */
    void applied(JournalGroup group)
    {
        groups.add(group);
        undone.clear();
        changed = true;
    }

    /**
     * Records an undo.
     *
     * @param hash The hash of the document after the undo.
     * @param group The group of the undo, as journaled.
     */
    void undone(String hash, JournalGroup group)
    {
        int start = -1;
        for (int i = groups.size() - 1; i >= 0 && start < 0; i--)
        {
            if (groups.get(i).getBase().equals(hash))
            {
                start = i;
            }
        }
        if (start < 0)
        {
            groups.add(group);
            undone.push(List.of());
        }
        else
        {
            final List<JournalGroup> step = groups.subList(start, groups.size());
            undone.push(new ArrayList<>(step));
            step.clear();
        }
        changed = true;
    }

    /**
     * Records a redo.
     *
     * @param group The group of the redo, as journaled.
     */
    void redone(JournalGroup group)
    {
        final List<JournalGroup> step = undone.isEmpty() ? List.of() : undone.pop();
        if (step.isEmpty())
        {
            groups.add(group);
        }
        else
        {
            groups.addAll(step);
        }
        changed = true;
    }

    /**
     * Tells whether the groups changed since the last save.
     *
     * @return {@code true} if a save must write them.
     */
    boolean isChanged()
    {
        return changed;
    }

    /**
     * Marks the groups saved.
     */
    void saved()
    {
        changed = false;
    }

    /**
     * Returns the groups of the patch.
     *
     * @return A copy, in order.
     */
    List<JournalGroup> getGroups()
    {
        return new ArrayList<>(groups);
    }
}
