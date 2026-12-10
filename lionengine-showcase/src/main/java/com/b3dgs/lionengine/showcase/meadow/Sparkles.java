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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The sparkles of a coin taken (ADR-0311): a small burst of golden stars at the coin, each twinkling out in the four
 * frames of {@link Assets#getSparkles()} within half a second. Drawn only: the sparkles never change the play.
 *
 * <p>
 * One emitter built from {@code particles/sparkles.json}, with a pool of a fixed size drawn from a random source of
 * its own; it is advanced with the update steps, so a pause stops it, and allocates nothing once created.
 * </p>
 */
final class Sparkles
{
    /** Definition file of the sparkles. */
    static final ResourceKey FILE = new ResourceKey("particles/sparkles.json");
    /** Sparkles of a coin. */
    static final int PER_COIN = 6;
    /** Sparkles alive at once at most: those of the coins of a few steps. */
    static final int CAPACITY = 64;

    /** Seed of the sparkles. */
    private static final long SEED = 0xC014L;

    /**
     * Loads the definition and creates the emitter.
     *
     * @param resources The resources of the game.
     * @param frames The frames of a sparkle, owned by the sheets of the game.
     * @return The sparkles.
     */
    static Sparkles create(Resources resources, SpriteSheet frames)
    {
        final ParticleEmitter emitter = new ParticleEmitter(ParticleLoader.load(resources, FILE),
                                                            CAPACITY,
                                                            new RandomSource(SEED),
                                                            frames);
        emitter.setLayer(View.EFFECT_LAYER);
        return new Sparkles(emitter);
    }

    /** The emitter. */
    private final ParticleEmitter emitter;

    /**
     * Creates the sparkles.
     *
     * @param emitter The emitter of the sparkles.
     */
    private Sparkles(ParticleEmitter emitter)
    {
        this.emitter = emitter;
    }

    /**
     * Removes every sparkle, before a game.
     */
    void reset()
    {
        emitter.clear();
    }

    /**
     * Advances every sparkle by the step, then throws the sparkles of the coins taken in the step.
     *
     * @param stage The stage, with the coins taken in its last step.
     * @param seconds The time of the step, in seconds.
     */
    void update(Stage stage, double seconds)
    {
        emitter.update(seconds);
        for (int i = 0; i < stage.getTakenCount(); i++)
        {
            emitter.setPosition(stage.getTakenX(i), stage.getTakenY(i));
            emitter.burst(PER_COIN);
        }
    }

    /**
     * Adds the sparkles to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param view The view of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, ViewTransform view, double alpha)
    {
        emitter.render(commands, view.scale(), view.offsetX(), view.offsetY(), alpha);
    }

    /**
     * Returns the number of sparkles alive, for the tests.
     *
     * @return The sparkles alive.
     */
    int getCount()
    {
        return emitter.getCount();
    }

    /**
     * Returns the emitter, for the tests.
     *
     * @return The emitter.
     */
    ParticleEmitter getEmitter()
    {
        return emitter;
    }

    /**
     * Releases the emitter; the frames belong to the sheets of the game.
     */
    void release()
    {
        emitter.close();
    }
}
