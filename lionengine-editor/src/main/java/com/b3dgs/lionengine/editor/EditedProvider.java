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
package com.b3dgs.lionengine.editor;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * The resources of a folder of the project in the state of the editor (playtest-bots.md batch 2, ADR-0421): the bytes
 * of the documents opened from that folder, as edited, and the files of the folder for every other key. A playtest run
 * by the agent server reads a level changed and not saved through it. Read-only.
 */
final class EditedProvider implements ResourceProvider
{
    /** The files of the folder. */
    private final ResourceProvider folder;
    /** The bytes of the documents opened, by key. */
    private final Map<ResourceKey, byte[]> edited;

    /**
     * Creates the provider.
     *
     * @param folder The files of the folder.
     * @param edited The bytes of the documents opened from the folder, by key; kept as given.
     */
    EditedProvider(ResourceProvider folder, Map<ResourceKey, byte[]> edited)
    {
        this.folder = folder;
        this.edited = Map.copyOf(edited);
    }

    @Override
    public boolean has(ResourceKey key)
    {
        return edited.containsKey(key) || folder.has(key);
    }

    @Override
    public InputStream open(ResourceKey key)
    {
        final byte[] bytes = edited.get(key);
        final InputStream stream;
        if (bytes == null)
        {
            stream = folder.open(key);
        }
        else
        {
            stream = new ByteArrayInputStream(bytes);
        }
        return stream;
    }

    @Override
    public boolean isWritable()
    {
        return false;
    }

    @Override
    public OutputStream openWrite(ResourceKey key)
    {
        throw new IllegalStateException("The resources of a playtest cannot be written: " + key);
    }

    @Override
    public List<ResourceKey> list(String path)
    {
        return folder.list(path);
    }
}
