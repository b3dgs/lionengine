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
package com.b3dgs.lionengine.showcase.ridge.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.EventKind;
import com.b3dgs.lionengine.showcase.ridge.Fixtures;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Skill;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.showcase.ridge.app.input.Controls;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of Windfall Ridge from its menu to the end of a match and back, through the platform, the loop, the
 * scenes and the input state (REQ-DOC-001).
 */
final class GameTest
{
    /** Frames of a charge of half the power, about. */
    private static final int CHARGE = 45;

    /**
     * Waits until the person aims.
     *
     * @param rig The game, a match started.
     */
    private static void awaitTurn(RidgeRig rig)
    {
        final Match match = rig.getPlay().getMatch();
        rig.until(() -> match.getPhase() == Phase.OVER || match.getPhase() == Phase.AIM && match.getCrew() == 0);
    }

    /**
     * A match against the easy computer is played from the menu to its end with the keys, asked for again, paused and
     * left.
     */
    @Test
    void testMatch()
    {
        try (RidgeRig rig = new RidgeRig())
        {
            rig.choose(Options.SKILL);
            rig.tap(Key.LEFT);
            final PlayScene scene = rig.play();
            final Match match = scene.getMatch();
            assertEquals(Phase.READY, match.getPhase());

            awaitTurn(rig);
            final Cart cart = match.getCart(match.getPlayer());
            final double x = cart.getX(1.0);
            rig.hold(cart.isFacingLeft() ? Key.A : Key.D, 20);
            assertTrue(cart.getFuel() < Tuning.FUEL);
            assertNotEquals(x, cart.getX(1.0));
            final double angle = cart.getAngle();
            rig.hold(Key.UP, 10);
            assertTrue(cart.getAngle() > angle);
            rig.tap(Key.E);
            assertEquals(Crop.GRAPES, match.getCrop());

            while (match.getPhase() != Phase.OVER)
            {
                rig.hold(Key.SPACE, CHARGE);
                rig.until(() -> match.getPhase() != Phase.AIM);
                awaitTurn(rig);
            }
            assertFalse(scene.isAgainOffered());
            final int won = match.getWinner() == 0 ? 1 : 0;
            assertEquals(won, rig.getGame().getSettings().getWins(Skill.EASY));

            rig.tap(Key.ENTER);
            assertEquals(Phase.OVER, match.getPhase());
            rig.until(scene::isAgainOffered);
            rig.tap(Key.ENTER);
            assertEquals(Phase.READY, match.getPhase());
            assertEquals(Tuning.CREW_CARTS, match.getLeft(0));

            rig.tap(Key.ESCAPE);
            assertTrue(scene.isPaused());
            rig.tap(Key.ESCAPE);
            assertEquals(Options.PLAY, rig.getMenu().getSelected());
        }
    }

    /**
     * The computer plays a demo to its end; a match won against it is counted, a demo is not.
     */
    @Test
    void testDemo()
    {
        try (RidgeRig rig = new RidgeRig())
        {
            rig.choose(Options.MODE);
            rig.tap(Key.LEFT);
            final PlayScene scene = rig.play();
            rig.until(() -> scene.getMatch().getPhase() == Phase.OVER);
            rig.until(scene::isAgainOffered);
            assertTrue(rig.isShown("play.again", Palette.CREAM));
            for (final Skill skill : Skill.values())
            {
                assertEquals(0, rig.getGame().getSettings().getWins(skill));
            }
            rig.tap(Key.ESCAPE);
            assertEquals(MenuPages.MAIN, rig.getMenu().getPage());
        }
    }

    /**
     * A pause holds the match, tells how to play, and ends with the same key or a confirmation.
     */
    @Test
    void testPause()
    {
        try (RidgeRig rig = new RidgeRig())
        {
            final PlayScene scene = rig.play();
            awaitTurn(rig);
            final double clock = scene.getMatch().getClock();
            rig.getGame().getInput().press(Key.P);
            rig.frames(30);
            rig.getGame().getInput().release(Key.P);
            assertTrue(scene.isPaused());
            assertEquals(clock, scene.getMatch().getClock());
            assertTrue(rig.isShown("help.cart", 0xFFFFF6E0));
            assertTrue(rig.isShown("play.resume", 0xFFFFF6E0));
            rig.tap(Key.P);
            assertFalse(scene.isPaused());
            rig.tap(Key.P);
            rig.tap(Key.ENTER);
            assertFalse(scene.isPaused());
            assertTrue(scene.getMatch().getClock() < clock);
        }
    }

    /**
     * The barrel points at the pointer once it moved, and the left button held charges.
     */
    @Test
    void testMouse()
    {
        try (RidgeRig rig = new RidgeRig())
        {
            final Match match = rig.play().getMatch();
            awaitTurn(rig);
            rig.frames(120);
            final Cart cart = match.getCart(match.getPlayer());
            final double x = rig.getGame().getStage().toFrameX(cart.getX(1.0));
            final double y = rig.getGame().getStage().toFrameY(cart.getY(1.0) + Tuning.PIVOT);
            rig.getGame().getInput().setPointer(0, x + 80.0, y - 80.0, true);
            rig.frames(1);
            assertEquals(45.0, cart.getAngle(), 1.0);
            rig.getGame().getInput().setPointer(0, x - 80.0, y + 20.0, true);
            rig.frames(1);
            assertEquals(Tuning.ANGLE_MOST, cart.getAngle(), 1.0E-6);
            rig.getGame().getInput().press(PointerButton.LEFT);
            rig.frames(20);
            assertTrue(match.isCharging());
            rig.getGame().getInput().release(PointerButton.LEFT);
            rig.frames(1);
            assertEquals(Phase.FLIGHT, match.getPhase());
            assertTrue(Fixtures.find(match, EventKind.FIRE) >= 0);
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
        try (RidgeRig rig = new RidgeRig())
        {
            rig.getPlatform().post(PlatformEvent.Kind.BACKGROUND);
            rig.frames(1);
            assertTrue(rig.getAudio().isOutputPaused());
            rig.getPlatform().post(PlatformEvent.Kind.FOREGROUND);
            rig.frames(1);
            assertFalse(rig.getAudio().isOutputPaused());
        }
        assertTrue(0 < Layers.HUD && Layers.HUD < Layers.VEIL);
        assertTrue(Layers.VEIL < Layers.PANEL && Layers.PANEL < Layers.TEXT);
    }

    /**
     * The game runs on another thread than the one that loaded it, as the desktop loop does: the menu, then a match on
     * a new ground, with shots.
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
            for (int frame = 0; frame < 1500; frame++)
            {
                if (frame == 5)
                {
                    game.getInput().press(Key.ENTER);
                }
                now[0] += RidgeRig.FRAME;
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
        final RidgeRig rig = new RidgeRig();
        final Game game = rig.getGame();
        final int texture = game.getAssets().getWhite().getTexture();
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
