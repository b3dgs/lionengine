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
import java.io.OutputStream;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * The resources given to the check of a document: the bytes to check served under the key of the document, before
 * the resources of the game (ADR-0332 decision 3, ADR-0344).
 *
 * <p>
 * A {@link StreamProvider} placed first serves the bytes; every other key is looked up in the resources of the game,
 * read only. A reader that loads its file through the resources ({@code ParticleLoader.load(resources, key)}) so
 * reads the changed content, and the files it refers to from the game.
 * </p>
 */
final class ServedResources
{
    /** Provider of the bytes to check, placed first. */
    private final StreamProvider served = new StreamProvider();
    /** Key of the document. */
    private final ResourceKey key;
    /** The resources given to the check. */
    private final Resources resources;

    /**
     * Creates the resources of the checks of a document.
     *
     * @param game The resources of the game (never {@code null}).
     * @param key The key of the document (never {@code null}).
     */
    ServedResources(Resources game, ResourceKey key)
    {
        this.key = key;
        resources = new Resources(served, new GameProvider(game));
    }

    /**
     * Serves bytes under the key of the document.
     *
     * @param bytes The bytes to check, not changed afterwards.
     * @return The resources that serve them first.
     */
    Resources serve(byte[] bytes)
    {
        served.register(key, () -> new ByteArrayInputStream(bytes));
        return resources;
    }

    /**
     * The resources of the game as a provider, read only.
     */
    static final class GameProvider implements ResourceProvider
    {
        /** The resources of the game. */
        private final Resources game;

        /**
         * Creates the provider.
         *
         * @param game The resources of the game.
         */
        GameProvider(Resources game)
        {
            this.game = game;
        }

        @Override
        public boolean has(ResourceKey key)
        {
            return game.exists(key);
        }

        @Override
        public InputStream open(ResourceKey key)
        {
            return game.open(key);
        }

        @Override
        public boolean isWritable()
        {
            return false;
        }

        /**
         * Refuses writing: a check only reads.
         *
         * @param key The resource key.
         * @return Never returns.
         * @throws IllegalStateException Always.
         */
        @Override
        public OutputStream openWrite(ResourceKey key)
        {
            throw new IllegalStateException("A check cannot write: " + key);
        }
    }
}
