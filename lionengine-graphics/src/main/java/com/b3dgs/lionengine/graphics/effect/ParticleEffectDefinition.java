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

import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What a particle effect is made of: its parts, one emitter each, in the order they are updated and drawn
 * (REQ-PART-015). Written in code, or read from a file by {@link ParticleEffectLoader}.
 *
 * <p>
 * Immutable: one definition serves any number of {@link ParticleEffect}, and any thread may read it.
 * </p>
 *
 * @param parts The parts, at least one, unmodifiable.
 * @since 11.0.0
 */
public record ParticleEffectDefinition(List<ParticleEffectPart> parts)
{
    /**
     * Creates a definition.
     *
     * @param parts The parts, at least one, none {@code null}; copied.
     * @throws IllegalArgumentException If the parts are {@code null} or empty, or one is {@code null}.
     */
    public ParticleEffectDefinition
    {
        if (parts == null || parts.isEmpty())
        {
            throw new IllegalArgumentException("Effect without part");
        }
        for (final ParticleEffectPart part : parts)
        {
            if (part == null)
            {
                throw new IllegalArgumentException("Part must not be null");
            }
        }
        parts = List.copyOf(parts);
    }

    /**
     * Returns the sheets the particles are drawn from, which the game loads into the {@link SheetGroup} it gives to
     * the effect. The frames a {@link ParticleDefinition} names are checked against them there.
     *
     * @return The ids of the sheets, each once, in the order of the parts, unmodifiable; empty for an effect whose
     *         particles are all squares.
     */
    public List<ResourceKey> getSheets()
    {
        final List<ResourceKey> sheets = new ArrayList<>();
        for (final ParticleEffectPart part : parts)
        {
            if (part.sheet() != null && !sheets.contains(part.sheet()))
            {
                sheets.add(part.sheet());
            }
        }
        return List.copyOf(sheets);
    }
}
