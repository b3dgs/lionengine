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
package com.b3dgs.lionengine.graphics.effect;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Reading of a particle effect file through the parameters of {@link ParticleEffectSchema}, and the checks they cannot
 * state, each located at the value refused (REQ-PART-015, REQ-DEF-002).
 */
final class ParticleEffectFile
{
    /**
     * Reads the definition of a document, then checks that every member was read.
     *
     * @param file The configuration of the root object of the document.
     * @param source The definitions of the particle files.
     * @return The definition.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of the
     *             wrong kind, or refused.
     */
    static ParticleEffectDefinition read(Configuration file, ParticleSource source)
    {
        ParticleEffectSchema.HEADER.read(file);
        final List<ParticleEffectPart> parts = new ArrayList<>();
        for (final Configuration part : ParticleEffectSchema.PARTS.read(file))
        {
            parts.add(readPart(part, source));
        }
        file.checkAllRead();
        return new ParticleEffectDefinition(parts);
    }

    /**
     * Reads a part.
     *
     * @param part The configuration of the part.
     * @param source The definitions of the particle files.
     * @return The part.
     * @throws DefinitionException If a member is refused.
     */
    static ParticleEffectPart readPart(Configuration part, ParticleSource source)
    {
        final ResourceKey particles = ResourceKey.read(part, ParticleEffectSchema.PARTICLES);
        final ResourceKey sheet = ResourceKey.read(part, ParticleEffectSchema.SHEET);
        final int capacity = ParticleEffectSchema.CAPACITY.readInt(part);
        final ParticleEffectTiming timing = readTiming(part);
        final List<Double> offset = ParticleEffectSchema.OFFSET.read(part);
        final int layer = ParticleEffectSchema.LAYER.readInt(part);
        return new ParticleEffectPart(source.load(particles),
                                      sheet,
                                      capacity,
                                      timing,
                                      offset.get(0).doubleValue(),
                                      offset.get(1).doubleValue(),
                                      layer);
    }

    /**
     * Reads the timing of a part.
     *
     * @param part The configuration of the part.
     * @return The timing.
     * @throws DefinitionException If a member is refused, the part throws nothing, or it has both a duration and no
     *             end.
     */
    private static ParticleEffectTiming readTiming(Configuration part)
    {
        final double duration = ParticleEffectSchema.DURATION.readDouble(part);
        final boolean endless = ParticleEffectSchema.ENDLESS.readBoolean(part);
        if (endless && duration > 0.0)
        {
            throw part.createError(ParticleEffectSchema.ENDLESS.getName(), "Endless part with a duration");
        }
        final int burst = ParticleEffectSchema.BURST.readInt(part);
        if (burst == 0 && duration <= 0.0 && !endless)
        {
            throw part.createError(ParticleEffectSchema.BURST.getName(), "Part without burst nor duration");
        }
        return new ParticleEffectTiming(burst,
                                        ParticleEffectSchema.DELAY.readDouble(part),
                                        endless ? ParticleEffectTiming.ENDLESS : duration);
    }

    /**
     * Private constructor.
     */
    private ParticleEffectFile()
    {
        throw new UnsupportedOperationException();
    }
}
