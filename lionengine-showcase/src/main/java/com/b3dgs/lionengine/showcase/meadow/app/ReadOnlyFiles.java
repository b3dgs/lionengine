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
package com.b3dgs.lionengine.showcase.meadow.app;

import java.io.InputStream;
import java.io.OutputStream;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Resources already open, such as the packaged files of the game or the assets of Android, as a provider that is read
 * only: placed in other resources before or after more files, as the shipped files under the patches of the player
 * ({@link MyMeadow}) and the files of a project ({@link ScriptedPlay}).
 */
final class ReadOnlyFiles implements ResourceProvider
{
    /** The files. */
    private final Resources files;

    /**
     * Creates the provider.
     *
     * @param files The files.
     */
    ReadOnlyFiles(Resources files)
    {
        this.files = files;
    }

    @Override
    public boolean has(ResourceKey key)
    {
        return files.exists(key);
    }

    @Override
    public InputStream open(ResourceKey key)
    {
        return files.open(key);
    }

    @Override
    public boolean isWritable()
    {
        return false;
    }

    @Override
    public OutputStream openWrite(ResourceKey key)
    {
        throw new IllegalStateException("Read only: " + key.path());
    }
}
