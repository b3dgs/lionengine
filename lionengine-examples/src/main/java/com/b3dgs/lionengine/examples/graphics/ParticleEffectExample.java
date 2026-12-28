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
package com.b3dgs.lionengine.examples.graphics;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.effect.ParticleEffect;
import com.b3dgs.lionengine.graphics.effect.ParticleEffectDefinition;
import com.b3dgs.lionengine.graphics.effect.ParticleEffectLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * An effect of several emitters read from one file: the flash, the sparks and the smoke of an explosion, thrown at
 * several places by one call each, and the smoke of a rocket that follows it until it lands (REQ-DOC-001,
 * REQ-PART-015).
 *
 * <p>
 * The explosion is {@code effects/explosion.json}; each part names a particle file ({@link ParticleLoaderExample}) and
 * says when and where it throws its particles:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.particle-effect",
 *   "version": 1,
 *   "parts": [
 *     {"particles": "particles/smoke.json", "delay": 0.1, "duration": 0.5, "offset": [0, 0.25]},
 *     {"particles": "particles/sparks.json", "capacity": 128, "burst": 24, "layer": 1},
 *     {"particles": "particles/flash.json", "capacity": 4, "burst": 1, "layer": 2}
 *   ]
 * }
 * </pre>
 *
 * <p>
 * The trail is {@code effects/trail.json}, of one part that is {@code "endless"}: the game keeps the handle of the
 * play to move it, then to stop it. Headless; the commands of the last frame are returned for reading.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleEffectExample
{
    /** Key of the explosion. */
    public static final ResourceKey EXPLOSION_FILE = new ResourceKey("effects/explosion.json");
    /** Key of the trail of the rocket. */
    public static final ResourceKey TRAIL_FILE = new ResourceKey("effects/trail.json");
    /** Steps the rocket flies for. */
    public static final int FLIGHT_STEPS = 60;
    /** Steps run after the explosion. */
    public static final int END_STEPS = 12;
    /** Explosions at once at most. */
    private static final int EXPLOSIONS = 8;
    /** Speed of the rocket, in meters per second. */
    private static final double SPEED = 8.0;
    /** Height of the rocket, in meters. */
    private static final double HEIGHT = 3.0;
    /** Meters from the rocket to the second explosion. */
    private static final double APART = 2.0;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Pixels per meter of the view. */
    private static final double SCALE = 16.0;
    /** Width of the frame, in pixels. */
    private static final int FRAME_WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int FRAME_HEIGHT = 180;
    /** Initial capacity of the commands. */
    private static final int CAPACITY = 256;
    /** Seed of the random source. */
    private static final long SEED = 7L;

    /**
     * Private constructor.
     */
    private ParticleEffectExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Flies a rocket with its trail, then blows it up at two places at once.
     *
     * @param resources The resources holding the effects and the particle files they name.
     * @param textures The textures of the render backend.
     * @return The last frame: the trail, then the smoke, the sparks and the flashes.
     */
    public static CommandBuffer run(Resources resources, TextureStore textures)
    {
        final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, CAPACITY);
        final RandomSource random = new RandomSource(SEED);
        // #region particle-effect
        final ParticleEffectLoader loader = new ParticleEffectLoader(resources);
        final ParticleEffectDefinition blast = loader.load(EXPLOSION_FILE);
        try (ParticleEffect trail = new ParticleEffect(loader.load(TRAIL_FILE), 1, random, textures);
             ParticleEffect explosion = new ParticleEffect(blast, EXPLOSIONS, random, textures))
        {
            double x = 0.0;
            final int rocket = trail.play(x, HEIGHT);
            for (int step = 0; step < FLIGHT_STEPS; step++)
            {
                x += SPEED * STEP;
                trail.move(rocket, x, HEIGHT);
                trail.update(STEP);
            }
            trail.stop(rocket);

            explosion.play(x, HEIGHT);
            explosion.play(x + APART, HEIGHT);
            for (int step = 0; step < END_STEPS; step++)
            {
                trail.update(STEP);
                explosion.update(STEP);
            }
            trail.render(commands, SCALE, 0.0, FRAME_HEIGHT, 1.0);
            explosion.render(commands, SCALE, 0.0, FRAME_HEIGHT, 1.0);
        }
        // #endregion particle-effect
        return commands;
    }
}
