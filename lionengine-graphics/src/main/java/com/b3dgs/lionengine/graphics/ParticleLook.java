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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * What a particle shows at a moment of its life, computed for {@link ParticleEmitter}: the cells of its frames, its
 * frame, its color and the angle its image is turned to; and the checks of an index and of the frame it is drawn in.
 *
 * <p>
 * No state: every method computes from its arguments and allocates nothing but {@link #frames(SpriteSheet, int, int)},
 * called once by emitter.
 * </p>
 */
final class ParticleLook
{
    /** Message of a use after the close. */
    private static final String ERROR_CLOSED = "Particle emitter is closed";
    /** Shift of the red channel. */
    private static final int RED = 16;
    /** Shift of the green channel. */
    private static final int GREEN = 8;

    /**
     * Returns the source rectangles and offsets of the frames drawn, read once from the sheet, whose cells never
     * change.
     *
     * @param sheet The sheet, {@code null} for the white pixel.
     * @param first The first frame of the definition.
     * @param count The number of frames from the first one.
     * @return The values of the frames, {@link SheetCells#STRIDE} by frame from the first one.
     */
    static int[] frames(SpriteSheet sheet, int first, int count)
    {
        final int[] frames;
        if (sheet == null)
        {
            frames = new int[]
            {
                0, 0, 1, 1, 0, 0
            };
        }
        else
        {
            frames = sheet.copyCells(first, count);
        }
        return frames;
    }

    /**
     * Checks that an emitter is not closed.
     *
     * @param closed If the emitter is closed.
     * @throws IllegalStateException If it is closed.
     */
    static void checkOpen(boolean closed)
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }

    /**
     * Checks an index.
     *
     * @param name The name of what it is the index of.
     * @param index The index.
     * @param size The number of indices.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, size)}.
     */
    static void checkIndex(String name, int index, int size)
    {
        if (index < 0 || index >= size)
        {
            throw new IndexOutOfBoundsException(name + " " + index + " of " + size);
        }
    }

    /**
     * Checks what a frame gives to draw the particles.
     *
     * @param commands The command buffer.
     * @param scale The pixels per meter.
     * @param offsetX The horizontal screen position of the world origin.
     * @param offsetY The vertical screen position of the world origin.
     * @param factor The interpolation between the last two updates.
     * @throws IllegalArgumentException If the buffer is {@code null}, the scale is not positive and finite, an offset
     *             is not finite or the factor is not in {@code [0, 1]}.
     */
    static void checkFrame(CommandBuffer commands, double scale, double offsetX, double offsetY, double factor)
    {
        Checks.notNull(commands, "Commands");
        Checks.positive(scale, "Scale");
        Checks.finite(offsetX, offsetY, "Offset");
        Checks.unit(factor, "Presentation factor");
    }

    /**
     * Returns the value between two others.
     *
     * @param from The value at {@code 0}.
     * @param to The value at {@code 1}.
     * @param fraction The fraction of the way.
     * @return The value.
     */
    static double lerp(double from, double to, double fraction)
    {
        return from + (to - from) * fraction;
    }

    /**
     * Returns the frame of a particle, from the first frame of the definition.
     *
     * @param definition The definition of the particles (never {@code null}).
     * @param frameCount The number of frames of the definition.
     * @param drawn The frame drawn at the birth of the particle, used unless the frames follow its life.
     * @param life The fraction of its life, in {@code [0, 1)}.
     * @return The frame, in {@code [0, frameCount)}.
     */
    static int frame(ParticleDefinition definition, int frameCount, int drawn, double life)
    {
        final int frame;
        if (definition.getFrames() == ParticleFrames.LIFE)
        {
            frame = Math.min(frameCount - 1, (int) (life * frameCount));
        }
        else
        {
            frame = drawn;
        }
        return frame;
    }

    /**
     * Returns the tint of a particle: its color multiplied by the tint of its emitter.
     *
     * @param definition The definition of the particles (never {@code null}).
     * @param tint The tint of the emitter, {@code 0xAARRGGBB}.
     * @param eased The eased fraction of the life of the particle.
     * @return The tint, {@code 0xAARRGGBB}, with the alpha of the tint of the emitter.
     */
    static int color(ParticleDefinition definition, int tint, double eased)
    {
        final int from = definition.getColorStart();
        final int to = definition.getColorEnd();
        final int color = channel(from, to, RED, eased) | channel(from, to, GREEN, eased) | channel(from, to, 0, eased);
        return Argb.multiply(Argb.OPAQUE | color, tint);
    }

    /**
     * Returns the angle a particle goes to, when its image is turned to it.
     *
     * @param definition The definition of the particles (never {@code null}).
     * @param velocityX The horizontal velocity of the particle.
     * @param velocityY The vertical velocity of the particle.
     * @return The angle, in degrees, counter-clockwise from the right; {@code 0} for an image that is not aligned.
     */
    static double heading(ParticleDefinition definition, double velocityX, double velocityY)
    {
        return definition.isAligned() ? Math.toDegrees(StrictMath.atan2(velocityY, velocityX)) : 0.0;
    }

    /**
     * Returns one channel of a color between two colors, kept in {@code [0, 255]}, at its place in the color.
     *
     * @param from The color at {@code 0}, {@code 0xRRGGBB}.
     * @param to The color at {@code 1}, {@code 0xRRGGBB}.
     * @param shift The shift of the channel.
     * @param fraction The fraction of the way.
     * @return The channel, shifted to its place.
     */
    private static int channel(int from, int to, int shift, double fraction)
    {
        final long value = Math.round(lerp(from >> shift & 255, to >> shift & 255, fraction));
        return (int) Math.clamp(value, 0L, 255L) << shift;
    }

    /**
     * Not instantiable.
     */
    private ParticleLook()
    {
        throw new UnsupportedOperationException();
    }
}
