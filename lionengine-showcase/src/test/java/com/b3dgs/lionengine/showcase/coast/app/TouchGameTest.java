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

import java.util.function.Predicate;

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
 * Headless tests of the game played by touch, as on Android (ADR-0145, ADR-0455): a tap in the menu, the stick of
 * the left thumb, the three virtual buttons, several fingers, the automatic throttle, the tap that confirms beside the
 * buttons only, the labels in the language of the player, the back key, and the buttons hidden while a gamepad plays.
 */
final class TouchGameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Vertical center of the driving buttons. */
    private static final double BUTTONS_Y = 272.0 + 40.0;
    /** Place of the left thumb, beside the picture. */
    private static final double THUMB_X = -60.0;
    /** Way of the left thumb at the end of its stick. */
    private static final double WAY = 36.0;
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
    private static final long BUTTONS = 3L;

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
     * Draws the controls of the touch screen alone and counts the buttons, drawn with the white image of the game.
     *
     * @return The number of rectangles on their layer.
     */
    private long countButtons()
    {
        final CommandBuffer commands = game.getCommands();
        commands.clear();
        game.getControls().renderTouch(game);
        final int white = game.getAssets().getWhite().getTexture();
        return count(drawn -> drawn.getLayer() == Controls.TOUCH_LAYER && drawn.getTexture() == white);
    }

    /**
     * Counts the commands of the buffer that a test accepts.
     *
     * @param test The test.
     * @return Their number.
     */
    private long count(Predicate<RenderCommand> test)
    {
        final CommandBuffer commands = game.getCommands();
        final RenderCommand drawn = new RenderCommand();
        long count = 0L;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, drawn);
            if (test.test(drawn))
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
        countButtons();
        return count(drawn -> drawn.getLayer() > Controls.TOUCH_LAYER);
    }

    /**
     * A tap on play starts the race, which draws the buttons; the menu shows none.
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
     * Slides the left thumb beside the picture, through a step.
     *
     * @param x The horizontal position.
     * @param touching {@code true} while it touches.
     */
    private void thumb(double x, boolean touching)
    {
        game.getInput().setPointer(2, x, BUTTONS_Y, false, touching);
        game.getControls().advance();
    }

    /**
     * The left thumb steers as far as it goes, from where it landed, and goes back from where it stopped.
     */
    @Test
    void testSteer()
    {
        final Controls controls = game.getControls();
        thumb(THUMB_X, true);
        assertEquals(0.0, controls.getSteer());
        thumb(THUMB_X - 2.0 * WAY, true);
        assertEquals(-1.0, controls.getSteer(), 1.0e-9);
        thumb(THUMB_X, true);
        assertEquals(1.0, controls.getSteer(), 1.0e-9);
        thumb(THUMB_X, false);
        assertEquals(0.0, controls.getSteer());
    }

    /**
     * The driving buttons are held from above them and from the border.
     */
    @Test
    void testReach()
    {
        final Controls controls = game.getControls();
        touch(0, TURBO_X, 200.0);
        assertTrue(controls.wasTurbo());
        game.getInput().setPointer(1, Game.WIDTH + 50.0, BUTTONS_Y, false, true);
        controls.advance();
        assertTrue(controls.isBrake());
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

        thumb(THUMB_X, true);
        thumb(THUMB_X - WAY, true);
        touch(1, BRAKE_X, BUTTONS_Y);
        assertTrue(controls.isBrake());
        assertFalse(controls.isGas());
        assertEquals(-1.0, controls.getSteer(), 1.0e-9);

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
            TURBO_X, BRAKE_X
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
        assertEquals("BRAKETURBOII".length(), countGlyphs());
        game.getStrings().setLanguage(Language.GERMAN);
        assertEquals("BREMSETURBOII".length(), countGlyphs());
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

        touch(0, TURBO_X, BUTTONS_Y);
        assertFalse(controls.wasTurbo());
        assertEquals(0.0, controls.getSteer());
        assertTrue(controls.wasConfirm());
        lift(0, TURBO_X, BUTTONS_Y);

        pad.disconnect();
        frames(1);
        assertEquals(BUTTONS, countButtons());
        assertTrue(controls.isGas());
    }
}
