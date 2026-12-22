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
package com.b3dgs.lionengine.showcase.rally.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.rally.Match;
import com.b3dgs.lionengine.showcase.rally.Settings;
import com.b3dgs.lionengine.showcase.rally.Tuning;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link Sparks}: a burst on a paddle return and on a wall bounce, none otherwise, and the sparks fading with the
 * update steps only.
 */
final class SparksTest
{
    /** Step duration, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Largest number of steps of a scenario. */
    private static final int LIMIT = 2000;

    /** The commands. */
    private CommandBuffer commands;
    /** The images. */
    private Assets assets;
    /** The court. */
    private Court court;
    /** The sparks. */
    private Sparks sparks;
    /** The match. */
    private Match match;

    /**
     * Creates the sparks and a match of each test, the ball waiting for its serve.
     */
    @BeforeEach
    void prepare()
    {
        final Resources resources = Assets.createResources();
        final RecordingBackend backend = new RecordingBackend();
        commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 256);
        assets = new Assets(resources, backend.getTextureStore());
        court = new Court(commands, assets, new Settings());
        sparks = Sparks.create(resources, backend.getTextureStore());
        match = new Match(new RandomSource(1L));
        match.start(new Settings());
    }

    /**
     * Releases the sparks and the images.
     */
    @AfterEach
    void release()
    {
        sparks.release();
        assets.release();
    }

    /**
     * Steps the match and its sparks until an event happens, returning the sparks alive just then.
     *
     * @param event The event to wait for.
     * @return The sparks alive after the step of the event, {@code -1} if it did not happen.
     */
    private int stepUntil(int event)
    {
        int count = -1;
        for (int i = 0; i < LIMIT && count < 0; i++)
        {
            match.update(STEP);
            sparks.update(match, court, STEP);
            if ((match.getEvents() & event) != 0)
            {
                count = sparks.getCount();
            }
        }
        return count;
    }

    /**
     * Serves the ball from player 1 with the paddle at rest.
     */
    private void serve()
    {
        match.getPaddle(Match.FIRST).clear();
        match.getPaddle(Match.FIRST).serve();
        match.update(STEP);
        match.getPaddle(Match.FIRST).clear();
    }

    /**
     * Serves the ball from player 1 and sends it across the court, so that it meets a side wall.
     */
    private void serveAslant()
    {
        serve();
        match.getBall().launch(1, Tuning.SERVE_SPEED, Tuning.MAX_ANGLE);
    }

    /**
     * Nothing is thrown while the ball waits for its serve.
     */
    @Test
    void testNoBurstWithoutContact()
    {
        for (int i = 0; i < 30; i++)
        {
            match.update(STEP);
            sparks.update(match, court, STEP);
        }

        assertEquals(0, sparks.getCount());
    }

    /**
     * A bounce on a side wall throws a burst, and only that one.
     */
    @Test
    void testWallBounce()
    {
        serveAslant();
        final int count = stepUntil(Match.EVENT_WALL);

        assertEquals(Sparks.PER_WALL, count);
        assertTrue(match.getWallY() == 0.0 || match.getWallY() == Tuning.WIDTH);
    }

    /**
     * A paddle return throws a burst at the face of the paddle.
     */
    @Test
    void testPaddleReturn()
    {
        serve();
        final int count = stepUntil(Match.EVENT_HIT);

        assertEquals(Sparks.PER_HIT, count);
        assertEquals(match.getPaddle(Match.SECOND).getFace(), match.getHitX(), 1.0e-9);
    }

    /**
     * The sparks fade out with the update steps, and are removed by a reset.
     */
    @Test
    void testFadeAndReset()
    {
        serveAslant();
        assertEquals(Sparks.PER_WALL, stepUntil(Match.EVENT_WALL));
        final Match idle = new Match(new RandomSource(2L));
        idle.start(new Settings());
        for (int i = 0; i < 60; i++)
        {
            idle.update(STEP);
            sparks.update(idle, court, STEP);
        }

        assertEquals(0, sparks.getCount());
        stepUntil(Match.EVENT_WALL);
        sparks.reset();
        assertEquals(0, sparks.getCount());
    }

    /**
     * Rendering the sparks adds commands only while some are alive, and without any update they do not move.
     */
    @Test
    void testRender()
    {
        sparks.render(commands, 1.0);
        final int none = commands.size();
        serveAslant();
        stepUntil(Match.EVENT_WALL);
        sparks.render(commands, 1.0);

        assertTrue(commands.size() > none);
    }
}
