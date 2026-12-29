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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.Values;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The carts: the wheels turn as they roll, the box leans with the ground under its wheels, the barrel turns about its
 * axle, the gunner is thrown back by its shot, hurt by a blast and cheers at the end; a lost cart is a wreck.
 */
final class CartsView
{
    /** Frame of a gunner thrown back by its shot; the frames before it turn the wheels. */
    static final int RECOIL = 4;
    /** Frame of a gunner hurt. */
    static final int HURT = RECOIL + 1;
    /** Frame of a wreck. */
    static final int WRECK = HURT + 1;
    /** Frame of a gunner who cheers. */
    static final int CHEER = WRECK + 1;

    /** Distance rolled for each frame of the wheels, in meters. */
    private static final double SPOKE = 0.12;
    /** Time a gunner is thrown back, in seconds. */
    private static final double RECOIL_TIME = 0.3;
    /** Time a gunner is hurt, in seconds. */
    private static final double HURT_TIME = 0.7;
    /** Distance between the wheels, in meters. */
    private static final double WHEELS = 0.7;
    /** Height over its foot the ground is looked for under a wheel, in meters. */
    private static final double STEP = 0.4;
    /** Largest lean of a cart, in degrees. */
    private static final double LEAN_MOST = 32.0;
    /** Lean gained in a second, in degrees. */
    private static final double LEAN_GAIN = 160.0;
    /** Height of the axle of the barrel over the foot of the cart, in meters. */
    private static final double AXLE = Tuning.CART_HEIGHT / 2.0 + Tuning.PIVOT;
    /** Distance the barrel goes back at a shot, in meters. */
    private static final double KICK = 0.22;
    /** Times a gunner jumps in a second as it cheers. */
    private static final double CHEER_RATE = 2.5;
    /** Angle over which a barrel points to the left, in degrees. */
    private static final double UPRIGHT = Tuning.ANGLE_MOST / 2.0;

    /** The pictures. */
    private final Pictures pictures;
    /** The flags. */
    private final Flags flags;
    /** Distance rolled by each cart, in meters. */
    private final double[] rolled = new double[Tuning.CARTS];
    /** Place of each cart at the last step, in meters. */
    private final double[] places = new double[Tuning.CARTS];
    /** Lean of each cart, in degrees counter-clockwise. */
    private final double[] leans = new double[Tuning.CARTS];
    /** Seconds left thrown back, by cart. */
    private final double[] recoils = new double[Tuning.CARTS];
    /** Seconds left hurt, by cart. */
    private final double[] hurts = new double[Tuning.CARTS];
    /** Time of the stage, in seconds. */
    private double time;

    /**
     * Creates the carts.
     *
     * @param pictures The pictures.
     */
    CartsView(Pictures pictures)
    {
        super();

        this.pictures = pictures;
        flags = new Flags(pictures.getWhite());
    }

