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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the play of the meadow stepped by a script (playtest-bots.md, "Fox Hop's meadow", ADR-0422): its level only, its
 * values after the steps of a frame, its events, its picture.
 */
final class ScriptedPlayTest
{
    /** The steps of a second. */
    private static final int SECOND = 60;
    /** The lives of the default settings. */
    private static final int LIVES = 3;

    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The play, {@code null} when not started. */
    private ScriptedPlay play;

    /**
     * Creates the test.
     */
    ScriptedPlayTest()
    {
        super();
    }

    /**
     * Creates the platform.
     */
    @BeforeEach
    void prepare()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        renderer = new RecordingBackend();
        platform.attach(renderer);
    }

    /**
     * Closes the play.
     */
    @AfterEach
    void close()
    {
        if (play != null)
        {
            play.close();
        }
    }

    /**
     * Starts the play of the meadow.
     *
     * @param level The level.
     * @return The play.
     */
    private ScriptedPlay start(ResourceKey level)
    {
        return ScriptedPlay.start(platform, renderer, Assets.createResources(), level, new Log());
    }

    /**
     * Plays steps with a frame.
     *
     * @param frame The frame.
     * @param steps The steps.
     */
    private void steps(ActionFrame frame, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            play.step(frame);
        }
    }

    /**
     * Test another level refused.
     */
    @Test
    void testRefused()
    {
        final ResourceKey other = new ResourceKey("levels/post.json");

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> start(other));

        assertTrue(exception.getMessage().contains(ScriptedPlay.LEVEL.path()), exception.getMessage());
    }

    /**
     * Test the values of the play: the fox running right with its actions held, jumping, its picture drawn.
     */
    @Test
    void testPlay()
    {
        play = start(ScriptedPlay.LEVEL);
        final ActionFrame frame = new ActionFrame(Game.getActions());
        final double x = play.getX();
        assertFalse(play.isEnded());
        assertEquals(LIVES, play.getLives());

        frame.setDigital(Controls.RUN_RIGHT, true, true, false);
        steps(frame, SECOND);
        frame.setDigital(Controls.RUN_RIGHT, true, false, false);
        steps(frame, SECOND);

        assertTrue(play.getX() > x, () -> String.valueOf(play.getX()));
        assertTrue(play.getY() > 0.0);
        assertTrue(play.isGrounded());
        assertEquals(StageState.PLAYING.name(), play.getState());
        assertFalse(play.isEnded());
        assertEquals(LIVES, play.getLives());
        assertTrue(play.getHealth() > 0);
        assertTrue(play.getCoins() >= 0);
        assertTrue(play.getScore() >= 0);
        assertTrue(play.getTime() > 0.0);
        assertFalse(play.hasEvent("jump"));

        frame.setDigital(Controls.JUMP, true, true, false);
        play.step(frame);

        assertTrue(play.hasEvent("jump"));
        assertFalse(play.isGrounded());
        assertThrows(IllegalArgumentException.class, () -> play.hasEvent("fly"));

        final int frames = renderer.getFrameCount();
        play.draw();
        assertEquals(frames + 1, renderer.getFrameCount());
        assertFalse(renderer.getLastFrame().isEmpty());
    }
}
