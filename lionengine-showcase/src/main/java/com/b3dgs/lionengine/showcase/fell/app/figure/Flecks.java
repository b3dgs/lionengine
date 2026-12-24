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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.fell.Side;

/**
 * The small pictures that fly over a fight, in a pool: a new one takes the place of the oldest one when none is free.
 *
 * <p>
 * They are not particles of a {@code ParticleEmitter}: they take the light of the hour, and they fall on a ground they
 * mark, which an emitter does not know.
 * </p>
 */
final class Flecks
{
    /** Pictures at once. */
    private static final int CAPACITY = 320;
    /** Farthest and nearest ground a drop falls on, in meters from that of the soldiers. */
    private static final double FAR = 0.07;
    /** Nearest ground. */
    private static final double NEAR = -0.16;
    /** Sizes of the drops. */
    private static final int DROPS = 3;
    /** Cell of the first clot. */
    private static final int CLOT = 6;
    /** Share of the drops that leave a spot. */
    private static final double MARKS = 0.7;
    /** Slowest drop, a share of the mean speed. */
    private static final double WEAK = 0.3;
    /** Fastest drop, a share of the mean speed. */
    private static final double STRONG = 1.3;
    /** Fastest speed of a drop away from the others, in meters per second. */
    private static final double SPREAD = 1.4;
    /** Half the height the splinters of a shield leave from, in meters. */
    private static final double SHIELD = 0.25;
    /** Fastest rise of a splinter, in meters per second. */
    private static final double SPRING = 3.6;
    /** Fastest rise of the dust, in meters per second. */
    private static final double LIFT = 0.2;
    /** Smallest puff, a share of the size asked for. */
    private static final double SMALL = 0.65;
    /** Splinters of wood in their sheet. */
    private static final int WOOD = 4;
    /** Fastest turn of a splinter, in degrees per second. */
    private static final double SPIN = 900.0;
    /** A turn, in degrees. */
    private static final double TURN = 360.0;

    /** Files. */
    private final Art art;
    /** Numbers. */
    private final RandomSource random;
    /** What the drops leave. */
    private final Stains stains;
    /** Pictures. */
    private final Fleck[] flecks = new Fleck[CAPACITY];
    /** Next one to write. */
    private int next;

    /**
     * Creates the pictures.
     *
     * @param art The files.
     * @param random The numbers.
     * @param stains What the drops leave on the ground.
     */
    Flecks(Art art, RandomSource random, Stains stains)
    {
        this.art = art;
        this.random = random;
        this.stains = stains;
        for (int i = 0; i < CAPACITY; i++)
        {
            flecks[i] = new Fleck();
        }
    }

    /**
     * Removes every picture.
     */
    void clear()
    {
        for (final Fleck fleck : flecks)
        {
            fleck.start(FleckKind.BURST, null, null, 0);
            fleck.update(FleckKind.BURST.getLife());
        }
    }

    /**
     * Takes a picture of the pool.
     *
     * @param kind What it is.
     * @param key The sheet.
     * @param side The army whose colors it wears.
     * @param frame The cell.
     * @return The picture, started.
     */
    private Fleck take(FleckKind kind, ResourceKey key, Side side, int frame)
    {
        final Fleck fleck = flecks[next];
        next = (next + 1) % CAPACITY;
        fleck.start(kind, art.getSheet(key), art.getImage(key, side), frame);
        return fleck;
    }