    /**
     * Takes the carts of a new match.
     *
     * @param match The match.
     */
    void start(Match match)
    {
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            places[i] = cart.getX(1.0);
            leans[i] = getSlope(match, cart);
            recoils[i] = 0.0;
            hurts[i] = 0.0;
        }
    }

    /**
     * Throws a gunner back.
     *
     * @param cart The index of its cart.
     */
    void startRecoil(int cart)
    {
        recoils[cart] = RECOIL_TIME;
    }

    /**
     * Hurts a gunner.
     *
     * @param cart The index of its cart.
     */
    void startHurt(int cart)
    {
        hurts[cart] = HURT_TIME;
    }

    /**
     * Rolls the wheels and leans the carts.
     *
     * @param match The match.
     * @param stepSeconds The step, in seconds.
     */
    void update(Match match, double stepSeconds)
    {
        time += stepSeconds;
        flags.update(match.getWind(), stepSeconds);
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            final double x = cart.getX(1.0);
            rolled[i] += Math.abs(x - places[i]);
            places[i] = x;
            leans[i] = Values.approach(leans[i], getSlope(match, cart), LEAN_GAIN * stepSeconds);
            recoils[i] = Math.max(0.0, recoils[i] - stepSeconds);
            hurts[i] = Math.max(0.0, hurts[i] - stepSeconds);
        }
    }

    /**
     * Returns the lean the ground gives a cart.
     *
     * @param match The match.
     * @param cart The cart.
     * @return The lean, in degrees counter-clockwise, {@code 0} in the air.
     */
    private static double getSlope(Match match, Cart cart)
    {
        final double slope;
        if (cart.isGrounded())
        {
            final double x = cart.getX(1.0);
            final double y = cart.getY(1.0) - Tuning.CART_HEIGHT / 2.0 + STEP;
            final double rise = match.getFloor(x + WHEELS / 2.0, y) - match.getFloor(x - WHEELS / 2.0, y);
            slope = Math.clamp(Math.toDegrees(Math.atan2(rise, WHEELS)), -LEAN_MOST, LEAN_MOST);
        }
        else
        {
            slope = 0.0;
        }
        return slope;
    }

    /**
     * Draws the carts.
     *
     * @param commands The render commands, in the viewport of the world.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param alpha The part of the step drawn, from {@code 0} to {@code 1}.
     */
    void render(CommandBuffer commands, Lens lens, Match match, double alpha)
    {
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            final int frame = getFrame(match, i);
            final double x = cart.getX(alpha);
            final double foot = cart.getY(alpha) - Tuning.CART_HEIGHT / 2.0;
            final double hop = frame == CHEER ? Math.abs(Math.sin(Math.PI * CHEER_RATE * time + i)) / 4.0 : 0.0;
            if (cart.isAlive())
            {
                flags.render(commands, lens, i, cart.getCrew(), x, foot + hop, leans[i], cart.isFacingLeft());
            }
            final Sprite sprite = pictures.getCart(cart.getCrew());
            sprite.setFrame(frame);
            sprite.setScale(cart.isFacingLeft() ? -1.0 : 1.0, 1.0);
            sprite.setRotation(leans[i]);
            sprite.render(commands, lens.toMapX(x), lens.toMapY(foot + hop));
            if (cart.isAlive())
            {
                renderBarrel(commands, lens, i, cart.getAngle(), x, foot + hop);
            }
        }
    }

    /**
     * Draws the barrel of a cart, turned about its axle.
     *
     * @param commands The render commands.
     * @param lens Where the world is seen.
     * @param index The index of the cart.
     * @param angle The angle of the barrel, in degrees counter-clockwise from the right.
     * @param x The horizontal place of the cart, in meters.
     * @param foot The vertical place of its foot, in meters.
     */
    private void renderBarrel(CommandBuffer commands, Lens lens, int index, double angle, double x, double foot)
    {
        final Sprite barrel = pictures.getBarrel();
        final double kick = KICK * recoils[index] / RECOIL_TIME;
        final double axleX = x - AXLE * Angles.sin(leans[index]) - kick * Angles.cos(angle);
        final double axleY = foot + AXLE * Angles.cos(leans[index]) - kick * Angles.sin(angle);
        // Upside down past the vertical, so that its light stays over it
        barrel.setScale(1.0, angle > UPRIGHT ? -1.0 : 1.0);
        barrel.setRotation(angle);
        barrel.render(commands, lens.toMapX(axleX), lens.toMapY(axleY));
    }

    /**
     * Returns the frame of a cart.
     *
     * @param match The match.
     * @param index The index of the cart.
     * @return The frame.
     */
    int getFrame(Match match, int index)
    {
        final Cart cart = match.getCart(index);
        final int frame;
        if (!cart.isAlive())
        {
            frame = WRECK;
        }
        else if (hurts[index] > 0.0)
        {
            frame = HURT;
        }
        else if (recoils[index] > 0.0)
        {
            frame = RECOIL;
        }
        else if (match.getPhase() == Phase.OVER && cart.getCrew() == match.getWinner())
        {
            frame = CHEER;
        }
        else
        {
            frame = (int) (rolled[index] / SPOKE) % RECOIL;
        }
        return frame;
    }

    /**
     * Returns the flags, for the tests.
     *
     * @return The flags.
     */
    Flags getFlags()
    {
        return flags;
    }

    /**
     * Returns the lean of a cart, for the tests.
     *
     * @param index The index of the cart.
     * @return The lean, in degrees counter-clockwise.
     */
    double getLean(int index)
    {
        return leans[index];
    }
}
