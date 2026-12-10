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

import java.util.function.Consumer;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleArea;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleDefinitionBuilder;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleRange;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Sparks of a hit and the smoke of a fire, two particle emitters (REQ-PART-001 to REQ-PART-003, ADR-0211).
 *
 * <p>
 * The sparks burst once from the point of the hit: {@value #SPARKS} of them leave upward within a spread of 120
 * degrees, fall under the gravity, turn from yellow to red and fade out in 0.3 to 0.6 s, drawn
 * {@link BlendMode#ADDITIVE} so that they light what they cover. The smoke rises without end from a fire of one
 * meter: {@value #SMOKE_RATE} particles a second appear in a rectangle, slow down by drag, grow and fade along a
 * smooth curve, drawn below the sparks.
 * </p>
 *
 * <p>
 * The game owns the emitters: it moves them, updates them with the seconds of each step and draws them with the view
 * transform of its camera (here {@value #SCALE} pixels per meter, the world origin at the center of the frame) and the
 * interpolation of the loop. Each emitter keeps its particles in a pool of a fixed capacity and allocates nothing once
 * created. Headless; the commands of the frame drawn after {@value #STEPS} steps are returned for reading.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleExample
{
    /** Width of the frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    public static final int HEIGHT = 180;
    /** Sparks of the hit. */
    public static final int SPARKS = 24;
    /** Smoke particles per second. */
    public static final double SMOKE_RATE = 20.0;
    /** Steps run, at 60 steps per second. */
    public static final int STEPS = 30;
    /** Layer of the smoke. */
    public static final int SMOKE_LAYER = 1;
    /** Layer of the sparks, above the smoke. */
    public static final int SPARK_LAYER = 2;
    /** Pixels per meter of the view. */
    public static final double SCALE = 16.0;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Interpolation between the last two steps of the frame. */
    private static final double ALPHA = 0.5;
    /** Capacity of the commands. */
    private static final int CAPACITY = 64;
    /** Seed of the random source. */
    private static final long SEED = 7L;
    /** Most smoke particles alive. */
    private static final int SMOKE_CAPACITY = 32;
    /** Fall of the sparks, in meters per second squared. */
    private static final double SPARK_FALL = -9.8;
    /** Direction of the sparks and of the smoke, in degrees: up. */
    private static final double UP = 90.0;
    /** Spread of the sparks, in degrees. */
    private static final double SPARK_SPREAD = 120.0;
    /** Spread of the smoke, in degrees. */
    private static final double SMOKE_SPREAD = 30.0;
    /** Slowest spark, in meters per second. */
    private static final double SPARK_SLOW = 3.0;
    /** Fastest spark, in meters per second. */
    private static final double SPARK_FAST = 6.0;
    /** Shortest spark, in seconds. */
    private static final double SPARK_SHORT = 0.3;
    /** Longest spark, in seconds. */
    private static final double SPARK_LONG = 0.6;
    /** Size of a spark, in meters. */
    private static final double SPARK_SIZE = 0.125;
    /** Color of a new spark. */
    private static final int YELLOW = 0xFFE060;
    /** Color of an old spark. */
    private static final int RED = 0xC02000;
    /** Speed of the smoke, in meters per second. */
    private static final double SMOKE_SPEED = 1.5;
    /** Life of the smoke, in seconds. */
    private static final double SMOKE_LIFE = 2.0;
    /** Drag of the smoke, per second. */
    private static final double SMOKE_DRAG = 0.5;
    /** Size of a new smoke particle, in meters. */
    private static final double SMOKE_SMALL = 0.25;
    /** Size of an old smoke particle, in meters. */
    private static final double SMOKE_LARGE = 1.0;
    /** Gray of the smoke. */
    private static final int GRAY = 0x606060;
    /** Opacity of a new smoke particle. */
    private static final double SMOKE_OPACITY = 0.6;
    /** Width of the fire, in meters. */
    private static final double FIRE_WIDTH = 1.0;
    /** Height of the fire, in meters. */
    private static final double FIRE_HEIGHT = 0.25;
    /** Horizontal position of the fire, in meters. */
    private static final double FIRE_X = -4.0;
    /** Horizontal position of the hit, in meters. */
    private static final double HIT_X = 3.0;
    /** Vertical position of the hit, in meters. */
    private static final double HIT_Y = 1.0;

    /**
     * Private constructor.
     */
    private ParticleExample()
    {
        throw new UnsupportedOperationException();
    }

    // #region particle-sparks
    /**
     * Returns the definition of the sparks.
     *
     * @return The definition.
     */
    public static ParticleDefinition sparkDefinition()
    {
        return new ParticleDefinitionBuilder().direction(UP, SPARK_SPREAD)
                                              .speed(new ParticleRange(SPARK_SLOW, SPARK_FAST))
                                              .life(new ParticleRange(SPARK_SHORT, SPARK_LONG))
                                              .gravity(0.0, SPARK_FALL)
                                              .size(ParticleRange.of(SPARK_SIZE), ParticleRange.of(SPARK_SIZE))
                                              .color(YELLOW, RED)
                                              .opacity(1.0, 0.0)
                                              .blend(BlendMode.ADDITIVE)
                                              .build();
    }
    // #endregion particle-sparks

    /**
     * Returns the definition of the smoke.
     *
     * @return The definition.
     */
    public static ParticleDefinition smokeDefinition()
    {
        return new ParticleDefinitionBuilder().rate(SMOKE_RATE)
                                              .area(ParticleArea.RECTANGLE, FIRE_WIDTH, FIRE_HEIGHT)
                                              .direction(UP, SMOKE_SPREAD)
                                              .speed(ParticleRange.of(SMOKE_SPEED))
                                              .life(ParticleRange.of(SMOKE_LIFE))
                                              .drag(SMOKE_DRAG)
                                              .size(ParticleRange.of(SMOKE_SMALL), ParticleRange.of(SMOKE_LARGE))
                                              .color(GRAY, GRAY)
                                              .opacity(SMOKE_OPACITY, 0.0)
                                              .easing(Easing.SMOOTHSTEP)
                                              .build();
    }

    /**
     * Runs the example.
     *
     * @param textures The textures of the render backend.
     * @return The commands of the frame drawn after the steps: the smoke, then the sparks.
     */
    public static CommandBuffer run(TextureStore textures)
    {
        return run(textures, STEPS, frame ->
        {
            // Nothing to present.
        });
    }

    /**
     * Runs the example and gives the frame to the caller while the textures of the emitters are still alive.
     *
     * @param textures The textures of the render backend.
     * @param steps The steps to run, at 60 steps per second.
     * @param presenter Receives the commands of the frame, for example to present them on a backend.
     * @return The commands of the frame drawn after the steps: the smoke, then the sparks.
     */
    public static CommandBuffer run(TextureStore textures, int steps, Consumer<CommandBuffer> presenter)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        final RandomSource random = new RandomSource(SEED);
        try (ParticleEmitter fire = new ParticleEmitter(smokeDefinition(), SMOKE_CAPACITY, random, textures);
             ParticleEmitter hit = new ParticleEmitter(sparkDefinition(), SPARKS, random, textures))
        {
            // #region particle-start
            fire.setPosition(FIRE_X, 0.0);
            fire.setLayer(SMOKE_LAYER);
            fire.start();
            hit.setPosition(HIT_X, HIT_Y);
            hit.setLayer(SPARK_LAYER);
            hit.burst(SPARKS);
            // #endregion particle-start
            // #region particle-update
            for (int step = 0; step < steps; step++)
            {
                fire.update(STEP);
                hit.update(STEP);
            }
            // #endregion particle-update
            // #region particle-render
            final double offsetX = WIDTH / 2.0;
            final double offsetY = HEIGHT / 2.0;
            fire.render(commands, SCALE, offsetX, offsetY, ALPHA);
            hit.render(commands, SCALE, offsetX, offsetY, ALPHA);
            // #endregion particle-render
            presenter.accept(commands);
        }
        return commands;
    }
}
