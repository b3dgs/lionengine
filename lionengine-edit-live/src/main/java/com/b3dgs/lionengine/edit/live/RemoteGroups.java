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

import java.util.List;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.ReplayResult;

/**
 * Applies a group posted from outside the game by the replay rule of the journal (ADR-0345, ADR-0401): applied as any
 * group when its base is the hash of the document, otherwise only if it holds a {@code test} and all its tests pass.
 */
final class RemoteGroups
{
    /** Prefix of the refusal of a format with no reloader. */
    static final String NOT_EDITED = "Format not edited by the game: ";
    /** Prefix of the refusal of a group skipped or refused by the replay. */
    static final String NOT_APPLIED = "Group not applied: ";

    /**
     * Applies a group to a document by the replay rule.
     *
     * @param document The document of the group.
     * @param group The group.
     * @return {@code null} if applied; otherwise the refusal, the document unchanged.
     */
    static IllegalStateException apply(EditDocument document, JournalGroup group)
    {
        final Journal one = new Journal();
        one.add(group);
        final ReplayResult.Entry entry = one.replay(List.of(document)).getEntries().get(0);
        IllegalStateException refusal = null;
        if (entry.status() != ReplayResult.Status.APPLIED)
        {
            refusal = new IllegalStateException(NOT_APPLIED + entry.reason());
        }
        return refusal;
    }

    /**
     * Private constructor.
     */
    private RemoteGroups()
    {
        throw new UnsupportedOperationException();
    }
}
