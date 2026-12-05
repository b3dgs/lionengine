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
package com.b3dgs.lionengine.resources.memory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * Writable provider that keeps its resources in memory, for temporary storage, generated content and the tests of a
 * storage (ADR-0032, ADR-0189, REQ-RES-002, REQ-RES-006, REQ-SAVE-002).
 *
 * <p>
 * Content is written with {@link #openWrite(ResourceKey)} and becomes readable when the stream is closed; until then,
 * readers get the previous content, if any. Stored content is never modified: a write replaces it, so streams already
 * opened keep reading the content they started with. Content lives as long as the provider: it is lost at exit.
 * {@link #list(String)} gives the keys stored directly in a folder and {@link #delete(ResourceKey)} removes a key.
 * </p>
 *
 * <p>
 * Threads: reading and listing are thread-safe; writing and deleting run on the runtime thread only, as for every
 * provider.
 * </p>
 *
 * @since 11.0.0
 */
public final class MemoryProvider implements ResourceProvider
{
    /** Key separator. */
    private static final char SEPARATOR = '/';
    /** Order of the listed keys: by path, as {@link String#compareTo} sorts. */
    private static final Comparator<ResourceKey> BY_PATH = (first, second) -> first.path().compareTo(second.path());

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

    /** Guards the content. */
    private final Object lock = new Object();
    /** Content by key, never modified once stored. */
    private final Map<ResourceKey, byte[]> contents = new HashMap<>();

    /**
     * Creates an empty provider.
     */
    public MemoryProvider()
    {
        super();
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    @Override
    public boolean has(ResourceKey key)
    {
        checkKey(key);
        synchronized (lock)
        {
            return contents.containsKey(key);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    @Override
    public InputStream open(ResourceKey key)
    {
        checkKey(key);
        final byte[] data;
        synchronized (lock)
        {
            data = contents.get(key);
        }
        if (data == null)
        {
            throw new ResourceException(key, ResourceException.Reason.MISSING, null);
        }
        return new ByteArrayInputStream(data);
    }

    /**
     * {@inheritDoc}
     *
     * @return {@code true}: this provider stores what is written.
     */
    @Override
    public boolean isWritable()
    {
        return true;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The content is stored when the stream is first closed; bytes written after that are ignored. Never throws
     * {@link ResourceException}: memory storage cannot fail to write.
     * </p>
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    @Override
    public OutputStream openWrite(ResourceKey key)
    {
        checkKey(key);
        return new StoredOutput(key);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If {@code folder} is {@code null} or not a valid path.
     */
    @Override
    public List<ResourceKey> list(String folder)
    {
        final String prefix = toPrefix(folder);
        final List<ResourceKey> keys = new ArrayList<>();
        synchronized (lock)
        {
            for (final ResourceKey key : contents.keySet())
            {
                final String path = key.path();
                if (path.startsWith(prefix) && path.indexOf(SEPARATOR, prefix.length()) < 0)
                {
                    keys.add(key);
                }
            }
        }
        keys.sort(BY_PATH);
        return keys;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Never throws {@link ResourceException}: memory storage cannot fail to delete.
     * </p>
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    @Override
    public boolean delete(ResourceKey key)
    {
        checkKey(key);
        synchronized (lock)
        {
            return contents.remove(key) != null;
        }
    }

    /**
     * Returns the start of the paths of the keys stored directly in a folder.
     *
     * @param folder The folder, {@code ""} for the root.
     * @return {@code ""} for the root, otherwise the folder followed by the separator.
     * @throws IllegalArgumentException If {@code folder} is {@code null} or not a valid path.
     */
    private static String toPrefix(String folder)
    {
        if (folder == null)
        {
            throw new IllegalArgumentException("Folder must not be null");
        }
        final String prefix;
        if (folder.isEmpty())
        {
            prefix = folder;
        }
        else
        {
            prefix = new ResourceKey(folder).path() + SEPARATOR;
        }
        return prefix;
    }

    /**
     * Write stream that stores its content at its first close.
     */
    private final class StoredOutput extends ByteArrayOutputStream
    {
        /** Key written. */
        private final ResourceKey key;
        /** {@code true} once closed. */
        private boolean closed;

        /**
         * Creates the stream.
         *
         * @param key The key written.
         */
        StoredOutput(ResourceKey key)
        {
            super();
            this.key = key;
        }

        @Override
        public void close()
        {
            if (!closed)
            {
                closed = true;
                final byte[] data = toByteArray();
                synchronized (lock)
                {
                    contents.put(key, data);
                }
            }
        }
    }
}
