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
package com.b3dgs.lionengine.resources.file;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The files under a root folder, found by key with the exact case of the key and never read outside the root
 * (ADR-0007, ADR-0032): the reading shared by {@link FileProvider} and {@link FileStorageProvider}.
 *
 * <p>
 * Thread-safe; it keeps no state but its root.
 * </p>
 */
final class FileRoot
{
    /** Key separator. */
    static final String SEPARATOR = "/";
    /** Names of a folder that cannot be listed. */
    private static final String[] NO_NAMES = new String[0];

    /**
     * Tells whether a folder has an entry of this exact name.
     *
     * @param folder The folder.
     * @param name The entry name.
     * @return {@code true} if the folder lists the name with the same case.
     */
    private static boolean contains(File folder, String name)
    {
        final String[] names = folder.list();
        if (names != null)
        {
            for (final String entry : names)
            {
                if (entry.equals(name))
                {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns the names of the entries of a folder, sorted in ascending {@link String#compareTo} order.
     *
     * @param folder The folder.
     * @return The names, a new array; empty if the folder cannot be listed.
     */
    static String[] getNames(File folder)
    {
        final String[] names = folder.list();
        if (names == null)
        {
            return NO_NAMES;
        }
        Arrays.sort(names);
        return names;
    }

    /** Root folder, canonical. */
    private final File root;
    /** Canonical path of the root followed by the system separator: every readable file starts with it. */
    private final String prefix;

    /**
     * Creates the files of an existing root folder.
     *
     * @param root The root folder; it must exist.
     * @throws IllegalArgumentException If {@code root} has no canonical path.
     */
    FileRoot(File root)
    {
        try
        {
            this.root = root.getCanonicalFile();
        }
        catch (final IOException exception)
        {
            throw new IllegalArgumentException("Root without canonical path: " + root, exception);
        }
        prefix = this.root.getPath() + File.separator;
    }

    /**
     * Returns the root folder.
     *
     * @return The canonical root folder.
     */
    File getRoot()
    {
        return root;
    }

    /**
     * Returns the entry reached by a path when every segment exists with its exact case.
     *
     * @param path The path, a key or a folder of the key space.
     * @return The entry, {@code null} if a segment does not exist with this exact case.
     */
    private File walk(String path)
    {
        final String[] segments = path.split(SEPARATOR);
        File file = root;
        int found = 0;
        while (found < segments.length && contains(file, segments[found]))
        {
            file = new File(file, segments[found]);
            found++;
        }
        if (found == segments.length)
        {
            return file;
        }
        return null;
    }

    /**
     * Returns the file of a key when it exists with the exact case of the key.
     *
     * @param key The key.
     * @return The file, {@code null} if there is no regular file with this exact path.
     */
    File find(ResourceKey key)
    {
        final File file = walk(key.path());
        if (file != null && file.isFile())
        {
            return file;
        }
        return null;
    }

    /**
     * Returns a folder of the key space when it exists with its exact case.
     *
     * @param folder The folder, {@code ""} for the root, otherwise a valid key path.
     * @return The folder, {@code null} if there is no folder with this exact path.
     */
    File findFolder(String folder)
    {
        final File file;
        if (folder.isEmpty())
        {
            file = root;
        }
        else
        {
            file = walk(folder);
        }
        if (file != null && file.isDirectory())
        {
            return file;
        }
        return null;
    }

    /**
     * Tells whether a file resolves under the root, its links followed: the file and each folder between it and the
     * root resolve under the root. Each element is checked on its own because {@link File#getCanonicalPath()} resolves
     * a link on Windows only when it is the last existing element of the path, not a linked folder in the middle.
     *
     * @param file The file, existing or not, built from {@link #getRoot()}.
     * @return {@code true} if the canonical path of the file and of each folder up to the root is under the root.
     * @throws IOException If a canonical path cannot be computed.
     */
    boolean isUnderRoot(File file) throws IOException
    {
        boolean under = true;
        File current = file;
        while (under && current != null && !root.equals(current))
        {
            under = current.getCanonicalPath().startsWith(prefix);
            current = current.getParentFile();
        }
        return under;
    }

    /**
     * Returns the error of a file that resolves outside the root.
     *
     * @param key The key of the file.
     * @param file The file.
     * @return The error, with reason {@link ResourceException.Reason#INACCESSIBLE}.
     */
    static ResourceException outside(ResourceKey key, File file)
    {
        return new ResourceException(key,
                                     ResourceException.Reason.INACCESSIBLE,
                                     new IOException("Outside the root: " + file));
    }

    /**
     * Opens the file of a key for reading.
     *
     * @param key The key.
     * @return A new stream, owned and closed by the caller.
     * @throws ResourceException With reason {@link ResourceException.Reason#MISSING} if there is no file of the key, or
     *             {@link ResourceException.Reason#INACCESSIBLE} if it cannot be read or resolves outside the root.
     */
    InputStream open(ResourceKey key)
    {
        final File file = find(key);
        if (file == null)
        {
            throw new ResourceException(key, ResourceException.Reason.MISSING, null);
        }
        try
        {
            if (!isUnderRoot(file))
            {
                throw outside(key, file);
            }
            return new FileInputStream(file);
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
    }
}
