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

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A part that left a body, or a half of a shield: a few pictures that fly together as one rigid body, bounce on the
 * ground and come to rest.
 *
 * <p>
 * Its motion is that of a body of one unit of mass that touches the ground by the lowest of its corners, or by its
 * edge for a head, which rolls. The angles are counter-clockwise, in degrees; the places in meters, Y up.
 * </p>
 */
final class Piece
{
    /** Pictures of a piece at most. */
    private static final int PICTURES = 4;
    /** Corners of a piece at most. */
    private static final int CORNERS = 4;
    /** Acceleration to the ground. */
    private static final double GRAVITY = 15.0;
    /** Degrees in a radian. */
    private static final double DEGREES = 180.0 / Math.PI;
    /** Share of the speed kept by a bounce. */
    private static final double BOUNCE = 0.38;
    /** Speed under which a contact no longer bounces. */
    private static final double SOFT = 0.7;
    /** Friction of the ground. */
    private static final double FRICTION = 0.5;
    /** Share of the speed kept in a second by a part that rolls. */
    private static final double ROLL = 0.12;
    /** Speed of a bounce of full strength. */
    private static final double LOUD = 6.0;
    /** Speed of the softest bounce that is heard. */
    private static final double HEARD = 1.0;
    /** Speed under which a part may rest. */
    private static final double STILL = 0.25;
    /** Turn under which a part may rest, in degrees per second. */
    private static final double STILL_TURN = 115.0;
    /** Difference of height of two corners that lie on the ground. */
    private static final double FLAT = 0.03;
    /** Mean of the squares of the distances of the mass, over that of the corners. */
    private static final double SPREAD = 0.4;
    /** Share of its motion kept in a step by a part that lies on two corners. */
    private static final double LYING = 0.8;
    /** Time without a motion after which a part rests, in seconds. */
    private static final double REST = 0.12;
    /** How far a part can go from the middle of the arena, in meters: out of the frame of a fight at its end. */
    private static final double WALL = 9.0;

    /** Sheets of the pictures. */
    private final SpriteSheet[] sheets = new SpriteSheet[PICTURES];
    /** Images of the pictures. */
    private final Image[] images = new Image[PICTURES];
    /** Cells of the pictures. */
    private final int[] frames = new int[PICTURES];
    /** Places of the pictures from the center, to the right, in meters. */
    private final double[] pictureX = new double[PICTURES];
    /** Places of the pictures from the center, up. */
    private final double[] pictureY = new double[PICTURES];
    /** Angles of the pictures. */
    private final double[] pictureAngle = new double[PICTURES];
    /** Places of the corners from the center, to the right. */
    private final double[] cornerX = new double[CORNERS];
    /** Places of the corners from the center, up. */
    private final double[] cornerY = new double[CORNERS];
    /** Number of pictures. */
    private int pictureCount;
    /** Number of corners, {@code 0} for a part that rolls. */
    private int cornerCount;
    /** Radius of a part that rolls. */
    private double radius;
    /** Square of the distance of the mass from the center. */
    private double inertia;
    /** {@code true} for the pictures of a body that faces left. */
    private boolean mirrored;
    /** {@code true} for a head. */
    private boolean head;
    /** Place of the center along the ground. */
    private double x;
    /** Height of the center. */
    private double y;
    /** Angle. */
    private double angle;
    /** Place before the last step. */
    private double previousX;
    /** Height before the last step. */
    private double previousY;
    /** Angle before the last step. */
    private double previousAngle;
    /** Speed along the ground, in meters per second. */
    private double speedX;
    /** Speed up. */
    private double speedY;
    /** Turn, in degrees per second. */
    private double turn;
    /** Time without a motion. */
    private double stillTime;
    /** Opacity. */
    private double opacity;

    /**
     * Creates a piece that shows nothing.
     */
    Piece()
    {
        super();
    }

