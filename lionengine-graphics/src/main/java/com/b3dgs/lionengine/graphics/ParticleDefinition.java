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

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.render.BlendMode;

/**
 * What the particles of an emitter look like and how they move, immutable (REQ-PART-002, REQ-PART-003, REQ-PART-009,
 * ADR-0211, ADR-0509).
 *
 * <p>
 * Built in code by {@link ParticleDefinitionBuilder}, which gives every value not set the default of this class: no
 * continuous emission, a point, every direction, {@value #DEFAULT_SPEED} m/s, a life of {@value #DEFAULT_LIFE} s, no
 * gravity and no drag, a particle that dies on the ground without a bounce, a size of {@value #DEFAULT_SIZE} m, white
 * and opaque from start to end along {@link Easing#LINEAR}, no rotation, no spin and an image that does not
 * follow the path of its particle, the first frame only, drawn {@link BlendMode#NORMAL}.
 * </p>
 *
 * <p>
 * Units: meters, seconds and degrees, the world Y axis pointing up (ADR-0013), angles counter-clockwise from the right
 * (ADR-0016). Each value written as a {@link ParticleRange} is drawn by each particle when it appears. Shared by any
 * number of emitters; thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class ParticleDefinition
{
    /** Default particles emitted per second while the emitter runs: none, bursts only. */
    public static final double DEFAULT_RATE = 0.0;
    /** Default direction, in degrees: to the right. */
    public static final double DEFAULT_DIRECTION = 0.0;
    /** Default spread around the direction, in degrees: every direction. */
    public static final double DEFAULT_SPREAD = 360.0;
    /** Default speed, in meters per second. */
    public static final double DEFAULT_SPEED = 1.0;
    /** Default life, in seconds. */
    public static final double DEFAULT_LIFE = 1.0;
    /** Default size at the start and at the end of the life, in meters. */
    public static final double DEFAULT_SIZE = 0.25;
    /** Default color at the start and at the end of the life, {@code 0xRRGGBB}: white. */
    public static final int DEFAULT_COLOR = 0xFFFFFF;
    /** Default share of the speed towards the ground given back by a bounce. */
    public static final double DEFAULT_RESTITUTION = 0.5;
    /** Default share of the speed along the ground, and of the spin, lost by a bounce. */
    public static final double DEFAULT_FRICTION = 0.5;

    /** Particles per second. */
    private final double rate;
    /** Area of the new particles. */
    private final ParticleArea area;
    /** Width of the area, in meters. */
    private final double areaWidth;
    /** Height of the area, in meters. */
    private final double areaHeight;
    /** Direction, in degrees. */
    private final double direction;
    /** Spread, in degrees. */
    private final double spread;
    /** Speed, in meters per second. */
    private final ParticleRange speed;
    /** Life, in seconds. */
    private final ParticleRange life;
    /** Horizontal acceleration, in meters per second squared. */
    private final double gravityX;
    /** Vertical acceleration, in meters per second squared, Y up. */
    private final double gravityY;
    /** Drag, per second. */
    private final double drag;
    /** What becomes of a particle that lands. */
    private final ParticleContact contact;
    /** Bounces before a particle lands. */
    private final int bounces;
    /** Share of the speed given back by a bounce. */
    private final double restitution;
    /** Share of the speed along the ground lost by a bounce. */
    private final double friction;
    /** Size at the start, in meters. */
    private final ParticleRange sizeStart;
    /** Size at the end, in meters. */
    private final ParticleRange sizeEnd;
    /** Color at the start, {@code 0xRRGGBB}. */
    private final int colorStart;
    /** Color at the end, {@code 0xRRGGBB}. */
    private final int colorEnd;
    /** Opacity at the start. */
    private final double opacityStart;
    /** Opacity at the end. */
    private final double opacityEnd;
    /** Curve of the size, color and opacity over the life. */
    private final Easing easing;
    /** Rotation at the start, in degrees. */
    private final ParticleRange rotation;
    /** Spin, in degrees per second. */
    private final ParticleRange spin;
    /** {@code true} when the image is turned to the velocity of its particle. */
    private final boolean aligned;
    /** First frame. */
    private final int firstFrame;
    /** Last frame. */
    private final int lastFrame;
    /** Choice of the frames. */
    private final ParticleFrames frames;
    /** Blend mode. */
    private final BlendMode blend;

    /**
     * Creates a definition from its builder, whose values are checked.
     *
     * @param builder The builder.
     */
    ParticleDefinition(ParticleDefinitionBuilder builder)
    {
        super();

        rate = builder.rate;
        area = builder.area;
        areaWidth = builder.areaWidth;
        areaHeight = builder.areaHeight;
        direction = builder.direction;
        spread = builder.spread;
        speed = builder.speed;
        life = builder.life;
        gravityX = builder.gravityX;
        gravityY = builder.gravityY;
        drag = builder.drag;
        contact = builder.contact;
        bounces = builder.bounces;
        restitution = builder.restitution;
        friction = builder.friction;
        sizeStart = builder.sizeStart;
        sizeEnd = builder.sizeEnd;
        colorStart = builder.colorStart;
        colorEnd = builder.colorEnd;
        opacityStart = builder.opacityStart;
        opacityEnd = builder.opacityEnd;
        easing = builder.easing;
        rotation = builder.rotation;
        spin = builder.spin;
        aligned = builder.aligned;
        firstFrame = builder.firstFrame;
        lastFrame = builder.lastFrame;
        frames = builder.frames;
        blend = builder.blend;
    }

    /**
     * Returns the particles emitted per second while the emitter runs.
     *
     * @return The rate, at least {@code 0}.
     */
    public double getRate()
    {
        return rate;
    }

    /**
     * Returns the area where the new particles appear.
     *
     * @return The area.
     */
    public ParticleArea getArea()
    {
        return area;
    }

    /**
     * Returns the width of the area.
     *
     * @return The width, in meters, at least {@code 0}.
     */
    public double getAreaWidth()
    {
        return areaWidth;
    }

    /**
     * Returns the height of the area.
     *
     * @return The height, in meters, at least {@code 0}.
     */
    public double getAreaHeight()
    {
        return areaHeight;
    }

    /**
     * Returns the direction of the new particles.
     *
     * @return The direction, in degrees, counter-clockwise from the right.
     */
    public double getDirection()
    {
        return direction;
    }

    /**
     * Returns the spread around the direction: a particle leaves within half of it on each side.
     *
     * @return The spread, in degrees, in {@code [0, 360]}.
     */
    public double getSpread()
    {
        return spread;
    }

    /**
     * Returns the speed of the new particles.
     *
     * @return The speed, in meters per second, at least {@code 0}.
     */
    public ParticleRange getSpeed()
    {
        return speed;
    }

    /**
     * Returns the life of the particles.
     *
     * @return The life, in seconds, above {@code 0}.
     */
    public ParticleRange getLife()
    {
        return life;
    }

    /**
     * Returns the horizontal acceleration of the particles.
     *
     * @return The acceleration, in meters per second squared.
     */
    public double getGravityX()
    {
        return gravityX;
    }

    /**
     * Returns the vertical acceleration of the particles, Y up: a fall is negative.
     *
     * @return The acceleration, in meters per second squared.
     */
    public double getGravityY()
    {
        return gravityY;
    }

    /**
     * Returns the drag that slows the particles: each step divides their speed by {@code 1 + drag * seconds}.
     *
     * @return The drag, per second, at least {@code 0}.
     */
    public double getDrag()
    {
        return drag;
    }

    /**
     * Returns what becomes of a particle that lands on the ground of its emitter.
     *
     * @return The end of a particle once its bounces are used.
     */
    public ParticleContact getContact()
    {
        return contact;
    }

    /**
     * Returns the times a particle bounces on the ground before it lands.
     *
     * @return The number of bounces, at least {@code 0}.
     */
    public int getBounces()
    {
        return bounces;
    }

    /**
     * Returns the share of the speed towards the ground that a bounce gives back.
     *
     * @return The restitution, in {@code [0, 1]}.
     */
    public double getRestitution()
    {
        return restitution;
    }

    /**
     * Returns the share of the speed along the ground, and of the spin, that a bounce takes.
     *
     * @return The friction, in {@code [0, 1]}.
     */
    public double getFriction()
    {
        return friction;
    }

    /**
     * Returns the size of a particle when it appears: the width of its frame, its height following the frame.
     *
     * @return The size, in meters, at least {@code 0}.
     */
    public ParticleRange getSizeStart()
    {
        return sizeStart;
    }

    /**
     * Returns the size of a particle at the end of its life.
     *
     * @return The size, in meters, at least {@code 0}.
     */
    public ParticleRange getSizeEnd()
    {
        return sizeEnd;
    }

    /**
     * Returns the color of a particle when it appears.
     *
     * @return The color, {@code 0xRRGGBB}.
     */
    public int getColorStart()
    {
        return colorStart;
    }

    /**
     * Returns the color of a particle at the end of its life.
     *
     * @return The color, {@code 0xRRGGBB}.
     */
    public int getColorEnd()
    {
        return colorEnd;
    }

    /**
     * Returns the opacity of a particle when it appears.
     *
     * @return The opacity, in {@code [0, 1]}.
     */
    public double getOpacityStart()
    {
        return opacityStart;
    }

    /**
     * Returns the opacity of a particle at the end of its life.
     *
     * @return The opacity, in {@code [0, 1]}.
     */
    public double getOpacityEnd()
    {
        return opacityEnd;
    }

    /**
     * Returns the curve of the size, the color and the opacity over the life.
     *
     * @return The curve.
     */
    public Easing getEasing()
    {
        return easing;
    }

    /**
     * Returns the rotation of a particle when it appears.
     *
     * @return The rotation, in degrees, counter-clockwise.
     */
    public ParticleRange getRotation()
    {
        return rotation;
    }

    /**
     * Returns the spin of a particle.
     *
     * @return The spin, in degrees per second, counter-clockwise.
     */
    public ParticleRange getSpin()
    {
        return spin;
    }

    /**
     * Tells whether the image of a particle is turned to its velocity, its rotation added.
     *
     * @return {@code true} for an image that follows the path of its particle; {@code false} by default.
     */
    public boolean isAligned()
    {
        return aligned;
    }

    /**
     * Returns the first frame shown by the particles.
     *
     * @return The frame, at least {@code 0}: a cell of the sheet of the emitter.
     */
    public int getFirstFrame()
    {
        return firstFrame;
    }

    /**
     * Returns the last frame shown by the particles.
     *
     * @return The frame, at least the first one.
     */
    public int getLastFrame()
    {
        return lastFrame;
    }

    /**
     * Returns how a particle chooses its frames.
     *
     * @return The choice of the frames.
     */
    public ParticleFrames getFrames()
    {
        return frames;
    }

    /**
     * Returns the blend mode of the particles.
     *
     * @return The blend mode.
     */
    public BlendMode getBlend()
    {
        return blend;
    }
}
