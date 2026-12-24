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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * What a blow throws: the blood, the sparks, the flashes, the dust, the splashes and the splinters, an emitter for each
 * kind, read from its particle file.
 */
final class Sprays
{
    /** Kinds. */
    private static final SprayKind[] KINDS = SprayKind.values();

    /**
     * Creates the emitter of a kind.
     *
     * @param kind The kind.
     * @param definition What its file says.
     * @param art The files.
     * @param textures The texture store of the render backend.
     * @param random The numbers.
     * @return The emitter.
     */
    private static ParticleEmitter create(SprayKind kind,
                                          ParticleDefinition definition,
                                          Art art,
                                          TextureStore textures,
                                          RandomSource random)
    {
        final int capacity = kind.getCapacity();
        final ParticleEmitter emitter;
        if (kind.getSheet() == null)
        {
            emitter = new ParticleEmitter(definition, capacity, random, textures);
        }
        else
        {
            emitter = new ParticleEmitter(definition, capacity, random, art.getSheet(kind.getSheet()));
        }
        emitter.setGround(kind.getNear(), kind.getFar());
        return emitter;
    }

    /** Emitters, by kind. */
    private final ParticleEmitter[] emitters = new ParticleEmitter[KINDS.length];

    /**
     * Creates the emitters.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the render backend.
     * @param art The files.
     * @param random The numbers.
     */
    Sprays(Resources resources, TextureStore textures, Art art, RandomSource random)
    {
        final ParticleLoader loader = new ParticleLoader(resources);
        for (final SprayKind kind : KINDS)
        {
            emitters[kind.ordinal()] = create(kind, loader.load(kind.getFile()), art, textures, random);
        }
    }

    /**
     * Returns the emitter of a kind.
     *
     * @param kind The kind.
     * @return The emitter.
     */
    ParticleEmitter get(SprayKind kind)
    {
        return emitters[kind.ordinal()];
    }

    /**
     * Throws particles.
     *
     * @param kind What is thrown.
     * @param count The number of particles.
     * @param x The place along the ground, in meters.
     * @param height The height.
     */
    void burst(SprayKind kind, int count, double x, double height)
    {
        final ParticleEmitter emitter = get(kind);
        emitter.setPosition(x, height);
        emitter.burst(count);
    }

    /**
     * Advances the particles.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.update(step);
        }
    }

    /**
     * Draws the particles: those that give their own light on the next layer, the others under the light of the hour.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, int layer)
    {
        for (final SprayKind kind : KINDS)
        {
            final ParticleEmitter emitter = get(kind);
            emitter.setTint(kind.isLight() ? CommandBuffer.NO_TINT : view.getTint());
            emitter.setLayer(kind.isLight() ? layer + 1 : layer);
            emitter.render(commands, view.getScale(), view.getColumn(0.0), view.getLine(0.0), alpha);
        }
    }

    /**
     * Returns the number of particles of a kind.
     *
     * @param kind The kind.
     * @return The number.
     */
    int getCount(SprayKind kind)
    {
        return get(kind).getCount();
    }

    /**
     * Removes the particles.
     */
    void clear()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.clear();
        }
    }

    /**
     * Releases the emitters.
     */
    void release()
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.close();
        }
    }
}
