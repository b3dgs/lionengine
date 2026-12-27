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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.RandomSource;

/**
 * The state of the particles of an emitter, in parallel arrays of primitives allocated once (REQ-PART-001,
 * REQ-PART-006, REQ-PART-007, REQ-PART-010, REQ-PART-011, ADR-0211, ADR-0508, ADR-0509, ADR-0512).
 *
 * <p>
 * The particles alive are the first {@link #count} of each array, the oldest first;
 * {@link #update(double, ParticleDefinition, double, double)} removes those at the end of their life, or that die on
 * the ground, {@link #keepInside(double, double, double, double)} those outside a rectangle,
 * {@link #keepOutside(int, double, double, double, double, double)} those inside one, {@link #keepAboveGround()} those
 * under their ground, and all four keep the order of the others. Read and written by {@link ParticleEmitter}
 * only; runtime thread only.
 * </p>
 */
final class ParticlePool
{
    /** Values of a landing in {@link #landingPlaces}. */
    static final int LANDING = 3;
    /** Bounces of a particle that landed. */
    private static final int LANDED = -1;
    /** Half, of a range. */
    private static final double HALF = 0.5;
    /** Degrees of a turn. */
    private static final double TURN = 360.0;

    /**
     * Checks an index.
     *
     * @param name The name of what it is the index of.
     * @param index The index.
     * @param size The number of indices.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, size)}.
     */
    private static void checkIndex(String name, int index, int size)
    {
        if (index < 0 || index >= size)
        {
            throw new IndexOutOfBoundsException(name + " " + index + " of " + size);
        }
    }

    /**
     * Returns the part of the velocity by size of a particle.
     *
     * @param sizes The range of the start size.
     * @param size The start size of the particle, in meters.
     * @return The place in the range, from {@code -1} for the smallest to {@code 1} for the largest; {@code 0} for a
     *         range of one size.
     */
    private static double partOf(ParticleRange sizes, double size)
    {
        final double middle = (sizes.min() + sizes.max()) * HALF;
        final double reach = sizes.max() - middle;
        return reach > 0.0 ? (size - middle) / reach : 0.0;
    }

    /** Horizontal positions, in meters. */
    final double[] xs;
    /** Vertical positions, in meters. */
    final double[] ys;
    /** Horizontal positions before the last update. */
    final double[] previousXs;
    /** Vertical positions before the last update. */
    final double[] previousYs;
    /** Horizontal velocities, in meters per second. */
    final double[] velocityXs;
    /** Vertical velocities, in meters per second. */
    final double[] velocityYs;
    /** Ages, in seconds. */
    final double[] ages;
    /** Lives, in seconds. */
    final double[] lives;
    /** Start sizes, in meters. */
    final double[] sizeStarts;
    /** Parts of the velocity by size: {@code -1} for the smallest start size, {@code 1} for the largest. */
    final double[] sizeParts;
    /** End sizes, in meters. */
    final double[] sizeEnds;
    /** Rotations, in degrees. */
    final double[] rotations;
    /** Rotations before the last update. */
    final double[] previousRotations;
    /** Spins, in degrees per second. */
    final double[] spins;
    /** Frames drawn at random, from the first frame. */
    final int[] frames;
    /** Bounces made on the ground, {@link #LANDED} once a particle landed. */
    final int[] bounces;
    /** Places of the grounds of the particles between the two heights, {@code 0} at the lowest, below {@code 1}. */
    final double[] depths;
    /**
     * Ways travelled since the particles were shown again under a floor, in meters: infinite for one never hidden,
     * negative for a hidden one, the way left before it is shown.
     */
    final double[] ways;
    /**
     * Places where particles landed in the last update, in meters, for the first {@link #landings}: the horizontal
     * position, the height then the size of each, {@link #LANDING} values.
     */
    final double[] landingPlaces;
    /** Lowest height of the ground, in meters; {@link ParticleEmitter#NO_GROUND} for none. */
    double groundLow = ParticleEmitter.NO_GROUND;
    /** Highest height of the ground, in meters, at least the lowest one; the same for one height and for no ground. */
    double groundHigh = ParticleEmitter.NO_GROUND;
    /** Floor, {@code null} for none. */
    ParticleFloor floor;
    /** Range of the hidden way under the floor, {@code null} for a floor met as the ground. */
    ParticleRange floorGap;
    /** Horizontal velocity of the largest particles, the opposite of that of the smallest, in meters per second. */
    double sizeVelocityX;
    /** Vertical velocity of the largest particles, the opposite of that of the smallest, in meters per second. */
    double sizeVelocityY;
    /** Particles alive. */
    int count;
    /** Particles that landed in the last update. */
    int landings;
    /** Random source of the new particles and of the hidden ways. */
    private final RandomSource random;

