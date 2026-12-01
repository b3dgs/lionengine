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
package com.b3dgs.lionengine.examples.render;

import java.io.IOException;
import java.io.InputStream;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * The shaders of {@link CrtExample} and {@link LibretroExample}: packaged with the classes, next to them, served by a
 * {@link StreamProvider}.
 */
final class CrtFiles
{
    /** Error message of a shader that is not packaged. */
    private static final String ERROR_MISSING = "Packaged shader not found: ";

    /**
     * Returns the resources holding packaged shaders.
     *
     * @param keys The keys of the shaders, their paths next to the classes of the example.
     * @return The resources holding them.
     */
    static Resources createResources(ResourceKey... keys)
    {
        final StreamProvider files = new StreamProvider();
        for (final ResourceKey key : keys)
        {
            files.register(key, () -> open(key));
        }
        return new Resources(files);
    }

    /**
     * Opens a packaged shader; package-private for the test of a missing file.
     *
     * @param key The key of the shader, its path next to the classes of the example.
     * @return The stream, owned by the caller.
     * @throws IOException If the shader is not packaged.
     */
    static InputStream open(ResourceKey key) throws IOException
    {
        final InputStream stream = CrtFiles.class.getResourceAsStream(key.path());
        if (stream == null)
        {
            throw new IOException(ERROR_MISSING + key.path());
        }
        return stream;
    }

    /**
     * Private constructor.
     */
    private CrtFiles()
    {
        throw new UnsupportedOperationException();
    }
}
