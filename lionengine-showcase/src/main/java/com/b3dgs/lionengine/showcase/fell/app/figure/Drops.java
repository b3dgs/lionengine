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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The blood in the air, in a pool: a new drop takes the place of the oldest one when none is free.
 *
 * <p>
 * It is not a {@code ParticleEmitter} as the rest of what a blow throws: a drop turns along its speed and draws out
 * into a streak when it is fast, and the blood of a stump leaves along the limb while the body falls, where a particle
 * keeps the turn and the picture it was born with, and leaves in the direction of its file.
 * </p>
 */
final class Drops
{
    /** Drops at once. */
    private static final int CAPACITY = 256;
    /** Farthest ground a drop falls on, in meters from that of the soldiers. */
    private static final double FAR = 0.07;
    /** Nearest ground. */
    private static final double NEAR = -0.16;
    /** Sizes of the drops. */
    private static final int SIZES = 3;
    /** Cell of the first clot; there is one clot among as many drops. */
    private static final int CLOT = 6;
    /** Share of the drops that leave a spot. */
    private static final double MARKS = 0.7;
    /** Slowest drop, a share of the mean speed. */
    private static final double WEAK = 0.3;
    /** Fastest drop, a share of the mean speed. */
    private static final double STRONG = 1.3;
    /** Fastest speed of a drop away from the others, in meters per second. */
    private static final double SPREAD = 1.4;

    /** Files. */
    private final Art art;
    /** Numbers. */
    private final RandomSource random;
    /** What the drops leave. */
    private final Stains stains;
    /** Drops. */
    private final Drop[] drops = new Drop[CAPACITY];
    /** Next one to write. */
    private int next;

    /**
     * Creates the drops.
     *
     * @param art The files.
     * @param random The numbers.
     * @param stains What the drops leave on the ground.
     */
    Drops(Art art, RandomSource random, Stains stains)
    {
        this.art = art;
        this.random = random;
        this.stains = stains;
        for (int i = 0; i < CAPACITY; i++)
        {
            drops[i] = new Drop();
        }
    }

    /**
     * Removes every drop.
     */
    void clear()
    {
        for (final Drop drop : drops)
        {
            drop.stop();
        }
    }

    /**
     * Throws drops.
     *
     * @param count The number of drops.
     * @param x The place along the ground, in meters.
     * @param height The height.
     * @param around How far from this place a drop can start, in meters.
     * @param speedX The mean speed along the ground, in meters per second.
     * @param speedY The mean speed up.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    void bleed(int count, double x, double height, double around, double speedX, double speedY)
    {
        for (int i = 0; i < count; i++)
        {
            final Drop drop = drops[next];
            next = (next + 1) % CAPACITY;
            final boolean clot = i % CLOT == CLOT - 1;
            final int frame = clot ? CLOT + random.nextInt(2) : random.nextInt(SIZES);
            final double force = random.nextDouble(WEAK, STRONG);
            final double away = 2.0 * random.nextDouble() - 1.0;
            final double up = 2.0 * random.nextDouble() - 1.0;
            drop.start(frame, x + away * around, height + up * around, random.nextDouble(NEAR, FAR));
            drop.launch(speedX * force + away * SPREAD, speedY * force + up * SPREAD);
        }
    }

    /**
     * Advances the drops.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        for (final Drop drop : drops)
        {
            if (drop.isFlying() && drop.update(step) && random.nextDouble() < MARKS)
            {
                stains.spot(drop.getX(), drop.getGround(), drop.isClot());
            }
        }
    }

    /**
     * Draws the drops.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, int layer)
    {
        final SpriteSheet sheet = art.getSheet(Art.BLOOD);
        for (int i = 0; i < CAPACITY; i++)
        {
            final Drop drop = drops[(next + i) % CAPACITY];
            if (drop.isFlying())
            {
                drop.render(commands, view, sheet, alpha, layer);
            }
        }
    }

    /**
     * Returns the number of drops in the air.
     *
     * @return The number.
     */
    int getCount()
    {
        int count = 0;
        for (final Drop drop : drops)
        {
            count += drop.isFlying() ? 1 : 0;
        }
        return count;
    }
}
