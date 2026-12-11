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
package com.b3dgs.lionengine.edit.live;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The live reloader of the particle files ({@value ParticleLoader#FORMAT}): gives the new definition of a changed file
 * to the emitters the game built from it (ADR-0335 decision 2, ADR-0349, REQ-EDIT-004).
 *
 * <p>
 * The game tells which emitter was built from which file ({@link #add(ResourceKey, ParticleEmitter)}) and forgets an
 * emitter it closes ({@link #remove(ResourceKey, ParticleEmitter)}). When the document of such a file changed,
 * {@link #reload(EditDocument)} reads the new {@link ParticleDefinition} with {@link ParticleLoader} through resources
 * that serve the bytes of the document under its key, the other files from the resources of the game, and gives it to
 * each emitter ({@link ParticleEmitter#setDefinition(ParticleDefinition)}): the particles it emits from the next update
 * follow it, and what it reads at each update for the living ones too (gravity, drag, colors, opacities, curve, blend
 * and the choice of the frame, owner decision of 2026-12-11). A definition with other first or last frames than an
 * emitter's is refused for all of them, none changed. The emitters stay the game's: never closed here.
 * </p>
 *
 * <p>
 * Runtime thread only, with the {@link LiveEditor} it is registered on; a reload allocates (the file read again), at
 * the rate of the changes.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleReloader implements LiveReloader
{
    /** The resources of the game. */
    private final Resources resources;
    /** The emitters, by the key of their file. */
    private final Map<ResourceKey, List<ParticleEmitter>> emitters = new HashMap<>();

    /**
     * Creates a reloader with no emitter.
     *
     * @param resources The resources of the game, which serve the files the particle files refer to (never
     *            {@code null}).
     * @throws IllegalArgumentException If {@code resources} is {@code null}.
     */
    public ParticleReloader(Resources resources)
    {
        if (resources == null)
        {
            throw new IllegalArgumentException("Resources must not be null");
        }
        this.resources = resources;
    }

    /**
     * Tells the reloader that an emitter was built from a particle file.
     *
     * @param key The key of the file (never {@code null}).
     * @param emitter The emitter (never {@code null}); added once.
     * @throws IllegalArgumentException If an argument is {@code null}, or the emitter is already added for the key.
     */
    public void add(ResourceKey key, ParticleEmitter emitter)
    {
        checkArguments(key, emitter);
        List<ParticleEmitter> list = emitters.get(key);
        if (list == null)
        {
            list = new ArrayList<>();
            emitters.put(key, list);
        }
        if (indexOf(list, emitter) >= 0)
        {
            throw new IllegalArgumentException("Emitter already added for " + key);
        }
        list.add(emitter);
    }

    /**
     * Forgets an emitter, for example before the game closes it.
     *
     * @param key The key of its file (never {@code null}).
     * @param emitter The emitter (never {@code null}).
     * @return {@code true} if it was added for the key.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public boolean remove(ResourceKey key, ParticleEmitter emitter)
    {
        checkArguments(key, emitter);
        final List<ParticleEmitter> list = emitters.get(key);
        final int index = list == null ? -1 : indexOf(list, emitter);
        if (index >= 0)
        {
            list.remove(index);
        }
        return index >= 0;
    }

    /**
     * Returns the number of emitters of a file.
     *
     * @param key The key of the file.
     * @return The number of emitters added for it and not removed.
     */
    public int getCount(ResourceKey key)
    {
        final List<ParticleEmitter> list = emitters.get(key);
        return list == null ? 0 : list.size();
    }

    /**
     * Gives the new definition of the file to its emitters; a file without emitter is left alone.
     *
     * @param document The document of the particle file, just changed (never {@code null}).
     * @throws DefinitionException If the particle reader refuses the new content.
     * @throws ResourceException If the file cannot be read.
     * @throws IllegalArgumentException If the first or last frame of the new definition differs from an emitter's;
     *             no emitter is changed then.
     */
    @Override
    public void reload(EditDocument document)
    {
        final List<ParticleEmitter> list = emitters.get(document.getKey());
        if (list != null && !list.isEmpty())
        {
            final ParticleDefinition definition = ParticleLoader.load(DocumentProvider.serve(document, resources),
                                                                      document.getKey());
            checkFrames(list, definition, document.getKey());
            for (int i = 0; i < list.size(); i++)
            {
                list.get(i).setDefinition(definition);
            }
        }
    }

    /**
     * Checks that every emitter can take a definition: the same first and last frames.
     *
     * @param list The emitters.
     * @param definition The new definition.
     * @param key The key of the file, for the message.
     * @throws IllegalArgumentException If the frames of an emitter differ.
     */
    private static void checkFrames(List<ParticleEmitter> list, ParticleDefinition definition, ResourceKey key)
    {
        for (int i = 0; i < list.size(); i++)
        {
            final ParticleDefinition current = list.get(i).getDefinition();
            if (current.getFirstFrame() != definition.getFirstFrame()
                || current.getLastFrame() != definition.getLastFrame())
            {
                throw new IllegalArgumentException("Frames differ from an emitter of " + key);
            }
        }
    }

    /**
     * Finds an emitter in a list, by identity.
     *
     * @param list The list.
     * @param emitter The emitter.
     * @return Its index, {@code -1} if absent.
     */
    private static int indexOf(List<ParticleEmitter> list, ParticleEmitter emitter)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < list.size(); i++)
        {
            if (list.get(i) == emitter)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Checks a key and an emitter.
     *
     * @param key The key.
     * @param emitter The emitter.
     * @throws IllegalArgumentException If one is {@code null}.
     */
    private static void checkArguments(ResourceKey key, ParticleEmitter emitter)
    {
        if (key == null || emitter == null)
        {
            throw new IllegalArgumentException("Key and emitter must not be null");
        }
    }
}
