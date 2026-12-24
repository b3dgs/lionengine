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
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.render.BlendMode;

/**
 * Builds a {@link ParticleDefinition} in code (REQ-PART-002, REQ-PART-003, REQ-PART-009, ADR-0211,
 * ADR-0509).
 *
 * <p>
 * Every value starts at the default of {@link ParticleDefinition}. Each setter checks its own values, throws
 * {@link IllegalArgumentException} and changes nothing when one is refused, and replaces the values of an earlier call.
 * {@link #build()} returns an immutable definition; the builder can go on for another definition. One thread at a time;
 * not meant for a per-frame path.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleDefinitionBuilder
{
    /** Mask of the color channels of a color. */
    private static final int RGB = 0xFFFFFF;
    /** Largest spread, in degrees. */
    private static final double FULL_TURN = 360.0;
    /** Separator of the values of a message. */
    private static final String SEPARATOR = ", ";

    /**
     * Checks that a range is not {@code null} and starts at {@code 0} or above.
     *
     * @param range The range.
     * @param name The name of the range, for the message.
     * @throws IllegalArgumentException If it is not.
     */
    private static void checkRange(ParticleRange range, String name)
    {
        Checks.notNull(range, name);
        Checks.notNegative(range.min(), name);
    }

    /** Particles per second; the fields are read by {@link ParticleDefinition}. */
    double rate = ParticleDefinition.DEFAULT_RATE;
    /** Area of the new particles. */
    ParticleArea area = ParticleArea.POINT;
    /** Width of the area, in meters. */
    double areaWidth;
    /** Height of the area, in meters. */
    double areaHeight;
    /** Direction, in degrees. */
    double direction = ParticleDefinition.DEFAULT_DIRECTION;
    /** Spread, in degrees. */
    double spread = ParticleDefinition.DEFAULT_SPREAD;
    /** Speed, in meters per second. */
    ParticleRange speed = ParticleRange.of(ParticleDefinition.DEFAULT_SPEED);
    /** Life, in seconds. */
    ParticleRange life = ParticleRange.of(ParticleDefinition.DEFAULT_LIFE);
    /** Horizontal acceleration, in meters per second squared. */
    double gravityX;
    /** Vertical acceleration, in meters per second squared. */
    double gravityY;
    /** Drag, per second. */
    double drag;
    /** What becomes of a particle that lands. */
    ParticleContact contact = ParticleContact.DIE;
    /** Bounces before a particle lands. */
    int bounces;
    /** Share of the speed given back by a bounce. */
    double restitution = ParticleDefinition.DEFAULT_RESTITUTION;
    /** Share of the speed along the ground lost by a bounce. */
    double friction = ParticleDefinition.DEFAULT_FRICTION;
    /** Size at the start, in meters. */
    ParticleRange sizeStart = ParticleRange.of(ParticleDefinition.DEFAULT_SIZE);
    /** Size at the end, in meters. */
    ParticleRange sizeEnd = ParticleRange.of(ParticleDefinition.DEFAULT_SIZE);
    /** Color at the start. */
    int colorStart = ParticleDefinition.DEFAULT_COLOR;
    /** Color at the end. */
    int colorEnd = ParticleDefinition.DEFAULT_COLOR;
    /** Opacity at the start. */
    double opacityStart = 1.0;
    /** Opacity at the end. */
    double opacityEnd = 1.0;
    /** Curve over the life. */
    Easing easing = Easing.LINEAR;
    /** Rotation at the start, in degrees. */
    ParticleRange rotation = ParticleRange.of(0.0);
    /** Spin, in degrees per second. */
    ParticleRange spin = ParticleRange.of(0.0);
    /** Image turned to the velocity of its particle. */
    boolean aligned;
    /** First frame. */
    int firstFrame;
    /** Last frame. */
    int lastFrame;
    /** Choice of the frames. */
    ParticleFrames frames = ParticleFrames.RANDOM;
    /** Blend mode. */
    BlendMode blend = BlendMode.NORMAL;

    /**
     * Creates a builder with the default values of {@link ParticleDefinition}.
     */
    public ParticleDefinitionBuilder()
    {
        super();
    }

    /**
     * Sets the particles emitted per second while the emitter runs ({@link ParticleEmitter#start()}).
     *
     * @param perSecond The rate, finite and at least {@code 0}; {@code 0} for bursts only.
     * @return This builder.
     * @throws IllegalArgumentException If the rate is negative or not finite.
     */
    public ParticleDefinitionBuilder rate(double perSecond)
    {
        Checks.notNegative(perSecond, "Rate");
        rate = perSecond;
        return this;
    }

    /**
     * Sets the area where the new particles appear, centered on the emitter.
     *
     * @param shape The shape of the area (never {@code null}).
     * @param width The width, in meters, finite and at least {@code 0}.
     * @param height The height, in meters, finite and at least {@code 0}.
     * @return This builder.
     * @throws IllegalArgumentException If the shape is {@code null} or a size is negative or not finite.
     */
    public ParticleDefinitionBuilder area(ParticleArea shape, double width, double height)
    {
        Checks.notNull(shape, "Area");
        Checks.notNegative(width, "Area width");
        Checks.notNegative(height, "Area height");
        area = shape;
        areaWidth = width;
        areaHeight = height;
        return this;
    }

    /**
     * Sets the direction of the new particles: each one leaves at an angle drawn in
     * {@code [degrees - spread / 2, degrees + spread / 2]}.
     *
     * @param degrees The direction, in degrees, counter-clockwise from the right, finite.
     * @param spreadDegrees The spread, in degrees, in {@code [0, 360]}.
     * @return This builder.
     * @throws IllegalArgumentException If the direction is not finite or the spread is not in {@code [0, 360]}.
     */
    public ParticleDefinitionBuilder direction(double degrees, double spreadDegrees)
    {
        Checks.finite(degrees, "Direction");
        if (!(spreadDegrees >= 0.0 && spreadDegrees <= FULL_TURN))
        {
            throw new IllegalArgumentException("Spread not in [0, 360]: " + spreadDegrees);
        }
        direction = degrees;
        spread = spreadDegrees;
        return this;
    }

    /**
     * Sets the speed of the new particles.
     *
     * @param metersPerSecond The speed, in meters per second, from {@code 0} (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the range is {@code null} or starts below {@code 0}.
     */
    public ParticleDefinitionBuilder speed(ParticleRange metersPerSecond)
    {
        checkRange(metersPerSecond, "Speed");
        speed = metersPerSecond;
        return this;
    }

    /**
     * Sets the life of the particles: a particle is removed by the first update that brings its age to its life.
     *
     * @param seconds The life, in seconds, above {@code 0} (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the range is {@code null} or does not start above {@code 0}.
     */
    public ParticleDefinitionBuilder life(ParticleRange seconds)
    {
        Checks.notNull(seconds, "Life");
        if (seconds.min() <= 0.0)
        {
            throw new IllegalArgumentException("Life not positive: " + seconds.min());
        }
        life = seconds;
        return this;
    }

    /**
     * Sets the acceleration of the particles, such as a gravity. A wind is given to the emitter
     * ({@link ParticleEmitter#setWind(double, double)}).
     *
     * @param x The horizontal acceleration, in meters per second squared, finite.
     * @param y The vertical acceleration, in meters per second squared, Y up (a fall is negative), finite.
     * @return This builder.
     * @throws IllegalArgumentException If a value is not finite.
     */
    public ParticleDefinitionBuilder gravity(double x, double y)
    {
        Checks.finite(x, y, "Gravity");
        gravityX = x;
        gravityY = y;
        return this;
    }

    /**
     * Sets the drag that brings the particles to the velocity of the air, at rest unless the emitter has a wind ({@link
     * ParticleEmitter#setWind(double, double)}): each update of {@code s} seconds divides the difference by {@code 1 +
     * drag * s}. With a gravity, a particle reaches the velocity {@code wind + gravity / drag}: a light flake has a
     * large drag, a heavy drop a small one.
     *
     * @param perSecond The drag, per second, finite and at least {@code 0}; {@code 0} for none.
     * @return This builder.
     * @throws IllegalArgumentException If the drag is negative or not finite.
     */
    public ParticleDefinitionBuilder drag(double perSecond)
    {
        Checks.notNegative(perSecond, "Drag");
        drag = perSecond;
        return this;
    }

    /**
     * Sets what happens to a particle that meets the ground, for an emitter that has one
     * ({@link ParticleEmitter#setGround(double)}): it bounces some times, then it lands.
     *
     * @param end What becomes of a particle that lands, at its first contact after its bounces (never {@code null}).
     * @param count The number of bounces before it lands, at least {@code 0}.
     * @param restitutionShare The share of the speed towards the ground that a bounce gives back upwards, in
     *            {@code [0, 1]}.
     * @param frictionShare The share of the speed along the ground, and of the spin, that a bounce takes, in
     *            {@code [0, 1]}.
     * @return This builder.
     * @throws IllegalArgumentException If the contact is {@code null}, the number is negative, or a share is not in
     *             {@code [0, 1]}.
     */
    public ParticleDefinitionBuilder ground(ParticleContact end,
                                            int count,
                                            double restitutionShare,
                                            double frictionShare)
    {
        Checks.notNull(end, "Contact");
        Checks.notNegative(count, "Bounces");
        Checks.unit(restitutionShare, "Restitution");
        Checks.unit(frictionShare, "Friction");
        contact = end;
        bounces = count;
        restitution = restitutionShare;
        friction = frictionShare;
        return this;
    }

    /**
     * Sets the size of a particle at the start and at the end of its life: the width its frame is drawn at, its height
     * following the proportions of the frame. The size goes from one to the other along the curve.
     *
     * @param start The size when it appears, in meters, from {@code 0} (never {@code null}).
     * @param end The size at the end of its life, in meters, from {@code 0} (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If a range is {@code null} or starts below {@code 0}.
     */
    public ParticleDefinitionBuilder size(ParticleRange start, ParticleRange end)
    {
        checkRange(start, "Start size");
        checkRange(end, "End size");
        sizeStart = start;
        sizeEnd = end;
        return this;
    }

    /**
     * Sets the color of a particle at the start and at the end of its life; each channel goes from one to the other
     * along the curve. The color tints the frame.
     *
     * @param startRgb The color when it appears, {@code 0xRRGGBB} (the alpha byte is ignored).
     * @param endRgb The color at the end of its life, {@code 0xRRGGBB} (the alpha byte is ignored).
     * @return This builder.
     */
    public ParticleDefinitionBuilder color(int startRgb, int endRgb)
    {
        colorStart = startRgb & RGB;
        colorEnd = endRgb & RGB;
        return this;
    }

    /**
     * Sets the opacity of a particle at the start and at the end of its life; it goes from one to the other along the
     * curve.
     *
     * @param start The opacity when it appears, in {@code [0, 1]}.
     * @param end The opacity at the end of its life, in {@code [0, 1]}.
     * @return This builder.
     * @throws IllegalArgumentException If an opacity is not in {@code [0, 1]}.
     */
    public ParticleDefinitionBuilder opacity(double start, double end)
    {
        Checks.unit(start, "Start opacity");
        Checks.unit(end, "End opacity");
        opacityStart = start;
        opacityEnd = end;
        return this;
    }

    /**
     * Sets the curve of the size, the color and the opacity over the life. A curve that leaves {@code [0, 1]} may
     * take them past their end values; the size and the opacity never go below {@code 0}, the opacity never above
     * {@code 1}, and each channel of the color stays in {@code [0, 255]}.
     *
     * @param curve The curve (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the curve is {@code null}.
     */
    public ParticleDefinitionBuilder easing(Easing curve)
    {
        Checks.notNull(curve, "Easing");
        easing = curve;
        return this;
    }

    /**
     * Sets the rotation of a particle when it appears and its spin.
     *
     * @param startDegrees The rotation, in degrees, counter-clockwise (never {@code null}).
     * @param spinDegreesPerSecond The spin, in degrees per second, counter-clockwise (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If a range is {@code null}.
     */
    public ParticleDefinitionBuilder rotation(ParticleRange startDegrees, ParticleRange spinDegreesPerSecond)
    {
        Checks.notNull(startDegrees, "Rotation");
        Checks.notNull(spinDegreesPerSecond, "Spin");
        rotation = startDegrees;
        spin = spinDegreesPerSecond;
        return this;
    }

    /**
     * Sets whether the image of a particle is turned to its velocity, as a drop of rain, a tracer or a spark drawn as a
     * streak: an image drawn pointing to the right points where the particle goes. The rotation of the particle and its
     * spin are added to it.
     *
     * @param value {@code true} for an image that follows the path of its particle, {@code false} (the default) for one
     *            that only takes its rotation.
     * @return This builder.
     */
    public ParticleDefinitionBuilder aligned(boolean value)
    {
        aligned = value;
        return this;
    }

    /**
     * Sets the frames shown by the particles: cells of the sheet of the emitter, from the first to the last.
     *
     * @param first The first frame, at least {@code 0}.
     * @param last The last frame, at least {@code first}.
     * @param choice How a particle chooses its frames (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the first frame is negative, the last is below it, or the choice is
     *             {@code null}.
     */
    public ParticleDefinitionBuilder frames(int first, int last, ParticleFrames choice)
    {
        if (first < 0 || last < first)
        {
            throw new IllegalArgumentException("Frames not in order from 0: " + first + SEPARATOR + last);
        }
        Checks.notNull(choice, "Frame choice");
        firstFrame = first;
        lastFrame = last;
        frames = choice;
        return this;
    }

    /**
     * Sets the blend mode of the particles: {@link BlendMode#ADDITIVE} for a glow, a spark or a fire.
     *
     * @param mode The blend mode (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the mode is {@code null}.
     */
    public ParticleDefinitionBuilder blend(BlendMode mode)
    {
        Checks.notNull(mode, "Blend mode");
        blend = mode;
        return this;
    }

    /**
     * Returns a definition of the current values.
     *
     * @return The definition, immutable.
     */
    public ParticleDefinition build()
    {
        return new ParticleDefinition(this);
    }
}
