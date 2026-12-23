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
package com.b3dgs.lionengine.level;

import java.util.List;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The resources a level names by key (ADR-0380, level-format.md, "Shapes, places, properties and references"): its
 * particle emitters, its parallax backgrounds and its music. The level gives the keys; the game loads them with the
 * loaders it uses. Version 1 of the format names no light: the engine has no light file to name.
 *
 * <p>
 * Immutable: any thread may read it.
 * </p>
 *
 * @param particles The particle emitters, in the order of the file; unmodifiable.
 * @param backgrounds The keys of the background files ({@code lionengine.background}), drawn from the first;
 *            unmodifiable.
 * @param music The key of the music, a long sound, {@code null} if none.
 * @since 11.0.0
 */
public record LevelReferences(List<LevelEmitter> particles, List<ResourceKey> backgrounds, ResourceKey music)
{
    /** No reference: no emitter, no background and no music. */
    public static final LevelReferences NONE = new LevelReferences(List.of(), List.of(), null);

    /**
     * Creates the references of a level.
     *
     * @param particles The particle emitters (never {@code null}, without {@code null}); copied.
     * @param backgrounds The keys of the background files (never {@code null}, without {@code null}); copied.
     * @param music The key of the music, {@code null} if none.
     * @throws IllegalArgumentException If a list or an element is {@code null}.
     */
    public LevelReferences
    {
        particles = LevelChecks.copy(particles, "Particles");
        backgrounds = LevelChecks.copy(backgrounds, "Backgrounds");
    }
}