    /**
     * Throws drops of blood.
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
            final boolean clot = i % CLOT == CLOT - 1;
            final Fleck fleck = take(clot ? FleckKind.CLOT : FleckKind.DROP,
                                     Art.BLOOD,
                                     Side.LEFT,
                                     clot ? CLOT + random.nextInt(2) : random.nextInt(DROPS));
            final double force = random.nextDouble(WEAK, STRONG);
            final double away = 2.0 * random.nextDouble() - 1.0;
            final double up = 2.0 * random.nextDouble() - 1.0;
            fleck.place(x + away * around, height + up * around, random.nextDouble(NEAR, FAR));
            fleck.launch(speedX * force + away * SPREAD, speedY * force + up * SPREAD);
        }
    }

    /**
     * Throws splinters of a shield.
     *
     * @param count The number of splinters.
     * @param side The army of the shield.
     * @param x The place along the ground, in meters.
     * @param height The height.
     * @param speedX The mean speed along the ground, in meters per second.
     * @param broken {@code true} to throw its rim and its boss too.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    void splinter(int count, Side side, double x, double height, double speedX, boolean broken)
    {
        final int cells = broken ? art.getSheet(Art.SPLINTERS).getCellCount() : WOOD;
        for (int i = 0; i < count; i++)
        {
            final Fleck fleck = take(FleckKind.SPLINTER, Art.SPLINTERS, side, i % cells);
            fleck.place(x, height + random.nextDouble(-SHIELD, SHIELD), random.nextDouble(NEAR, FAR));
            fleck.launch(speedX * random.nextDouble(-WEAK, STRONG) + random.nextDouble(-1.0, 1.0),
                         random.nextDouble(1.0, SPRING));
            fleck.turn(random.nextDouble(0.0, TURN), random.nextDouble(-SPIN, SPIN));
        }
    }

    /**
     * Raises dust.
     *
     * @param count The number of puffs.
     * @param x The place along the ground, in meters.
     * @param width The width they rise over, in meters.
     * @param speed The speed they part at, in meters per second.
     * @param size Their scale.
     */
    void dust(int count, double x, double width, double speed, double size)
    {
        for (int i = 0; i < count; i++)
        {
            final double away = count == 1 ? 0.0 : 2.0 * i / (count - 1) - 1.0;
            final Fleck fleck = take(FleckKind.PUFF, Art.PUFFS, Side.LEFT, 0);
            fleck.place(x + away * width / 2.0, random.nextDouble(NEAR, 0.0) / 2.0, 0.0);
            fleck.launch(away * speed, random.nextDouble(0.0, LIFT));
            fleck.setSize(size * random.nextDouble(SMALL, 1.0));
        }
    }

    /**
     * Splashes blood on the ground.
     *
     * @param x The place along the ground, in meters.
     * @param size The scale.
     */
    void splash(double x, double size)
    {
        final Fleck fleck = take(FleckKind.SPLASH, Art.SPLASHES, Side.LEFT, 0);
        fleck.place(x, random.nextDouble(NEAR, 0.0) / 2.0, 0.0);
        fleck.setSize(size);
    }

    /**
     * Shows the flash of two weapons that meet.
     *
     * @param x The place along the ground, in meters.
     * @param height The height.
     * @param size The scale.
     */
    void flash(double x, double height, double size)
    {
        final Fleck fleck = take(FleckKind.BURST, Art.BURSTS, Side.LEFT, 0);
        fleck.place(x, height, 0.0);
        fleck.turn(random.nextDouble(0.0, TURN), 0.0);
        fleck.setSize(size);
    }

    /**
     * Advances the pictures.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        for (final Fleck fleck : flecks)
        {
            if (!fleck.isOver() && fleck.update(step) && random.nextDouble() < MARKS)
            {
                stains.spot(fleck.getX(), fleck.getGround(), fleck.getKind() == FleckKind.CLOT);
            }
        }
    }

    /**
     * Draws the pictures, the light ones on the next layer.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, int layer)
    {
        for (int i = 0; i < CAPACITY; i++)
        {
            final Fleck fleck = flecks[(next + i) % CAPACITY];
            if (!fleck.isOver())
            {
                fleck.render(commands, view, alpha, fleck.getKind().isLight() ? layer + 1 : layer);
            }
        }
    }

    /**
     * Counts the pictures of a kind.
     *
     * @param kind The kind.
     * @return The number of pictures that are not over.
     */
    int getCount(FleckKind kind)
    {
        int count = 0;
        for (final Fleck fleck : flecks)
        {
            count += fleck.getKind() == kind && !fleck.isOver() ? 1 : 0;
        }
        return count;
    }
}
