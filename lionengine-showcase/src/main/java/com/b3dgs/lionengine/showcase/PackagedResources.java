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

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * The resources of a game whose files are packaged with its classes (ADR-0104, ADR-0111).
 *
 * <p>
 * A {@link StreamProvider} serves each file under its resource key, the path of the file relative to the package of the
 * class given, so that the image cache and the sound caches read them as any other resource. Every file is listed by
 * hand until the engine reads packaged files by itself ({@code OQ-181}). Shared by the games of the showcase.
 * </p>
 *
 * @since 11.0.0
 */
public final class PackagedResources
{
    /** Error message of a missing packaged file. */
    private static final String ERROR_MISSING = "Packaged file not found: ";

    /**
     * Creates the resources of the files packaged next to a class.
     *
     * @param owner The class next to which the files are packaged.
     * @param keys The keys of the files, their paths relative to the package of the class.
     * @return The resources.
     */
    public static Resources create(Class<?> owner, ResourceKey... keys)
    {
        final StreamProvider files = new StreamProvider();
        for (final ResourceKey key : keys)
        {
            files.register(key, () -> open(owner, key));
        }
        return new Resources(files);
    }

    /**
     * Opens a file packaged next to a class.
     *
     * @param owner The class next to which the file is packaged.
     * @param key The key of the file, its path relative to the package of the class.
     * @return The stream, owned by the caller.
     * @throws IOException If the file is not packaged.
     */
    private static InputStream open(Class<?> owner, ResourceKey key) throws IOException
    {
        final InputStream stream = owner.getResourceAsStream(key.path());
        if (stream == null)
        {
            throw new IOException(ERROR_MISSING + key.path());
        }
        return stream;
    }

    /**
     * Private constructor.
     */
    private PackagedResources()
    {
        throw new UnsupportedOperationException();
    }
}
