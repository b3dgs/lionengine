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
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleDefinitionBuilder;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleRange;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * The smoke of a chimney that leans when the wind rises, over a fire that dies down (REQ-PART-007, REQ-PART-008,
 * ADR-0509).
 *
 * <p>
 * One definition serves both changes, at any step: {@link ParticleEmitter#setWind(double, double)} gives the velocity
 * of the air, to which the drag of the definition brings the smoke already in the air and the next one, and
 * {@link ParticleEmitter#setRateScale(double)} the share of its rate the emitter throws, none at {@code 0}. Headless;
 * where the smoke goes in the calm and in the wind, and how much of it there is, are returned for reading.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleWindExample
{
    /** Smoke particles per second of the whole fire. */
    public static final double RATE = 40.0;
    /** Life of the smoke, in seconds. */
    public static final double LIFE = 2.0;
    /** Wind of the gust, in meters per second. */
    public static final double WIND = 3.0;
    /** Scale of the rate of the dying fire. */
    public static final double EMBERS = 0.25;
    /** Speed of the new smoke, in meters per second, in every direction. */
    private static final double SPEED = 0.25;
    /** Size of the new smoke, in meters. */
    private static final double SMALL = 0.25;
    /** Drag of the smoke, per second: it takes most of the wind in half a second. */
    private static final double DRAG = 2.0;
    /** Acceleration of the hot smoke, in meters per second squared: with the drag, a rise of one meter per second. */
    private static final double RISE = 2.0;
    /** Capacity of the emitter: the smoke of the whole fire. */
    private static final int CAPACITY = 100;
    /** Steps of each part, at 60 steps per second: twice the life of the smoke. */
    private static final int STEPS = 240;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Pixels per meter of the view. */
    private static final double SCALE = 16.0;
    /** Width of the frame, in pixels. */
    private static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int HEIGHT = 180;
    /** Seed of the random source. */
    private static final long SEED = 7L;

    /**
     * Private constructor.
     */
    private ParticleWindExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the definition of the smoke.
     *
     * @return The definition.
     */
    private static ParticleDefinition smoke()
    {
        return new ParticleDefinitionBuilder().rate(RATE)
                                              .speed(ParticleRange.of(SPEED))
                                              .life(ParticleRange.of(LIFE))
                                              .gravity(0.0, RISE)
                                              .drag(DRAG)
                                              .size(ParticleRange.of(SMALL), ParticleRange.of(1.0))
                                              .opacity(1.0, 0.0)
                                              .build();
    }

    /**
     * Runs the smoke in the calm, then in the wind, then over the dying fire.
     *
     * @param textures The textures of the render backend.
     * @return Where the smoke is and how much of it there is after each part.
     */
    public static Result run(TextureStore textures)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        // #region particle-wind
        try (ParticleEmitter chimney = new ParticleEmitter(smoke(), CAPACITY, new RandomSource(SEED), textures))
        {
            chimney.start();
            update(chimney);
            final double calm = drift(chimney, commands);

            chimney.setWind(WIND, 0.0);
            update(chimney);
            final double leaning = drift(chimney, commands);
            final int whole = chimney.getCount();

            chimney.setRateScale(EMBERS);
            update(chimney);
            return new Result(calm, leaning, whole, chimney.getCount());
        }
        // #endregion particle-wind
    }

    /**
     * Updates an emitter for a part of the example.
     *
     * @param emitter The emitter.
     */
    private static void update(ParticleEmitter emitter)
    {
        for (int step = 0; step < STEPS; step++)
        {
            emitter.update(STEP);
        }
    }

    /**
     * Returns how far to the right of the chimney the smoke is, in the mean.
     *
     * @param emitter The emitter.
     * @param commands The commands to draw it with.
     * @return The mean horizontal position of the particles, in meters.
     */
    private static double drift(ParticleEmitter emitter, CommandBuffer commands)
    {
        commands.clear();
        emitter.render(commands, SCALE, 0.0, 0.0, 1.0);
        final RenderCommand command = new RenderCommand();
        double sum = 0.0;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            sum += command.getX() / SCALE;
        }
        return sum / commands.size();
    }

    /**
     * Result of the example.
     *
     * @param calm The mean horizontal position of the smoke in the calm, in meters.
     * @param leaning The same in the wind.
     * @param whole The number of particles over the whole fire.
     * @param embers The number of particles over the dying fire.
     * @since 11.0.0
     */
    public record Result(double calm, double leaning, int whole, int embers)
    {
        // Value type of the example.
    }
}