    /**
     * Creates an empty pool.
     *
     * @param capacity The most particles alive, positive.
     * @param random The random source of the emitter.
     */
    ParticlePool(int capacity, RandomSource random)
    {
        super();

        this.random = random;
        xs = new double[capacity];
        ys = new double[capacity];
        previousXs = new double[capacity];
        previousYs = new double[capacity];
        velocityXs = new double[capacity];
        velocityYs = new double[capacity];
        ages = new double[capacity];
        lives = new double[capacity];
        sizeStarts = new double[capacity];
        sizeParts = new double[capacity];
        sizeEnds = new double[capacity];
        rotations = new double[capacity];
        previousRotations = new double[capacity];
        spins = new double[capacity];
        frames = new int[capacity];
        bounces = new int[capacity];
        depths = new double[capacity];
        ways = new double[capacity];
        landingPlaces = new double[capacity * LANDING];
    }

    /**
     * Returns the room left.
     *
     * @return The particles that can still be added.
     */
    int getFree()
    {
        return xs.length - count;
    }

    /**
     * Tells whether a particle is drawn.
     *
     * @param i The index of the particle.
     * @return {@code false} while it is hidden under a floor it crossed.
     */
    boolean isShown(int i)
    {
        return ways[i] >= 0.0;
    }

    /**
     * Returns the size of a particle between its start and its end.
     *
     * @param i The index of the particle.
     * @param eased The share of its life, eased by the curve of the definition.
     * @return The size, in meters, at least {@code 0}.
     */
    double sizeOf(int i, double eased)
    {
        return Math.max(0.0, ParticleLook.lerp(sizeStarts[i], sizeEnds[i], eased));
    }

    /**
     * Checks the index of a particle.
     *
     * @param index The index.
     * @throws IndexOutOfBoundsException If no particle alive has it.
     */
    void checkParticle(int index)
    {
        checkIndex("Particle", index, count);
    }

    /**
     * Checks the index of a landing.
     *
     * @param index The index.
     * @throws IndexOutOfBoundsException If no landing of the last update has it.
     */
    void checkLanding(int index)
    {
        checkIndex("Landing", index, landings);
    }

    /**
     * Places the next particle in an area, its previous position the same; the pool has room for it.
     *
     * @param area The shape of the area.
     * @param x The horizontal center of the area, in meters.
     * @param y The vertical center of the area, in meters.
     * @param width The width of the area, in meters.
     * @param height The height of the area, in meters.
     */
    void place(ParticleArea area, double x, double y, double width, double height)
    {
        final int i = count;
        switch (area)
        {
            case RECTANGLE ->
            {
                xs[i] = x + (random.nextDouble() - HALF) * width;
                ys[i] = y + (random.nextDouble() - HALF) * height;
            }
            case CIRCLE -> placeInEllipse(i, x, y, width, height);
            default ->
            {
                xs[i] = x;
                ys[i] = y;
            }
        }
        previousXs[i] = xs[i];
        previousYs[i] = ys[i];
    }

    /**
     * Places a particle in an ellipse, each place of its surface as likely.
     *
     * @param i The index of the particle.
     * @param x The horizontal center of the ellipse, in meters.
     * @param y The vertical center of the ellipse, in meters.
     * @param width The width of the ellipse, in meters.
     * @param height The height of the ellipse, in meters.
     */
    private void placeInEllipse(int i, double x, double y, double width, double height)
    {
        final double radius = Math.sqrt(random.nextDouble()) * HALF;
        final double angle = random.nextDouble() * TURN;
        xs[i] = x + Angles.cos(angle) * radius * width;
        ys[i] = y + Angles.sin(angle) * radius * height;
    }

