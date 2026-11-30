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

/**
 * The rules of a match, without input devices or drawing, so that they run the same in a window and in a test.
 *
 * <p>
 * The ball starts held in front of the paddle of the serving player, follows it, and leaves when that player serves
 * (the computer serves after a delay); the paddle motion gives the serve its angle. A ball behind a paddle is a point
 * for the other player, who then lets the loser serve; {@value Tuning#POINTS_TO_WIN} points win. In the solo mode a
 * wall replaces player 2: the first score counts the returns of the current run, the second the best run, and a miss
 * only ends the run. The clock counts the time of play, the end of the match excluded. Each step reports what
 * happened ({@link #EVENT_HIT}, {@link #EVENT_WALL}, {@link #EVENT_GOAL}) for the sounds.
 * </p>
 */
final class Match
{
    /** Event: the ball was returned by a paddle. */
    static final int EVENT_HIT = 1;
    /** Event: the ball bounced on a wall. */
    static final int EVENT_WALL = 2;
    /** Event: a point ended. */
    static final int EVENT_GOAL = 4;
    /** Player 1, on the side of {@code x = 0}. */
    static final int FIRST = 1;
    /** Player 2, on the side of {@code x = LENGTH}. */
    static final int SECOND = 2;

    /** Distance between the ball center and the paddle face while the ball waits for the serve. */
    private static final double HOLD = Tuning.BALL_RADIUS + 1.0;
    /** Position of the ball center when it touches the solo wall. */
    private static final double WALL = Tuning.LENGTH - Tuning.WALL_INSET - Tuning.BALL_RADIUS;

    /**
     * Phase of a match.
     */
    private enum Phase
    {
        /** The ball waits for the serve. */
        SERVE,
        /** The ball is in play. */
        PLAY,
        /** The match is won. */
        OVER
    }

    /** The ball. */
    private final Ball ball = new Ball();
    /** Paddle of player 1. */
    private final Paddle firstPaddle = new Paddle(Tuning.PADDLE_INSET, 1);
    /** Paddle of player 2. */
    private final Paddle secondPaddle = new Paddle(Tuning.LENGTH - Tuning.PADDLE_INSET, -1);
    /** Input of player 1. */
    private final PaddleInput firstInput = new PaddleInput();
    /** Input of player 2, when human. */
    private final PaddleInput secondInput = new PaddleInput();
    /** The computer, playing player 2 in {@link Mode#CPU}. */
    private final Opponent opponent;
    /** Who plays. */
    private Mode mode = Mode.CPU;
    /** Game speed factor. */
    private double factor = 1.0;
    /** Score of player 1, or the current run in solo. */
    private int firstScore;
    /** Score of player 2, or the best run in solo. */
    private int secondScore;
    /** Player serving next, {@link #FIRST} or {@link #SECOND}. */
    private int server = FIRST;
    /** Winner, {@code 0} until the match is over. */
    private int winner;
    /** Time of play, in seconds. */
    private double time;
    /** Current phase. */
    private Phase phase = Phase.SERVE;
    /** Events of the last step, as a combination of the event flags. */
    private int events;

    /**
     * Creates a match.
     *
     * @param random The random source of the computer.
     */
    Match(RandomSource random)
    {
        opponent = new Opponent(random);
    }

    /**
     * Starts a new match: scores and clock at zero, paddles centered, player 1 serving.
     *
     * @param settings The options of the match.
     */
    void start(Settings settings)
    {
        mode = settings.getMode();
        factor = settings.getSpeed().getFactor();
        opponent.reset(settings.getDifficulty());
        firstScore = 0;
        secondScore = 0;
        winner = 0;
        time = 0.0;
        events = 0;
        firstPaddle.center();
        secondPaddle.center();
        firstInput.clear();
        secondInput.clear();
        server = FIRST;
        phase = Phase.SERVE;
        // Held twice: the previous position too, so the first frame does not draw the ball moving from the last match.
        ball.hold(firstPaddle.getFace() + HOLD, firstPaddle.getY());
        ball.hold(firstPaddle.getFace() + HOLD, firstPaddle.getY());
    }

    /**
     * Runs one step of the match with the inputs set for it.
     *
     * @param seconds The step duration, in seconds.
     */
    void update(double seconds)
    {
        events = 0;
        if (phase == Phase.OVER)
        {
            firstPaddle.stay();
            secondPaddle.stay();
        }
        else
        {
            time += seconds;
            firstInput.apply(firstPaddle, seconds);
            moveSecond(seconds);
            if (phase == Phase.SERVE)
            {
                serve(seconds);
            }
            else
            {
                play(seconds);
            }
        }
    }

    /**
     * Moves the paddle of player 2: the computer, the second human, or nothing in solo.
     *
     * @param seconds The step duration, in seconds.
     */
    private void moveSecond(double seconds)
    {
        switch (mode)
        {
            case CPU -> opponent.play(secondPaddle, ball, factor, seconds);
            case DUO -> secondInput.apply(secondPaddle, seconds);
            default -> secondPaddle.stay();
        }
    }

    /**
     * Holds the ball in front of the serving paddle, and launches it when the server serves.
     *
     * @param seconds The step duration, in seconds.
     */
    private void serve(double seconds)
    {
        final Paddle paddle = getPaddle(server);
        final int direction = server == FIRST ? 1 : -1;
        ball.hold(paddle.getFace() + direction * HOLD, paddle.getY());
        if (isServeAsked(seconds))
        {
            final double motion = paddle.getVelocity() / (Tuning.KEY_SPEED * factor);
            final double angle = Math.clamp(motion, -1.0, 1.0) * Tuning.SERVE_ANGLE;
            ball.launch(direction, Tuning.SERVE_SPEED * factor, angle);
            phase = Phase.PLAY;
        }
    }

