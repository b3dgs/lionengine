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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleRange;

/**
 * A rain, a snow or a drifting mist that fills what a view shows: it feeds a {@link ParticleEmitter} so that its
 * particles have the same density everywhere in the view, whatever its place, its size and the wind (REQ-PART-010,
 * REQ-PART-011, ADR-0510, ADR-0512).
 *
 * <p>
 * Use: the game creates the emitter, gives it its ground, its tint, its layer and, at any step, its wind; it gives the
 * density here and, at each step, the rectangle of the world the view shows. It draws the emitter, reads its landings
 * and closes it. While it feeds an emitter, the precipitation calls {@link ParticleEmitter#update(double)},
 * {@link ParticleEmitter#setPosition(double, double)} and {@link ParticleEmitter#setVelocity(double, double)}, and the
 * game calls none of the three, nor {@link ParticleEmitter#start()}.
 * </p>
 *
 * <pre>
 * rain.setGround(0.0);
 * final Precipitation fall = new Precipitation(rain);
 * fall.setDensity(1.5);
 *
 * void update(double seconds)
 * {
 *     rain.setWind(wind, 0.0);
 *     view.sample(camera, 1.0);
 *     fall.update(seconds, view.getLeft(), view.getBottom(), view.getWidth(), view.getHeight());
 *     for (int i = 0; i &lt; rain.getLandingCount(); i++)
 *     {
 *         splashes.setPosition(rain.getLandingX(i), rain.getLandingY(i));
 *         splashes.burst(3);
 *     }
 * }
 * </pre>
 *
 * <p>
 * Fall: all the particles share one velocity, that of the fall. With a drag, it is the velocity to which the wind, the
 * gravity and the drag bring a particle, {@code wind + gravity / drag}; when the wind changes, it follows it as the
 * particles do. Without drag, it is the mean velocity of the definition, and the wind has no effect. A particle is born
 * with the velocity its definition draws, of which the mean is replaced by the velocity of the fall: the direction and
 * the speed of the definition only spread the particles around it. The rate and the area of the definition are not
 * used.
 * </p>
 *
 * <p>
 * Filled area: the rectangle of the view and that of the step before, between which a frame interpolates, with a
 * margin that hides the birth and the removal of the particles, cut at the ground of the emitter. The particles that
 * leave it are removed. On a ground with a depth ({@link ParticleEmitter#setGround(double, double)}), the area is
 * cut at its lowest height, and a particle is not born under the height it lands on: the fall thins from the highest
 * one to the lowest one, as its particles land across the band. The area filled at the step before is carried by the
 * fall, and what it leaves empty of the new one is given new particles at the density, uniformly: a strip above,
 * from which the rain comes, a strip on the side of the wind, the strip a camera discovers when it moves or moves
 * back. So nothing appears in a view that was already filled, and a density that grows or drops comes with the fall,
 * from above and from the wind. The first update, the one after {@link #clear()} and one whose view shares nothing
 * with the last fill the whole view at once.
 * </p>
 *
 * <p>
 * Depth: a precipitation has one. A game that wants far drops, smaller and slower, creates another emitter and another
 * precipitation, with the rectangle its view shows at that depth, and draws it at the scale of that depth.
 * </p>
 *
 * <p>
 * The life of the definition is at least the time a particle takes to cross the view: a shorter one leaves the bottom
 * empty. The capacity of the emitter is at least the density times the largest area filled; what it has no room for is
 * counted by {@link ParticleEmitter#getDropped()}. The same seed, calls and steps give the same particles. Nothing
 * allocates after the constructor. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Precipitation
{
    /** Half. */
    private static final double HALF = 0.5;
    /** Strip above the filled area, or the whole area. */
    private static final int ABOVE = 0;
    /** Strip below the filled area. */
    private static final int BELOW = 1;
    /** Strip on the left of the filled area. */
    private static final int LEFT = 2;
    /** Strip on the right of the filled area. */
    private static final int RIGHT = 3;
    /** Number of strips. */
    private static final int STRIPS = 4;

    /**
     * Returns the part of the speed left on the mean direction of particles that leave within a spread.
     *
     * @param spread The spread, in degrees, in {@code [0, 360]}.
     * @return The mean of the cosine of the angle to the direction, in {@code [0, 1]}.
     */
    private static double meanOf(double spread)
    {
        final double half = spread * HALF;
        return half > 0.0 ? Math.max(0.0, Angles.sin(half) / Math.toRadians(half)) : 1.0;
    }

    /** The emitter fed, owned by the game. */
    private final ParticleEmitter emitter;
    /** Fraction of a particle carried by each strip: one by strip, so that none takes the particles of another. */
    private final double[] carries = new double[STRIPS];
    /** View of the last update. */
    private final FallArea view = new FallArea();
    /** Area filled by the last update, without a size before the first one. */
    private final FallArea filled = new FallArea();
    /** Area to fill, computed by an update. */
    private final FallArea next = new FallArea();
    /** Density, in particles per square meter. */
    private double density;
    /** Horizontal velocity of the fall, in meters per second. */
    private double fallX;
    /** Vertical velocity of the fall, in meters per second. */
    private double fallY;
    /** {@code true} once the velocity of the fall is known. */
    private boolean falling;

    /**
     * Creates a precipitation, of density {@code 0}.
     *
     * @param emitter The emitter to feed (never {@code null}), owned by the caller, who draws it and closes it.
     * @throws IllegalArgumentException If the emitter is {@code null}.
     */
    public Precipitation(ParticleEmitter emitter)
    {
        super();

        Checks.notNull(emitter, "Particle emitter");
        this.emitter = emitter;
    }

    /**
     * Sets the density of the particles in flight, from the next update: the strength of the shower. The new particles
     * take it, so that it comes with the fall; {@code 0} lets the last ones fall. It may change at every step.
     *
     * @param particlesPerSquareMeter The particles by square meter of the view, finite and at least {@code 0};
     *            {@code 0} by default.
     * @throws IllegalArgumentException If the density is negative or not finite.
     */
    public void setDensity(double particlesPerSquareMeter)
    {
        density = Checks.notNegative(particlesPerSquareMeter, "Density");
    }

    /**
     * Returns the density of the particles in flight.
     *
     * @return The particles by square meter of the view, at least {@code 0}.
     */
    public double getDensity()
    {
        return density;
    }

    /**
     * Updates the emitter by an update step, then removes the particles that left the view and fills what the fall and
     * the view left empty.
     *
     * @param seconds The seconds of the step, scaled by the time scale, finite and at least {@code 0}.
     * @param viewLeft The left edge of what the view shows at the end of the step, in meters, finite.
     * @param viewBottom The bottom edge of what the view shows, in meters, Y up, finite.
     * @param viewWidth The width of what the view shows, in meters, finite and positive.
     * @param viewHeight The height of what the view shows, in meters, finite and positive.
     * @throws IllegalArgumentException If a value is outside its range; nothing is changed then.
     * @throws IllegalStateException If the emitter is closed.
     */
    public void update(double seconds, double viewLeft, double viewBottom, double viewWidth, double viewHeight)
    {
        Checks.notNegative(seconds, "Step");
        Checks.finite(viewLeft, viewBottom, "View edge");
        Checks.positive(viewWidth, "View width");
        Checks.positive(viewHeight, "View height");

        updateFall(seconds);
        emitter.update(seconds);

        final double moveX = fallX * seconds;
        final double moveY = fallY * seconds;
        next.set(viewLeft, viewBottom, viewLeft + viewWidth, viewBottom + viewHeight);
        if (next.overlaps(view))
        {
            next.include(view);
        }
        view.set(viewLeft, viewBottom, viewLeft + viewWidth, viewBottom + viewHeight);
        next.grow(emitter.getReach() + Math.abs(moveX), emitter.getReach() + Math.abs(moveY));
        next.bottom = Math.max(next.bottom, emitter.getGround());
        emitter.keepInside(next.left, Math.min(next.bottom, next.top), next.right, next.top);

        filled.translate(moveX, moveY);
        fill();
        if (emitter.getGroundHigh() > emitter.getGround())
        {
            // The strips are cut at the lowest height only: those born under their own would all land at the next step.
            emitter.keepAboveGround();
        }
        filled.set(next);
    }

    /**
     * Removes every particle and forgets the view: the next update fills it at once, at the density it then has, with
     * the fall of the wind it then has. For a new match or a new place.
     *
     * @throws IllegalStateException If the emitter is closed.
     */
    public void clear()
    {
        emitter.clear();
        view.set(0.0, 0.0, 0.0, 0.0);
        filled.set(0.0, 0.0, 0.0, 0.0);
        falling = false;
        for (int i = 0; i < STRIPS; i++)
        {
            carries[i] = 0.0;
        }
    }

    /**
     * Advances the velocity of the fall as the particles advance theirs, and has the new ones born with it.
     *
     * @param seconds The seconds of the step.
     */
    private void updateFall(double seconds)
    {
        final ParticleDefinition definition = emitter.getDefinition();
        final ParticleRange range = definition.getSpeed();
        final double speed = (range.min() + range.max()) * HALF * meanOf(definition.getSpread());
        final double meanX = Angles.cos(definition.getDirection()) * speed;
        final double meanY = Angles.sin(definition.getDirection()) * speed;
        final double drag = definition.getDrag();
        if (drag <= 0.0)
        {
            fallX = meanX;
            fallY = meanY;
        }
        else if (falling)
        {
            final double slow = 1.0 / (1.0 + drag * seconds);
            fallX = (fallX + (definition.getGravityX() + drag * emitter.getWindX()) * seconds) * slow;
            fallY = (fallY + (definition.getGravityY() + drag * emitter.getWindY()) * seconds) * slow;
        }
        else
        {
            fallX = emitter.getWindX() + definition.getGravityX() / drag;
            fallY = emitter.getWindY() + definition.getGravityY() / drag;
        }
        falling = true;
        emitter.setVelocity(fallX - meanX, fallY - meanY);
    }

    /**
     * Fills what the area filled before, carried by the fall, does not cover of the area to fill.
     */
    private void fill()
    {
        if (filled.overlaps(next))
        {
            final double low = Math.max(filled.bottom, next.bottom);
            final double high = Math.min(filled.top, next.top);
            fill(ABOVE, next.left, high, next.right, next.top);
            fill(BELOW, next.left, next.bottom, next.right, low);
            fill(LEFT, next.left, low, filled.left, high);
            fill(RIGHT, filled.right, low, next.right, high);
        }
        else
        {
            fill(ABOVE, next.left, next.bottom, next.right, next.top);
        }
    }

    /**
     * Fills a strip at the density.
     *
     * @param strip The strip, whose fraction of a particle is carried.
     * @param left The left edge, in meters.
     * @param bottom The bottom edge, in meters.
     * @param right The right edge, in meters; at the left one or before it for no strip.
     * @param top The top edge, in meters; at the bottom one or under it for no strip.
     */
    private void fill(int strip, double left, double bottom, double right, double top)
    {
        final double width = right - left;
        final double height = top - bottom;
        if (width > 0.0 && height > 0.0)
        {
            final double wanted = carries[strip] + density * width * height;
            final double whole = Math.floor(wanted);
            carries[strip] = wanted - whole;
            emitter.setPosition(left + width * HALF, bottom + height * HALF);
            emitter.burst((int) whole, width, height);
        }
    }
}
