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
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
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
    /** Real path of the root, its links resolved by the file system: every readable file resolves under it. */
    private final Path realRoot;

    /**
     * Creates the files of an existing root folder.
     *
     * @param root The root folder; it must exist.
     * @throws IllegalArgumentException If {@code root} has no canonical path or no real path.
     */
    FileRoot(File root)
    {
        try
        {
            this.root = root.getCanonicalFile();
            realRoot = this.root.toPath().toRealPath();
        }
        catch (final IOException exception)
        {
            throw new IllegalArgumentException("Root without canonical path: " + root, exception);
        }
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
     * Tells whether a file resolves under the root, its links followed: the real path of the file, or of its nearest
     * existing parent when the file does not exist yet, is under the real path of the root.
     *
     * <p>
     * The links are resolved by the file system ({@link Path#toRealPath(LinkOption...)}), which follows a link at any
     * depth of the path on every system. {@link File#getCanonicalPath()} is not used for this: on Windows it resolves
     * no symbolic link before Java 24, so a link to a file outside the root would be read as a file of the root on the
     * Java 21 runtime of the engine (ADR-0393). An element that does not exist cannot be a link; a link whose target
     * does not exist has no real path and fails with an {@link IOException}.
     * </p>
     *
     * @param file The file, existing or not, built from {@link #getRoot()}.
     * @return {@code true} if the file is the root or resolves under it.
     * @throws IOException If the real path of the file or of its nearest existing parent cannot be read.
     */
    boolean isUnderRoot(File file) throws IOException
    {
        File current = file;
        Path existing = null;
        while (existing == null && current != null && !root.equals(current))
        {
            final Path path = current.toPath();
            if (Files.exists(path, LinkOption.NOFOLLOW_LINKS))
            {
                existing = path;
            }
            else
            {
                current = current.getParentFile();
            }
        }
        if (existing != null)
        {
            return existing.toRealPath().startsWith(realRoot);
        }
        return current != null;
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