    /**
     * Tells whether the server serves at this step.
     *
     * @param seconds The step duration, in seconds.
     * @return {@code true} to serve.
     */
    private boolean isServeAsked(double seconds)
    {
        final boolean asked;
        if (server == FIRST)
        {
            asked = firstInput.isServing();
        }
        else if (mode == Mode.CPU)
        {
            asked = opponent.isReadyToServe(seconds);
        }
        else
        {
            asked = secondInput.isServing();
        }
        return asked;
    }

    /**
     * Moves the ball in play and applies what it meets: side walls, paddles, the solo wall, the goal lines.
     *
     * @param seconds The step duration, in seconds.
     */
    private void play(double seconds)
    {
        if (ball.move(seconds))
        {
            events |= EVENT_WALL;
        }
        if (ball.getVelocityX() < 0.0)
        {
            hit(firstPaddle, 1);
        }
        else if (mode == Mode.SOLO)
        {
            if (ball.getX() > WALL)
            {
                ball.reflect(WALL);
                events |= EVENT_WALL;
            }
        }
        else
        {
            hit(secondPaddle, -1);
        }
        if (ball.getX() < -Tuning.BALL_RADIUS)
        {
            point(SECOND);
        }
        else if (ball.getX() > Tuning.LENGTH + Tuning.BALL_RADIUS)
        {
            point(FIRST);
        }
    }

    /**
     * Returns the ball if it crossed the face of a paddle during the step within its reach.
     *
     * @param paddle The paddle the ball moves toward.
     * @param direction {@code 1} for the paddle of player 1, {@code -1} for the other one.
     */
    private void hit(Paddle paddle, int direction)
    {
        final double contact = paddle.getFace() + direction * Tuning.BALL_RADIUS;
        final double before = (ball.getX(0.0) - contact) * direction;
        final double after = (ball.getX() - contact) * direction;
        if (before >= 0.0 && after < 0.0)
        {
            final double ratio = before / (before - after);
            final double offset = paddle.getOffset(ball.getY(ratio));
            if (Math.abs(offset) <= 1.0)
            {
                ball.setX(contact);
                ball.bounce(direction, offset, Tuning.MAX_SPEED * factor);
                events |= EVENT_HIT;
                countReturn(direction);
            }
        }
    }

    /**
     * Counts a return of player 1 in solo: the current run, and the best run.
     *
     * @param direction The direction of the return, {@code 1} for a return of player 1.
     */
    private void countReturn(int direction)
    {
        if (mode == Mode.SOLO && direction == 1)
        {
            firstScore++;
            secondScore = Math.max(secondScore, firstScore);
        }
    }

    /**
     * Ends a point: scores it, ends the match on the winning point, otherwise gives the serve to the loser.
     *
     * @param scorer The player who won the point.
     */
    private void point(int scorer)
    {
        events |= EVENT_GOAL;
        if (mode == Mode.SOLO)
        {
            firstScore = 0;
            server = FIRST;
        }
        else if (scorer == FIRST)
        {
            firstScore++;
            server = SECOND;
        }
        else
        {
            secondScore++;
            server = FIRST;
        }
        if (Math.max(firstScore, secondScore) >= Tuning.POINTS_TO_WIN && mode != Mode.SOLO)
        {
            winner = scorer;
            phase = Phase.OVER;
        }
        else
        {
            phase = Phase.SERVE;
            if (server == SECOND)
            {
                opponent.prepareServe();
            }
        }
    }

    /**
     * Returns the paddle of a player.
     *
     * @param player {@link #FIRST} or {@link #SECOND}.
     * @return The paddle.
     */
    Paddle getPaddle(int player)
    {
        return player == FIRST ? firstPaddle : secondPaddle;
    }

    /**
     * Returns the input of a human player, filled by the scene before each step.
     *
     * @param player {@link #FIRST} or {@link #SECOND}.
     * @return The input.
     */
    PaddleInput getInput(int player)
    {
        return player == FIRST ? firstInput : secondInput;
    }

    /**
     * Returns the ball.
     *
     * @return The ball.
     */
    Ball getBall()
    {
        return ball;
    }

    /**
     * Returns the score of player 1, or the current run in solo.
     *
     * @return The score.
     */
    int getFirstScore()
    {
        return firstScore;
    }

    /**
     * Returns the score of player 2, or the best run in solo.
     *
     * @return The score.
     */
    int getSecondScore()
    {
        return secondScore;
    }

    /**
     * Returns the time of play.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }

    /**
     * Returns the player serving next.
     *
     * @return {@link #FIRST} or {@link #SECOND}.
     */
    int getServer()
    {
        return server;
    }

    /**
     * Tells whether the ball waits for a serve.
     *
     * @return {@code true} before a serve.
     */
    boolean isServing()
    {
        return phase == Phase.SERVE;
    }

    /**
     * Tells whether the match is won.
     *
     * @return {@code true} once a player reached the winning score.
     */
    boolean isOver()
    {
        return phase == Phase.OVER;
    }

    /**
     * Returns the winner.
     *
     * @return {@link #FIRST} or {@link #SECOND}, {@code 0} until the match is over.
     */
    int getWinner()
    {
        return winner;
    }

    /**
     * Returns what happened at the last step.
     *
     * @return A combination of {@link #EVENT_HIT}, {@link #EVENT_WALL} and {@link #EVENT_GOAL}, {@code 0} if none.
     */
    int getEvents()
    {
        return events;
    }
}
