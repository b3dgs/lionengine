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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;

/**
 * Test {@link Match}: the serve, the returns and their gain of speed, the points, the end of the match, the solo mode
 * and the two-player mode.
 */
final class MatchTest
{
    /** Step duration, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Precision of the computed values. */
    private static final double DELTA = 1.0e-9;
    /** Center of the court across. */
    private static final double CENTER = 120.0;
    /** Largest number of steps of a scenario. */
    private static final int LIMIT = 2000;
    /** Distance between the face of a paddle and the held ball: the radius plus one. */
    private static final double HOLD = Tuning.BALL_RADIUS + 1.0;
    /** Distance across the court from the center of a paddle to its edge, for the ball. */
    private static final double REACH = Tuning.NORMAL_LENGTH / 2.0 + Tuning.BALL_RADIUS;

    /**
     * Creates a match started with settings.
     *
     * @param mode The mode.
     * @param speed The speed.
     * @return The match, without paddle smoothness.
     */
    private static Match create(Settings.Mode mode, Settings.Speed speed)
    {
        return create(mode, speed, Settings.Length.NORMAL, Settings.Smoothness.OFF);
    }

    /**
     * Creates a match started with settings.
     *
     * @param mode The mode.
     * @param speed The speed.
     * @param length The paddle length.
     * @param smoothness The paddle smoothness.
     * @return The match.
     */
    private static Match create(Settings.Mode mode,
                                Settings.Speed speed,
                                Settings.Length length,
                                Settings.Smoothness smoothness)
    {
        final Settings settings = new Settings();
        while (settings.getMode() != mode)
        {
            settings.cycleMode(1);
        }
        while (settings.getSpeed() != speed)
        {
            settings.cycleSpeed(1);
        }
        while (settings.getLength() != length)
        {
            settings.cycleLength(1);
        }
        while (settings.getSmoothness() != smoothness)
        {
            settings.cycleSmoothness(1);
        }
        final Match match = new Match(new RandomSource(1L));
        match.start(settings);
        return match;
    }

    /**
     * Runs steps until an event happens.
     *
     * @param match The match.
     * @param event The event flag to wait for.
     * @return {@code true} if the event happened before the limit.
     */
    private static boolean runUntil(Match match, int event)
    {
        boolean found = false;
        for (int i = 0; i < LIMIT && !found; i++)
        {
            match.update(STEP);
            found = (match.getEvents() & event) != 0;
        }
        return found;
    }

    /**
     * Serves the ball from player 1 with the paddle at rest.
     *
     * @param match The match.
     */
    private static void serveFirst(Match match)
    {
        match.getPaddle(Match.FIRST).clear();
        match.getPaddle(Match.FIRST).serve();
        match.update(STEP);
        match.getPaddle(Match.FIRST).clear();
    }

    /**
     * Plays a point in two-player mode that player 2 wins: player 1 serves, player 2 returns, player 1 misses.
     *
     * @param match The match, with player 1 to serve.
     */
    private static void playPointOfSecond(Match match)
    {
        final Ball ball = match.getBall();
        serveFirst(match);
        match.getPaddle(Match.FIRST).aim(ball.getY() < CENTER ? Tuning.WIDTH - 20.0 : 20.0);
        boolean goal = false;
        for (int i = 0; i < LIMIT && !goal; i++)
        {
            match.getPaddle(Match.SECOND).aim(ball.getY());
            match.update(STEP);
            goal = (match.getEvents() & Match.EVENT_GOAL) != 0;
        }
        assertTrue(goal);
    }

