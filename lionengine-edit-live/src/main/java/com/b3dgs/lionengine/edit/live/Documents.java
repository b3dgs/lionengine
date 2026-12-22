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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The documents of an editor: each opened the first time it is needed, from the bytes of the game's resources, in the
 * edit format whose name is the {@code format} member of the file, and kept until they are dropped (ADR-0349 decision
 * 4); and the journal of the run, through which every change of the editor is applied. For a player, the documents are
 * opened through the patches of the player and every change follows its {@link PlayerEdits} (ADR-0411). The content of
 * the documents, as edited, is published for the loaders of the game ({@link EditedDocuments}). Runtime thread only.
 */
final class Documents
{
    /**
     * Checks a key.
     *
     * @param key The key.
     * @throws IllegalArgumentException If {@code null}.
     */
    static void checkKey(ResourceKey key)
    {
        if (key == null)
        {
            throw new IllegalArgumentException("Key must not be null");
        }
    }

    /** Prefix of the refusal of a remote group skipped by the replay rule. */
    static final String NOT_APPLIED = "Group not applied: ";

    /** The resources of the game, {@code null} for a player, whose patches read the files. */
    private final Resources resources;
    /** The edit formats, by name. */
    private final Map<String, EditFormat> formats = new HashMap<>();
    /** The documents opened, by key. */
    private final Map<ResourceKey, EditDocument> opened = new HashMap<>();
    /** The documents opened, as edited, for the loaders of the game. */
    private final EditedDocuments edited = new EditedDocuments();
    /** The reader of the format of a file. */
    private final JsonReader reader = new JsonReader();
    /** The journal of the run. */
    private final Journal journal = new Journal();
    /** The edits of a player, {@code null} for the development profile. */
    private final PlayerEdits player;

    /**
     * Creates the documents of the resources of a game.
     *
     * @param resources The resources of the game.
     * @param formats The edit formats, one per name; copied.
     * @throws IllegalArgumentException If an argument or a format is {@code null}, or a format is named twice.
     */
    Documents(Resources resources, List<EditFormat> formats)
    {
        if (resources == null || formats == null)
        {
            throw new IllegalArgumentException("Resources and formats must not be null");
        }
        this.resources = resources;
        player = null;
        for (int i = 0; i < formats.size(); i++)
        {
            final EditFormat format = formats.get(i);
            if (format == null || this.formats.put(format.name(), format) != null)
            {
                throw new IllegalArgumentException("A format is null or named twice");
            }
        }
    }

