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
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The sparks of steel on steel and the glints among them, two emitters read from their files. They give their own
 * light.
 */
final class Sprays
{
    /** Sparks at once. */
    private static final int SPARKS = 160;
    /** Glints at once. */
    private static final int GLINTS = 32;
    /** Sparks for a glint. */
    private static final int SHARE = 4;

    /** Sparks. */
    private final ParticleEmitter sparks;
    /** Glints. */
    private final ParticleEmitter glints;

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
        sparks = new ParticleEmitter(loader.load(Art.key("sparks-spray")), SPARKS, random, textures);
        glints = new ParticleEmitter(loader.load(Art.key("glints-spray")), GLINTS, random, art.getSheet(Art.GLINTS));
    }

    /**
     * Throws sparks.
     *
     * @param count The number of sparks.
     * @param x The place along the ground, in meters.
     * @param height The height.
     */
    void burst(int count, double x, double height)
    {
        sparks.setPosition(x, height);
        sparks.burst(count);
        glints.setPosition(x, height);
        glints.burst(count / SHARE + 1);
    }

    /**
     * Advances the sparks.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        sparks.update(step);
        glints.update(step);
    }

    /**
     * Draws the sparks.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, int layer)
    {
        sparks.setLayer(layer);
        sparks.render(commands, view.getScale(), view.getColumn(0.0), view.getLine(0.0), alpha);
        glints.setLayer(layer);
        glints.render(commands, view.getScale(), view.getColumn(0.0), view.getLine(0.0), alpha);
    }

    /**
     * Returns the number of sparks.
     *
     * @return The sparks and the glints in the air.
     */
    int getCount()
    {
        return sparks.getCount() + glints.getCount();
    }

    /**
     * Removes the sparks.
     */
    void clear()
    {
        sparks.clear();
        glints.clear();
    }

    /**
     * Releases the emitters.
     */
    void release()
    {
        sparks.close();
        glints.close();
    }
}
