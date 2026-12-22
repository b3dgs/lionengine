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
 * for the other player, who then lets the loser serve; {@value Tuning#POINTS_TO_WIN} points win. In the demo the
 * computer plays both paddles, each with its own aim and serve delay. In the solo mode a
 * wall replaces player 2: the first score counts the returns of the current run, the second the best run, and a miss
 * only ends the run. The clock counts the time of play, the end of the match excluded. Each step reports what
 * happened ({@link #EVENT_HIT}, {@link #EVENT_WALL}, {@link #EVENT_GOAL}, {@link #EVENT_OVER}) for the sounds and the
 * effects. The paddle length comes from the settings; in the shrink mode a paddle loses a step at each of its returns
 * and both start long again at each serve.
 * </p>
 *
 * @since 11.0.0
 */
public final class Match
{
    /** Event: the ball was returned by a paddle. */
    public static final int EVENT_HIT = 1;
    /** Event: the ball bounced on a wall. */
    public static final int EVENT_WALL = 2;
    /** Event: a point ended. */
    public static final int EVENT_GOAL = 4;
    /** Event: the match was won, with {@link #EVENT_GOAL}. */
    public static final int EVENT_OVER = 8;
    /** Player 1, on the side of {@code x = 0}. */
    public static final int FIRST = 1;
    /** Player 2, on the side of {@code x = LENGTH}. */
    public static final int SECOND = 2;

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
    /** Position along the court of the last paddle return, on the face of the paddle. */
    private double hitX;
    /** Position across the court of the last paddle return. */
    private double hitY;
    /** Position along the court of the last wall bounce, on the wall. */
    private double wallX;
    /** Position across the court of the last wall bounce, on the wall. */
    private double wallY;
    /** Paddle of player 1. */
    private final Paddle firstPaddle = new Paddle(Tuning.PADDLE_INSET, 1);
    /** Paddle of player 2. */
    private final Paddle secondPaddle = new Paddle(Tuning.LENGTH - Tuning.PADDLE_INSET, -1);
    /** The computer playing player 1, in the demo. */
    private final Opponent firstComputer;
    /** The computer playing player 2, against a player and in the demo. */
    private final Opponent secondComputer;
    /** Who plays. */
    private Settings.Mode mode = Settings.Mode.VS_CPU;
    /** Paddle length. */
    private Settings.Length length = Settings.Length.NORMAL;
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
     * @param random The random source of the computer, shared by both players in the demo.
     */
    public Match(RandomSource random)
    {
        firstComputer = new Opponent(random);
        secondComputer = new Opponent(random);
    }

    /**
     * Starts a new match: scores and clock at zero, paddles centered, player 1 serving.
     *
     * @param settings The options of the match.
     */
    public void start(Settings settings)
    {
        mode = settings.getMode();
        factor = settings.getSpeed().getFactor();
        length = settings.getLength();
        firstComputer.reset(settings.getDifficulty());
        secondComputer.reset(settings.getDifficulty());
        firstScore = 0;
        secondScore = 0;
        winner = 0;
        time = 0.0;
        events = 0;
        final Settings.Smoothness smoothness = settings.getSmoothness();
        firstPaddle.reset(length.size, mode.isDemo() ? Settings.Smoothness.OFF : smoothness);
        secondPaddle.reset(length.size, mode == Settings.Mode.TWO_PLAYERS ? smoothness : Settings.Smoothness.OFF);
        server = FIRST;
        prepareServe();
        // Held twice: the previous position too, so the first frame does not draw the ball moving from the last match.
        ball.hold(firstPaddle.getFace() + HOLD, firstPaddle.getY());
        ball.hold(firstPaddle.getFace() + HOLD, firstPaddle.getY());
    }

    /**
     * Runs one step of the match with the inputs set for it.
     *
     * @param seconds The step duration, in seconds.
     */
    public void update(double seconds)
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
            // In this order: in the demo both computers draw their errors from the same random source.
            move(FIRST, seconds);
            move(SECOND, seconds);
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
     * Returns the computer that plays a player.
     *
     * @param player {@link #FIRST} or {@link #SECOND}.
     * @return The computer, {@code null} for a human and for the wall of the solo mode.
     */
    private Opponent getComputer(int player)
    {
        return switch (mode)
        {
            case VS_CPU -> player == SECOND ? secondComputer : null;
            case CPU_VS_CPU -> player == SECOND ? secondComputer : firstComputer;
            default -> null;
        };
    }

    /**
     * Moves the paddle of a player: the computer, the human, or nothing for the wall of the solo mode.
     *
     * @param player {@link #FIRST} or {@link #SECOND}.
     * @param seconds The step duration, in seconds.
     */
    private void move(int player, double seconds)
    {
        final Paddle paddle = getPaddle(player);
        final Opponent computer = getComputer(player);
        if (computer != null)
        {
            computer.play(paddle, ball, factor, seconds);
        }
        else if (player == SECOND && mode == Settings.Mode.SOLO_WALL)
        {
            paddle.stay();
        }
        else
        {
            paddle.move(seconds);
        }
    }

    /**
     * Waits for the serve of the next point: the computer serves after a delay, a human when it asks.
     */
    private void prepareServe()
    {
        phase = Phase.SERVE;
        final Opponent computer = getComputer(server);
        if (computer != null)
        {
            computer.prepareServe();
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
        final int direction = paddle.getDirection();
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
        final Opponent computer = getComputer(server);
        return computer == null ? getPaddle(server).isServing() : computer.isReadyToServe(seconds);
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
            wallX = ball.getX();
            wallY = ball.getY() < Tuning.CENTER ? 0.0 : Tuning.WIDTH;
        }
        if (ball.getVelocityX() < 0.0)
        {
            hit(firstPaddle);
        }
        else if (mode == Settings.Mode.SOLO_WALL)
        {
            bounceOnWall();
        }
        else
        {
            hit(secondPaddle);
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
     * Sends the ball back if it passed the wall of the solo mode during the step.
     */
    private void bounceOnWall()
    {
        if (ball.getX() > WALL)
        {
            ball.reflect(WALL);
            events |= EVENT_WALL;
            wallX = WALL + Tuning.BALL_RADIUS;
            wallY = ball.getY();
        }
    }

    /**
     * Returns the ball if it crossed the face of a paddle during the step within its reach.
     *
     * @param paddle The paddle the ball moves toward.
     */
    private void hit(Paddle paddle)
    {
        final int direction = paddle.getDirection();
        final double contact = paddle.getFace() + direction * Tuning.BALL_RADIUS;
        final double before = (ball.getX(0.0) - contact) * direction;
        final double after = (ball.getX() - contact) * direction;
        if (before >= 0.0 && after < 0.0)
        {
            final double ratio = before / (before - after);
            final double offset = paddle.getOffset(ball.getY(ratio));
            if (Math.abs(offset) <= 1.0)
            {
                hitX = paddle.getFace();
                hitY = ball.getY(ratio);
                ball.setX(contact);
                ball.bounce(direction, offset, Tuning.MAX_SPEED * factor);
                events |= EVENT_HIT;
                countReturn(paddle);
            }
        }
    }

    /**
     * Counts a return: shortens the paddle in the shrink mode, and counts the run and the best run in solo, where only
     * player 1 returns the ball.
     *
     * @param paddle The paddle that returned the ball.
     */
    private void countReturn(Paddle paddle)
    {
        if (length == Settings.Length.SHRINK)
        {
            paddle.shrink();
        }
        if (mode == Settings.Mode.SOLO_WALL)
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
        if (mode == Settings.Mode.SOLO_WALL)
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
        if (Math.max(firstScore, secondScore) >= Tuning.POINTS_TO_WIN && mode != Settings.Mode.SOLO_WALL)
        {
            winner = scorer;
            phase = Phase.OVER;
            events |= EVENT_OVER;
        }
        else
        {
            if (length == Settings.Length.SHRINK)
            {
                firstPaddle.reset(length.size, firstPaddle.getSmoothness());
                secondPaddle.reset(length.size, secondPaddle.getSmoothness());
            }
            prepareServe();
        }
    }

    /**
     * Returns the paddle of a player.
     *
     * @param player {@link #FIRST} or {@link #SECOND}.
     * @return The paddle.
     */
    public Paddle getPaddle(int player)
    {
        return player == FIRST ? firstPaddle : secondPaddle;
    }

    /**
     * Returns the position along the court of the last paddle return, valid when {@link #EVENT_HIT} is set.
     *
     * @return The position on the face of the paddle.
     */
    public double getHitX()
    {
        return hitX;
    }

    /**
     * Returns the position across the court of the last paddle return, valid when {@link #EVENT_HIT} is set.
     *
     * @return The position where the ball met the paddle.
     */
    public double getHitY()
    {
        return hitY;
    }

    /**
     * Returns the position along the court of the last wall bounce, valid when {@link #EVENT_WALL} is set.
     *
     * @return The position on the wall.
     */
    public double getWallX()
    {
        return wallX;
    }

    /**
     * Returns the position across the court of the last wall bounce, valid when {@link #EVENT_WALL} is set.
     *
     * @return The position on the wall.
     */
    public double getWallY()
    {
        return wallY;
    }

    /**
     * Returns the ball.
     *
     * @return The ball.
     */
    public Ball getBall()
    {
        return ball;
    }

    /**
     * Returns the score of player 1, or the current run in solo.
     *
     * @return The score.
     */
    public int getFirstScore()
    {
        return firstScore;
    }

    /**
     * Returns the score of player 2, or the best run in solo.
     *
     * @return The score.
     */
    public int getSecondScore()
    {
        return secondScore;
    }

    /**
     * Returns the time of play.
     *
     * @return The time, in seconds.
     */
    public double getTime()
    {
        return time;
    }

    /**
     * Returns the player serving next.
     *
     * @return {@link #FIRST} or {@link #SECOND}.
     */
    public int getServer()
    {
        return server;
    }

    /**
     * Tells whether the ball waits for a serve.
     *
     * @return {@code true} before a serve.
     */
    public boolean isServing()
    {
        return phase == Phase.SERVE;
    }

    /**
     * Tells whether the match is won.
     *
     * @return {@code true} once a player reached the winning score.
     */
    public boolean isOver()
    {
        return phase == Phase.OVER;
    }

    /**
     * Returns the winner.
     *
     * @return {@link #FIRST} or {@link #SECOND}, {@code 0} until the match is over.
     */
    public int getWinner()
    {
        return winner;
    }

    /**
     * Returns what happened at the last step.
     *
     * @return A combination of {@link #EVENT_HIT}, {@link #EVENT_WALL} and {@link #EVENT_GOAL}, {@code 0} if none.
     */
    public int getEvents()
    {
        return events;
    }
}
