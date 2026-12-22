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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The changes of an editor, delivered by the inbox of the loop (ADR-0349, ADR-0401, ADR-0468): each is applied to its
 * document through the journal of the run, then the reloaders of the format of the document are called, then the
 * listeners. A refusal is reported to the {@link ControlsState}, and told to the listeners for a remote group. Runtime
 * thread only, but {@link #isClosed()}.
 */
final class LiveChanges
{
    /** Message of a closed editor. */
    private static final String ERROR_CLOSED = "Editor closed";
    /** Start of the refusal of a format with no reloader. */
    static final String NOT_EDITED = "Format not edited by the game: ";

    /** The documents opened and the journal of the run. */
    private final Documents documents;
    /** The simulation, the refusals and the notice. */
    private final ControlsState state;
    /** The reloaders, by the name of their format. */
    private final Map<String, List<LiveReloader>> reloaders = new HashMap<>();
    /** The listeners of the groups applied. */
    private final LiveListeners listeners = new LiveListeners();
    /** {@code true} once closed; read by the posts of any thread. */
    private volatile boolean closed;

    /**
     * Creates the changes of an editor of the development profile.
     *
     * @param resources The resources of the game.
     * @param formats The edit formats, one per name.
     * @param log The log of the refusals.
     * @throws IllegalArgumentException If an argument is {@code null}, or a format is {@code null} or named twice.
     */
    LiveChanges(Resources resources, List<EditFormat> formats, Log log)
    {
        this(new Documents(resources, formats), log);
    }

    /**
     * Creates the changes of an editor of the player profile.
     *
     * @param patches The patches of the player.
     * @param strings The strings of the game.
     * @param log The log of the refusals.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    LiveChanges(PlayerPatches patches, StringTable strings, Log log)
    {
        this(new Documents(patches, strings), log);
    }

    /**
     * Creates the changes of an editor.
     *
     * @param documents The documents of the editor.
     * @param log The log of the refusals.
     * @throws IllegalArgumentException If the log is {@code null}.
     */
    private LiveChanges(Documents documents, Log log)
    {
        if (log == null)
        {
            throw new IllegalArgumentException("Log must not be null");
        }
        this.documents = documents;
        state = new ControlsState(log);
    }

    /**
     * Returns the state the controls bar follows.
     *
     * @return The simulation, the refusals reported and the notice.
     */
    ControlsState getState()
    {
        return state;
    }

    /**
     * Returns the documents opened and the journal of the run.
     *
     * @return The documents.
     */
    Documents getDocuments()
    {
        return documents;
    }

    /**
     * Returns the edits of a player.
     *
     * @return The edits, {@code null} for the development profile.
     */
    PlayerEdits getPlayer()
    {
        return documents.getPlayer();
    }

    /**
     * Returns the listeners of the groups applied.
     *
     * @return The listeners.
     */
    LiveListeners getListeners()
    {
        return listeners;
    }

    /**
     * Registers the reloader of a format, called after those registered before it.
     *
     * @param format The name of the format.
     * @param reloader The reloader.
     * @throws IllegalStateException If the editor is closed.
     */
    void register(String format, LiveReloader reloader)
    {
        checkOpen();
        reloaders.computeIfAbsent(format, name -> new ArrayList<>()).add(reloader);
    }

    /**
     * Returns the formats that have a reloader.
     *
     * @return Their names, sorted; a copy.
     */
    List<String> getReloadedFormats()
    {
        final List<String> formats = new ArrayList<>(reloaders.keySet());
        formats.sort(null);
        return formats;
    }

    /**
     * Returns the document of a file, opened the first time it is needed.
     *
     * @param key The key of the file.
     * @return The document.
     * @throws IllegalStateException If the editor is closed.
     */
    EditDocument getDocument(ResourceKey key)
    {
        checkOpen();
        return documents.get(key);
    }

    /**
     * Applies a group of the game.
     *
     * @param key The key of the file.
     * @param group The group.
     * @param merge {@code true} to join the last undo step.
     */
    void apply(ResourceKey key, OperationGroup group, boolean merge)
    {
        deliver(key, null, () ->
        {
            documents.apply(getDocument(key), group, merge);
            return null;
        });
    }

    /**
     * Undoes or redoes the last change of a document.
     *
     * @param key The key of the file.
     * @param undo {@code true} to undo, {@code false} to redo.
     */
    void takeBack(ResourceKey key, boolean undo)
    {
        deliver(key, null, () ->
        {
            final EditDocument document = getDocument(key);
            RuntimeException refusal = null;
            if (undo ? document.canUndo() : document.canRedo())
            {
                documents.takeBack(document, undo);
            }
            else
            {
                refusal = new IllegalStateException((undo ? "Nothing to undo: " : "Nothing to redo: ") + key);
            }
            return refusal;
        });
    }

    /**
     * Applies a remote group by the replay rule of the journal, refused for a format with no reloader.
     *
     * @param key The key of its document.
     * @param group The group.
     */
    void applyRemote(ResourceKey key, JournalGroup group)
    {
        deliver(key, group, () ->
        {
            final EditDocument document = getDocument(key);
            final RuntimeException refusal;
            if (reloaders.containsKey(document.getFormat()))
            {
                refusal = documents.applyRemote(document, group);
            }
            else
            {
                refusal = new IllegalStateException(NOT_EDITED + document.getFormat());
            }
            return refusal;
        });
    }

    /**
     * Tells whether the editor is closed. Any thread.
     *
     * @return {@code true} once closed.
     */
    boolean isClosed()
    {
        return closed;
    }

    /**
     * Drops the documents, the reloaders and the listeners: the changes delivered later are ignored.
     */
    void close()
    {
        closed = true;
        documents.clear();
        reloaders.clear();
        listeners.clear();
    }

    /**
     * Checks that the editor is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }

    /**
     * Runs a change delivered by the inbox; nothing happens once the editor is closed. Applied, the reloaders are
     * called, then the listeners, outside of what can refuse the change: what a listener throws goes to the loop and
     * never makes an applied change a refused one. Refused, the refusal is reported, and told to the listeners for a
     * remote group.
     *
     * @param key The key of the file.
     * @param remote The remote group, {@code null} for a change of the game.
     * @param change The change, returning or throwing its refusal, {@code null} if applied.
     */
    private void deliver(ResourceKey key, JournalGroup remote, Supplier<RuntimeException> change)
    {
        if (!closed)
        {
            final RuntimeException refusal = Documents.attempt(change);
            if (refusal == null)
            {
                applied(documents.get(key), documents.getLast(), remote != null);
            }
            else
            {
                refused(key, remote, refusal);
            }
        }
    }

    /**
     * Calls the reloaders of a changed document, a failure reported, then tells the listeners.
     *
     * @param document The document.
     * @param group The group that changed it, the last one of the journal of the run.
     * @param remote {@code true} for a remote group.
     */
    private void applied(EditDocument document, JournalGroup group, boolean remote)
    {
        final List<LiveReloader> list = reloaders.getOrDefault(document.getFormat(), List.of());
        for (int i = 0; i < list.size(); i++)
        {
            final LiveReloader reloader = list.get(i);
            final RuntimeException failure = Documents.attempt(() ->
            {
                reloader.reload(document);
                return null;
            });
            if (failure != null)
            {
                state.report(document.getKey(), failure);
            }
        }
        listeners.applied(document, group, remote);
    }

    /**
     * Reports a refusal, told to the listeners for a remote group.
     *
     * @param key The key of the file.
     * @param remote The remote group, {@code null} for a change of the game.
     * @param refusal The refusal.
     */
    private void refused(ResourceKey key, JournalGroup remote, RuntimeException refusal)
    {
        state.report(key, refusal);
        if (remote != null)
        {
            listeners.refused(key, remote, refusal);
        }
    }
}
