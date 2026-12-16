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

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The changes of a player, kept in the writable storage of the game as one patch per document, and applied over the
 * shipped data when the game loads a document (ADR-0335 decision 5, REQ-EDIT-005, ADR-0410).
 *
 * <p>
 * <b>Storage</b>: the patch of a document of key {@code k} is a journal ({@code lionengine.journal}, ADR-0345) holding
 * the groups of {@code k} only, stored in the {@link SaveStore} of the game under {@link #getPatchKey(ResourceKey)}
 * ({@value #PATCH_FOLDER} followed by the path of {@code k}), written whole with its backup copy. A level of the player
 * ({@link PlayerScope#addPlayerLevel(ResourceKey, ResourceKey)}) is a patch of its own key over its template.
 * </p>
 *
 * <p>
 * <b>Loading</b>: the game places {@link #getProvider()} first in the {@link Resources} it reads its data with. For a
 * key the scope allows that has a patch, and for a level of the player, the provider has the key and serves the shipped
 * document (the template of a level of the player) with the patch replayed over it, computed at each open and never
 * cached; every other key is left to the next providers, so the readers of the game load a patched document as any
 * file. The shipped {@link Resources} given to the patches must not hold this provider.
 * </p>
 *
 * <p>
 * <b>Replay</b>: each group of the patch is first checked by the scope ({@link PlayerScope#check}): one out of scope is
 * refused, or skipped when its base is not the hash of the document (the document changed under it), and never
 * applied; a group naming another document is refused. Each other group follows the replay rule of the journal: applied
 * when its base is the hash of the document, otherwise only if all its {@code test} operations pass, refused by the
 * check of the format. {@link #getReport(ResourceKey)} gives the outcome of the last replay of a document,
 * {@link #getReports()} of every document replayed; a patch that neither its copy nor its backup can read serves the
 * shipped document, an empty report and {@link #getError(ResourceKey)}.
 * </p>
 *
 * <p>
 * <b>Writing</b>: at a save of the player editor, the patch of a document is rewritten with the groups of its last
 * replay that applied, then the groups made since that the player did not undo: a group skipped after a game update is
 * dropped at the next save of its document, never before. {@link #reset(ResourceKey)} deletes a patch and its backup.
 * </p>
 *
 * <p>
 * A patch is data only: operations and pointers read by {@link Journal#read(byte[], String)}, no class name; an
 * operation the scope refuses is never applied, whatever the file says. Runtime thread, with the save store; the
 * methods are synchronized so that the provider may also be read by a loading worker.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlayerPatches
{
    /** The folder of the patches in the save store. */
    public static final String PATCH_FOLDER = "edit/player/";

    /** The prefix of the reason of a group of another document. */
    private static final String ANOTHER_DOCUMENT = "Another document: ";
    /** The prefix of the reason of a group out of scope on a changed document. */
    private static final String BASE_DIFFERS = "the base differs and ";

    /**
     * Returns the key of the patch of a document in the save store.
     *
     * @param key The key of the document (never {@code null}).
     * @return The key of its patch, {@value #PATCH_FOLDER} followed by the path of the document.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    public static ResourceKey getPatchKey(ResourceKey key)
    {
        checkKey(key);
        return new ResourceKey(PATCH_FOLDER + key.path());
    }

    /**
     * Returns the folder of the patch of a document, as the save store lists it.
     *
     * @param patch The key of the patch.
     * @return Its folder.
     */
    private static String folder(ResourceKey patch)
    {
        final String path = patch.path();
        return path.substring(0, path.lastIndexOf('/'));
    }

    /** The save store of the game. */
    private final SaveStore store;
    /** The documents of the shipped data. */
    private final Documents documents;
    /** The scope of the player, closed. */
    private final PlayerScope scope;
    /** The reports of the last replay, by key, in the order first replayed. */
    private final Map<ResourceKey, ReplayResult> reports = new LinkedHashMap<>();
    /** The groups of the last replay that applied, by key. */
    private final Map<ResourceKey, List<JournalGroup>> kept = new HashMap<>();
    /** The error of a patch that could not be read, by key. */
    private final Map<ResourceKey, String> errors = new HashMap<>();
    /** The provider of the patched documents. */
    private final ResourceProvider provider = new PatchProvider();

    /**
     * Creates the patches of a player.
     *
     * @param store The save store of the game, its writable storage (never {@code null}).
     * @param shipped The resources of the shipped data, without the provider of these patches (never {@code null}).
     * @param formats The edit formats of the documents a player may change (never {@code null}, no {@code null}, no
     *            name twice).
     * @param scope The scope of the player, closed (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, a format is {@code null} or named twice, or the
     *             scope is not closed.
     */
    public PlayerPatches(SaveStore store, Resources shipped, List<EditFormat> formats, PlayerScope scope)
    {
        if (store == null || shipped == null || formats == null || scope == null)
        {
            throw new IllegalArgumentException("Store, resources, formats and scope must not be null");
        }
        if (!scope.isClosed())
        {
            throw new IllegalArgumentException("Scope not closed");
        }
        this.store = store;
        this.scope = scope;
        documents = new Documents(shipped);
        for (int i = 0; i < formats.size(); i++)
        {
            documents.addFormat(formats.get(i));
        }
    }

    /**
     * Returns the provider of the patched documents, to place first in the resources of the game.
     *
     * @return The provider, read only (never {@code null}).
     */
    public ResourceProvider getProvider()
    {
        return provider;
    }

    /**
     * Returns the scope of the player.
     *
     * @return The scope, closed.
     */
    public PlayerScope getScope()
    {
        return scope;
    }

    /**
     * Tells whether the provider serves a document: a key the scope allows with a patch, or a level of the player.
     *
     * @param key The key of the document (never {@code null}).
     * @return {@code true} if served patched.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    public synchronized boolean isPatched(ResourceKey key)
    {
        checkKey(key);
        return scope.isAllowed(key) && (scope.getTemplate(key) != null || hasPatch(key));
    }

    /**
     * Tells whether a document has a patch in the save store, its copy or its backup.
     *
     * @param key The key of the document (never {@code null}).
     * @return {@code true} if a patch is stored.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    public synchronized boolean hasPatch(ResourceKey key)
    {
        final ResourceKey patch = getPatchKey(key);
        return store.list(folder(patch)).contains(patch);
    }

    /**
     * Returns the outcome of the last replay of a document.
     *
     * @param key The key of the document.
     * @return The report, {@code null} if the document was not replayed since the patches were created or reset.
     */
    public synchronized ReplayResult getReport(ResourceKey key)
    {
        return reports.get(key);
    }

    /**
     * Returns the outcome of the last replay of every document replayed.
     *
     * @return The reports by key, in the order the documents were first replayed; a copy (never {@code null}).
     */
    public synchronized Map<ResourceKey, ReplayResult> getReports()
    {
        return Collections.unmodifiableMap(new LinkedHashMap<>(reports));
    }

    /**
     * Returns why the patch of a document could not be read at its last replay.
     *
     * @param key The key of the document.
     * @return The message of the failure, {@code null} if the patch was read or the document not replayed.
     */
    public synchronized String getError(ResourceKey key)
    {
        return errors.get(key);
    }

    /**
     * Deletes the patch of a document and its backup: the next load serves the shipped data (the template of a level
     * of the player).
     *
     * @param key The key of the document (never {@code null}).
     * @return {@code true} if a patch or its backup was deleted.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws ResourceException If a copy cannot be deleted.
     */
    public synchronized boolean reset(ResourceKey key)
    {
        final boolean deleted = store.delete(getPatchKey(key));
        reports.remove(key);
        kept.remove(key);
        errors.remove(key);
        return deleted;
    }

    /**
     * Opens a document with its patch replayed, and keeps the report and the groups applied.
     *
     * @param key The key of the document, allowed by the scope.
     * @return The document, patched.
     * @throws IllegalArgumentException If the scope does not allow the key.
     * @throws DefinitionException If the shipped document is refused by its edit format.
     * @throws ResourceException If the shipped document cannot be read.
     */
    synchronized EditDocument open(ResourceKey key)
    {
        if (!scope.isAllowed(key))
        {
            throw new IllegalArgumentException(ScopeRules.NOT_ALLOWED + key.path());
        }
        final ResourceKey template = scope.getTemplate(key);
        final EditDocument document = documents.read(template == null ? key : template, key);
        errors.remove(key);
        final List<JournalGroup> groups = readPatch(key);
        final List<ReplayResult.Entry> entries = new ArrayList<>(groups.size());
        final List<JournalGroup> applied = new ArrayList<>(groups.size());
        for (int i = 0; i < groups.size(); i++)
        {
            final JournalGroup group = groups.get(i);
            final ReplayResult.Entry entry = replay(i, group, document);
            if (entry.status() == ReplayResult.Status.APPLIED)
            {
                applied.add(group);
            }
            entries.add(entry);
        }
        reports.put(key, new ReplayResult(entries));
        kept.put(key, applied);
        return document;
    }

    /**
     * Returns the groups of the last replay of a document that applied, the groups a rewrite of its patch keeps.
     *
     * @param key The key of the document.
     * @return A copy of the groups, empty if the document was not replayed since the patches were created or reset.
     */
    synchronized List<JournalGroup> getKept(ResourceKey key)
    {
        return new ArrayList<>(kept.getOrDefault(key, List.of()));
    }

    /**
     * Writes the patch of a document whole: the player editor gives the groups of the last replay that applied
     * ({@link #getKept(ResourceKey)} when it opened the document), then the groups made since, undone ones left out.
     *
     * @param key The key of the document, allowed by the scope.
     * @param groups The groups, each recorded with the revision and hash of the document before it (never
     *            {@code null}, no {@code null}).
     * @throws IllegalArgumentException If the scope does not allow the key, or a group is {@code null} or names another
     *             document.
     * @throws ResourceException If the patch cannot be written.
     */
    synchronized void write(ResourceKey key, List<JournalGroup> groups)
    {
        if (!scope.isAllowed(key))
        {
            throw new IllegalArgumentException(ScopeRules.NOT_ALLOWED + key.path());
        }
        final Journal journal = new Journal();
        for (int i = 0; i < groups.size(); i++)
        {
            final JournalGroup group = groups.get(i);
            if (group == null || !key.path().equals(group.getDocument()))
            {
                throw new IllegalArgumentException(ANOTHER_DOCUMENT + (group == null ? null : group.getDocument()));
            }
            journal.add(group);
        }
        store.write(getPatchKey(key), journal.toBytes());
    }

    /**
     * Reads the groups of the patch of a document; an unreadable patch gives none and keeps its error.
     *
     * @param key The key of the document.
     * @return The groups, empty without a patch.
     */
    private List<JournalGroup> readPatch(ResourceKey key)
    {
        List<JournalGroup> groups = List.of();
        if (hasPatch(key))
        {
            try
            {
                groups = store.read(getPatchKey(key), (read, data) -> Journal.read(data, read.path())).getGroups();
            }
            catch (final DefinitionException | ResourceException exception)
            {
                errors.put(key, message(exception));
            }
        }
        return groups;
    }

    /**
     * Replays one group of a patch on its document: the document and the scope checked first.
     *
     * @param index The index of the group in the patch.
     * @param group The group.
     * @param document The document.
     * @return The entry of the report.
     */
    private ReplayResult.Entry replay(int index, JournalGroup group, EditDocument document)
    {
        final String path = group.getDocument();
        final ReplayResult.Entry entry;
        if (!document.getKey().path().equals(path))
        {
            entry = new ReplayResult.Entry(index,
                                           path,
                                           group.getRevision(),
                                           ReplayResult.Status.REFUSED,
                                           ANOTHER_DOCUMENT + path);
        }
        else
        {
            entry = replayInScope(index, group, document);
        }
        return entry;
    }

    /**
     * Replays one group of the document of a patch, refused or skipped when out of scope.
     *
     * @param index The index of the group in the patch.
     * @param group The group.
     * @param document The document.
     * @return The entry of the report.
     */
    private ReplayResult.Entry replayInScope(int index, JournalGroup group, EditDocument document)
    {
        ReplayResult.Entry entry;
        try
        {
            scope.check(document, group.getGroup());
            final Journal single = new Journal();
            single.add(group);
            final ReplayResult.Entry replayed = single.replay(List.of(document)).getEntries().get(0);
            entry = new ReplayResult.Entry(index,
                                           replayed.document(),
                                           replayed.revision(),
                                           replayed.status(),
                                           replayed.reason());
        }
        catch (final IllegalArgumentException refusal)
        {
            if (document.getHash().equals(group.getBase()))
            {
                entry = new ReplayResult.Entry(index,
                                               group.getDocument(),
                                               group.getRevision(),
                                               ReplayResult.Status.REFUSED,
                                               message(refusal));
            }
            else
            {
                entry = new ReplayResult.Entry(index,
                                               group.getDocument(),
                                               group.getRevision(),
                                               ReplayResult.Status.SKIPPED,
                                               BASE_DIFFERS + message(refusal));
            }
        }
        return entry;
    }

    /**
     * Checks a key.
     *
     * @param key The key.
     * @throws IllegalArgumentException If {@code null}.
     */
    private static void checkKey(ResourceKey key)
    {
        if (key == null)
        {
            throw new IllegalArgumentException("Key must not be null");
        }
    }

    /**
     * Gives the message of a refusal, kept as the reason of a patch not applied.
     *
     * @param refusal The refusal.
     * @return Its message.
     */
    private static String message(RuntimeException refusal)
    {
        return refusal.getMessage();
    }

    /**
     * The provider of the patched documents, read only.
     */
    private final class PatchProvider implements ResourceProvider
    {
        /**
         * Creates the provider.
         */
        PatchProvider()
        {
            super();
        }

        @Override
        public boolean has(ResourceKey key)
        {
            return isPatched(key);
        }

        @Override
        public InputStream open(ResourceKey key)
        {
            if (!isPatched(key))
            {
                throw new ResourceException(key, ResourceException.Reason.MISSING, null);
            }
            try
            {
                return new ByteArrayInputStream(PlayerPatches.this.open(key).toBytes());
            }
            catch (final DefinitionException exception)
            {
                throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
            }
        }

        @Override
        public boolean isWritable()
        {
            return false;
        }

        /**
         * Refuses writing: the patches are written by the player editor only.
         *
         * @param key The resource key.
         * @return Never returns.
         * @throws IllegalStateException Always.
         */
        @Override
        public OutputStream openWrite(ResourceKey key)
        {
            throw new IllegalStateException("Read-only provider of the patches of a player: " + key);
        }
    }
}
