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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * The files of the documents an editor opened, as edited, for what the game builds after a change (ADR-0468): the
 * canonical bytes of each document at its last revision, under its key; no other key. Read only. The runtime thread
 * publishes the bytes, any thread reads them.
 */
final class EditedDocuments implements ResourceProvider
{
    /** The canonical bytes of the documents, by key; an array is never changed once published. */
    private final Map<ResourceKey, byte[]> files = new ConcurrentHashMap<>();

    /**
     * Creates a provider of no file.
     */
    EditedDocuments()
    {
        super();
    }

    /**
     * Publishes the content of a document, opened or changed.
     *
     * @param document The document.
     */
    void publish(EditDocument document)
    {
        files.put(document.getKey(), document.toBytes());
    }

    /**
     * Forgets the files.
     */
    void clear()
    {
        files.clear();
    }

    @Override
    public boolean has(ResourceKey key)
    {
        return files.containsKey(key);
    }

    @Override
    public InputStream open(ResourceKey key)
    {
        final byte[] bytes = files.get(key);
        if (bytes == null)
        {
            throw new ResourceException(key, ResourceException.Reason.MISSING, null);
        }
        return new ByteArrayInputStream(bytes);
    }
}