    /**
     * Adds particles at the place of an emitter, as many as the pool has room for.
     *
     * @param emitter The emitter: its definition, its position and its velocity.
     * @param frameCount The number of frames of the definition.
     * @param wanted The particles asked for, a whole number at least {@code 0}.
     * @param area The shape of the area they appear in.
     * @param width The width of the area, in meters.
     * @param height The height of the area, in meters.
     * @return The particles that found no room.
     */
    long emit(ParticleEmitter emitter, int frameCount, double wanted, ParticleArea area, double width, double height)
    {
        final int made = (int) Math.min(wanted, getFree());
        for (int i = 0; i < made; i++)
        {
            place(area, emitter.getX(), emitter.getY(), width, height);
            spawn(emitter.getDefinition(), frameCount, emitter.getVelocityX(), emitter.getVelocityY());
        }
        return (long) (wanted - made);
    }

    /**
     * Adds the next particle, which was given its place.
     *
     * @param definition The definition of the particles.
     * @param frameCount The number of frames of the definition.
     * @param velocityX The horizontal velocity added to the one drawn, in meters per second.
     * @param velocityY The vertical velocity added to the one drawn, in meters per second.
     */
    void spawn(ParticleDefinition definition, int frameCount, double velocityX, double velocityY)
    {
        final int i = count;
        final double angle = definition.getDirection() + definition.getSpread() * (random.nextDouble() - HALF);
        final double speed = definition.getSpeed().draw(random);
        ages[i] = 0.0;
        bounces[i] = 0;
        ways[i] = Double.POSITIVE_INFINITY;
        lives[i] = definition.getLife().draw(random);
        final ParticleRange sizes = definition.getSizeStart();
        sizeStarts[i] = sizes.draw(random);
        sizeParts[i] = partOf(sizes, sizeStarts[i]);
        velocityXs[i] = velocityX + Angles.cos(angle) * speed + sizeParts[i] * sizeVelocityX;
        velocityYs[i] = velocityY + Angles.sin(angle) * speed + sizeParts[i] * sizeVelocityY;
        sizeEnds[i] = definition.getSizeEnd().draw(random);
        rotations[i] = definition.getRotation().draw(random);
        previousRotations[i] = rotations[i];
        spins[i] = definition.getSpin().draw(random);
        if (definition.getFrames() == ParticleFrames.RANDOM && frameCount > 1)
        {
            frames[i] = random.nextInt(frameCount);
        }
        else
        {
            frames[i] = 0;
        }
        // Drawn last, and for two heights only: a ground of one height leaves the numbers of the others as they are.
        depths[i] = hasDepth() ? random.nextDouble() : 0.0;
        count++;
    }

