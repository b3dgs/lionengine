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
package com.b3dgs.lionengine.resources.web;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * Files of a folder beside the page (REQ-RES-001, REQ-PLATFORM-009, ADR-0545).
 *
 * <p>
 * A server does not list a folder: the file {@value #INDEX} of the folder does, one path per line, written when the page is
 * packaged ({@code web/gradle/application.gradle.kts}). {@link #preload(ProgressListener)} brings every file in memory
 * before the game starts, several at a time; a file not brought yet is asked for when it is opened, and the Java thread
 * that opens it waits, so the loop stops meanwhile. A file read stays in memory.
 * </p>
 *
 * <p>
 * Threads: any Java thread of the page. A function the browser calls is none, and must not open a file.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebFiles implements ResourceProvider
{
    /** Name of the file that lists the others. */
    public static final String INDEX = "files.txt";
    /** Number of files asked for at a time. */
    private static final int THREADS = 8;

    /**
     * Told the files as they come.
     */
    @FunctionalInterface
    public interface ProgressListener
    {
        /**
         * Called when a file is in memory.
         *
         * @param loaded The number of files in memory.
         * @param count The number of files.
         */
        void onProgress(int loaded, int count);
    }

    /**
     * Opens a folder: reads its index, the calling Java thread waiting for it.
     *
     * @param folder The folder, relative to the page, such as {@code assets} (never {@code null}).
     * @return The files.
     * @throws IllegalArgumentException If {@code folder} is {@code null}.
     * @throws IOException If the server does not give the index.
     */
    public static WebFiles open(String folder) throws IOException
    {
        Checks.notNull(folder, "Folder");
        return new WebFiles(new PageFolder(folder));
    }

    /** Where the files are read. */
    private final FileSource source;
    /** Keys of the files. */
    private final Set<ResourceKey> keys = new HashSet<>();
    /** Files in memory. */
    private final Map<ResourceKey, byte[]> contents = new HashMap<>();

    /**
     * Creates the provider and reads the index.
     *
     * @param source Where the files are read.
     * @throws IOException If the index cannot be read.
     */
    WebFiles(FileSource source) throws IOException
    {
        super();
        this.source = source;
        new String(source.read(INDEX), StandardCharsets.UTF_8).lines()
                                                              .filter(line -> !line.isBlank())
                                                              .forEach(line -> keys.add(new ResourceKey(line)));
    }

    /**
     * Brings every file in memory, the calling Java thread waiting for them.
     *
     * @param listener Told each file as it comes (never {@code null}).
     * @throws IllegalArgumentException If {@code listener} is {@code null}.
     * @throws ResourceException If the server does not give a file.
     */
    public void preload(ProgressListener listener)
    {
        Checks.notNull(listener, "Listener");
        new Preload(listener).run();
    }

    /**
     * Reads a file, from memory if it is there.
     *
     * @param key The key of a file of the index.
     * @return The content.
     */
    private byte[] load(ResourceKey key)
    {
        byte[] content;
        synchronized (contents)
        {
            content = contents.get(key);
        }
        if (content == null)
        {
            try
            {
                content = source.read(key.path());
            }
            catch (final IOException exception)
            {
                throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
            }
            synchronized (contents)
            {
                contents.put(key, content);
            }
        }
        return content;
    }

    @Override
    public boolean has(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        return keys.contains(key);
    }

    @Override
    public InputStream open(ResourceKey key)
    {
        if (!has(key))
        {
            throw new ResourceException(key, ResourceException.Reason.MISSING, null);
        }
        return new ByteArrayInputStream(load(key));
    }

    /**
     * Load of every file by several threads, which wait for the server most of the time.
     */
    private final class Preload
    {
        /** Told each file. */
        private final ProgressListener listener;
        /** Files not asked for. */
        private final Queue<ResourceKey> waiting = new ArrayDeque<>(keys);
        /** Number of files in memory. */
        private int loaded;
        /** First failure, {@code null} if none. */
        private RuntimeException failure;

        /**
         * Creates the load.
         *
         * @param listener Told each file.
         */
        Preload(ProgressListener listener)
        {
            super();
            this.listener = listener;
        }

        /**
         * Loads the files and waits for the threads.
         */
        void run()
        {
            final Thread[] threads = new Thread[Math.min(THREADS, keys.size())];
            for (int i = 0; i < threads.length; i++)
            {
                threads[i] = new Thread(this::work, "lionengine-files-" + i);
                threads[i].setDaemon(true);
                threads[i].start();
            }
            try
            {
                for (final Thread thread : threads)
                {
                    thread.join();
                }
            }
            catch (final InterruptedException exception)
            {
                Thread.currentThread().interrupt();
                fail(new IllegalStateException("Interrupted", exception));
            }
            if (failure != null)
            {
                throw failure;
            }
        }

        /**
         * Loads files until none waits or one failed.
         */
        private void work()
        {
            try
            {
                for (ResourceKey key = next(); key != null; key = next())
                {
                    load(key);
                    count();
                }
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final RuntimeException exception)
            {
                fail(exception);
            }
        }

        /**
         * Takes a file.
         *
         * @return Its key, {@code null} if none waits.
         */
        private synchronized ResourceKey next()
        {
            return waiting.poll();
        }

        /**
         * Counts a file and tells it.
         */
        private synchronized void count()
        {
            loaded++;
            listener.onProgress(loaded, keys.size());
        }

        /**
         * Keeps the first failure and forgets the files that wait.
         *
         * @param exception The failure.
         */
        private synchronized void fail(RuntimeException exception)
        {
            if (failure == null)
            {
                failure = exception;
            }
            waiting.clear();
        }
    }
}
