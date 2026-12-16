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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The documents of an editor: each opened the first time it is needed, from the bytes of the game's resources, in the
 * edit format whose name is the {@code format} member of the file, and kept until they are dropped (ADR-0349 decision
 * 4). Runtime thread only.
 */
final class Documents
{
    /** The resources of the game. */
    private final Resources resources;
    /** The edit formats, by name. */
    private final Map<String, EditFormat> formats = new HashMap<>();
    /** The documents opened, by key. */
    private final Map<ResourceKey, EditDocument> opened = new HashMap<>();
    /** The reader of the format of a file. */
    private final JsonReader reader = new JsonReader();

    /**
     * Creates the documents of the resources of a game.
     *
     * @param resources The resources of the game.
     */
    Documents(Resources resources)
    {
        this.resources = resources;
    }

    /**
     * Adds an edit format.
     *
     * @param format The format.
     * @throws IllegalArgumentException If it is {@code null} or its name is already given.
     */
    void addFormat(EditFormat format)
    {
        if (format == null || formats.put(format.name(), format) != null)
        {
            throw new IllegalArgumentException("A format is null or named twice");
        }
    }

    /**
     * Returns the document of a file, opened the first time.
     *
     * @param key The key of the file.
     * @return The document.
     * @throws DefinitionException If the file is not a JSON object, its format has no edit format, or the edit format
     *             refuses it.
     * @throws ResourceException If the file cannot be read.
     */
    EditDocument get(ResourceKey key)
    {
        EditDocument document = opened.get(key);
        if (document == null)
        {
            document = open(key);
            opened.put(key, document);
        }
        return document;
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
    }

    /**
     * Opens the document of a file in the edit format named by its {@code format} member.
     *
     * @param key The key of the file.
     * @return The document.
     * @throws DefinitionException If the file is not a JSON object, its format has no edit format, or the edit format
     *             refuses it.
     * @throws ResourceException If the file cannot be read.
     */
    private EditDocument open(ResourceKey key)
    {
        return read(key, key);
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
