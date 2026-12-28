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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.RegistryIds;
import com.b3dgs.lionengine.resources.FileStorageProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Saves of a game kept by the browser, in the {@code localStorage} of the site (REQ-RES-006, REQ-PLATFORM-009,
 * ADR-0545).
 *
 * <p>
 * A save is written at once, whole, when its stream is closed. The browser gives a site about five million characters,
 * and a save takes four for three bytes: a write it refuses fails with a {@link IOException}. The saves belong
 * to the address of the page and to the browser of the player, who may erase them with the data of the site; two games
 * of one site have two game ids.
 * </p>
 *
 * @since 11.0.0
 */
public final class WebSaves implements ResourceProvider
{
    /** Warning of a store without storage. */
    private static final String SAVE_OFF = "The browser keeps nothing for the site: saving is off, the saves are lost"
                                           + " when the game ends";
    /** Start of the names in the storage. */
    private static final String ROOT = "lionengine/";
    /** Separator of the folders. */
    private static final char SEPARATOR = '/';

    /**
     * Opens the saves of a game, as {@link SaveStore#openOrOff(String, Log, int)} does in a folder: where the browser
     * keeps nothing, the store is off, with a warning in the log.
     *
     * @param gameId The id of the game, as {@link FileStorageProvider#forUserData(String)} takes it.
     * @param log The log (never {@code null}).
     * @param readLimit The largest size of a save in bytes, from 1 to {@link SaveStore#MAX_READ_LIMIT}.
     * @return The store, off or not.
     * @throws IllegalArgumentException If an argument is not valid.
     */
    public static SaveStore openOrOff(String gameId, Log log, int readLimit)
    {
        checkGameId(gameId);
        Checks.notNull(log, "Log");
        final LocalStorage storage = LocalStorage.open();
        final SaveStore store;
        if (storage == null)
        {
            log.log(LogLevel.WARNING, SAVE_OFF);
            store = SaveStore.createOff(readLimit);
        }
        else
        {
            store = new SaveStore(new WebSaves(storage, gameId), readLimit);
        }
        return store;
    }

    /**
     * Refuses an invalid game id.
     *
     * @param gameId The id.
     */
    private static void checkGameId(String gameId)
    {
        if (!RegistryIds.isValidName(gameId) || gameId.length() > FileStorageProvider.MAX_GAME_ID_LENGTH)
        {
            throw new IllegalArgumentException("Invalid game id: " + gameId);
        }
    }

    /** Storage. */
    private final SaveStorage storage;
    /** Start of the names of the game. */
    private final String root;

    /**
     * Creates the saves of a game over a storage.
     *
     * @param storage The storage.
     * @param gameId The id of the game.
     */
    WebSaves(SaveStorage storage, String gameId)
    {
        super();
        checkGameId(gameId);
        this.storage = storage;
        root = ROOT + gameId + SEPARATOR;
    }

    /**
     * Returns the name of a save in the storage.
     *
     * @param key The key.
     * @return The name.
     */
    private String name(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        return root + key.path();
    }

    @Override
    public boolean has(ResourceKey key)
    {
        return storage.get(name(key)) != null;
    }

    @Override
    public InputStream open(ResourceKey key)
    {
        final String text = storage.get(name(key));
        if (text == null)
        {
            throw new ResourceException(key, ResourceException.Reason.MISSING, null);
        }
        try
        {
            return new ByteArrayInputStream(Base64.getDecoder().decode(text));
        }
        catch (final IllegalArgumentException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
    }

    @Override
    public boolean isWritable()
    {
        return true;
    }

    @Override
    public OutputStream openWrite(ResourceKey key)
    {
        return new Output(name(key));
    }

    @Override
    public List<ResourceKey> list(String folder)
    {
        Checks.notNull(folder, "Folder");
        // The key checks the folder.
        final String start = folder.isEmpty() ? root : name(new ResourceKey(folder)) + SEPARATOR;
        final List<ResourceKey> keys = new ArrayList<>();
        for (final String name : storage.getNames())
        {
            if (name.startsWith(start) && name.indexOf(SEPARATOR, start.length()) < 0)
            {
                keys.add(new ResourceKey(name.substring(root.length())));
            }
        }
        keys.sort(null);
        return keys;
    }

    @Override
    public boolean delete(ResourceKey key)
    {
        final boolean found = has(key);
        storage.remove(name(key));
        return found;
    }

    /**
     * Save being written, kept in memory until it is closed.
     */
    private final class Output extends ByteArrayOutputStream
    {
        /** Name in the storage. */
        private final String name;
        /** Whether the stream was closed. */
        private boolean closed;

        /**
         * Creates the stream.
         *
         * @param name The name in the storage.
         */
        Output(String name)
        {
            super();
            this.name = name;
        }

        @Override
        public void close() throws IOException
        {
            if (!closed)
            {
                closed = true;
                storage.set(name, Base64.getEncoder().encodeToString(toByteArray()));
            }
        }
    }
}
