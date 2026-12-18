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
package com.b3dgs.lionengine.editor.view;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The resources of the files a theme names, with the document of the theme served as it is now (REQ-RASTER-007,
 * ADR-0441): the bytes of the document for its own key, the resources of the folder for every other key, so that the
 * preview reads the theme being edited, not the file on the disk, and the palette image, the background file and the
 * water file it names from the folder. Read-only.
 */
final class DocumentResources implements ResourceProvider
{
    /**
     * Creates resources serving a document over others.
     *
     * @param base The resources of the folder.
     * @param document The document, at its current revision.
     * @return The resources, serving the canonical bytes of the document at this call.
     */
    static Resources over(Resources base, EditDocument document)
    {
        return new Resources(new DocumentResources(base, document.getKey(), document.toBytes()));
    }

    /** The resources of the folder. */
    private final Resources base;
    /** The key of the document. */
    private final ResourceKey key;
    /** The bytes of the document. */
    private final byte[] bytes;

    /**
     * Creates the provider.
     *
     * @param base The resources of the folder.
     * @param key The key of the document.
     * @param bytes The bytes of the document, kept as given.
     */
    private DocumentResources(Resources base, ResourceKey key, byte[] bytes)
    {
        super();

        this.base = base;
        this.key = key;
        this.bytes = bytes;
    }

    @Override
    public boolean has(ResourceKey resource)
    {
        return key.equals(resource) || base.exists(resource);
    }

    @Override
    public InputStream open(ResourceKey resource)
    {
        return key.equals(resource) ? new ByteArrayInputStream(bytes) : base.open(resource);
    }

    @Override
    public boolean isWritable()
    {
        return false;
    }

    @Override
    public OutputStream openWrite(ResourceKey resource)
    {
        throw new IllegalStateException("The resources of a preview cannot be written: " + resource);
    }

    @Override
    public List<ResourceKey> list(String folder)
    {
        return base.list(folder);
    }
}
