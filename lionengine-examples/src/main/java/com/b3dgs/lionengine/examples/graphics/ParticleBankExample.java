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
import com.b3dgs.lionengine.graphics.ParticleBank;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The effects of a scene kept in one bank: the smoke of two fires, each owed its own fraction of a puff, and the sparks
 * of a blow (REQ-DOC-001).
 *
 * <p>
 * Each kind of particles is a definition file; for example {@code particles/smoke.json}:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.particles",
 *   "version": 1,
 *   "direction": {"angle": 90, "spread": 30},
 *   "speed": [0.5, 1],
 *   "life": 10,
 *   "size": {"start": 0.25, "end": 1},
 *   "color": {"start": "#808080", "end": "#404040"}
 * }
 * </pre>
 *
 * <p>
 * The bank loads the files, gives each emitter its index, in the order they are added and drawn, and updates, draws,
 * clears and closes them together. The game keeps what makes them appear: where, when, how many. Headless; the
 * commands of the last frame are returned for reading.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleBankExample
{
    /** Key of the smoke. */
    public static final ResourceKey SMOKE_FILE = new ResourceKey("particles/smoke.json");
    /** Key of the sparks. */
    public static final ResourceKey SPARKS_FILE = new ResourceKey("particles/sparks.json");
    /** Puffs of smoke of a fire by second. */
    public static final double SMOKE_RATE = 5.0;
    /** Sparks of the blow. */
    public static final int SPARKS_COUNT = 12;
    /** Seconds run. */
    public static final int SECONDS = 2;
    /** Index of the smoke in the bank. */
    private static final int SMOKE = 0;
    /** Index of the sparks in the bank. */
    private static final int SPARKS = 1;
    /** Layer of the smoke. */
    private static final int BACK_LAYER = 1;
    /** Layer of the sparks. */
    private static final int FRONT_LAYER = 2;
    /** Particles of a kind alive at once at most. */
    private static final int CAPACITY = 64;
    /** Horizontal places of the fires, in meters. */
    private static final double[] FIRES =
    {
        -2.0, 2.0
    };
    /** Height of the blow, in meters. */
    private static final double BLOW = 1.0;
    /** Steps by second. */
    private static final int RATE = 60;
    /** Pixels per meter of the view. */
    private static final double SCALE = 16.0;
    /** Width of the frame, in pixels. */
    private static final int FRAME_WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int FRAME_HEIGHT = 180;
    /** Seed of the random source. */
    private static final long SEED = 7L;

    /**
     * Private constructor.
     */
    private ParticleBankExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Burns two fires for {@value #SECONDS} seconds and strikes a blow at the last step.
     *
     * @param resources The resources holding {@link #SMOKE_FILE} and {@link #SPARKS_FILE}.
     * @param textures The textures of the render backend.
     * @return The last frame: the smoke, then the sparks.
     */
    public static CommandBuffer run(Resources resources, TextureStore textures)
    {
        final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, 2 * CAPACITY);
        final RandomSource random = new RandomSource(SEED);
        final double seconds = 1.0 / RATE;
        final int steps = SECONDS * RATE;
        // #region particle-bank
        try (ParticleBank bank = new ParticleBank(resources, textures))
        {
            bank.add(SMOKE_FILE, CAPACITY, random, BACK_LAYER);
            bank.add(SPARKS_FILE, CAPACITY, random, FRONT_LAYER);
            final double[] owed = new double[FIRES.length];
            for (int step = 1; step <= steps; step++)
            {
                for (int i = 0; i < FIRES.length; i++)
                {
                    owed[i] = bank.emit(SMOKE, owed[i] + SMOKE_RATE * seconds, FIRES[i], 0.0);
                }
                if (step == steps)
                {
                    bank.burst(SPARKS, SPARKS_COUNT, 0.0, BLOW);
                }
                bank.update(seconds);
            }
            bank.render(commands, SCALE, FRAME_WIDTH / 2.0, FRAME_HEIGHT, 1.0);
        }
        // #endregion particle-bank
        return commands;
    }
}
