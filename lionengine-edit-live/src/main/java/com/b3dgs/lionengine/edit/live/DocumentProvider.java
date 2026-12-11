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

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The resources a reloader reads a changed file through: the canonical bytes of its document under its key, every
 * other key from the resources of the game, read only (ADR-0349).
 */
final class DocumentProvider implements ResourceProvider
{
    /**
     * Returns resources that serve the content of a document first.
     *
     * @param document The document.
     * @param game The resources of the game.
     * @return The resources, read only.
     */
    static Resources serve(EditDocument document, Resources game)
    {
        return new Resources(new DocumentProvider(document.getKey(), document.toBytes(), game));
    }

    /** Key of the document. */
    private final ResourceKey key;
    /** Canonical bytes of the document. */
    private final byte[] bytes;
    /** Resources of the game. */
    private final Resources game;

    /**
     * Creates the provider.
     *
     * @param key The key of the document.
     * @param bytes The canonical bytes of the document, owned by this provider.
     * @param game The resources of the game.
     */
    DocumentProvider(ResourceKey key, byte[] bytes, Resources game)
    {
        this.key = key;
        this.bytes = bytes;
        this.game = game;
    }

    @Override
    public boolean has(ResourceKey resource)
    {
        return key.equals(resource) || game.exists(resource);
    }

    @Override
    public InputStream open(ResourceKey resource)
    {
        final InputStream stream;
        if (key.equals(resource))
        {
            stream = new ByteArrayInputStream(bytes);
        }
        else
        {
            stream = game.open(resource);
        }
        return stream;
    }

    @Override
    public boolean isWritable()
    {
        return false;
    }

    /**
     * Refuses writing: a reloader only reads.
     *
     * @param resource The resource key.
     * @return Never returns.
     * @throws IllegalStateException Always.
     */
    @Override
    public OutputStream openWrite(ResourceKey resource)
    {
        throw new IllegalStateException("A reloader cannot write: " + resource);
    }
}
