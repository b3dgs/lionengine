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
import java.util.List;
import java.util.function.Function;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * The resources of a folder of the project in the state of the editor (playtest-bots.md, "The agent server", ADR-0421):
 * the bytes of the documents opened from that folder, as edited, and the files of the folder for every other key. A
 * playtest, a picture and a view read a file changed and not saved through it (ADR-0480), and so does the check of a
 * group and of a save ({@link OpenedFile}, ADR-0491), the tool {@code validate} of the agent server and the search of
 * the changes a file saved misses (ADR-0495). Read-only.
 */
final class EditedProvider implements ResourceProvider
{
    /** The files of the folder. */
    private final ResourceProvider folder;
    /** Gives the bytes of the document opened with a key, {@code null} if none. */
    private final Function<ResourceKey, byte[]> edited;

    /**
     * Creates the provider.
     *
     * @param folder The files of the folder.
     * @param edited Gives the bytes of the document opened from the folder with a key, {@code null} if none; asked at
     *            each reading.
     */
    EditedProvider(ResourceProvider folder, Function<ResourceKey, byte[]> edited)
    {
        this.folder = folder;
        this.edited = edited;
    }

    @Override
    public boolean has(ResourceKey key)
    {
        return edited.apply(key) != null || folder.has(key);
    }

    @Override
    public InputStream open(ResourceKey key)
    {
        final byte[] bytes = edited.apply(key);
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
    public List<ResourceKey> list(String path)
    {
        return folder.list(path);
    }
}
