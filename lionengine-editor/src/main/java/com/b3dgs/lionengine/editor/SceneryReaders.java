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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.effect.ParticleEffectLoader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.scenery.BackgroundLoader;
import com.b3dgs.lionengine.scenery.ThemeLoader;
import com.b3dgs.lionengine.scenery.WaterLoader;

/**
 * The {@link FormatReader}s of the files of the scenery of a level and of its effects, for {@link EngineExtension}:
 * each reads the file with the loader of the game, from the resource root of the file.
 */
final class SceneryReaders
{
    /**
     * Reads a particle file.
     *
     * @param file The data file.
     * @throws DefinitionException If the file is not valid.
     */
    static void readParticles(DataFile file)
    {
        new ParticleLoader(file.resources()).load(file.key());
    }

    /**
     * Reads a particle effect file with the particle files it names, from the resource root of the file.
     *
     * @param file The data file.
     * @throws DefinitionException If the file or a particle file it names is not valid, or a particle file is missing
     *             (located at the member that names it).
     */
    static void readParticleEffect(DataFile file)
    {
        try
        {
            new ParticleEffectLoader(file.resources()).load(file.key());
        }
        catch (final ResourceException exception)
        {
            throw KeyErrors.of(file.root(), exception);
        }
    }

    /**
     * Reads a background file.
     *
     * @param file The data file.
     * @throws DefinitionException If the file is not valid.
     */
    static void readBackground(DataFile file)
    {
        new BackgroundLoader(file.resources()).load(file.key());
    }

    /**
     * Reads a water file.
     *
     * @param file The data file.
     * @throws DefinitionException If the file is not valid.
     */
    static void readWater(DataFile file)
    {
        new WaterLoader(file.resources()).load(file.key());
    }

    /**
     * Reads a theme file with the files it names, from the resource root of the file.
     *
     * @param file The data file.
     * @throws DefinitionException If the file or a file it names is not valid, a file it names is missing (located at
     *             the member that names it) or its palette image cannot be decoded.
     */
    static void readTheme(DataFile file)
    {
        try
        {
            new ThemeLoader(file.resources()).load(file.key());
        }
        catch (final ResourceException exception)
        {
            throw KeyErrors.of(file.root(), exception);
        }
        catch (final ImageDecodingException exception)
        {
            final DefinitionException error = new DefinitionException(exception.getMessage(), file.root(), null, null);
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Private constructor.
     */
    private SceneryReaders()
    {
        throw new UnsupportedOperationException();
    }
}