    /**
     * Advances every particle by a step: removes those whose age reaches their life, moves the others, and makes those
     * that reach the ground or the floor bounce, land or cross it.
     *
     * @param seconds The seconds of the step.
     * @param definition The definition of the particles.
     * @param windX The horizontal velocity of the air, in meters per second.
     * @param windY The vertical velocity of the air, in meters per second.
     */
    void update(double seconds, ParticleDefinition definition, double windX, double windY)
    {
        final double drag = definition.getDrag();
        final double slow = 1.0 / (1.0 + drag * seconds);
        final double gainX = (definition.getGravityX() + drag * windX) * seconds;
        final double gainY = (definition.getGravityY() + drag * windY) * seconds;
        final double partX = drag * sizeVelocityX * seconds;
        final double partY = drag * sizeVelocityY * seconds;
        landings = 0;
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            final double age = ages[i] + seconds;
            if (age < lives[i])
            {
                if (kept != i)
                {
                    move(i, kept);
                }
                ages[kept] = age;
                accelerate(kept, gainX + sizeParts[kept] * partX, gainY + sizeParts[kept] * partY, slow);
                if (advance(kept, seconds, definition, groundOf(kept)))
                {
                    kept++;
                }
            }
        }
        count = kept;
    }

    /**
     * Removes the particles outside a rectangle, its edges inside.
     *
     * @param left The left edge, in meters.
     * @param bottom The bottom edge, in meters.
     * @param right The right edge, in meters.
     * @param top The top edge, in meters.
     */
    void keepInside(double left, double bottom, double right, double top)
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            final boolean inWidth = xs[i] >= left && xs[i] <= right;
            if (inWidth && ys[i] >= bottom && ys[i] <= top)
            {
                if (kept != i)
                {
                    move(i, kept);
                }
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Removes the newest particles inside a rectangle carried by the velocity of their size, its edges outside.
     *
     * @param first The index of the first particle that may be removed, at least {@code 0}.
     * @param left The left edge, in meters.
     * @param bottom The bottom edge, in meters.
     * @param right The right edge, in meters.
     * @param top The top edge, in meters.
     * @param seconds The seconds the rectangle is carried for.
     */
    void keepOutside(int first, double left, double bottom, double right, double top, double seconds)
    {
        int kept = Math.min(first, count);
        for (int i = kept; i < count; i++)
        {
            final double x = xs[i] - sizeParts[i] * sizeVelocityX * seconds;
            final double y = ys[i] - sizeParts[i] * sizeVelocityY * seconds;
            final boolean inWidth = x > left && x < right;
            if (!(inWidth && y > bottom && y < top))
            {
                if (kept != i)
                {
                    move(i, kept);
                }
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Tells whether the ground has a depth: a height by particle, between two.
     *
     * @return {@code false} for a ground of one height and for no ground.
     */
    boolean hasDepth()
    {
        return groundHigh > groundLow;
    }

    /**
     * Removes the particles in flight that are under the ground they are to land on.
     */
    void keepAboveGround()
    {
        int kept = 0;
        for (int i = 0; i < count; i++)
        {
            if (bounces[i] == LANDED || ys[i] >= groundOf(i))
            {
                if (kept != i)
                {
                    move(i, kept);
                }
                kept++;
            }
        }
        count = kept;
    }

    /**
     * Returns the height of the ground of a particle.
     *
     * @param i The index of the particle.
     * @return The height, in meters; {@link ParticleEmitter#NO_GROUND} for none.
     */
    private double groundOf(int i)
    {
        return hasDepth() ? groundLow + (groundHigh - groundLow) * depths[i] : groundLow;
    }

    /**
     * Moves a particle to a lower index, over a removed one.
     *
     * @param from The index of the particle.
     * @param to Its new index.
     */
    private void move(int from, int to)
    {
        xs[to] = xs[from];
        ys[to] = ys[from];
        previousXs[to] = previousXs[from];
        previousYs[to] = previousYs[from];
        previousRotations[to] = previousRotations[from];
        ages[to] = ages[from];
        velocityXs[to] = velocityXs[from];
        velocityYs[to] = velocityYs[from];
        lives[to] = lives[from];
        sizeStarts[to] = sizeStarts[from];
        sizeParts[to] = sizeParts[from];
        sizeEnds[to] = sizeEnds[from];
        rotations[to] = rotations[from];
        spins[to] = spins[from];
        frames[to] = frames[from];
        bounces[to] = bounces[from];
        depths[to] = depths[from];
        ways[to] = ways[from];
    }

    /**
     * Accelerates a particle that did not land.
     *
     * @param i The index of the particle.
     * @param gainX The horizontal velocity the gravity and the air give it in the step, in meters per second.
     * @param gainY The vertical velocity the gravity and the air give it in the step, in meters per second.
     * @param slow The factor of the drag: {@code 1 / (1 + drag * seconds)}.
     */
    private void accelerate(int i, double gainX, double gainY, double slow)
    {
        if (bounces[i] != LANDED)
        {
            velocityXs[i] = (velocityXs[i] + gainX) * slow;
            velocityYs[i] = (velocityYs[i] + gainY) * slow;
        }
    }

    /**
     * Moves a particle by its velocity and turns it by its spin, up to the ground or the floor that stops it, keeping
     * where it was. A particle that landed stays.
     *
     * @param i The index of the particle.
     * @param seconds The seconds of the step.
     * @param definition The definition of the particles.
     * @param ground The height of the ground of the particle, in meters.
     * @return {@code true} if the particle lives on, {@code false} if it died on the ground or on the floor.
     */
    private boolean advance(int i, double seconds, ParticleDefinition definition, double ground)
    {
        previousXs[i] = xs[i];
        previousYs[i] = ys[i];
        previousRotations[i] = rotations[i];
        boolean alive = true;
        if (bounces[i] != LANDED)
        {
            alive = travel(i, seconds, definition, ground);
        }
        return alive;
    }

    /**
     * Moves a particle in flight up to the first of the floor and the ground, or through the floor.
     *
     * @param i The index of the particle, in flight.
     * @param seconds The seconds of the step.
     * @param definition The definition of the particles.
     * @param ground The height of the ground of the particle, in meters.
     * @return {@code true} if the particle lives on, {@code false} if it died on the ground or on the floor.
     */
    private boolean travel(int i, double seconds, ParticleDefinition definition, double ground)
    {
        final double move = velocityXs[i] * seconds;
        final double rise = velocityYs[i] * seconds;
        double x = xs[i] + move;
        double met = meetFloor(i, x, rise);
        if (met <= ParticleEmitter.NO_GROUND && Math.abs(move) > 0.0)
        {
            x = xs[i];
            met = meetRisenFloor(i, move, rise);
        }
        final boolean alive;
        if (met > ground && floorGap == null)
        {
            xs[i] = x;
            ys[i] = met;
            rotations[i] += spins[i] * seconds;
            alive = meetGround(i, definition, isShown(i));
        }
        else if (met > ground)
        {
            final double passed = seconds * ((met - ys[i]) / rise);
            cross(i, definition, x, met, passed);
            alive = fly(i, seconds, passed, definition, ground);
        }
        else
        {
            alive = fly(i, seconds, 0.0, definition, ground);
        }
        return alive;
    }

    /**
     * Returns the floor a particle meets at a column when it goes down in a step.
     *
     * @param i The index of the particle, in flight.
     * @param x The column, in meters.
     * @param rise The vertical move of the step, in meters, Y up.
     * @return The height, in meters; {@link ParticleEmitter#NO_GROUND} if it meets none.
     */
    private double meetFloor(int i, double x, double rise)
    {
        double met = ParticleEmitter.NO_GROUND;
        if (floor != null && rise < 0.0)
        {
            final double from = ys[i];
            final double height = floor.cross(x, from, from + rise);
            // One that ended a step on a floor it crosses does not cross it again; one that bounced there meets it.
            final boolean under = height < from || floorGap == null && Double.compare(height, from) == 0;
            if (under && height >= from + rise)
            {
                met = height;
            }
        }
        return met;
    }

    /**
     * Returns the floor a particle meets at the column it leaves, when the floor rises over it in the step: without
     * that, a slope that rises in its way passes over it. A floor that goes down, or ends, stays under the particle.
     *
     * @param i The index of the particle, in flight.
     * @param move The horizontal move of the step, in meters.
     * @param rise The vertical move of the step, in meters, Y up.
     * @return The height at the column it leaves, in meters; {@link ParticleEmitter#NO_GROUND} if it meets none.
     */
    private double meetRisenFloor(int i, double move, double rise)
    {
        double met = meetFloor(i, xs[i], rise);
        if (met > ParticleEmitter.NO_GROUND)
        {
            final double from = ys[i];
            final double most = from + Math.abs(move);
            final double height = floor.cross(xs[i] + move, most, from);
            if (!(height >= from && height <= most))
            {
                met = ParticleEmitter.NO_GROUND;
            }
        }
        return met;
    }

    /**
     * Hides a particle that crosses the floor, and tells its landing if it was shown.
     *
     * @param i The index of the particle.
     * @param definition The definition of the particles.
     * @param x The horizontal position where it crosses the floor, in meters.
     * @param y The height of the floor there, in meters.
     * @param passed The seconds of the step before it crosses the floor.
     */
    private void cross(int i, ParticleDefinition definition, double x, double y, double passed)
    {
        if (isShown(i))
        {
            addLanding(i, definition, x, y);
        }
        ways[i] = Math.min(ways[i] + speedOf(i) * passed, -floorGap.draw(random));
    }

    /**
     * Returns the speed of a particle along its path, needed for its way alone.
     *
     * @param i The index of the particle.
     * @return The speed, in meters per second; {@code 0} for a particle never hidden, whose way stays infinite.
     */
    private double speedOf(int i)
    {
        final double speed;
        if (ways[i] < Double.POSITIVE_INFINITY)
        {
            speed = Math.sqrt(velocityXs[i] * velocityXs[i] + velocityYs[i] * velocityYs[i]);
        }
        else
        {
            speed = 0.0;
        }
        return speed;
    }

    /**
     * Moves a particle up to the ground if it reaches it, and counts its way if it was ever hidden.
     *
     * @param i The index of the particle, in flight.
     * @param seconds The seconds of the step.
     * @param passed The seconds of the step before the particle crossed the floor, {@code 0} if it did not.
     * @param definition The definition of the particles.
     * @param ground The height of the ground of the particle, in meters.
     * @return {@code true} if the particle lives on, {@code false} if it died on the ground.
     */
    private boolean fly(int i, double seconds, double passed, ParticleDefinition definition, double ground)
    {
        // Read before a bounce changes it.
        final double speed = speedOf(i);
        final double rise = velocityYs[i] * seconds;
        double moved = seconds;
        boolean alive = true;
        if (rise < 0.0 && ys[i] + rise <= ground)
        {
            // A particle already under the ground is put on it at once.
            moved = seconds * Math.clamp((ground - ys[i]) / rise, 0.0, 1.0);
            xs[i] += velocityXs[i] * moved;
            ys[i] = ground;
            rotations[i] += spins[i] * moved;
            // One that crossed the floor in this step was told there.
            alive = meetGround(i, definition, passed <= 0.0 && isShown(i));
        }
        else
        {
            xs[i] += velocityXs[i] * seconds;
            ys[i] += rise;
            rotations[i] += spins[i] * seconds;
        }
        ways[i] += speed * Math.max(0.0, moved - passed);
        return alive;
    }

    /**
     * Makes a particle that reached the ground bounce, or land once its bounces are used.
     *
     * @param i The index of the particle.
     * @param definition The definition of the particles.
     * @param told {@code true} to tell its landing, {@code false} for a particle that was hidden.
     * @return {@code true} if the particle lives on, {@code false} if it dies.
     */
    private boolean meetGround(int i, ParticleDefinition definition, boolean told)
    {
        final boolean bounced = bounces[i] < definition.getBounces();
        if (bounced)
        {
            final double kept = 1.0 - definition.getFriction();
            bounces[i]++;
            velocityXs[i] *= kept;
            velocityYs[i] *= -definition.getRestitution();
            spins[i] *= kept;
        }
        else
        {
            bounces[i] = LANDED;
            if (told)
            {
                addLanding(i, definition, xs[i], ys[i]);
            }
        }
        return bounced || definition.getContact() == ParticleContact.STAY;
    }

    /**
     * Adds a landing of the update; a particle has one at most, so that there is room for all.
     *
     * @param i The index of the particle, for its size.
     * @param definition The definition of the particles.
     * @param x The horizontal position, in meters.
     * @param y The height, in meters.
     */
    private void addLanding(int i, ParticleDefinition definition, double x, double y)
    {
        final int place = landings * LANDING;
        landingPlaces[place] = x;
        landingPlaces[place + 1] = y;
        landingPlaces[place + 2] = sizeOf(i, definition.getEasing().apply(ages[i] / lives[i]));
        landings++;
    }
}