    /**
     * Starts another piece.
     *
     * @param centerX The place of its center along the ground, in meters.
     * @param centerY The height of its center.
     * @param facesLeft {@code true} for the pictures of a body that faces left.
     */
    void start(double centerX, double centerY, boolean facesLeft)
    {
        pictureCount = 0;
        cornerCount = 0;
        radius = 0.0;
        inertia = 0.0;
        mirrored = facesLeft;
        head = false;
        x = centerX;
        y = centerY;
        angle = 0.0;
        keep();
        stillTime = 0.0;
        opacity = 1.0;
    }

    /**
     * Keeps the place, before a step.
     */
    private void keep()
    {
        previousX = x;
        previousY = y;
        previousAngle = angle;
    }

    /**
     * Adds a picture.
     *
     * @param sheet The sheet.
     * @param frame The cell.
     * @param image The image.
     * @param placeX The place of its pivot along the ground, in meters.
     * @param placeY The height of its pivot.
     * @param turned Its angle.
     */
    void add(SpriteSheet sheet, int frame, Image image, double placeX, double placeY, double turned)
    {
        sheets[pictureCount] = sheet;
        frames[pictureCount] = frame;
        images[pictureCount] = image;
        pictureX[pictureCount] = placeX - x;
        pictureY[pictureCount] = placeY - y;
        pictureAngle[pictureCount] = turned;
        pictureCount++;
    }

    /**
     * Adds a corner the piece can lie on.
     *
     * @param placeX Its place along the ground, in meters.
     * @param placeY Its height.
     */
    void addCorner(double placeX, double placeY)
    {
        cornerX[cornerCount] = placeX - x;
        cornerY[cornerCount] = placeY - y;
        final double reach = cornerX[cornerCount] * cornerX[cornerCount] + cornerY[cornerCount] * cornerY[cornerCount];
        inertia = (inertia * cornerCount + reach * SPREAD) / (cornerCount + 1);
        cornerCount++;
    }

    /**
     * Makes a round piece, which rolls.
     *
     * @param newRadius The radius, in meters.
     */
    void setRound(double newRadius)
    {
        radius = newRadius;
        inertia = newRadius * newRadius / 2.0;
        head = true;
    }

    /**
     * Throws the piece.
     *
     * @param newSpeedX The speed along the ground, in meters per second.
     * @param newSpeedY The speed up.
     * @param newTurn The turn, in degrees per second.
     */
    void launch(double newSpeedX, double newSpeedY, double newTurn)
    {
        speedX = newSpeedX;
        speedY = newSpeedY;
        turn = newTurn;
        stillTime = 0.0;
    }

    /**
     * Advances the piece.
     *
     * @param step The step, in seconds.
     * @param bounces The bounces of the step.
     */
    void update(double step, Bounces bounces)
    {
        keep();
        if (!isResting())
        {
            speedY -= GRAVITY * step;
            x += speedX * step;
            y += speedY * step;
            angle += turn * step;
            if (Math.abs(x) > WALL)
            {
                x = Math.copySign(WALL, x);
                speedX = -speedX * BOUNCE;
            }
            if (cornerCount == 0)
            {
                touch(0.0, -radius, step, bounces);
            }
            else
            {
                touchCorner(step, bounces);
            }
        }
    }

    /**
     * Touches the ground by the lowest corner.
     *
     * @param step The step, in seconds.
     * @param bounces The bounces of the step.
     */
    private void touchCorner(double step, Bounces bounces)
    {
        final double cos = Angles.cos(angle);
        final double sin = Angles.sin(angle);
        double lowX = 0.0;
        double low = Double.POSITIVE_INFINITY;
        double second = Double.POSITIVE_INFINITY;
        for (int i = 0; i < cornerCount; i++)
        {
            final double cornerHeight = cornerX[i] * sin + cornerY[i] * cos;
            if (cornerHeight < low)
            {
                second = low;
                low = cornerHeight;
                lowX = cornerX[i] * cos - cornerY[i] * sin;
            }
            else
            {
                second = Math.min(second, cornerHeight);
            }
        }
        touch(lowX, low, step, bounces);
        if (second - low > FLAT)
        {
            stillTime = 0.0;
        }
        else if (y + low <= FLAT)
        {
            turn *= LYING;
            speedX *= LYING;
        }
    }

