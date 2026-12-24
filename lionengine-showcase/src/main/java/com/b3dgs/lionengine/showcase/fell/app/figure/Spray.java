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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * The emitters of a kind: one for each ground its particles fall on, which share them out.
 */
final class Spray
{
    /** Kind. */
    private final SprayKind kind;
    /** Emitters. */
    private final ParticleEmitter[] emitters;
    /** Emitter of the next particle. */
    private int next;

    /**
     * Creates the emitters.
     *
     * @param kind The kind.
     * @param definition What its file says.
     * @param art The files.
     * @param textures The texture store of the render backend.
     * @param random The numbers.
     */
    Spray(SprayKind kind, ParticleDefinition definition, Art art, TextureStore textures, RandomSource random)
    {
        this.kind = kind;
        emitters = new ParticleEmitter[kind.getDepth()];
        for (int i = 0; i < emitters.length; i++)
        {
            final int capacity = kind.getCapacity();
            emitters[i] = kind.getSheet() == null
                                                  ? new ParticleEmitter(definition, capacity, random, textures)
                                                  : new ParticleEmitter(definition,
                                                                        capacity,
                                                                        random,
                                                                        art.getSheet(kind.getSheet()));
            emitters[i].setGround(kind.getGround(i, ParticleEmitter.NO_GROUND));
        }
    }

    /**
     * Throws particles.
     *
     * @param count The number of particles.
     * @param x The place along the ground, in meters.
     * @param height The height.
     */
    void burst(int count, double x, double height)
    {
        for (int i = 0; i < emitters.length; i++)
        {
            emitters[i].setPosition(x, height);
        }
        for (int i = 0; i < count; i++)
        {
            emitters[next].burst(1);
            next = (next + 1) % emitters.length;
        }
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
     * Draws the particles, under the light of the hour unless they give their own.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, int layer)
    {
        for (final ParticleEmitter emitter : emitters)
        {
            emitter.setTint(kind.isLight() ? CommandBuffer.NO_TINT : view.getTint());
            emitter.setLayer(layer);
            emitter.render(commands, view.getScale(), view.getColumn(0.0), view.getLine(0.0), alpha);
        }
    }

    /**
     * Returns the kind.
     *
     * @return The kind.
     */
    SprayKind getKind()
    {
        return kind;
    }

    /**
     * Returns the number of particles.
     *
     * @return The number.
     */
    int getCount()
    {
        int count = 0;
        for (final ParticleEmitter emitter : emitters)
        {
            count += emitter.getCount();
        }
        return count;
    }

    /**
     * Removes the particles.
     */
    void clear()
    {
        next = 0;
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
