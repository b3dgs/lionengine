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
package com.b3dgs.lionengine.showcase;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The saves of a game test of the showcase: a store over a memory provider that counts the writes of each key, the
 * warnings logged, and the means to put a file in the memory as a damaged disk would (REQ-SAVE-006, REQ-SAVE-007).
 *
 * <p>
 * A test starts its game, over {@link #getStore()}, once to change its options and again to find them: the memory
 * stays between the two starts, as the folder of the player does. The writes are counted on the provider, under the
 * key {@code <game>/settings.json}, so that a test tells that nothing was written during play.
 * </p>
 */
public final class SettingsFixture
{
    /** Part of the key of a settings file after the name of the game. */
    private static final String FILE = "/settings.json";

    /** The memory the saves are kept in. */
    private final FakeResourceProvider memory = new FakeResourceProvider(true);
    /** The memory, counting the writes. */
    private final CountingProvider provider = new CountingProvider(memory);
    /** The store of the saves. */
    private final SaveStore store = new SaveStore(provider);
    /** The warnings logged. */
    private final List<String> warnings = new ArrayList<>();
    /** The log of the game, keeping the warnings. */
    private final Log log = new Log((level, message, error) ->
    {
        if (level == LogLevel.WARNING)
        {
            warnings.add(message.toString());
        }
    });

    /**
     * Creates the fixture, with nothing saved.
     */
    public SettingsFixture()
    {
        super();
    }

    /**
     * Returns the store of the saves, to give to {@code Showcase.keepSettings}.
     *
     * @return The store.
     */
    public SaveStore getStore()
    {
        return store;
    }

    /**
     * Returns the log of the game.
     *
     * @return The log, which keeps the warnings.
     */
    public Log getLog()
    {
        return log;
    }

    /**
     * Returns the number of warnings logged so far.
     *
     * @return The number.
     */
    public int getWarnings()
    {
        return warnings.size();
    }

    /**
     * Returns the warnings logged so far.
     *
     * @return The messages, in order.
     */
    public List<String> getMessages()
    {
        return new ArrayList<>(warnings);
    }

    /**
     * Returns the number of times the settings file of a game was opened for writing.
     *
     * @param game The name of the game, such as {@code rally}.
     * @return The number of writes of the key, its backup excepted.
     */
    public int getWrites(String game)
    {
        return provider.getWrites(game + FILE);
    }

    /**
     * Puts a text in the settings file of a game, as a disk would hold it, without counting a write.
     *
     * @param game The name of the game.
     * @param text The content of the file.
     */
    public void put(String game, String text)
    {
        try (OutputStream out = memory.openWrite(new ResourceKey(game + FILE)))
        {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
        catch (final IOException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Tells whether the settings file of a game exists.
     *
     * @param game The name of the game.
     * @return {@code true} if there is a file.
     */
    public boolean has(String game)
    {
        return memory.has(new ResourceKey(game + FILE));
    }

    /**
     * Returns the content of the settings file of a game.
     *
     * @param game The name of the game.
     * @return The text of the file.
     */
    public String get(String game)
    {
        try (InputStream in = memory.open(new ResourceKey(game + FILE)))
        {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (final IOException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * A provider over another that counts how many times each key is opened for writing.
     */
    private static final class CountingProvider implements ResourceProvider
    {
        /** The provider the calls go to. */
        private final ResourceProvider provider;
        /** The writes of each path. */
        private final Map<String, Integer> writes = new HashMap<>();

        /**
         * Creates the provider.
         *
         * @param provider The provider the calls go to.
         */
        CountingProvider(ResourceProvider provider)
        {
            this.provider = provider;
        }

        /**
         * Returns the writes of a path.
         *
         * @param path The path of the key.
         * @return The number of times it was opened for writing.
         */
        int getWrites(String path)
        {
            return writes.getOrDefault(path, 0);
        }

        @Override
        public boolean has(ResourceKey key)
        {
            return provider.has(key);
        }

        @Override
        public InputStream open(ResourceKey key)
        {
            return provider.open(key);
        }

        @Override
        public boolean isWritable()
        {
            return provider.isWritable();
        }

        @Override
        public OutputStream openWrite(ResourceKey key)
        {
            writes.merge(key.path(), 1, Integer::sum);
            return provider.openWrite(key);
        }

        @Override
        public List<ResourceKey> list(String folder)
        {
            return provider.list(folder);
        }

        @Override
        public boolean delete(ResourceKey key)
        {
            return provider.delete(key);
        }
    }
}
