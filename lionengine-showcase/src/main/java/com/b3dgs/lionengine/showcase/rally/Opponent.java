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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.Timer;

/**
 * The computer opponent, playing the paddle of player 2, or of either player in the demo of the computer against
 * itself ({@link Settings.Mode#CPU_VS_CPU}).
 *
 * <p>
 * When the ball starts coming at it, it waits its reaction time, then heads to where the ball will cross its face,
 * bounces on the side walls included, missed by an error drawn once per approach from the seeded random source of the
 * game. Otherwise it goes back to the center. Its difficulty sets its speed, its error and its reaction time.
 * </p>
 */
final class Opponent
{
    /** Center of the court across. */
    private static final double CENTER = Tuning.WIDTH / 2.0;
    /** Lowest ball center across the court. */
    private static final double MIN_Y = Tuning.BALL_RADIUS;
    /** Distance the ball center travels across the court between the two side walls. */
    private static final double SPAN = Tuning.WIDTH - 2.0 * Tuning.BALL_RADIUS;

    /**
     * Predicts where the ball center crosses a position along the court, bounces on the side walls included.
     *
     * @param ball The ball, coming toward the position.
     * @param x The position along the court.
     * @return The position across the court.
     */
    static double predict(Ball ball, double x)
    {
        final double time = (x - ball.getX()) / ball.getVelocityX();
        final double unfolded = ball.getY() - MIN_Y + ball.getVelocityY() * time;
        double folded = unfolded % (SPAN + SPAN);
        if (folded < 0.0)
        {
            folded += SPAN + SPAN;
        }
        if (folded > SPAN)
        {
            folded = SPAN + SPAN - folded;
        }
        return MIN_Y + folded;
    }

    /** Random source of the aiming errors. */
    private final RandomSource random;
    /** Skill. */
    private Settings.Difficulty difficulty = Settings.Difficulty.NORMAL;
    /** Aiming error of the current approach, across the court. */
    private double error;
    /** Time left before reacting or serving, in seconds. */
    private final Timer wait = new Timer();
    /** {@code true} while the ball comes at the paddle. */
    private boolean incoming;

    /**
     * Creates the opponent.
     *
     * @param random The random source of the aiming errors.
     */
    Opponent(RandomSource random)
    {
        this.random = random;
    }

    /**
     * Prepares a new match.
     *
     * @param difficulty The skill.
     */
    void reset(Settings.Difficulty difficulty)
    {
        this.difficulty = difficulty;
        incoming = false;
        wait.stop();
    }

    /**
     * Moves the paddle for one step.
     *
     * @param paddle The paddle it plays.
     * @param ball The ball.
     * @param factor The game speed factor.
     * @param seconds The step duration, in seconds.
     */
    void play(Paddle paddle, Ball ball, double factor, double seconds)
    {
        final int direction = paddle.getDirection();
        final boolean coming = ball.getVelocityX() * direction < 0.0;
        if (coming && !incoming)
        {
            wait.start(difficulty.reaction, false);
            error = (random.nextDouble() * 2.0 - 1.0) * difficulty.error;
        }
        incoming = coming;
        double target = CENTER;
        if (coming && wait.isRunning())
        {
            wait.update(seconds);
            target = paddle.getY();
        }
        else if (coming)
        {
            target = predict(ball, paddle.getFace() + direction * Tuning.BALL_RADIUS) + error;
        }
        paddle.steer(target, difficulty.speed * factor, seconds);
    }

    /**
     * Starts the delay before the serve.
     */
    void prepareServe()
    {
        wait.start(Tuning.CPU_SERVE_DELAY, false);
    }

    /**
     * Waits before serving, for one step.
     *
     * @param seconds The step duration, in seconds.
     * @return {@code true} once the delay has passed.
     */
    boolean isReadyToServe(double seconds)
    {
        wait.update(seconds);
        return !wait.isRunning();
    }
}
