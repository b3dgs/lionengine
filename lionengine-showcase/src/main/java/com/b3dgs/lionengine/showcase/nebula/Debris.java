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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The fragments thrown where an object bursts: one handful of shards at the place of each explosion, in proportion to
 * its size, drawn with the explosions (REQ-PART-001 to REQ-PART-004, ADR-0211).
 *
 * <p>
 * One emitter built from {@code particles/debris.json}. It is a fixed pool drawn from a random source of its own, so
 * the shards never change the waves of the flight, and is advanced with the update steps: the shards slow down in the
 * slow motion of a hit and stop in a pause. Runtime thread only.
 * </p>
 */
final class Debris
{
    /** Definition file of the shards. */
    static final ResourceKey FILE = new ResourceKey("particles/debris.json");
    /** Layer of the shards, with the explosions. */
    static final int LAYER = View.BURST_LAYER;
    /** Shards alive at once at most. */
    static final int CAPACITY = 256;
    /** Shards thrown per meter of size of an explosion. */
    static final int PER_METER = 5;
    /** Shards thrown by an explosion at most. */
    static final int MAX_PER_BURST = 24;

    /** Seed of the particles. */
    private static final long SEED = 0xDEB5L;

    /**
     * Loads the definition and creates the emitter.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     * @return The shards.
     */
    static Debris create(Resources resources, TextureStore textures)
    {
        final ParticleEmitter made =
                new ParticleEmitter(ParticleLoader.load(resources, FILE), CAPACITY, new RandomSource(SEED), textures);
        made.setLayer(LAYER);
        return new Debris(made);
    }

    /** The emitter. */
    private final ParticleEmitter emitter;

    /**
     * Creates the shards.
     *
     * @param emitter The emitter of the shards.
     */
    private Debris(ParticleEmitter emitter)
    {
        this.emitter = emitter;
    }

    /**
     * Removes every shard, before a flight.
     */
    void reset()
    {
        emitter.clear();
    }

    /**
     * Throws the shards of the explosions of a step, then advances every shard by the step.
     *
     * @param stage The flight, just updated.
     * @param seconds The time of the step, in seconds.
     */
    void update(Stage stage, double seconds)
    {
        for (int i = 0; i < stage.getBurstCount(); i++)
        {
            emitter.setPosition(stage.getBurstX(i), stage.getBurstY(i));
            emitter.burst(Math.min(MAX_PER_BURST, (int) (stage.getBurstSize(i) * PER_METER)));
        }
        emitter.update(seconds);
    }

    /**
     * Adds the shards to the render commands.
     *
     * @param commands The render commands of the frame.
     * @param transform The view transform of the frame.
     * @param alpha The interpolation between the last two steps.
     */
    void render(CommandBuffer commands, ViewTransform transform, double alpha)
    {
        emitter.render(commands, transform.scale(), transform.offsetX(), transform.offsetY(), alpha);
    }

    /**
     * Returns the number of shards alive, for the tests.
     *
     * @return The particles alive.
     */
    int getCount()
    {
        return emitter.getCount();
    }

    /**
     * Releases the emitter and its texture.
     */
    void release()
    {
        emitter.close();
    }
}
