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
package com.b3dgs.lionengine.showcase.nebula.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.nebula.Kind;
import com.b3dgs.lionengine.showcase.nebula.Stage;
import com.b3dgs.lionengine.showcase.nebula.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of Star Moth played by touch (ADR-0640): the moth goes the way of a finger, beside the picture too, fires while
 * the finger stays, and the button pauses.
 */
final class TouchGameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the waves. */
    private static final long SEED = 3L;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    TouchGameTest()
    {
        super();
    }

    /**
     * Creates and starts the game on the headless platform with the capture, the menu shown.
     */
    @BeforeEach
    void start()
    {
        final RecordingBackend renderer = new RecordingBackend(OutputFilter.NONE);
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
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
     * Runs frames, one update step each.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
            audio.advance(FakeAudioBackend.PULL_FRAMES);
        }
    }

    /**
     * Presses and releases a key.
     *
     * @param code The key.
     */
    private void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(1);
        input.release(code);
        frames(1);
    }

    /**
     * Starts a flight and waits for the end of the ready pause, the waves stopped.
     *
     * @return The stage.
     */
    private Stage play()
    {
        tap(Key.ENTER);
        final Stage stage = assertInstanceOf(PlayScene.class, game.getScenes().getActive()).getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        stage.getSky().addFoe(Kind.ROCK, 100.0, 5.0, 0.0, 0.0);
        stage.setTime(Tuning.FLIGHT_TIME);
        frames(1);
        return stage;
    }

    /**
     * Returns the position of the moth.
     *
     * @param stage The stage.
     * @return The position.
     */
    private static Transformable moth(Stage stage)
    {
        return stage.getSky().getMothPosition();
    }

    /**
     * Moves the first finger, or lifts it, and runs frames.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param touching {@code true} while it touches.
     */
    private void finger(double x, double y, boolean touching)
    {
        final InputState input = game.getInput();
        input.setPointer(0, x, y, touching && x < Game.WIDTH, touching);
        if (touching)
        {
            input.press(PointerButton.LEFT);
        }
        else
        {
            input.release(PointerButton.LEFT);
        }
        frames(10);
    }

    /**
     * The moth stays where it is when the finger lands beside the picture, then goes its way, a little further.
     */
    @Test
    void testFinger()
    {
        final Stage stage = play();
        final double x = moth(stage).getX();
        final double y = moth(stage).getY();
        finger(Game.WIDTH + 60.0, 200.0, true);
        assertEquals(x, moth(stage).getX(), 1.0e-9);
        assertTrue(game.getControls().isFire());

        finger(Game.WIDTH + 80.0, 180.0, true);
        final double way = 20.0 * 1.3 / Game.PIXELS_PER_METER;
        assertEquals(x + way, moth(stage).getX(), 1.0e-9);
        assertEquals(y + way, moth(stage).getY(), 1.0e-9);

        finger(Game.WIDTH + 80.0, 180.0, false);
        assertFalse(game.getControls().isFire());
    }

    /**
     * The button pauses the flight, from the border beside it too, and the finger on it moves nothing.
     */
    @Test
    void testPause()
    {
        final Stage stage = play();
        final double x = moth(stage).getX();
        finger(Game.WIDTH + 20.0, 90.0, true);
        finger(Game.WIDTH - 40.0, 90.0, true);
        finger(Game.WIDTH - 40.0, 90.0, false);
        assertEquals(x, moth(stage).getX(), 1.0e-9);

        finger(300.0, 200.0, true);
        finger(310.0, 200.0, true);
        finger(310.0, 200.0, false);
        assertEquals(x, moth(stage).getX(), 1.0e-9);

        finger(Game.WIDTH + 20.0, 90.0, true);
        finger(Game.WIDTH + 20.0, 90.0, false);
        finger(300.0, 200.0, true);
        finger(310.0, 200.0, true);
        assertTrue(moth(stage).getX() > x);
    }

    /**
     * A page that can capture a mouse gives no capture to a game played by touch, whose finger moves the moth.
     */
    @Test
    void testNoCapture()
    {
        final Capture capture = new Capture();
        final Controls controls = new Controls(capture, () -> new PresentationGeometry(0, 0, 640, 360, 1.0, 1.0));
        controls.setCaptured(true);
        assertTrue(capture.isCaptured());

        controls.enableTouch();
        capture.setCaptured(true);
        final InputState state = controls.getInput().getState();
        state.setPointer(1, 200.0, 100.0, true);
        controls.advance();
        state.setPointer(1, 210.0, 100.0, true);
        controls.advance();
        assertTrue(controls.takeMoveX(1.0 / 60.0) > 0.0);

        controls.setCaptured(true);
        assertFalse(capture.isCaptured());
    }

    /**
     * A capture without a mouse.
     */
    private static final class Capture implements PointerCapture
    {
        /** {@code true} while captured. */
        private boolean captured;

        /**
         * Creates the capture, released.
         */
        Capture()
        {
            super();
        }

        @Override
        public void setCaptured(boolean capture)
        {
            captured = capture;
        }

        @Override
        public boolean isCaptured()
        {
            return captured;
        }

        @Override
        public double takeMotionX()
        {
            return 0.0;
        }

        @Override
        public double takeMotionY()
        {
            return 0.0;
        }
    }
}
