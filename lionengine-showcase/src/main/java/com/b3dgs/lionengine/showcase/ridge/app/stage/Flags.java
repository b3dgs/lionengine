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
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The flags of the carts, in the color of their crew: they stream where the wind blows, stiff and fast in a strong
 * wind, hanging in a still air, so that the wind is read where the shot starts (ADR-0599).
 *
 * <p>
 * A flag is one {@link Mesh} of two strips along its length, a dark one and a lighter one over it that leaves an
 * outline of a pixel, each row of vertices moved by the wave that runs along it. Every flag of a crew shows the same
 * wave, the carts being shifted from one another.
 * </p>
 */
final class Flags
{
    /** Pieces of a flag along its length. */
    static final int PIECES = 7;

    /** Length of a flag, in pixels. */
    private static final double LENGTH = 17.0;
    /** Half the height of a flag at its pole, in pixels. */
    private static final double HALF_HEIGHT = 3.5;
    /** Part of its height a flag loses at its end. */
    private static final double TAPER = 0.8;
    /** Width of the outline, in pixels. */
    private static final double OUTLINE = 1.0;
    /** Angle a flag hangs at in a still air, in degrees under the horizontal. */
    private static final double HANGING = 78.0;
    /** Reach of the wave at the end of a flag, in pixels, in a still air. */
    private static final double REACH = 0.8;
    /** Reach a strong wind adds. */
    private static final double REACH_GAIN = 2.2;
    /** Waves along a flag. */
    private static final double RIPPLES = 1.1;
    /** Waves that run along a flag in a second, in a still air. */
    private static final double RATE = 0.5;
    /** Waves a strong wind adds. */
    private static final double RATE_GAIN = 2.6;
    /** Shift of the wave from one cart to the next, in waves. */
    private static final double SHIFT = 0.37;
    /** Change of the wind seen by the flags in a second, as a part of the strongest one. */
    private static final double TURNING = 1.6;
    /** Degrees of a turn. */
    private static final double TURN = 360.0;
    /** Place of the hoist from the foot of the cart, along it toward its back, in meters. */
    private static final double HOIST_BACK = 14.0 / Lens.PIXELS;
    /** Height of the hoist over the foot of the cart, in meters. */
    private static final double HOIST_HEIGHT = 27.5 / Lens.PIXELS;
    /** Color of the outline. */
    private static final int DARK = 0xFF2E1A28;
    /** Colors of the lit side of the waves, by crew. */
    private static final int[] LIGHT =
    {
        0xFFEC623E, 0xFF8E94F6
    };
    /** Colors of the other side of the waves, by crew. */
    private static final int[] SHADE =
    {
        0xFFC42E2A, 0xFF5C56D6
    };
    /** Vertices of a strip. */
    private static final int STRIP = 2 * (PIECES + 1);

    /** The white image the flags are filled with. */
    private final Image white;
    /** The flags of the carts, one each: the renderer reads a mesh at the end of the frame. */
    private final Mesh[] meshes = new Mesh[Tuning.CARTS];
    /** The wind the flags show, from {@code -1} to {@code 1}, positive to the right. */
    private double wind;
    /** Waves that ran since the start. */
    private double waves;

    /**
     * Creates the flags.
     *
     * @param white The white image.
     */
    Flags(Image white)
    {
        super();

        this.white = white;
        for (int i = 0; i < meshes.length; i++)
        {
            meshes[i] = createFlag(white);
        }
    }

    /**
     * Creates a flag, its vertices to place.
     *
     * @param white The white image.
     * @return The flag.
     */
    private static Mesh createFlag(Image white)
    {
        final Mesh flag = new Mesh(2 * STRIP, 2 * 2 * PIECES);
        for (int vertex = 0; vertex < 2 * STRIP; vertex++)
        {
            flag.addVertex(0.0, 0.0, white.getWidth() / 2.0, white.getHeight() / 2.0);
            flag.setColor(vertex, DARK);
        }
        for (int strip = 0; strip < 2 * STRIP; strip += STRIP)
        {
            for (int top = strip; top < strip + 2 * PIECES; top += 2)
            {
                flag.addTriangle(top, top + 1, top + 1 + 2);
                flag.addTriangle(top, top + 1 + 2, top + 2);
            }
        }
        return flag;
    }

