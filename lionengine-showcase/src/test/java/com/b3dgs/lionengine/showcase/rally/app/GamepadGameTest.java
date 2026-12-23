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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.rally.Match;
import com.b3dgs.lionengine.showcase.rally.Paddle;
import com.b3dgs.lionengine.showcase.rally.Settings;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays Neon Rally with two gamepads in the slots of the desktop adapter (here fake devices), and with the CRT offered:
 * the gamepads drive the menu and the paddles, hot-plug included, and the CRT settings appear and request the filter
 * (REQ-IN-002, REQ-IN-004, REQ-IN-005, REQ-FILTER-001, REQ-FILTER-005, ADR-0138).
 */
final class GamepadGameTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Seed of the computer. */
    private static final long SEED = 42L;
    /** Index of the first gamepad slot. */
    private static final int FIRST = 1;
    /** Index of the second gamepad slot. */
    private static final int SECOND = 2;
    /** Index of the third gamepad slot, which plays for no seat. */
    private static final int THIRD = 3;

    /** Time of the clock of the loop. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer, which implements the CRT. */
    private RecordingBackend renderer;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;
    /** Gamepad slots, disconnected. */
    private List<FakeDevice> pads;

    /**
     * Creates and starts the game with three gamepad slots.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        renderer = new RecordingBackend(OutputFilter.CRT);
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()), SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        final InputState idle = new InputState(new BindingsBuilder().build());
        pads = List.of(new FakeDevice(game.getInbox(), idle, FIRST, false),
                       new FakeDevice(game.getInbox(), idle, SECOND, false),
                       new FakeDevice(game.getInbox(), idle, THIRD, false));
        game.attachGamepads(List.<InputDevice>copyOf(pads));
        game.start();
        frames(2);
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Runs frames, one update step each.
     *
     * @param count The number of frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Presses and releases a button of a gamepad, with a frame after each.
     *
     * @param pad The gamepad.
     * @param code The button.
     */
    private void tap(FakeDevice pad, int code)
    {
        pad.press(code);
        frames(1);
        pad.release(code);
        frames(1);
    }

    /**
     * Returns the rules of the match.
     *
     * @return The match.
     */
    private Match getMatch()
    {
        return assertInstanceOf(MatchScene.class, game.getScenes().getActive()).getMatch();
    }

    /**
     * Plugging a gamepad in or out is told by the label of the menu seats, and the first gamepad drives the menu: the
     * D-pad moves (a sound), {@code A} starts the match on {@code PLAY}, {@code A} serves, {@code B} goes back.
     */
    @Test
    void testMenuAndHotPlug()
    {
        assertEquals("PAD 1: OFF   PAD 2: OFF", game.getControls().getSeats().getLabel(game.getStrings()));
        pads.get(0).connect();
        frames(1);
        assertEquals("PAD 1: ON   PAD 2: OFF", game.getControls().getSeats().getLabel(game.getStrings()));
        pads.get(1).connect();
        frames(1);
        pads.get(0).disconnect();
        frames(1);
        assertEquals("PAD 1: OFF   PAD 2: ON", game.getControls().getSeats().getLabel(game.getStrings()));
        pads.get(0).connect();
        frames(1);

        final int played = audio.getPlayed().size();
        tap(pads.get(0), GamepadButton.DPAD_DOWN);
        assertEquals(played + 1, audio.getPlayed().size());
        tap(pads.get(0), GamepadButton.DPAD_UP);

        tap(pads.get(0), GamepadButton.A);
        final Match match = getMatch();
        assertTrue(match.isServing());
        tap(pads.get(0), GamepadButton.A);
        assertFalse(match.isServing());

        tap(pads.get(0), GamepadButton.B);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * The left stick of the first gamepad moves the paddle of player 1 along the axis of the view, in proportion to its
     * tilt; the D-pad moves it too; a gamepad unplugged while held stops it.
     */
    @Test
    void testFirstPaddle()
    {
        pads.get(0).connect();
        frames(1);
        tap(pads.get(0), GamepadButton.A);
        final Paddle paddle = getMatch().getPaddle(Match.FIRST);
        final double start = paddle.getY();

        pads.get(0).axis(GamepadAxis.LEFT_Y, 1.0);
        frames(20);
        final double moved = paddle.getY();
        assertTrue(moved > start);

        pads.get(0).disconnect();
        frames(40);
        final double stopped = paddle.getY();
        frames(20);
        assertEquals(stopped, paddle.getY(), 1.0E-9);

        pads.get(0).connect();
        pads.get(0).axis(GamepadAxis.LEFT_Y, 0.0);
        frames(1);
        pads.get(0).press(GamepadButton.DPAD_UP);
        frames(20);
        assertTrue(paddle.getY() < stopped);
    }

    /**
     * In the vertical view the stick moves the paddle along the other axis, and the view is switched with {@code Y}.
     */
    @Test
    void testVerticalView()
    {
        pads.get(0).connect();
        frames(1);
        tap(pads.get(0), GamepadButton.A);
        tap(pads.get(0), GamepadButton.Y);
        assertEquals(Settings.View.VERTICAL, game.getSettings().getView());
        final Paddle paddle = getMatch().getPaddle(Match.FIRST);
        final double start = paddle.getY();

        pads.get(0).axis(GamepadAxis.LEFT_Y, 1.0);
        frames(20);
        assertEquals(start, paddle.getY(), 0.0);

        pads.get(0).axis(GamepadAxis.LEFT_Y, 0.0);
        pads.get(0).axis(GamepadAxis.LEFT_X, -1.0);
        frames(20);
        assertTrue(paddle.getY() < start);
    }

    /**
     * Two players: the second gamepad moves and serves for player 2, the first one only for player 1, the third plays
     * for nobody.
     */
    @Test
    void testTwoPlayers()
    {
        game.getSettings().cycleMode(1);
        for (final FakeDevice pad : pads)
        {
            pad.connect();
        }
        frames(1);
        tap(pads.get(0), GamepadButton.A);
        final Match match = getMatch();
        final double first = match.getPaddle(Match.FIRST).getY();
        final double second = match.getPaddle(Match.SECOND).getY();

        pads.get(1).axis(GamepadAxis.LEFT_Y, 1.0);
        pads.get(2).axis(GamepadAxis.LEFT_Y, -1.0);
        frames(20);

        assertTrue(match.getPaddle(Match.SECOND).getY() > second);
        assertEquals(first, match.getPaddle(Match.FIRST).getY(), 1.0E-9);

        tap(pads.get(0), GamepadButton.A);
        assertFalse(match.isServing());
    }

    /**
     * The CRT settings are left out without {@code enableCrt}; with it they follow the display option, dimmed while the
     * CRT is off, and the display requests the CRT filter and gives its parameters to the renderer.
     */
    @Test
    void testCrt()
    {
        assertFalse(game.getDisplay().hasCrt());
        assertFalse(Options.CRT.isAvailable(game));
        game.enableCrt();
        assertTrue(game.getDisplay().hasCrt());
        assertTrue(Options.CRT.isAvailable(game));
        assertEquals("OFF", Options.CRT.getValue(game));
        assertFalse(Options.SCANLINES.isActive(game));

        Options.CRT.change().accept(game, 1);
        frames(2);
        assertEquals("ON", Options.CRT.getValue(game));
        assertTrue(Options.SCANLINES.isActive(game));
        assertEquals(List.of(OutputFilter.CRT), platform.getEffectiveResult().effective().filters());

        assertEquals("30%", Options.SCANLINES.getValue(game));
        Options.SCANLINES.change().accept(game, 1);
        assertEquals("40%", Options.SCANLINES.getValue(game));
        assertEquals(0.4F, renderer.getParameter(OutputFilter.CRT, "scanline"), 0.0F);
        Options.CURVATURE.change().accept(game, -1);
        assertEquals("2%", Options.CURVATURE.getValue(game));
        assertEquals(0.02F, renderer.getParameter(OutputFilter.CRT, "curvature"), 0.0F);

        Options.CRT.change().accept(game, 1);
        frames(2);
        assertTrue(platform.getEffectiveResult().effective().filters().isEmpty());
    }

    /**
     * With the CRT offered the options page lists the CRT after the resolution, which opens the CRT page with its
     * switch, its four parameters and the way back; without it the CRT is left out.
     */
    @Test
    void testCrtPage()
    {
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        menu.open(MenuScene.OPTIONS);
        frames(1);
        final int without = menu.size();
        game.enableCrt();
        frames(1);

        assertEquals(without + 1, menu.size());
        final int crt = Options.offered(game, MenuScene.OPTIONS).indexOf(Options.CRT);
        assertEquals(Options.offered(game, MenuScene.OPTIONS).indexOf(Options.RESOLUTION) + 1, crt);
        assertEquals("CRT", menu.getLabel(crt));
        pads.get(0).connect();
        frames(1);
        for (int i = 0; i < crt && menu.getSelected() != Options.CRT; i++)
        {
            tap(pads.get(0), GamepadButton.DPAD_DOWN);
        }
        assertEquals(Options.CRT, menu.getSelected());

        Options.CRT.action().accept(game, menu);
        assertEquals(MenuScene.CRT, menu.getPage());
        assertEquals(6, menu.size());
        assertEquals("ENABLED", menu.getLabel(0));
        assertEquals("VIGNETTE", menu.getLabel(4));
        assertFalse(menu.isActive(1));
        Options.ENABLED.change().accept(game, 1);
        frames(1);
        assertTrue(menu.isActive(1));

        menu.back();
        assertEquals(MenuScene.OPTIONS, menu.getPage());
        assertEquals(Options.CRT, menu.getSelected());
    }

    /**
     * The menu of a game created before {@code enableCrt}, as the launcher does it, lists the CRT on its options page
     * once it is entered again; it starts on its main page again, its choice on play (the only way out of the menu is
     * the play option of its main page).
     */
    @Test
    void testMenuListsCrtAfterEnableCrt()
    {
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        menu.open(MenuScene.OPTIONS);
        frames(1);
        final int without = menu.size();

        game.enableCrt();
        game.showMatch();
        frames(2);
        game.showMenu();
        frames(2);

        final MenuScene again = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(MenuScene.MAIN, again.getPage());
        assertEquals(Options.PLAY, again.getSelected());
        again.open(MenuScene.OPTIONS);
        frames(1);
        assertEquals(without + 1, again.size());
        assertEquals(Options.SMOOTHNESS, again.getSelected());
    }
}
