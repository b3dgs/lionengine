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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Drops that fall across a ground with a depth and stay there, and splinters that bounce once, under the light of an
 * evening (REQ-PART-005, REQ-PART-006, REQ-PART-011, ADR-0508, ADR-0512).
 *
 * <p>
 * What happens on the ground belongs to the effect, so it is in its file; for example {@code particles/splinters.json}:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.particles",
 *   "version": 1,
 *   "direction": {"angle": 90, "spread": 90},
 *   "speed": [2, 4],
 *   "life": 5,
 *   "gravity": [0, -15],
 *   "ground": {"contact": "STAY", "bounces": 1, "restitution": 0.4, "friction": 0.6},
 *   "size": {"start": 0.125, "end": 0.125},
 *   "color": {"start": "#A06030", "end": "#A06030"}
 * }
 * </pre>
 *
 * <p>
 * The height of the ground belongs to the place where the effect is used, so the game gives it to the emitter: one
 * for the splinters, which lie on a line, two for the drops, each of which lands on its own between them, as on a
 * floor seen from the side. The tint is the light of the scene: the game gives it to its emitters whenever it
 * changes, and it multiplies the colors of the particles in the air and on the ground. The places where the drops
 * landed are read after each update, here to keep the marks a game would draw. Headless; the commands of the last
 * frame are returned for reading.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleGroundExample
{
    /** Key of the drops: they stay where they land. */
    public static final ResourceKey DROPS = new ResourceKey("particles/drops.json");
    /** Key of the splinters: they bounce once, then stay. */
    public static final ResourceKey SPLINTERS = new ResourceKey("particles/splinters.json");
    /** Particles thrown by each emitter. */
    public static final int COUNT = 8;
    /** Height of the ground, in meters: where it is the farthest. */
    public static final double GROUND = 0.0;
    /** Height of the ground where it is the nearest, in meters. */
    public static final double NEAR_GROUND = -0.75;
    /** Height the particles are thrown from, in meters. */
    public static final double HEIGHT = 1.5;
    /** Light of the last frame, the one of dusk: {@code 0xAARRGGBB}. */
    public static final int DUSK = 0xFF8060A0;
    /** Pixels per meter of the view. */
    public static final double SCALE = 32.0;
    /** Width of the frame, in pixels. */
    private static final int FRAME_WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int FRAME_HEIGHT = 180;
    /** Horizontal screen position of the world origin, in pixels. */
    private static final double OFFSET_X = 160.0;
    /** Vertical screen position of the ground, in pixels. */
    private static final double OFFSET_Y = 150.0;
    /** Steps run, at 60 steps per second: the time for every particle to land. */
    private static final int STEPS = 180;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Seed of the random source. */
    private static final long SEED = 7L;
    /** Shift of the red channel of a color, the last one of the light. */
    private static final int RED_SHIFT = 16;
    /** Bits of a channel of a color. */
    private static final int CHANNEL_BITS = 8;
    /** Largest value of a channel of a color. */
    private static final int CHANNEL_MAX = 255;

    /**
     * Private constructor.
     */
    private ParticleGroundExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Throws the drops and the splinters, and runs until they lie on the ground.
     *
     * @param resources The resources holding {@link #DROPS} and {@link #SPLINTERS}.
     * @param textures The textures of the render backend.
     * @return The marks of the drops and the last frame.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, 2 * COUNT);
        final ParticleLoader loader = new ParticleLoader(resources);
        final RandomSource random = new RandomSource(SEED);
        final List<Mark> marks = new ArrayList<>(COUNT);
        // #region particle-ground
        final ParticleDefinition drop = loader.load(DROPS);
        final ParticleDefinition splinter = loader.load(SPLINTERS);
        try (ParticleEmitter drops = new ParticleEmitter(drop, COUNT, random, textures);
             ParticleEmitter splinters = new ParticleEmitter(splinter, COUNT, random, textures))
        {
            drops.setGround(NEAR_GROUND, GROUND);
            splinters.setGround(GROUND);
            drops.setPosition(0.0, HEIGHT);
            splinters.setPosition(0.0, HEIGHT);
            drops.burst(COUNT);
            splinters.burst(COUNT);
            for (int step = 1; step <= STEPS; step++)
            {
                drops.update(STEP);
                splinters.update(STEP);
                for (int i = 0; i < drops.getLandingCount(); i++)
                {
                    marks.add(new Mark(drops.getLandingX(i), drops.getLandingY(i)));
                }
                final int light = lightOf(step);
                drops.setTint(light);
                splinters.setTint(light);
                commands.clear();
                drops.render(commands, SCALE, OFFSET_X, OFFSET_Y, 1.0);
                splinters.render(commands, SCALE, OFFSET_X, OFFSET_Y, 1.0);
            }
        }
        // #endregion particle-ground
        return new Result(List.copyOf(marks), commands);
    }

    /**
     * Returns the light of a step, from white to {@link #DUSK}.
     *
     * @param step The step, from {@code 1} to the last one.
     * @return The light, opaque, {@code 0xAARRGGBB}.
     */
    private static int lightOf(int step)
    {
        int light = CommandBuffer.NO_TINT;
        for (int shift = 0; shift <= RED_SHIFT; shift += CHANNEL_BITS)
        {
            final int lost = (CHANNEL_MAX - (DUSK >> shift & CHANNEL_MAX)) * step / STEPS;
            light -= lost << shift;
        }
        return light;
    }

    /**
     * Place where a drop landed.
     *
     * @param x The horizontal position, in meters.
     * @param y The height, in meters, Y up.
     * @since 11.0.0
     */
    public record Mark(double x, double y)
    {
        // Value type of the example.
    }

    /**
     * Result of the example.
     *
     * @param marks The places where the drops landed, in the order they landed.
     * @param commands The last frame: the drops, then the splinters.
     * @since 11.0.0
     */
    public record Result(List<Mark> marks, CommandBuffer commands)
    {
        // Value type of the example.
    }
}
