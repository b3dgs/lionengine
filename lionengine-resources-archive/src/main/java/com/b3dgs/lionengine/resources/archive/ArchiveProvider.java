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
package com.b3dgs.lionengine.resources.archive;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * Read-only provider of the entries of a ZIP archive under a root folder of the archive, read through
 * {@link ZipFile} (ADR-0007, ADR-0037, ADR-0211, REQ-RES-002, REQ-RES-006).
 *
 * <p>
 * A key {@code sprites/hero.png} of a provider rooted at {@code data} reads the entry {@code data/sprites/hero.png};
 * the empty root is the root of the archive. A root is a folder name written like a key, without leading or trailing
 * {@code /}; a root that no entry starts with gives a provider without resources. Entry names are matched exactly:
 * case-sensitive, {@code /} separated, read as UTF-8. Directory entries, and the folders that entry names imply, are
 * not resources; a name that is also a directory entry of the archive ({@code name/}) is a folder.
 * </p>
 *
 * <p>
 * The key syntax of {@link ResourceKey} forbids a leading {@code /}, {@code \}, and {@code .} and {@code ..} segments,
 * so an entry whose name holds them is never reached; the provider writes nothing to the file system.
 * </p>
 *
 * <p>
 * Ownership: the provider opens the archive when it is created and keeps it open; each {@link #open(ResourceKey)}
 * inflates its entry as the caller reads. The application owns the provider and closes it once no thread reads through
 * it any more ({@link #close()}): the close also closes the streams still open, whose next read throws an
 * {@link IOException}, and {@link #has(ResourceKey)} and {@link #open(ResourceKey)} then throw
 * {@link IllegalStateException}. An entry whose data is damaged fails when it is read, with an {@link IOException} of
 * its stream.
 * </p>
 *
 * <p>
 * Read-only. Thread-safe for reading: {@link ZipFile} serializes the reads of its entries. The calls used are
 * available since Android API 1 and run on API 26 by the device test of the resources.
 * </p>
 *
 * @since 11.0.0
 */
public final class ArchiveProvider implements ResourceProvider, AutoCloseable
{
    /** Separator of the root and the key. */
    private static final String SEPARATOR = "/";

    /**
     * Checks that a key is not {@code null}.
     *
     * @param key The key.
     * @throws IllegalArgumentException If the key is {@code null}.
     */
    private static void checkKey(ResourceKey key)
    {
        if (key == null)
        {
            throw new IllegalArgumentException("Key must not be null");
        }
    }

    /**
     * Returns the prefix of the entry names of a root.
     *
     * @param root The root folder, or the empty string.
     * @return The root and a separator, or the empty string.
     * @throws IllegalArgumentException If {@code root} is {@code null} or not a valid path.
     */
    private static String prefix(String root)
    {
        if (root == null)
        {
            throw new IllegalArgumentException("Root must not be null");
        }
        if (root.isEmpty())
        {
            return "";
        }
        return new ResourceKey(root).path() + SEPARATOR;
    }

    /**
     * Opens an archive.
     *
     * @param archive The archive file.
     * @return The opened archive.
     * @throws IllegalArgumentException If {@code archive} is {@code null} or not an existing file.
     * @throws UncheckedIOException If the archive cannot be read or is not a ZIP archive.
     */
    private static ZipFile openArchive(File archive)
    {
        if (archive == null || !archive.isFile())
        {
            throw new IllegalArgumentException("Not a file: " + archive);
        }
        try
        {
            return new ZipFile(archive);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException("Archive cannot be opened: " + archive, exception);
        }
    }

    /** Archive read, open until {@link #close()}. */
    private final ZipFile zip;
    /** Prefix of every entry name: the root and a separator, or nothing. */
    private final String prefix;
    /** Closed state, read by every thread. */
    private volatile boolean closed;

    /**
     * Creates a provider of the entries of a ZIP archive under a root folder of the archive, and opens the archive.
     *
     * @param archive The ZIP archive file; it must exist (never {@code null}).
     * @param root The root folder in the archive, written like a {@link ResourceKey} (for example {@code data}), or the
     *            empty string for the root of the archive (never {@code null}).
     * @throws IllegalArgumentException If {@code archive} is {@code null} or not an existing file, or if {@code root}
     *             is {@code null} or not a valid path (leading or trailing {@code /}, empty segment, {@code .} or
     *             {@code ..} segment).
     * @throws UncheckedIOException If the archive cannot be read or is not a ZIP archive that {@link ZipFile} accepts.
     */
    public ArchiveProvider(File archive, String root)
    {
        super();

        prefix = prefix(root);
        zip = openArchive(archive);
    }

    /**
     * Returns the entry of a key when it names a file.
     *
     * @param key The key.
     * @return The entry, {@code null} if the archive has no such entry or if it is a directory.
     * @throws IllegalStateException If the provider is closed.
     */
    private ZipEntry find(ResourceKey key)
    {
        if (closed)
        {
            throw new IllegalStateException("Archive provider closed: " + zip.getName());
        }
        final String name = prefix + key.path();
        final ZipEntry entry = zip.getEntry(name);
        if (entry == null || isFolder(entry, name))
        {
            return null;
        }
        return entry;
    }

    /**
     * Tells whether an entry found by name is a folder. {@link ZipFile#getEntry(String)} also finds the directory entry
     * {@code name/}; on Android 8 (API 26) it then gives it the name looked up, without the trailing {@code /}, so that
     * {@link ZipEntry#isDirectory()} is {@code false}: the directory entry is looked up too.
     *
     * @param entry The entry found.
     * @param name The name looked up.
     * @return {@code true} if it is a folder.
     */
    private boolean isFolder(ZipEntry entry, String name)
    {
        return entry.isDirectory() || zip.getEntry(name + SEPARATOR) != null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Looks the entry up and opens no stream.
     * </p>
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws IllegalStateException If the provider is closed.
     */
    @Override
    public boolean has(ResourceKey key)
    {
        checkKey(key);
        return find(key) != null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The stream inflates the entry as it is read; {@link #close()} closes it too.
     * </p>
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws IllegalStateException If the provider is closed.
     */
    @Override
    public InputStream open(ResourceKey key)
    {
        checkKey(key);
        final ZipEntry entry = find(key);
        if (entry == null)
        {
            throw new ResourceException(key, ResourceException.Reason.MISSING, null);
        }
        try
        {
            return zip.getInputStream(entry);
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @return Always {@code false}: the archive is game data.
     */
    @Override
    public boolean isWritable()
    {
        return false;
    }

    /**
     * Refuses writing: the provider is read-only.
     *
     * @param key The resource key.
     * @return Never returns.
     * @throws IllegalStateException Always.
     */
    @Override
    public OutputStream openWrite(ResourceKey key)
    {
        throw new IllegalStateException("Read-only provider of an archive: " + zip.getName());
    }

    /**
     * Closes the archive and the streams of its entries still open. A second close has no effect.
     *
     * @throws UncheckedIOException If the archive cannot be closed; the provider is closed all the same.
     */
    @Override
    public void close()
    {
        if (closed)
        {
            return;
        }
        closed = true;
        try
        {
            zip.close();
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException("Archive cannot be closed: " + zip.getName(), exception);
        }
    }
}
