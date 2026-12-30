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
package com.b3dgs.lionengine.showcase.coast.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the game played by touch, as on Android (ADR-0145, ADR-0455): a tap in the menu, the five virtual
 * buttons, several fingers, the automatic throttle, the tap that confirms beside the buttons only, the labels in the
 * language of the player, the back key, and the buttons hidden while a gamepad plays.
 */
final class TouchGameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Vertical center of the driving buttons. */
    private static final double BUTTONS_Y = 272.0 + 40.0;
    /** Horizontal center of the button steering left. */
    private static final double LEFT_X = 8.0 + 42.0;
    /** Horizontal center of the button steering right. */
    private static final double RIGHT_X = 100.0 + 42.0;
    /** Horizontal center of the brake button. */
    private static final double BRAKE_X = 548.0 + 42.0;
    /** Horizontal center of the turbo button. */
    private static final double TURBO_X = 456.0 + 42.0;
    /** Horizontal center of the pause button. */
    private static final double PAUSE_X = 592.0 + 20.0;
    /** Vertical center of the pause button. */
    private static final double PAUSE_Y = 8.0 + 16.0;
    /** Middle of the frame, beside every button. */
    private static final double MIDDLE_X = Game.WIDTH / 2.0;
    /** Middle of the row of play in the menu, the third row. */
    private static final double PLAY_ROW_Y = 110.0 + 24.0 * 3 + 6.0;
    /** Number of virtual buttons. */
    private static final long BUTTONS = 5L;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The game. */
    private Game game;
    /** The gamepad slot, disconnected. */
    private FakeDevice pad;

    /**
     * Creates the test.
     */
    TouchGameTest()
    {
        super();
    }

    /**
     * Creates and starts the game played by touch in a full window, the menu shown.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(ScreenMode.FULL_WINDOW, Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()), Assets.createResources());
        game.attach(new FakeAudioBackend(game.getInbox()));
        pad = new FakeDevice(game.getInbox(), new InputState(new BindingsBuilder().build()), 1, false);
        game.attachGamepads(List.<InputDevice>of(pad));
        game.enableTouch();
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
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
     * Puts a finger on the frame, as the touch adapter posts it: the first finger holds the button of the pointer too.
     *
     * @param finger The index of the finger.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void touch(int finger, double x, double y)
    {
        game.getInput().setPointer(finger, x, y, true);
        if (finger == 0)
        {
            game.getInput().press(PointerButton.LEFT);
        }
        game.getControls().advance();
    }

    /**
     * Lifts a finger.
     *
     * @param finger The index of the finger.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void lift(int finger, double x, double y)
    {
        game.getInput().setPointer(finger, x, y, false);
        if (finger == 0)
        {
            game.getInput().release(PointerButton.LEFT);
        }
        game.getControls().advance();
    }

    /**
     * Taps the frame with the first finger through the loop.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void tapAt(double x, double y)
    {
        final InputState input = game.getInput();
        input.setPointer(0, x, y, true);
        input.press(PointerButton.LEFT);
        frames(2);
        input.setPointer(0, x, y, false);
        input.release(PointerButton.LEFT);
        frames(2);
    }

    /**
     * Draws the virtual buttons alone and counts them.
     *
     * @return The number of rectangles on their layer.
     */
    private long countButtons()
    {
        final CommandBuffer commands = game.getCommands();
        commands.clear();
        game.getControls().renderTouch(game);
        long count = 0L;
        final RenderCommand drawn = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, drawn);
            if (drawn.getLayer() == Controls.TOUCH_LAYER)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the number of glyphs of the labels of the virtual buttons.
     *
     * @return The number of glyphs drawn on the text layer.
     */
    private long countGlyphs()
    {
        final long buttons = countButtons();
        return game.getCommands().size() - buttons;
    }

    /**
     * A tap on play starts the race, which draws the five buttons; the menu shows none.
     */
    @Test
    void testMenuTap()
    {
        assertTrue(renderer.getLastFrame()
                           .stream()
                           .filter(command -> command.getLayer() == Controls.TOUCH_LAYER)
                           .noneMatch(command -> command.getAlpha() < 0.3F));

        tapAt(MIDDLE_X, PLAY_ROW_Y);

        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        assertTrue(game.getControls().isTouch());
        assertEquals(BUTTONS, countButtons());
    }

    /**
     * The buttons at the bottom left steer; both held steer straight.
     */
    @Test
    void testSteer()
    {
        final Controls controls = game.getControls();
        touch(0, LEFT_X, BUTTONS_Y);
        assertEquals(-1.0, controls.getSteer());
        touch(1, RIGHT_X, BUTTONS_Y);
        assertEquals(0.0, controls.getSteer());
        lift(0, LEFT_X, BUTTONS_Y);
        assertEquals(1.0, controls.getSteer());
        lift(1, RIGHT_X, BUTTONS_Y);
        assertEquals(0.0, controls.getSteer());
    }

    /**
     * The throttle opens by itself and closes while the brake button is held, a second finger steering meanwhile.
     */
    @Test
    void testThrottleAndBrake()
    {
        final Controls controls = game.getControls();
        assertTrue(controls.isGas());
        assertFalse(controls.isBrake());

        touch(0, LEFT_X, BUTTONS_Y);
        touch(1, BRAKE_X, BUTTONS_Y);
        assertTrue(controls.isBrake());
        assertFalse(controls.isGas());
        assertEquals(-1.0, controls.getSteer());

        lift(1, BRAKE_X, BUTTONS_Y);
        assertTrue(controls.isGas());
    }

    /**
     * The turbo and the pause buttons act once per touch.
     */
    @Test
    void testTurboAndPause()
    {
        final Controls controls = game.getControls();
        touch(0, TURBO_X, BUTTONS_Y);
        assertTrue(controls.wasTurbo());
        assertFalse(controls.wasPause());
        controls.advance();
        assertFalse(controls.wasTurbo());
        lift(0, TURBO_X, BUTTONS_Y);

        touch(0, PAUSE_X, PAUSE_Y);
        assertTrue(controls.wasPause());
        assertFalse(controls.wasTurbo());
        controls.advance();
        assertFalse(controls.wasPause());
    }

    /**
     * A tap on a button is no confirmation; a tap beside them is one, once, even by another finger while the first one
     * holds a button, and even shorter than a step.
     */
    @Test
    void testConfirm()
    {
        final Controls controls = game.getControls();
        for (final double x : new double[]
        {
            LEFT_X, RIGHT_X, TURBO_X, BRAKE_X
        })
        {
            touch(0, x, BUTTONS_Y);
            assertFalse(controls.wasConfirm());
            lift(0, x, BUTTONS_Y);
            assertFalse(controls.wasConfirm());
        }
        touch(0, PAUSE_X, PAUSE_Y);
        assertFalse(controls.wasConfirm());

        touch(1, MIDDLE_X, BUTTONS_Y);
        assertTrue(controls.wasConfirm());
        controls.advance();
        assertFalse(controls.wasConfirm());
        lift(1, MIDDLE_X, BUTTONS_Y);
        lift(0, PAUSE_X, PAUSE_Y);

        game.getInput().press(PointerButton.LEFT);
        lift(0, MIDDLE_X, PAUSE_Y);
        assertTrue(controls.wasConfirm());
    }

    /**
     * The back key of Android pauses the race, then goes back to the menu, and quits from the main menu: the loop
     * stops.
     */
    @Test
    void testBack()
    {
        tapAt(MIDDLE_X, PLAY_ROW_Y);
        game.getInput().press(Key.BACK);
        frames(1);
        game.getInput().release(Key.BACK);
        frames(1);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        game.getInput().press(Key.BACK);
        frames(1);
        game.getInput().release(Key.BACK);
        frames(1);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());

        game.getInput().press(Key.BACK);
        frames(1);
        assertThrows(IllegalStateException.class, platform::iterate);
    }

    /**
     * The labels follow the language of the player.
     */
    @Test
    void testLabels()
    {
        assertEquals("<>BRAKETURBOII".length(), countGlyphs());
        game.getStrings().setLanguage(Language.GERMAN);
        assertEquals("<>BREMSETURBOII".length(), countGlyphs());
    }

    /**
     * While a gamepad is connected the buttons are hidden and do nothing, the throttle is its own, and a tap where they
     * were confirms; unplugged, they come back.
     */
    @Test
    void testGamepadPlays()
    {
        final Controls controls = game.getControls();
        pad.connect();
        frames(1);
        assertEquals(0L, countButtons());
        assertTrue(controls.isTouch());
        assertFalse(controls.isGas());

        touch(0, LEFT_X, BUTTONS_Y);
        assertEquals(0.0, controls.getSteer());
        assertTrue(controls.wasConfirm());
        lift(0, LEFT_X, BUTTONS_Y);

        pad.disconnect();
        frames(1);
        assertEquals(BUTTONS, countButtons());
        assertTrue(controls.isGas());
    }
}
