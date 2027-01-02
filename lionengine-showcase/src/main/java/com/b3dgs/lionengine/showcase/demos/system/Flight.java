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
package com.b3dgs.lionengine.showcase.demos.system;

import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.StateHash;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;

/**
 * A flight of the demo of the replay: a ship that takes stars. Its rules read nothing but its input and its seed, so
 * the same input gives the same flight.
 *
 * @since 11.0.0
 */
final class Flight
{
    /** The time of a step, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** The width of the field, in pixels. */
    static final int WIDTH = 300;
    /** The height of the field, in pixels. */
    static final int HEIGHT = 222;
    /** The number of stars. */
    static final int STARS = 5;
    /** The move to the right. */
    private static final Action MOVE_X = Action.analog(0, "moveX");
    /** The move upwards. */
    private static final Action MOVE_Y = Action.analog(1, "moveY");
    /** The actions recorded. */
    static final List<Action> ACTIONS = List.of(MOVE_X, MOVE_Y);
    /** The space between the sides and the things, in pixels. */
    private static final double MARGIN = 18.0;
    /** The push of the ship, in pixels per second each second. */
    private static final double PUSH = 420.0;
    /** The part of the speed lost each second. */
    private static final double DRAG = 2.2;
    /** The distance where a star is taken, in pixels. */
    private static final double REACH = 20.0;
    /** The distance where the ship alone goes at full speed, in pixels. */
    private static final double CALM = 60.0;
    /** The speed under which the ship keeps its angle, in pixels per second. */
    private static final double STILL = 10.0;
    /** The steps between two points of the trail. */
    private static final int TRAIL_STEPS = 5;
    /** The most points of the trail. */
    private static final int TRAIL = 128;

    /** The input of the step. */
    private final ActionFrame input = new ActionFrame(ACTIONS);
    /** The random places. */
    private final RandomSource random;
    /** The places of the stars, in pixels. */
    private final double[] starX = new double[STARS];
    /** The places of the stars, in pixels. */
    private final double[] starY = new double[STARS];
    /** The points of the trail, in pixels. */
    private final double[] trailX = new double[TRAIL];
    /** The points of the trail, in pixels. */
    private final double[] trailY = new double[TRAIL];
    /** The hash of the state. */
    private final StateHash hash = new StateHash();
    /** The horizontal place of the ship, in pixels. */
    private double x = WIDTH / 2.0;
    /** The vertical place of the ship, in pixels from the top. */
    private double y = HEIGHT / 2.0;
    /** The speed of the ship, in pixels per second. */
    private double speedX;
    /** The speed of the ship, in pixels per second. */
    private double speedY;
    /** The angle of the ship, in degrees. */
    private double angle;
    /** The stars taken. */
    private int score;
    /** The stars taken, as a text. */
    private String scoreText = "0";
    /** The steps played. */
    private int steps;
    /** The points of the trail. */
    private int trailSize;

    /**
     * Creates a flight.
     *
     * @param seed The seed of the places of the stars.
     */
    Flight(long seed)
    {
        super();

        random = new RandomSource(seed);
        for (int i = 0; i < STARS; i++)
        {
            placeStar(i);
        }
    }

    /**
     * Puts a star at a random place.
     *
     * @param index The star.
     */
    private void placeStar(int index)
    {
        starX[index] = random.nextDouble(MARGIN, WIDTH - MARGIN);
        starY[index] = random.nextDouble(MARGIN, HEIGHT - MARGIN);
    }

    /**
     * Returns the input of the step.
     *
     * @return The input.
     */
    ActionFrame getInput()
    {
        return input;
    }

    /**
     * Sets the input of the step.
     *
     * @param moveX The move to the right, from -1 to 1.
     * @param moveY The move upwards, from -1 to 1.
     */
    void steer(double moveX, double moveY)
    {
        input.setValue(MOVE_X, moveX);
        input.setValue(MOVE_Y, moveY);
    }

    /**
     * Sets the input of the step so that the ship goes to the nearest star.
     */
    void steerAlone()
    {
        int nearest = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < STARS; i++)
        {
            final double distance = Math.hypot(starX[i] - x, starY[i] - y);
            if (distance < best)
            {
                best = distance;
                nearest = i;
            }
        }
        steer(Math.clamp((starX[nearest] - x) / CALM, -1.0, 1.0), Math.clamp((y - starY[nearest]) / CALM, -1.0, 1.0));
    }

    /**
     * Plays a step with its input.
     */
    void update()
    {
        speedX += (input.getValue(MOVE_X) * PUSH - speedX * DRAG) * STEP;
        speedY += (-input.getValue(MOVE_Y) * PUSH - speedY * DRAG) * STEP;
        x = Math.clamp(x + speedX * STEP, MARGIN, WIDTH - MARGIN);
        y = Math.clamp(y + speedY * STEP, MARGIN, HEIGHT - MARGIN);
        if (Math.hypot(speedX, speedY) > STILL)
        {
            angle = Math.toDegrees(Math.atan2(speedY, speedX));
        }
        for (int i = 0; i < STARS; i++)
        {
            if (Math.hypot(starX[i] - x, starY[i] - y) < REACH)
            {
                score++;
                scoreText = Integer.toString(score);
                placeStar(i);
            }
        }
        if (steps % TRAIL_STEPS == 0 && trailSize < TRAIL)
        {
            trailX[trailSize] = x;
            trailY[trailSize] = y;
            trailSize++;
        }
        steps++;
    }

    /**
     * Returns a hash of the state.
     *
     * @return The hash.
     */
    long getHash()
    {
        hash.clear();
        hash.add(x);
        hash.add(y);
        hash.add(score);
        for (int i = 0; i < STARS; i++)
        {
            hash.add(starX[i]);
            hash.add(starY[i]);
        }
        return hash.get();
    }

    /**
     * Returns the place of the ship.
     *
     * @return The horizontal place, in pixels.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the place of the ship.
     *
     * @return The vertical place, in pixels from the top.
     */
    double getY()
    {
        return y;
    }

    /**
     * Returns the angle of the ship.
     *
     * @return The angle, in degrees, clockwise.
     */
    double getAngle()
    {
        return angle;
    }

    /**
     * Returns the place of a star.
     *
     * @param index The star.
     * @return The horizontal place, in pixels.
     */
    double getStarX(int index)
    {
        return starX[index];
    }

    /**
     * Returns the place of a star.
     *
     * @param index The star.
     * @return The vertical place, in pixels from the top.
     */
    double getStarY(int index)
    {
        return starY[index];
    }

    /**
     * Returns the number of points of the trail.
     *
     * @return The number.
     */
    int getTrailSize()
    {
        return trailSize;
    }

    /**
     * Returns a point of the trail.
     *
     * @param index The point.
     * @return The horizontal place, in pixels.
     */
    double getTrailX(int index)
    {
        return trailX[index];
    }

    /**
     * Returns a point of the trail.
     *
     * @param index The point.
     * @return The vertical place, in pixels from the top.
     */
    double getTrailY(int index)
    {
        return trailY[index];
    }

    /**
     * Returns the stars taken.
     *
     * @return The number, as a text.
     */
    String getScoreText()
    {
        return scoreText;
    }
}