    /**
     * Stops the piece on the ground by a point of it.
     *
     * @param armX The place of the point from the center, to the right, in meters.
     * @param armY Its height from the center.
     * @param step The step, in seconds.
     * @param bounces The bounces of the step.
     */
    private void touch(double armX, double armY, double step, Bounces bounces)
    {
        final double depth = -(y + armY);
        if (depth >= 0.0)
        {
            y += depth;
            final double spin = turn / DEGREES;
            final double fall = speedY + spin * armX;
            if (fall < 0.0)
            {
                hit(armX, armY, fall, bounces);
            }
            final double kept = cornerCount == 0 ? Math.max(0.0, 1.0 - (1.0 - ROLL) * step * 2.0) : 1.0 - step;
            speedX *= kept;
            turn *= kept;
        }
        final boolean quiet = Math.abs(speedX) < STILL && Math.abs(speedY) < STILL * 2.0 && Math.abs(turn) < STILL_TURN;
        stillTime = quiet && depth > -FLAT ? stillTime + step : 0.0;
    }

    /**
     * Takes the blow of the ground on a point.
     *
     * @param armX The place of the point from the center, to the right.
     * @param armY Its height from the center.
     * @param fall The speed of the point toward the ground, negative.
     * @param bounces The bounces of the step.
     */
    private void hit(double armX, double armY, double fall, Bounces bounces)
    {
        final double back = -fall > SOFT ? BOUNCE : 0.0;
        final double push = -(1.0 + back) * fall / (1.0 + armX * armX / inertia);
        final double slide = speedX - turn / DEGREES * armY;
        final double stop = -slide / (1.0 + armY * armY / inertia);
        final double grip = Math.clamp(stop, -FRICTION * push, FRICTION * push);
        speedY += push;
        speedX += grip;
        turn += (armX * push - armY * grip) / inertia * DEGREES;
        if (-fall > HEARD)
        {
            bounces.add(x, Math.min(1.0, -fall / LOUD), head);
        }
    }

    /**
     * Fades the piece.
     *
     * @param value The opacity, in {@code [0, 1]}.
     */
    void setOpacity(double value)
    {
        opacity = value;
    }

    /**
     * Returns the opacity.
     *
     * @return The opacity, in {@code [0, 1]}.
     */
    double getOpacity()
    {
        return opacity;
    }

    /**
     * Tells whether the piece lies on the ground.
     *
     * @return {@code true} once it no longer moves.
     */
    boolean isResting()
    {
        return stillTime >= REST;
    }

    /**
     * Tells whether the piece is a head.
     *
     * @return {@code false} for another part.
     */
    boolean isHead()
    {
        return head;
    }

    /**
     * Returns the place of the center along the ground.
     *
     * @return The place, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the place of the center to draw at.
     *
     * @param alpha The position of the frame between two steps.
     * @return The place along the ground, in meters.
     */
    double getX(double alpha)
    {
        return Posture.mix(previousX, x, alpha);
    }

    /**
     * Returns the height of the center.
     *
     * @return The height, in meters.
     */
    double getY()
    {
        return y;
    }

    /**
     * Returns the angle.
     *
     * @return The angle since the start, in degrees.
     */
    double getAngle()
    {
        return angle;
    }

    /**
     * Draws the piece.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, int layer)
    {
        final double shownX = getX(alpha);
        final double shownY = Posture.mix(previousY, y, alpha);
        final double shown = Posture.mix(previousAngle, angle, alpha);
        final double cos = Angles.cos(shown);
        final double sin = Angles.sin(shown);
        for (int i = 0; i < pictureCount; i++)
        {
            view.stamp(commands,
                       sheets[i],
                       frames[i],
                       images[i],
                       shownX + pictureX[i] * cos - pictureY[i] * sin,
                       shownY + pictureX[i] * sin + pictureY[i] * cos)
                .scale((float) (mirrored ? -view.getFactor() : view.getFactor()), (float) view.getFactor())
                .rotation((float) (pictureAngle[i] + shown))
                .alpha((float) opacity)
                .layer(layer);
        }
    }
}
