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
import com.b3dgs.lionengine.graphics.ParticleArea;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleDefinitionBuilder;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleRange;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * A rain over a floor made of steps and a slope, with a ledge above it: each drop leaves a splash on what it meets
 * first, goes on hidden, and is shown again lower, so that it rains under the ledge too. The drops are streaks of whole
 * pixels drawn by a painter.
 *
 * <p>
 * The floor belongs to the level, so the game gives it to the emitter as a function: the height met at a place between
 * two heights. The gap is the way a drop goes hidden under what it crossed. The water below is the ground of the
 * emitter: a drop dies there. The splashes are read after each update as the landings of a ground are. The painter
 * chooses the length of a streak from the size of its drop and its opacity from the way it made since it was shown
 * again. The emitter calls the floor and the painter at each update and each frame: a game creates them once, and they
 * allocate nothing. Headless; the commands of the last frame are returned for reading.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleFloorExample
{
    /** Height of the ledge, in meters. */
    public static final double LEDGE = 4.0;
    /** Half the width of the ledge, in meters: it is over the origin. */
    public static final double LEDGE_HALF = 1.5;
    /** Height of the water, in meters, under the floor. */
    public static final double WATER = -2.0;
    /** Pixels per meter of the view. */
    public static final double SCALE = 16.0;
    /** Horizontal screen position of the world origin, in pixels. */
    public static final double OFFSET_X = 160.0;
    /** Vertical screen position of the world origin, in pixels. */
    public static final double OFFSET_Y = 140.0;
    /** Width of the frame, in pixels. */
    private static final int FRAME_WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int FRAME_HEIGHT = 180;
    /** Height of a step of the floor, in meters. */
    private static final double RISE = 0.5;
    /** Width of a step of the floor, in meters. */
    private static final double TREAD = 2.0;
    /** Drops alive at once at most. */
    private static final int CAPACITY = 256;
    /** Drops by second. */
    private static final double RATE = 120.0;
    /** Width of the rain, in meters. */
    private static final double WIDTH = 16.0;
    /** Height the drops come from, in meters. */
    private static final double TOP = 9.0;
    /** Life of a drop, in seconds: more than the time of its fall. */
    private static final double LIFE = 4.0;
    /** Speed of a drop, in meters per second. */
    private static final double SPEED = 10.0;
    /** Direction of a drop, in degrees. */
    private static final double DOWN = -90.0;
    /** Smallest size of a drop, in meters. */
    private static final double SMALL = 0.25;
    /** Largest size of a drop, in meters. */
    private static final double LARGE = 0.5;
    /** Shortest hidden way under a floor, in meters: the thickness of the ledge. */
    private static final double GAP_LEAST = 0.75;
    /** Longest hidden way under a floor, in meters. */
    private static final double GAP_MOST = 2.0;
    /** Way in which a drop shown again comes, in meters. */
    private static final double FADE = 1.0;
    /** Steps run, at 60 steps per second. */
    private static final int STEPS = 180;
    /** Seconds of a step. */
    private static final double STEP = 1.0 / 60.0;
    /** Seed of the random source. */
    private static final long SEED = 7L;
    /** Color of a drop. */
    private static final int COLOR = 0xFFA0C0E0;

    /**
     * Private constructor.
     */
    private ParticleFloorExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the height of the floor: steps that go down to the right until the origin, then a slope that goes up.
     *
     * @param x The horizontal place, in meters.
     * @return The height, in meters.
     */
    public static double getFloor(double x)
    {
        final double height;
        if (x < 0.0)
        {
            height = -Math.floor(x / TREAD) * RISE;
        }
        else
        {
            height = x / TREAD;
        }
        return height;
    }

    /**
     * Returns the first floor a drop meets: the ledge, or the floor under it.
     *
     * @param x The horizontal place, in meters.
     * @param fromY The height it leaves, in meters.
     * @param toY The height it goes to, in meters.
     * @return The height met, {@link ParticleEmitter#NO_GROUND} for none.
     */
    private static double cross(double x, double fromY, double toY)
    {
        final double floor = getFloor(x);
        double met = ParticleEmitter.NO_GROUND;
        if (Math.abs(x) <= LEDGE_HALF && LEDGE <= fromY && LEDGE >= toY)
        {
            met = LEDGE;
        }
        else if (floor <= fromY && floor >= toY)
        {
            met = floor;
        }
        return met;
    }

    /**
     * Lets it rain for three seconds.
     *
     * @param textures The textures of the render backend.
     * @return The splashes and the last frame.
     */
    public static Result run(TextureStore textures)
    {
        final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, CAPACITY);
        final List<Splash> splashes = new ArrayList<>();
        final int pixel = textures.create(1, 1, new int[]
        {
            COLOR
        });
        // #region particle-floor
        final ParticleDefinition drop = new ParticleDefinitionBuilder().rate(RATE)
                                                                       .area(ParticleArea.RECTANGLE, WIDTH, 0.0)
                                                                       .direction(DOWN, 0.0)
                                                                       .speed(ParticleRange.of(SPEED))
                                                                       .life(ParticleRange.of(LIFE))
                                                                       .size(new ParticleRange(SMALL, LARGE),
                                                                             ParticleRange.of(LARGE))
                                                                       .build();
        try (ParticleEmitter rain = new ParticleEmitter(drop, CAPACITY, new RandomSource(SEED), textures))
        {
            rain.setPosition(0.0, TOP);
            rain.setFloor(ParticleFloorExample::cross);
            rain.setFloorGap(new ParticleRange(GAP_LEAST, GAP_MOST));
            rain.setGround(WATER);
            rain.start();
            for (int step = 0; step < STEPS; step++)
            {
                rain.update(STEP);
                for (int i = 0; i < rain.getLandingCount(); i++)
                {
                    splashes.add(new Splash(rain.getLandingX(i), rain.getLandingY(i)));
                }
            }
            rain.render(commands, SCALE, OFFSET_X, OFFSET_Y, 1.0, (buffer, emitter, index, x, y) ->
            {
                final long length = Math.round(emitter.getParticles().getSize(index) * SCALE);
                buffer.add(pixel, 0, 0, 1, 1)
                      .position((float) Math.rint(x), (float) (Math.rint(y) - length))
                      .scale(1.0F, (float) length)
                      .alpha((float) Math.min(1.0, emitter.getParticles().getWay(index) / FADE));
            });
        }
        // #endregion particle-floor
        textures.release(pixel);
        return new Result(List.copyOf(splashes), commands);
    }

    /**
     * Place where a drop met the ledge, the floor or the water.
     *
     * @param x The horizontal position, in meters.
     * @param y The height, in meters, Y up.
     * @since 11.0.0
     */
    public record Splash(double x, double y)
    {
        // Value type of the example.
    }

    /**
     * Result of the example.
     *
     * @param splashes The places where the drops landed, in the order they landed.
     * @param commands The last frame: the streaks of the drops.
     * @since 11.0.0
     */
    public record Result(List<Splash> splashes, CommandBuffer commands)
    {
        // Value type of the example.
    }
}
