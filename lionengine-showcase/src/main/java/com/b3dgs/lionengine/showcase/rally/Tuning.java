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
package com.b3dgs.lionengine.showcase.rally;

/**
 * Every number that shapes the game, in one place to tune it.
 *
 * <p>
 * The court has its own coordinates, the same in both views: {@code x} goes along the court from the goal line of
 * player 1 ({@code 0}) to the goal line of player 2 ({@link #LENGTH}), {@code y} goes across it from {@code 0} to
 * {@link #WIDTH}. One court unit is one pixel of the logical frame; speeds are court units per second.
 * The court view turns them into frame pixels, horizontally or vertically.
 * </p>
 *
 * @since 11.0.0
 */
public final class Tuning
{
    /** Court length, between the two goal lines. */
    public static final int LENGTH = 320;
    /** Court width, between the two side walls. */
    public static final int WIDTH = 240;
    /** Center of the court across. */
    public static final double CENTER = WIDTH / 2.0;
    /** Radius of the ball. */
    static final double BALL_RADIUS = 4.0;
    /** Distance from a goal line to the center of its paddle. */
    static final double PADDLE_INSET = 16.0;
    /** Length of a short paddle, across the court. */
    static final double SHORT_LENGTH = 32.0;
    /** Length of a normal paddle. */
    static final double NORMAL_LENGTH = 44.0;
    /** Length of a long paddle. */
    public static final double LONG_LENGTH = 64.0;
    /** Length of a paddle at the start of each point in the shrink mode. */
    static final double SHRINK_START = 96.0;
    /** Length lost by a paddle at each of its returns in the shrink mode. */
    static final double SHRINK_STEP = 4.0;
    /** Shortest length of a paddle in the shrink mode. */
    static final double SHRINK_MIN = 24.0;
    /** Acceleration of a paddle of low smoothness, in court units per second squared. */
    static final double LOW_ACCELERATION = 14_000.0;
    /** Rate at which a paddle of low smoothness closes the distance to the mouse, per second. */
    static final double LOW_FOLLOW = 36.0;
    /** Acceleration of a paddle of medium smoothness, in court units per second squared. */
    static final double MEDIUM_ACCELERATION = 6000.0;
    /** Rate at which a paddle of medium smoothness closes the distance to the mouse, per second. */
    static final double MEDIUM_FOLLOW = 24.0;
    /** Acceleration of a paddle of high smoothness, in court units per second squared. */
    static final double HIGH_ACCELERATION = 2600.0;
    /** Rate at which a paddle of high smoothness closes the distance to the mouse, per second. */
    static final double HIGH_FOLLOW = 14.0;
    /** Half the thickness of a paddle, along the court. */
    public static final double PADDLE_HALF_THICKNESS = 3.0;
    /** Distance from the far goal line to the face of the wall of the solo mode. */
    public static final double WALL_INSET = 6.0;
    /** Speed of a served ball, before the game speed factor. */
    public static final double SERVE_SPEED = 190.0;
    /** Highest ball speed, before the game speed factor. */
    public static final double MAX_SPEED = 560.0;
    /** Speed gained by a return at the very edge of a paddle, as a fraction of the current speed. */
    static final double EDGE_GAIN = 0.15;
    /** Speed gained by any return, as a fraction of the current speed. */
    static final double RETURN_GAIN = 0.02;
    /** Angle of a return at the very edge of a paddle, in degrees from the court axis. */
    public static final double MAX_ANGLE = 60.0;
    /** Largest serve angle, given by the paddle moving at full speed, in degrees. */
    static final double SERVE_ANGLE = 25.0;
    /** Speed of a paddle moved with the keyboard, before the game speed factor. */
    public static final double KEY_SPEED = 320.0;
    /** Highest speed of a paddle following the mouse. */
    static final double MOUSE_SPEED = 1400.0;
    /** Points that win a match. */
    static final int POINTS_TO_WIN = 7;
    /** Delay before the computer serves, in seconds. */
    static final double CPU_SERVE_DELAY = 0.8;
    /** Speed factor of the fast game speed. */
    static final double FAST_FACTOR = 1.4;
    /** Paddle speed of the easy computer. */
    static final double EASY_SPEED = 150.0;
    /** Aiming error of the easy computer, at most, across the court. */
    static final double EASY_ERROR = 26.0;
    /** Reaction time of the easy computer, in seconds. */
    static final double EASY_REACTION = 0.35;
    /** Paddle speed of the normal computer. */
    static final double NORMAL_SPEED = 220.0;
    /** Aiming error of the normal computer, at most. */
    static final double NORMAL_ERROR = 14.0;
    /** Reaction time of the normal computer, in seconds. */
    static final double NORMAL_REACTION = 0.18;
    /** Paddle speed of the hard computer. */
    static final double HARD_SPEED = 330.0;
    /** Aiming error of the hard computer, at most. */
    static final double HARD_ERROR = 5.0;
    /** Reaction time of the hard computer, in seconds. */
    static final double HARD_REACTION = 0.06;

    /**
     * Private constructor.
     */
    private Tuning()
    {
        throw new UnsupportedOperationException();
    }
}
