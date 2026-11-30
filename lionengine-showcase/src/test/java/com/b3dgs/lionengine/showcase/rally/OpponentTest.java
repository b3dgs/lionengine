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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;

/**
 * Test {@link Opponent}: the prediction of the ball with and without bounces, the movement of the paddle, the serve
 * delay and a hard computer in a match.
 */
final class OpponentTest
{
    /** Step duration, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Position along the court where the ball center is held in these tests. */
    private static final double START_X = 24.0;
    /** Position along the court of the paddle of player 2, where the ball is predicted. */
    private static final double TARGET_X = 297.0;
    /** Distance along the court from the start to the target. */
    private static final double DISTANCE = TARGET_X - START_X;
    /** Center of the court across. */
    private static final double CENTER = 120.0;
    /** Precision of the predictions. */
    private static final double DELTA = 1.0e-6;

    /** The ball. */
    private Ball ball;
    /** The paddle of player 2. */
    private Paddle paddle;
    /** The opponent. */
    private Opponent opponent;

    /**
     * Creates the ball, the paddle and the opponent of each test.
     */
    @BeforeEach
    void prepare()
    {
        ball = new Ball();
        paddle = new Paddle(Tuning.LENGTH - Tuning.PADDLE_INSET, -1);
        opponent = new Opponent(new RandomSource(1L));
    }

    /**
     * Launches the ball toward player 2 from the start position.
     *
     * @param y The position across the court.
     * @param angle The angle in degrees.
     */
    private void launch(double y, double angle)
    {
        ball.hold(START_X, y);
        ball.launch(1, Tuning.SERVE_SPEED, angle);
    }

    /**
     * A straight ball reaches the target at its own position.
     */
    @Test
    void testPredictStraight()
    {
        launch(CENTER, 0.0);

        assertEquals(CENTER, Opponent.predict(ball, TARGET_X), DELTA);
    }

    /**
     * An oblique ball with no bounce reaches the target by a plain extrapolation.
     */
    @Test
    void testPredictNoBounce()
    {
        launch(CENTER, 10.0);

        assertEquals(CENTER + DISTANCE * Math.tan(Math.toRadians(10.0)), Opponent.predict(ball, TARGET_X), DELTA);
    }

    /**
     * A ball going toward a larger y bounces once on the wall at {@code WIDTH - BALL_RADIUS}.
     */
    @Test
    void testPredictBounceHigh()
    {
        launch(CENTER, 30.0);
        final double wall = Tuning.WIDTH - Tuning.BALL_RADIUS;
        final double unfolded = CENTER + DISTANCE * Math.tan(Math.toRadians(30.0));

        assertEquals(wall - (unfolded - wall), Opponent.predict(ball, TARGET_X), DELTA);
        assertEquals(194.4, Opponent.predict(ball, TARGET_X), 0.1);
    }

    /**
     * A ball going toward a smaller y bounces once on the wall at {@code BALL_RADIUS}.
     */
    @Test
    void testPredictBounceLow()
    {
        launch(CENTER, -30.0);
        final double unfolded = CENTER - DISTANCE * Math.tan(Math.toRadians(30.0));

        assertEquals(Tuning.BALL_RADIUS - (unfolded - Tuning.BALL_RADIUS), Opponent.predict(ball, TARGET_X), DELTA);
        assertEquals(45.6, Opponent.predict(ball, TARGET_X), 0.1);
    }

    /**
     * A steep ball bounces on both walls.
     */
    @Test
    void testPredictTwoBounces()
    {
        launch(CENTER, 60.0);

        assertEquals(128.9, Opponent.predict(ball, TARGET_X), 0.1);
    }

    /**
     * The paddle waits for the reaction time, then goes toward the predicted point within the aiming error.
     */
    @Test
    void testPlayFollowsPrediction()
    {
        final double start = 60.0;
        final double goal = 200.0;
        paddle.steer(start, 1000.0, 1.0);
        launch(goal, 0.0);
        opponent.reset(Settings.Difficulty.NORMAL);

        for (int i = 0; i < 10; i++)
        {
            opponent.play(paddle, ball, 1.0, STEP);
            assertEquals(start, paddle.getY(), 0.0);
        }
        for (int i = 0; i < 100; i++)
        {
            opponent.play(paddle, ball, 1.0, STEP);
        }

        assertEquals(goal, paddle.getY(), Tuning.NORMAL_ERROR);
    }

    /**
     * The paddle moves at most at the speed of the difficulty, scaled by the game speed factor.
     */
    @Test
    void testPlaySpeedLimit()
    {
        final double start = 60.0;
        paddle.steer(start, 1000.0, 1.0);
        launch(200.0, 0.0);
        opponent.reset(Settings.Difficulty.HARD);

        for (int i = 0; i < 4; i++)
        {
            opponent.play(paddle, ball, Tuning.FAST_FACTOR, STEP);
        }
        final double before = paddle.getY();
        opponent.play(paddle, ball, Tuning.FAST_FACTOR, STEP);

        assertEquals(Tuning.HARD_SPEED * Tuning.FAST_FACTOR * STEP, paddle.getY() - before, DELTA);
    }

    /**
     * The paddle goes back to the center when the ball goes away.
     */
    @Test
    void testPlayBackToCenter()
    {
        final double start = 40.0;
        paddle.steer(start, 1000.0, 1.0);
        launch(200.0, 0.0);
        ball.launch(-1, Tuning.SERVE_SPEED, 0.0);
        opponent.reset(Settings.Difficulty.EASY);

        for (int i = 0; i < 100; i++)
        {
            opponent.play(paddle, ball, 1.0, STEP);
        }

        assertEquals(CENTER, paddle.getY(), DELTA);
    }

    /**
     * The computer is ready to serve once the delay elapsed since the preparation of the serve.
     */
    @Test
    void testReadyToServe()
    {
        opponent.reset(Settings.Difficulty.NORMAL);
        opponent.prepareServe();

        assertFalse(opponent.isReadyToServe(Tuning.CPU_SERVE_DELAY / 2.0));
        assertFalse(opponent.isReadyToServe(Tuning.CPU_SERVE_DELAY / 4.0));
        assertTrue(opponent.isReadyToServe(Tuning.CPU_SERVE_DELAY / 2.0));
    }

    /**
     * A hard computer returns a straight ball served by player 1: the ball comes back toward player 1.
     */
    @Test
    void testHardReturnsServe()
    {
        final Settings settings = new Settings();
        settings.cycleDifficulty(1);
        final Match match = new Match(new RandomSource(7L));
        match.start(settings);
        match.getPaddle(Match.FIRST).serve();
        int returns = 0;

        for (int i = 0; i < 400; i++)
        {
            match.update(STEP);
            if ((match.getEvents() & Match.EVENT_HIT) != 0 && match.getBall().getX() > Tuning.LENGTH / 2.0
                && match.getBall().getVelocityX() < 0.0)
            {
                returns++;
            }
        }

        assertTrue(returns > 0);
    }
}
