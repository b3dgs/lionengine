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

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Told of the groups a {@link LiveEditor} applies, for the session through which the desktop editor follows a running
 * game (ADR-0335 decisions 2 and 4, ADR-0401, REQ-EDIT-005, REQ-EDIT-007).
 *
 * <p>
 * Registered with {@link LiveEditor#addListener(LiveListener)}, it is called on the runtime thread at the start of a
 * turn, after the reloaders of the changed document: {@link #onApplied(EditDocument, JournalGroup, boolean)} for each
 * group applied, an undo and a redo included, whether it came from the game's interface or from
 * {@link LiveEditor#postRemote(JournalGroup)}; {@link #onRefused(ResourceKey, JournalGroup, RuntimeException)} for a
 * remote group the editor did not apply. A local change the editor refuses is told to nobody (it is reported by the
 * editor itself, {@link LiveEditor#getLastRefusal()}). A listener that throws changes nothing of this: the group stays
 * applied, or refused, the other listeners are told, then the exception goes to the loop (ADR-0468).
 * </p>
 *
 * @since 11.0.0
 */
public interface LiveListener
{
    /**
     * A group was applied to a document, entered the journal of the run, and the reloaders of its format were called.
     *
     * @param document The document, changed (never {@code null}); read during the call.
     * @param group The group as the journal of the run holds it: the key, the revision and hash of the document before
     *            it, and the operations applied (never {@code null}).
     * @param remote {@code true} if it was posted with {@link LiveEditor#postRemote(JournalGroup)}, {@code false} if
     *            it came from the game (its interface, {@link LiveEditor#post(ResourceKey,
     *            com.b3dgs.lionengine.edit.OperationGroup)}, an undo or a redo).
     */
    void onApplied(EditDocument document, JournalGroup group, boolean remote);

    /**
     * A group posted with {@link LiveEditor#postRemote(JournalGroup)} was not applied, and changed nothing.
     *
     * @param key The key of its document (never {@code null}).
     * @param group The group as posted (never {@code null}).
     * @param refusal Why: the {@link com.b3dgs.lionengine.DefinitionException} of the check of its format or of an
     *            operation, with its place in the file, a
     *            {@link com.b3dgs.lionengine.resources.ResourceException} of its file, or an
     *            {@link IllegalStateException} for a format the game follows with no reloader or a group skipped by
     *            the replay rule of the journal (never {@code null}).
     */
    void onRefused(ResourceKey key, JournalGroup group, RuntimeException refusal);
}
