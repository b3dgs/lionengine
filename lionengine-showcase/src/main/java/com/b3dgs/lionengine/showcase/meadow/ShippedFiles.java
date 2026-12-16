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
package com.b3dgs.lionengine.showcase.meadow;

import java.io.InputStream;
import java.io.OutputStream;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The files of the game as a provider, read only, placed after the provider of the patches of the player in the
 * resources the meadow of the player is read with ({@link MyMeadow}): the game's resources hold its packaged files or
 * the assets of Android, whose providers the game does not keep.
 */
final class ShippedFiles implements ResourceProvider
{
    /** The files of the game. */
    private final Resources files;

    /**
     * Creates the provider.
     *
     * @param files The files of the game.
     */
    ShippedFiles(Resources files)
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
        throw new IllegalStateException("The files of the game are read only: " + key.path());
    }
}
