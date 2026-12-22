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
package com.b3dgs.lionengine.edit;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The resources that serve one file from bytes, before the resources of a game that serve every other key: what the
 * check of a document and the readers of a changed file read through (ADR-0332 decision 3, ADR-0344, ADR-0468). Read
 * only.
 */
final class EditedResources implements ResourceProvider
{
    /**
     * Creates resources that serve a file from bytes.
     *
     * @param game The resources of the other files.
     * @param key The key of the file.
     * @param bytes The bytes of the file, not changed afterwards.
     * @return The resources, read only.
     */
    static Resources over(Resources game, ResourceKey key, byte[] bytes)
    {
        return new Resources(new EditedResources(game, key, bytes));
    }

    /** The resources of the other files. */
    private final Resources game;
    /** The key of the file. */
    private final ResourceKey file;
    /** The bytes of the file. */
    private final byte[] bytes;

    /**
     * Creates the provider.
     *
     * @param game The resources of the other files.
     * @param file The key of the file.
     * @param bytes The bytes of the file, not changed afterwards.
     */
    private EditedResources(Resources game, ResourceKey file, byte[] bytes)
    {
        this.game = game;
        this.file = file;
        this.bytes = bytes;
    }

    @Override
    public boolean has(ResourceKey key)
    {
        return file.equals(key) || game.exists(key);
    }

    @Override
    public InputStream open(ResourceKey key)
    {
        return file.equals(key) ? new ByteArrayInputStream(bytes) : game.open(key);
    }
}