    /**
     * Creates the documents of a player, opened through their patches.
     *
     * @param patches The patches of the player, which read the files and know their formats.
     * @param strings The strings of the game.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    Documents(PlayerPatches patches, StringTable strings)
    {
        if (patches == null || strings == null)
        {
            throw new IllegalArgumentException("Patches and strings must not be null");
        }
        resources = null;
        player = new PlayerEdits(patches, strings);
    }

    /**
     * Runs an action on documents and returns its refusal: the one it returns, or a refused definition, an unreadable
     * resource or a refused argument it throws; any other exception is a defect and goes through.
     *
     * @param action The action, returning its refusal or {@code null}.
     * @return The refusal, {@code null} if none.
     */
    static RuntimeException attempt(Supplier<RuntimeException> action)
    {
        try
        {
            return action.get();
        }
        catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            return exception;
        }
    }

    /**
     * Returns the edits of a player.
     *
     * @return The edits, {@code null} for the development profile.
     */
    PlayerEdits getPlayer()
    {
        return player;
    }

    /**
     * Applies a group through the journal of the run, checked first by the scope of a player.
     *
     * @param document The document.
     * @param group The group.
     * @param merge {@code true} to join the last undo step.
     * @throws IllegalArgumentException If the scope of a player refuses the group.
     * @throws DefinitionException If the document refuses the group.
     * @throws ResourceException If the check of the format cannot read a resource.
     */
    void apply(EditDocument document, OperationGroup group, boolean merge)
    {
        if (player != null)
        {
            player.check(document, group);
        }
        journal.apply(document, group, merge);
        edited.publish(document);
        if (player != null)
        {
            player.changed(document, getLast(), null);
        }
    }

    /**
     * Undoes or redoes the last step of a document through the journal of the run.
     *
     * @param document The document, which can undo or redo.
     * @param undo {@code true} to undo, {@code false} to redo.
     * @throws DefinitionException If the document refuses it.
     * @throws ResourceException If the check of the format cannot read a resource.
     */
    void takeBack(EditDocument document, boolean undo)
    {
        if (undo)
        {
            journal.undo(document);
        }
        else
        {
            journal.redo(document);
        }
        edited.publish(document);
        if (player != null)
        {
            player.changed(document, getLast(), Boolean.valueOf(undo));
        }
    }

    /**
     * Applies a group made outside the game by the replay rule of the journal, and journals it as the document records
     * it.
     *
     * @param document The document.
     * @param group The group.
     * @return The refusal, {@code null} if applied: what the document or the check of its format threw, or an
     *         {@link IllegalStateException} for a group the rule skips.
     */
    RuntimeException applyRemote(EditDocument document, JournalGroup group)
    {
        final ReplayResult.Entry entry = journal.replay(document, group);
        RuntimeException refusal = null;
        if (entry.status() == ReplayResult.Status.APPLIED)
        {
            edited.publish(document);
        }
        else if (entry.refusal() == null)
        {
            refusal = new IllegalStateException(NOT_APPLIED + entry.reason());
        }
        else
        {
            refusal = entry.refusal();
        }
        return refusal;
    }

    /**
     * Returns the documents opened, as edited.
     *
     * @return The provider of their files.
     */
    EditedDocuments getEdited()
    {
        return edited;
    }

    /**
     * Returns the last group of the journal of the run.
     *
     * @return The group.
     */
    JournalGroup getLast()
    {
        return journal.get(journal.size() - 1);
    }

    /**
     * Returns the groups of the journal of the run.
     *
     * @return The groups, in order.
     */
    List<JournalGroup> getJournalGroups()
    {
        return journal.getGroups();
    }

    /**
     * Returns the number of groups of the journal of the run.
     *
     * @return The number of groups.
     */
    int getJournalSize()
    {
        return journal.size();
    }

    /**
     * Returns the journal of the run as a file.
     *
     * @return Its bytes.
     */
    byte[] getJournalBytes()
    {
        return journal.toBytes();
    }

    /**
     * Returns the document of a file, opened the first time.
     *
     * @param key The key of the file.
     * @return The document.
     * @throws IllegalArgumentException If the scope of a player does not allow the key.
     * @throws DefinitionException If the file is not a JSON object, its format has no edit format, or the edit format
     *             refuses it.
     * @throws ResourceException If the file cannot be read.
     */
    EditDocument get(ResourceKey key)
    {
        if (player != null)
        {
            player.open(key, this);
        }
        EditDocument document = opened.get(key);
        if (document == null)
        {
            // Not computeIfAbsent: opening reads the resources, which may keep a document of a player (put).
            document = read(key, key);
            put(key, document);
        }
        return document;
    }

    /**
     * Keeps a document opened elsewhere (by the patches of a player).
     *
     * @param key The key of the file.
     * @param document The document.
     */
    void put(ResourceKey key, EditDocument document)
    {
        opened.put(key, document);
        edited.publish(document);
    }

    /**
     * Tells whether the document of a file is opened.
     *
     * @param key The key of the file.
     * @return {@code true} if it is opened.
     */
    boolean isOpened(ResourceKey key)
    {
        return opened.containsKey(key);
    }

    /**
     * Returns the documents opened.
     *
     * @return A copy of the documents, in no particular order.
     */
    List<EditDocument> list()
    {
        return new ArrayList<>(opened.values());
    }

    /**
     * Drops the documents.
     */
    void clear()
    {
        opened.clear();
        edited.clear();
        if (player != null)
        {
            player.clear();
        }
    }

    /**
     * Opens a new document from the bytes of a file of the resources, in the edit format named by its {@code format}
     * member, under a key that may differ from the file's (a level of a player read from its template). Not kept.
     *
     * @param source The key of the file read.
     * @param key The key of the document.
     * @return The document.
     * @throws DefinitionException If the file is not a JSON object, its format has no edit format, or the edit format
     *             refuses it.
     * @throws ResourceException If the file cannot be read.
     */
    EditDocument read(ResourceKey source, ResourceKey key)
    {
        final byte[] bytes = resources.readBytes(source, reader.getMaxDocumentSize());
        final JsonObject root = reader.read(bytes, source.path()).asObject();
        final String name = root.has(Configuration.FORMAT) ? root.get(Configuration.FORMAT).asString() : null;
        final EditFormat format = formats.get(name);
        if (format == null)
        {
            throw new DefinitionException("No edit format for the format " + name,
                                          source.path(),
                                          root.getLine(),
                                          root.getColumn(),
                                          root.getPath());
        }
        return EditDocument.open(bytes, key, format, resources);
    }
}