    /**
     * Follows the wind.
     *
     * @param level The wind of the match, up to {@link Tuning#WIND_MOST} on each side, positive to the right.
     * @param stepSeconds The step, in seconds.
     */
    void update(int level, double stepSeconds)
    {
        wind = Values.approach(wind, (double) level / Tuning.WIND_MOST, TURNING * stepSeconds);
        waves += (RATE + RATE_GAIN * Math.abs(wind)) * stepSeconds;
    }

    /**
     * Draws the flag of a cart.
     *
     * @param commands The render commands, in the viewport of the world.
     * @param lens Where the world is seen.
     * @param index The index of the cart.
     * @param crew The crew of the cart.
     * @param x The horizontal place of the cart, in meters.
     * @param foot The vertical place of its foot, in meters.
     * @param lean The lean of the cart, in degrees counter-clockwise.
     * @param left {@code true} for a cart that faces left.
     */
    void render(CommandBuffer commands,
                Lens lens,
                int index,
                int crew,
                double x,
                double foot,
                double lean,
                boolean left)
    {
        final double back = left ? HOIST_BACK : -HOIST_BACK;
        final double hoistX = x + back * Angles.cos(lean) - HOIST_HEIGHT * Angles.sin(lean);
        final double hoistY = foot + back * Angles.sin(lean) + HOIST_HEIGHT * Angles.cos(lean);
        final Mesh flag = meshes[index];
        wave(flag, waves + index * SHIFT, crew);
        white.draw(commands)
             .mesh(flag, WrapMode.CLAMP)
             .position((float) lens.toMapX(hoistX), (float) lens.toMapY(hoistY))
             .layer(StageLayers.CARTS);
    }

    /**
     * Gives a flag its shape and its colors.
     *
     * @param flag The flag.
     * @param phase The waves that ran along it.
     * @param crew The crew.
     */
    private void wave(Mesh flag, double phase, int crew)
    {
        final double strength = Math.abs(wind);
        final double hang = HANGING * (1.0 - strength) * (1.0 - strength);
        final double side = wind < 0.0 ? -1.0 : 1.0;
        final double alongX = side * Angles.cos(hang);
        final double alongY = Angles.sin(hang);
        final double reach = REACH + REACH_GAIN * strength;
        for (int piece = 0; piece <= PIECES; piece++)
        {
            final double part = (double) piece / PIECES;
            final double turn = (part * RIPPLES - phase) * TURN;
            final double shift = Angles.sin(turn) * reach * part;
            final double half = HALF_HEIGHT * (1.0 - TAPER * part);
            final double length = LENGTH * part;
            // The end of the outline goes past the end of the color
            final double outer = piece == PIECES ? length + OUTLINE : length;
            put(flag, 2 * piece, alongX * outer, alongY * outer + shift, half + OUTLINE, alongX, alongY);
            final int inner = STRIP + 2 * piece;
            put(flag, inner, alongX * length, alongY * length + shift, half, alongX, alongY);
            final int color = Angles.cos(turn) > 0.0 ? LIGHT[crew] : SHADE[crew];
            flag.setColor(inner, color);
            flag.setColor(inner + 1, color);
        }
    }

    /**
     * Places the two vertices of a row, on each side of the middle of the flag.
     *
     * @param flag The flag.
     * @param vertex The first vertex.
     * @param x The middle of the row, in pixels to the right of the hoist.
     * @param y The middle of the row, in pixels under the hoist.
     * @param half Half the height of the flag there, in pixels.
     * @param alongX The direction of the flag, to the right.
     * @param alongY The direction of the flag, down.
     */
    private static void put(Mesh flag, int vertex, double x, double y, double half, double alongX, double alongY)
    {
        flag.setPosition(vertex, x + alongY * half, y - alongX * half);
        flag.setPosition(vertex + 1, x - alongY * half, y + alongX * half);
    }

    /**
     * Returns the wind the flags show, for the tests.
     *
     * @return The wind, from {@code -1} to {@code 1}, positive to the right.
     */
    double getWind()
    {
        return wind;
    }
}
