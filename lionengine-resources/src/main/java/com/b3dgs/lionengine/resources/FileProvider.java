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
package com.b3dgs.lionengine.resources;

import java.io.File;
import java.io.InputStream;

import com.b3dgs.lionengine.Checks;

/**
 * Read-only provider of the files under a root directory, for desktop games (ADR-0007, ADR-0032, REQ-RES-002,
 * REQ-RES-006).
 *
 * <p>
 * The key {@code sprites/hero.png} is the file {@code sprites/hero.png} under the root, whatever the separator of the
 * system. Keys are case-sensitive on every system: on a case-insensitive filesystem, a key matches a file only when
 * every segment has the exact case of the file name. Directories are not resources.
 * </p>
 *
 * <p>
 * The provider never reads outside its root: keys cannot contain {@code .} or {@code ..} segments, and a file that
 * resolves outside the root through a symbolic link is present but refused, with reason
 * {@link ResourceException.Reason#INACCESSIBLE}. Thread-safe; it keeps no state but its root. Android games use the
 * Android asset provider instead. The game's own files (settings, saves) are written with
 * {@link FileStorageProvider}.
 * </p>
 *
 * @since 11.0.0
 */
public final class FileProvider implements ResourceProvider
{
    /** Name of the argument in the message of a check. */
    private static final String KEY_NAME = "Key";

    /** Files under the root. */
    private final FileRoot files;

    /**
     * Creates a provider of the files under a root directory.
     *
     * @param root The root directory; it must exist.
     * @throws IllegalArgumentException If {@code root} is {@code null}, is not a directory or has no canonical path.
     */
    public FileProvider(File root)
    {
        if (root == null || !root.isDirectory())
        {
            throw new IllegalArgumentException("Not a directory: " + root);
        }
        files = new FileRoot(root);
    }

    /**
     * Returns the root directory.
     *
     * @return The canonical root directory.
     */
    public File getRoot()
    {
        return files.getRoot();
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    @Override
    public boolean has(ResourceKey key)
    {
        Checks.notNull(key, KEY_NAME);
        return files.find(key) != null;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} also when the file resolves
     *             outside the root.
     */
    @Override
    public InputStream open(ResourceKey key)
    {
        Checks.notNull(key, KEY_NAME);
        return files.open(key);
    }
}