    /**
     * At the start player 1 serves: the ball is held in front of its paddle, follows it and the clock runs.
     */
    @Test
    void testStartHeldBall()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);
        final Paddle paddle = match.getPaddle(Match.FIRST);

        assertTrue(match.isServing());
        assertFalse(match.isOver());
        assertEquals(Match.FIRST, match.getServer());
        assertEquals(0, match.getWinner());
        assertEquals(paddle.getFace() + HOLD, match.getBall().getX(), DELTA);
        assertEquals(CENTER, match.getBall().getY(), DELTA);

        for (int i = 0; i < 3; i++)
        {
            match.getPaddle(Match.FIRST).push(Tuning.KEY_SPEED);
            match.update(STEP);
        }

        assertEquals(CENTER + 3.0 * Tuning.KEY_SPEED * STEP, paddle.getY(), DELTA);
        assertEquals(paddle.getY(), match.getBall().getY(), DELTA);
        assertEquals(paddle.getFace() + HOLD, match.getBall().getX(), DELTA);
        assertEquals(0.0, match.getBall().getSpeed(), 0.0);
        assertTrue(match.isServing());
        assertEquals(3.0 * STEP, match.getTime(), DELTA);
        assertEquals(0, match.getEvents());
    }

    /**
     * The mouse aim of player 1 moves the paddle and the held ball with it.
     */
    @Test
    void testHeldBallFollowsAim()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);

        match.getPaddle(Match.FIRST).aim(60.0);
        for (int i = 0; i < 10; i++)
        {
            match.update(STEP);
        }

        assertEquals(60.0, match.getPaddle(Match.FIRST).getY(), DELTA);
        assertEquals(60.0, match.getBall().getY(), DELTA);
    }

    /**
     * A serve with the paddle at rest launches the ball straight toward player 2 at the serve speed.
     */
    @Test
    void testServe()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);

        serveFirst(match);

        assertFalse(match.isServing());
        assertEquals(Tuning.SERVE_SPEED, match.getBall().getVelocityX(), DELTA);
        assertEquals(0.0, match.getBall().getVelocityY(), DELTA);
        assertEquals(Tuning.SERVE_SPEED, match.getBall().getSpeed(), DELTA);
    }

    /**
     * The fast speed scales the serve speed.
     */
    @Test
    void testServeFast()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.FAST);

        serveFirst(match);

        assertEquals(Tuning.SERVE_SPEED * Tuning.FAST_FACTOR, match.getBall().getSpeed(), DELTA);
    }

    /**
     * A paddle moving at full speed gives the serve its largest angle toward the side it moves.
     */
    @Test
    void testServeAngle()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);

        match.getPaddle(Match.FIRST).push(Tuning.KEY_SPEED);
        match.getPaddle(Match.FIRST).serve();
        match.update(STEP);

        final double radians = Math.toRadians(Tuning.SERVE_ANGLE);
        assertEquals(Tuning.SERVE_SPEED * Math.sin(radians), match.getBall().getVelocityY(), DELTA);
        assertEquals(Tuning.SERVE_SPEED * Math.cos(radians), match.getBall().getVelocityX(), DELTA);
    }

    /**
     * A return at the center of the paddle keeps the angle at zero and gains only the base gain.
     */
    @Test
    void testReturnCenter()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);
        serveFirst(match);
        match.getPaddle(Match.SECOND).aim(CENTER);

        assertTrue(runUntil(match, Match.EVENT_HIT));

        assertEquals(Tuning.SERVE_SPEED * (1.0 + Tuning.RETURN_GAIN), match.getBall().getSpeed(), DELTA);
        assertEquals(0.0, match.getBall().getVelocityY(), DELTA);
        assertTrue(match.getBall().getVelocityX() < 0.0);
        assertEquals(match.getPaddle(Match.SECOND).getFace() - Tuning.BALL_RADIUS, match.getBall().getX(), DELTA);
    }

    /**
     * A return near the edge leaves at a steeper angle and gains more speed.
     */
    @Test
    void testReturnEdge()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);
        final double offset = 0.8;
        serveFirst(match);
        match.getPaddle(Match.SECOND).aim(CENTER - offset * REACH);

        assertTrue(runUntil(match, Match.EVENT_HIT));

        final double gain = Tuning.RETURN_GAIN + Tuning.EDGE_GAIN * offset;
        final double speed = Tuning.SERVE_SPEED * (1.0 + gain);
        final double angle = Math.toRadians(offset * Tuning.MAX_ANGLE);
        assertEquals(speed, match.getBall().getSpeed(), DELTA);
        assertEquals(-speed * Math.cos(angle), match.getBall().getVelocityX(), DELTA);
        assertEquals(speed * Math.sin(angle), match.getBall().getVelocityY(), DELTA);
        assertTrue(speed > Tuning.SERVE_SPEED * (1.0 + Tuning.RETURN_GAIN));
    }

    /**
     * The speed never exceeds the maximum, scaled by the speed factor, however long the rally.
     */
    @Test
    void testSpeedCap()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.FAST);
        final Ball ball = match.getBall();
        final double cap = Tuning.MAX_SPEED * Tuning.FAST_FACTOR;
        double highest = 0.0;
        int hits = 0;
        serveFirst(match);

        for (int i = 0; i < 20000 && highest < cap && !match.isServing(); i++)
        {
            match.getPaddle(Match.FIRST).aim(ball.getY() - 0.5 * REACH);
            match.getPaddle(Match.SECOND).aim(ball.getY() - 0.5 * REACH);
            match.update(STEP);
            highest = Math.max(highest, ball.getSpeed());
            assertTrue(ball.getSpeed() <= cap + DELTA);
            if ((match.getEvents() & Match.EVENT_HIT) != 0)
            {
                hits++;
            }
        }

        assertEquals(cap, highest, DELTA);
        assertTrue(hits > 1);
        assertFalse(match.isServing());
    }

    /**
     * A ball bouncing on the side walls reports a wall event and reverses its velocity across the court.
     */
    @Test
    void testSideWall()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);

        match.getPaddle(Match.FIRST).push(Tuning.KEY_SPEED);
        for (int i = 0; i < 17; i++)
        {
            match.update(STEP);
        }
        match.getPaddle(Match.FIRST).serve();
        match.update(STEP);
        assertTrue(match.getBall().getVelocityY() > 0.0);
        match.getPaddle(Match.FIRST).clear();

        assertTrue(runUntil(match, Match.EVENT_WALL));

        assertTrue(match.getBall().getVelocityY() < 0.0);
        assertTrue(match.getBall().getY() <= Tuning.WIDTH - Tuning.BALL_RADIUS);
    }

    /**
     * A ball passing behind a paddle scores for the other player and the loser serves next.
     */
    @Test
    void testGoal()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);
        serveFirst(match);
        match.getPaddle(Match.SECOND).aim(30.0);

        assertTrue(runUntil(match, Match.EVENT_GOAL));

        assertEquals(1, match.getFirstScore());
        assertEquals(0, match.getSecondScore());
        assertEquals(Match.SECOND, match.getServer());
        assertTrue(match.isServing());
        assertFalse(match.isOver());
    }

    /**
     * In two-player mode, player 2 serves after losing a point, with its own keys.
     */
    @Test
    void testSecondServes()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);
        serveFirst(match);
        match.getPaddle(Match.SECOND).aim(30.0);
        assertTrue(runUntil(match, Match.EVENT_GOAL));
        final Paddle paddle = match.getPaddle(Match.SECOND);

        match.getPaddle(Match.SECOND).push(-Tuning.KEY_SPEED);
        match.update(STEP);
        final double moved = paddle.getY();
        match.getPaddle(Match.SECOND).clear();
        match.update(STEP);
        assertEquals(moved, paddle.getY(), DELTA);
        assertTrue(match.isServing());
        assertEquals(paddle.getFace() - HOLD, match.getBall().getX(), DELTA);
        assertEquals(paddle.getY(), match.getBall().getY(), DELTA);

        match.getPaddle(Match.SECOND).serve();
        match.update(STEP);

        assertFalse(match.isServing());
        assertEquals(-Tuning.SERVE_SPEED, match.getBall().getVelocityX(), DELTA);
        assertEquals(0.0, match.getBall().getVelocityY(), DELTA);
    }

    /**
     * The computer serves after losing a point, once its delay elapsed: its paddle is moved away from the ball just
     * before the return.
     */
    @Test
    void testComputerServes()
    {
        final Match match = create(Settings.Mode.VS_CPU, Settings.Speed.STANDARD);
        serveFirst(match);
        while (match.getBall().getX() < Tuning.LENGTH * 0.8)
        {
            match.update(STEP);
        }
        match.getPaddle(Match.SECOND).steer(Tuning.NORMAL_LENGTH / 2.0, 1.0e6, STEP);
        assertTrue(runUntil(match, Match.EVENT_GOAL));
        assertEquals(1, match.getFirstScore());
        assertEquals(Match.SECOND, match.getServer());
        assertTrue(match.isServing());

        final int delay = (int) Math.round(Tuning.CPU_SERVE_DELAY / STEP);
        for (int i = 0; i < delay - 5; i++)
        {
            match.update(STEP);
            assertTrue(match.isServing());
        }
        for (int i = 0; i < 10; i++)
        {
            match.update(STEP);
        }

        assertFalse(match.isServing());
        assertEquals(-Tuning.SERVE_SPEED, match.getBall().getVelocityX(), DELTA);
    }

    /**
     * The match ends on the winning point: the winner is set, the clock stops and nothing moves.
     */
    @Test
    void testMatchOver()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);
        for (int point = 1; point <= Tuning.POINTS_TO_WIN; point++)
        {
            assertFalse(match.isOver());
            playPointOfSecond(match);
            assertEquals(point, match.getSecondScore());
        }

        assertTrue(match.isOver());
        assertEquals(Match.SECOND, match.getWinner());
        assertEquals(0, match.getFirstScore());
        final double time = match.getTime();
        match.update(STEP);
        assertEquals(time, match.getTime(), 0.0);
        assertEquals(0, match.getEvents());
        assertTrue(match.isOver());
    }

    /**
     * In solo mode the ball bounces on the far wall.
     */
    @Test
    void testSoloWall()
    {
        final Match match = create(Settings.Mode.SOLO_WALL, Settings.Speed.STANDARD);
        serveFirst(match);

        assertTrue(runUntil(match, Match.EVENT_WALL));

        assertTrue(match.getBall().getVelocityX() < 0.0);
        assertEquals(Tuning.LENGTH - Tuning.WALL_INSET - Tuning.BALL_RADIUS, match.getBall().getX(), Tuning.SERVE_SPEED * STEP);
        assertEquals(0, match.getFirstScore());
    }

    /**
     * In solo mode each return counts in the run and the best; a miss resets the run but keeps the best, and the match
     * never ends.
     */
    @Test
    void testSoloRuns()
    {
        final Match match = create(Settings.Mode.SOLO_WALL, Settings.Speed.STANDARD);
        serveFirst(match);

        assertTrue(runUntil(match, Match.EVENT_HIT));
        assertEquals(1, match.getFirstScore());
        assertEquals(1, match.getSecondScore());
        assertTrue(runUntil(match, Match.EVENT_WALL));
        assertTrue(runUntil(match, Match.EVENT_HIT));
        assertEquals(2, match.getFirstScore());
        assertEquals(2, match.getSecondScore());

        match.getPaddle(Match.FIRST).aim(20.0);
        assertTrue(runUntil(match, Match.EVENT_GOAL));
        assertEquals(0, match.getFirstScore());
        assertEquals(2, match.getSecondScore());
        assertTrue(match.isServing());
        assertEquals(Match.FIRST, match.getServer());
        assertFalse(match.isOver());

        match.getPaddle(Match.FIRST).aim(CENTER);
        for (int i = 0; i < 30; i++)
        {
            match.update(STEP);
        }
        serveFirst(match);
        assertTrue(runUntil(match, Match.EVENT_HIT));
        assertEquals(1, match.getFirstScore());
        assertEquals(2, match.getSecondScore());
    }

    /**
     * In solo mode the paddle of player 2 never moves.
     */
    @Test
    void testSoloSecondPaddleStays()
    {
        final Match match = create(Settings.Mode.SOLO_WALL, Settings.Speed.STANDARD);
        match.getPaddle(Match.SECOND).push(Tuning.KEY_SPEED);

        for (int i = 0; i < 10; i++)
        {
            match.update(STEP);
        }

        assertEquals(CENTER, match.getPaddle(Match.SECOND).getY(), 0.0);
    }

    /**
     * In two-player mode the second paddle moves with its own input.
     */
    @Test
    void testDuoSecondPaddleMoves()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);

        match.getPaddle(Match.SECOND).push(Tuning.KEY_SPEED);
        match.update(STEP);

        assertEquals(CENTER + Tuning.KEY_SPEED * STEP, match.getPaddle(Match.SECOND).getY(), DELTA);
        assertEquals(Tuning.LENGTH - Tuning.PADDLE_INSET, match.getPaddle(Match.SECOND).getX(), 0.0);
    }

    /**
     * Starting again resets the scores, the clock and the serve.
     */
    @Test
    void testRestart()
    {
        final Settings settings = new Settings();
        settings.cycleMode(1);
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);
        serveFirst(match);
        match.getPaddle(Match.SECOND).aim(30.0);
        assertTrue(runUntil(match, Match.EVENT_GOAL));

        match.start(settings);

        assertEquals(0, match.getFirstScore());
        assertEquals(0.0, match.getTime(), 0.0);
        assertEquals(Match.FIRST, match.getServer());
        assertTrue(match.isServing());
    }

    /**
     * Plays a rally where both paddles follow the ball, until a number of returns of each, and gives the lengths of
     * the paddles at the end.
     *
     * @param match The match, with the ball in play.
     * @param returns The number of returns of player 2 to wait for.
     */
    private static void rally(Match match, int returns)
    {
        final Ball ball = match.getBall();
        int count = 0;
        for (int i = 0; i < LIMIT * 10 && count < returns; i++)
        {
            match.getPaddle(Match.FIRST).aim(ball.getY());
            match.getPaddle(Match.SECOND).aim(ball.getY());
            match.update(STEP);
            if ((match.getEvents() & Match.EVENT_HIT) != 0 && ball.getVelocityX() < 0.0)
            {
                count++;
            }
        }
        assertEquals(returns, count);
    }

    /**
     * The settings give the paddle length and the smoothness: the second paddle is smooth only for a second player.
     */
    @Test
    void testLengthAndSmoothness()
    {
        final Match solo = create(Settings.Mode.SOLO_WALL, Settings.Speed.STANDARD, Settings.Length.SHORT,
                                  Settings.Smoothness.HIGH);
        final Match cpu = create(Settings.Mode.VS_CPU, Settings.Speed.STANDARD, Settings.Length.LONG,
                                 Settings.Smoothness.HIGH);
        final Match duo = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD, Settings.Length.SHRINK,
                                 Settings.Smoothness.HIGH);

        assertEquals(Tuning.SHORT_LENGTH, solo.getPaddle(Match.FIRST).getLength(), 0.0);
        assertEquals(Tuning.LONG_LENGTH, cpu.getPaddle(Match.SECOND).getLength(), 0.0);
        assertEquals(Tuning.SHRINK_START, duo.getPaddle(Match.FIRST).getLength(), 0.0);
        assertTrue(solo.getPaddle(Match.FIRST).isSmooth());
        assertTrue(cpu.getPaddle(Match.FIRST).isSmooth());
        assertFalse(cpu.getPaddle(Match.SECOND).isSmooth());
        assertTrue(duo.getPaddle(Match.SECOND).isSmooth());
    }

    /**
     * The smooth motion of the first paddle accelerates: a key held for one step moves it less than the direct one.
     */
    @Test
    void testSmoothFirstPaddle()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD, Settings.Length.NORMAL,
                                   Settings.Smoothness.HIGH);

        match.getPaddle(Match.FIRST).push(Tuning.KEY_SPEED);
        match.update(STEP);

        final double moved = match.getPaddle(Match.FIRST).getY() - CENTER;
        assertTrue(moved > 0.0);
        assertTrue(moved < Tuning.KEY_SPEED * STEP);
    }

    /**
     * A short paddle misses a ball that a long one returns, at the same distance from the paddle center.
     */
    @Test
    void testLengthChangesReach()
    {
        final Match shortMatch = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD, Settings.Length.SHORT,
                                        Settings.Smoothness.OFF);
        final Match longMatch = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD, Settings.Length.LONG,
                                       Settings.Smoothness.OFF);
        serveFirst(shortMatch);
        serveFirst(longMatch);
        shortMatch.getPaddle(Match.SECOND).aim(CENTER - 24.0);
        longMatch.getPaddle(Match.SECOND).aim(CENTER - 24.0);

        assertTrue(runUntil(shortMatch, Match.EVENT_GOAL));
        assertTrue(runUntil(longMatch, Match.EVENT_HIT));
        assertEquals(1, shortMatch.getFirstScore());
        assertEquals(0, longMatch.getFirstScore());
    }

    /**
     * In the shrink mode a paddle shortens at each of its returns, down to the minimum, and the other one is kept.
     */
    @Test
    void testShrinkAtReturns()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD, Settings.Length.SHRINK,
                                   Settings.Smoothness.OFF);
        final Paddle first = match.getPaddle(Match.FIRST);
        final Paddle second = match.getPaddle(Match.SECOND);
        serveFirst(match);

        rally(match, 1);
        assertEquals(Tuning.SHRINK_START - Tuning.SHRINK_STEP, second.getLength(), 0.0);
        assertEquals(Tuning.SHRINK_START, first.getLength(), 0.0);

        rally(match, 1);
        assertEquals(Tuning.SHRINK_START - 2.0 * Tuning.SHRINK_STEP, second.getLength(), 0.0);
        assertEquals(Tuning.SHRINK_START - Tuning.SHRINK_STEP, first.getLength(), 0.0);

        rally(match, 30);
        assertEquals(Tuning.SHRINK_MIN, first.getLength(), 0.0);
        assertEquals(Tuning.SHRINK_MIN, second.getLength(), 0.0);
        assertFalse(match.isServing());
    }

    /**
     * In the shrink mode both paddles are long again after a point, but not on the winning point.
     */
    @Test
    void testShrinkRestoredAfterPoint()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD, Settings.Length.SHRINK,
                                   Settings.Smoothness.OFF);
        final Paddle second = match.getPaddle(Match.SECOND);

        playPointOfSecond(match);

        assertEquals(1, match.getSecondScore());
        assertEquals(Tuning.SHRINK_START, second.getLength(), 0.0);
        assertEquals(Tuning.SHRINK_START, match.getPaddle(Match.FIRST).getLength(), 0.0);

        for (int point = 2; point <= Tuning.POINTS_TO_WIN; point++)
        {
            playPointOfSecond(match);
        }

        assertTrue(match.isOver());
        assertEquals(Tuning.SHRINK_START - Tuning.SHRINK_STEP, second.getLength(), 0.0);
    }

    /**
     * The winning point reports the end of the match with the goal; the other points report the goal only.
     */
    @Test
    void testEventOver()
    {
        final Match match = create(Settings.Mode.TWO_PLAYERS, Settings.Speed.STANDARD);
        for (int point = 1; point < Tuning.POINTS_TO_WIN; point++)
        {
            playPointOfSecond(match);
            assertEquals(Match.EVENT_GOAL, match.getEvents() & (Match.EVENT_GOAL | Match.EVENT_OVER));
        }

        playPointOfSecond(match);

        assertEquals(Match.EVENT_GOAL | Match.EVENT_OVER, match.getEvents() & (Match.EVENT_GOAL | Match.EVENT_OVER));
        assertTrue(match.isOver());
    }

    /**
     * In the demo the computer plays both paddles: player 1 serves by itself after the delay of the computer, the
     * input of player 1 is not read, both paddles return the ball, and the match goes to its end with no input at all
     * (ADR-0378).
     */
    @Test
    void testDemoPlaysAlone()
    {
        final Match match = create(Settings.Mode.CPU_VS_CPU, Settings.Speed.STANDARD);
        final int delay = (int) Math.ceil(Tuning.CPU_SERVE_DELAY / STEP);
        for (int i = 0; i < delay - 1; i++)
        {
            match.update(STEP);
            assertTrue(match.isServing());
        }
        match.update(STEP);
        match.update(STEP);
        assertFalse(match.isServing());
        assertTrue(match.getBall().getVelocityX() > 0.0);

        boolean firstReturned = false;
        boolean over = false;
        for (int i = 0; i < LIMIT * 50 && !over; i++)
        {
            match.update(STEP);
            if ((match.getEvents() & Match.EVENT_HIT) != 0 && match.getBall().getVelocityX() > 0.0)
            {
                firstReturned = true;
            }
            over = match.isOver();
        }
        assertTrue(firstReturned, "The computer returns the ball as player 1");
        assertTrue(over, "The demo plays a whole match");
        assertEquals(Tuning.POINTS_TO_WIN, Math.max(match.getFirstScore(), match.getSecondScore()));
    }
}
