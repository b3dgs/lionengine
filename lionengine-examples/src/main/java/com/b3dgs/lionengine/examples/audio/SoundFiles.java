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
package com.b3dgs.lionengine.examples.audio;

import java.io.IOException;
import java.io.InputStream;

import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * Files of the desktop example {@link SoundCheckDesktop}: the sounds of {@link SoundCheck} packaged with the classes,
 * in the folder {@link SoundCheck#FOLDER} next to the scene class, served under their keys (ADR-0126).
 */
final class SoundFiles
{
    /** Separator of the folder and the key in a class-path name. */
    private static final String SEPARATOR = "/";
    /** Error message of a file that is not packaged. */
    private static final String ERROR_MISSING = "Packaged file not found: ";

    /**
     * Returns the resources of the example: its two sounds, packaged with the classes.
     *
     * @return The resources holding {@link SoundCheck#MUSIC} and {@link SoundCheck#CHIME}.
     */
    static Resources createResources()
    {
        final StreamProvider files = new StreamProvider();
        for (final ResourceKey key : new ResourceKey[]
        {
            SoundCheck.MUSIC, SoundCheck.CHIME
        })
        {
            files.register(key, () -> open(key));
        }
        return new Resources(files);
    }

    /**
     * Opens a packaged sound; package-private for the test of a missing file.
     *
     * @param key The key of the sound, its path in the folder {@link SoundCheck#FOLDER}.
     * @return The stream, owned by the caller.
     * @throws IOException If the sound is not packaged.
     */
    static InputStream open(ResourceKey key) throws IOException
    {
        final InputStream stream = SoundCheck.class.getResourceAsStream(SoundCheck.FOLDER + SEPARATOR + key.path());
        if (stream == null)
        {
            throw new IOException(ERROR_MISSING + key.path());
        }
        return stream;
    }

    /**
     * Private constructor.
     */
    private SoundFiles()
    {
        throw new UnsupportedOperationException();
    }
}
