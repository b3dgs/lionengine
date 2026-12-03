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
package com.b3dgs.lionengine.examples.input;

import java.io.ByteArrayInputStream;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * Resources serving one file from bytes held by the example, so that the bindings are loaded by their key as a game
 * loads its own file from its providers (ADR-0163).
 */
final class BindingsSource
{
    /**
     * Private constructor.
     */
    private BindingsSource()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns resources serving one file.
     *
     * @param key The key of the file.
     * @param utf8 The content of the file, not copied.
     * @return The resources, with one provider having only that key.
     */
    static Resources serve(ResourceKey key, byte[] utf8)
    {
        final StreamProvider provider = new StreamProvider();
        provider.register(key, () -> new ByteArrayInputStream(utf8));
        return new Resources(provider);
    }
}
