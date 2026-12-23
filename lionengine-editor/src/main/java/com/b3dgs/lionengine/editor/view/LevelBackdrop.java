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
package com.b3dgs.lionengine.editor.view;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.level.LevelEmitter;
import com.b3dgs.lionengine.level.LevelReferences;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.Background;
import com.b3dgs.lionengine.scenery.BackgroundLoader;

/**
 * The backgrounds and the particle emitters a {@link LevelPreview} draws from the references of its level
 * (level-format.md, "Shapes, places, properties and references" and "Level view", ADR-0387): each background file
 * loaded by {@link BackgroundLoader} into a {@link Background} over the image cache of the view, each particle file by
 * {@link ParticleLoader} into a {@link ParticleEmitter} of the capacity {@value ParticlePreview#CAPACITY} and the seed
 * {@value ParticlePreview#SEED} of the particle preview, placed at the position of its reference and started. The steps
 * advance the drift of the backgrounds and the particles; no system runs. The music is not played.
 *
 * <p>
 * Loaded whole or not at all: a file that cannot be loaded closes what was loaded before it. Kept while the references
 * of the level do not change ({@link #fits(LevelReferences)}); closed with the view or when the backdrop of other
 * references replaces it.
 * </p>
 */
final class LevelBackdrop
{
    /**
     * Loads the backgrounds and the emitters of references.
     *
     * @param references The references of the level.
     * @param cache The image cache of the view.
     * @param resources The resources of the level file.
     * @param textures The texture store of the view.
     * @return The backdrop.
     * @throws com.b3dgs.lionengine.DefinitionException If a background or particle file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file or an image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     */
    static LevelBackdrop load(LevelReferences references, ImageCache cache, Resources resources, TextureStore textures)
    {
        final LevelBackdrop backdrop = new LevelBackdrop(references);
        boolean loaded = false;
        try
        {
            backdrop.fill(cache, resources, textures);
            loaded = true;
        }
        finally
        {
            if (!loaded)
            {
                backdrop.close();
            }
        }
        return backdrop;
    }

    /**
     * Creates the background of a reference.
     *
     * @param key The background file.
     * @param cache The image cache of the view.
     * @param resources The resources of the level file.
     * @return The background.
     */
    private static Background createBackground(ResourceKey key, ImageCache cache, Resources resources)
    {
        return new Background(new BackgroundLoader(resources).load(key), cache);
    }

    /**
     * Creates the emitter of a reference, placed and started.
     *
     * @param particles The reference of the emitter.
     * @param resources The resources of the level file.
     * @param textures The texture store of the view.
     * @return The emitter.
     */
    private static ParticleEmitter createEmitter(LevelEmitter particles, Resources resources, TextureStore textures)
    {
        final ParticleEmitter emitter = new ParticleEmitter(new ParticleLoader(resources).load(particles.file()),
                                                            ParticlePreview.CAPACITY,
                                                            new RandomSource(ParticlePreview.SEED),
                                                            textures);
        emitter.setPosition(particles.x(), particles.y());
        emitter.start();
        return emitter;
    }

    /** The references loaded. */
    private final LevelReferences references;
    /** The backgrounds, drawn from the first. */
    private final List<Background> backgrounds = new ArrayList<>();
    /** The emitters, in the order of the level. */
    private final List<ParticleEmitter> emitters = new ArrayList<>();

    /**
     * Creates an empty backdrop.
     *
     * @param references The references it loads.
     */
    private LevelBackdrop(LevelReferences references)
    {
        super();

        this.references = references;
    }

    /**
     * Loads the backgrounds then the emitters of the references, each kept as soon as it is loaded, so that
     * {@link #close()} closes those loaded before a failure.
     *
     * @param cache The image cache of the view.
     * @param resources The resources of the level file.
     * @param textures The texture store of the view.
     */
    private void fill(ImageCache cache, Resources resources, TextureStore textures)
    {
        final List<ResourceKey> keys = references.backgrounds();
        final int count = keys.size();
        for (int i = 0; i < count; i++)
        {
            backgrounds.add(createBackground(keys.get(i), cache, resources));
        }
        final List<LevelEmitter> particles = references.particles();
        final int emitterCount = particles.size();
        for (int i = 0; i < emitterCount; i++)
        {
            emitters.add(createEmitter(particles.get(i), resources, textures));
        }
    }

    /**
     * Tells whether the backdrop shows references.
     *
     * @param next The references of a level.
     * @return {@code true} if they are the references loaded.
     */
    boolean fits(LevelReferences next)
    {
        return references.equals(next);
    }

    /**
     * Advances the drift of the backgrounds and the particles by a step.
     *
     * @param stepSeconds The step, in seconds of game time.
     */
    void update(double stepSeconds)
    {
        final int backgroundCount = backgrounds.size();
        for (int i = 0; i < backgroundCount; i++)
        {
            backgrounds.get(i).update(stepSeconds);
        }
        final int emitterCount = emitters.size();
        for (int i = 0; i < emitterCount; i++)
        {
            emitters.get(i).update(stepSeconds);
        }
    }

    /**
     * Draws the backgrounds at the scroll of a frame.
     *
     * @param buffer The buffer of the frame, under the viewport of the frame.
     * @param frame The frame.
     */
    void renderBackgrounds(CommandBuffer buffer, LevelFrame frame)
    {
        final int count = backgrounds.size();
        for (int i = 0; i < count; i++)
        {
            backgrounds.get(i).render(buffer, frame.getLeft(), frame.getBottom(), frame.getWidth(), frame.getHeight());
        }
    }

    /**
     * Draws the particles of the emitters through the transform of a frame.
     *
     * @param buffer The buffer of the frame, under the viewport of the frame.
     * @param frame The frame.
     * @param alpha The presentation factor.
     */
    void renderEmitters(CommandBuffer buffer, LevelFrame frame, double alpha)
    {
        final int count = emitters.size();
        for (int i = 0; i < count; i++)
        {
            emitters.get(i)
                    .render(buffer,
                            frame.getCameraView().getScale(),
                            frame.getCameraView().getOffsetX(),
                            frame.getCameraView().getOffsetY(),
                            alpha);
        }
    }

    /**
     * Closes the emitters, then the backgrounds, which release their images with their last holder.
     */
    void close()
    {
        final int emitterCount = emitters.size();
        for (int i = 0; i < emitterCount; i++)
        {
            emitters.get(i).close();
        }
        emitters.clear();
        final int backgroundCount = backgrounds.size();
        for (int i = 0; i < backgroundCount; i++)
        {
            backgrounds.get(i).close();
        }
        backgrounds.clear();
    }
}
