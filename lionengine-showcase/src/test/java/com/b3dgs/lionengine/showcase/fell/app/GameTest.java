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
package com.b3dgs.lionengine.showcase.fell.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.app.input.Controls;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of Crimson Fell from its menu to the end of a match and back, through the platform, the loop, the
 * scenes, the input state and the fake audio backend (REQ-DOC-001, ADR-0504).
 */
final class GameTest
{
    /** Frames between two blows of the scripted player. */
    private static final int BLOW = 24;

    /**
     * Plays the crimson soldier without skill: it walks on its opponent and strikes, until the match ends.
     *
     * @param rig The game, a match started.
     */
    private static void playToEnd(FellRig rig)
    {
        final Duel duel = rig.getPlay().getBout().getDuel();
        rig.getGame().getInput().press(Key.D);
        while (duel.getPhase() != Phase.MATCH_END)
        {
            rig.tap(Key.F);
            rig.frames(BLOW);
        }
        rig.getGame().getInput().release(Key.D);
    }

    /**
     * A match against the computer is played from the menu to its end, asked for again, left, and the settings are
     * kept.
     */
    @Test
    void testMatch()
    {
        try (FellRig rig = new FellRig())
        {
            rig.choose(Options.DIFFICULTY);
            rig.tap(Key.LEFT);
            assertEquals(Difficulty.EASY, rig.getGame().getSettings().getDifficulty());

            final PlayScene scene = rig.play();
            final Duel duel = scene.getBout().getDuel();
            assertEquals(Phase.INTRO, duel.getPhase());
            playToEnd(rig);
            assertNotNull(duel.getMatchWinner());
            assertEquals(2, duel.getWins(duel.getMatchWinner()));

            rig.until(scene::isAgainOffered);
            rig.tap(Key.ENTER);
            assertEquals(Phase.INTRO, duel.getPhase());
            assertEquals(0, duel.getWins(Side.LEFT) + duel.getWins(Side.RIGHT));

            rig.tap(Key.ESCAPE);
            rig.tap(Key.ESCAPE);
            assertEquals(Options.PLAY, rig.getMenu().getSelected());
            assertEquals(Difficulty.EASY, rig.getGame().getSettings().getDifficulty());
        }
    }

    /**
     * The game declares its actions for the editor.
     */
    @Test
    void testActions()
    {
        assertEquals(Controls.getActions(), Game.getActions());
        assertFalse(Game.getActions().isEmpty());
    }

    /**
     * The application in the background pauses the output of the audio, and the layers of the parts do not overlap.
     */
    @Test
    void testBackground()
    {
        try (FellRig rig = new FellRig())
        {
            rig.getPlatform().post(PlatformEvent.Kind.BACKGROUND);
            rig.frames(1);
            assertTrue(rig.getAudio().isOutputPaused());
            rig.getPlatform().post(PlatformEvent.Kind.FOREGROUND);
            rig.frames(1);
            assertFalse(rig.getAudio().isOutputPaused());
        }
        assertTrue(Layers.BACK < Layers.FIGURES && Layers.FIGURES < Layers.FRONT && Layers.FRONT < Layers.HUD);
        assertTrue(Layers.HUD < Layers.VEIL && Layers.VEIL < Layers.PANEL && Layers.PANEL < Layers.TEXT);
    }

    /**
     * The game runs on another thread than the one that loaded it, as the desktop loop does.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testRuntimeThread() throws InterruptedException
    {
        final HeadlessPlatform platform = new HeadlessPlatform(Game.WIDTH,
                                                               Game.HEIGHT,
                                                               DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                               new Log().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        renderer.keepLastFrames(1);
        platform.attach(renderer);
        final long[] now = new long[1];
        final Game game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()));
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread runtime = new Thread(() ->
        {
            game.start();
            for (int frame = 0; frame < 400; frame++)
            {
                if (frame == 5)
                {
                    game.getInput().press(Key.ENTER);
                }
                now[0] += FellRig.FRAME;
                platform.iterate();
            }
            assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        });
        runtime.setUncaughtExceptionHandler((thread, exception) -> failure.set(exception));
        runtime.start();
        runtime.join();
        game.close();

        assertNull(failure.get());
    }

    /**
     * Quit stops the loop; closing the game releases its images.
     */
    @Test
    void testQuit()
    {
        final FellRig rig = new FellRig();
        final Game game = rig.getGame();
        final int texture = game.getAssets().getWhite().getTexture();
        assertSame(game.getAttract(), game.getAttract());
        assertTrue(rig.getRenderer().isAlive(texture));
        rig.choose(Options.QUIT);
        game.getInput().press(Key.ENTER);
        rig.frames(1);
        final HeadlessPlatform platform = rig.getPlatform();
        assertThrows(IllegalStateException.class, platform::iterate);

        rig.close();

        assertFalse(rig.getRenderer().isAlive(texture));
    }
}
