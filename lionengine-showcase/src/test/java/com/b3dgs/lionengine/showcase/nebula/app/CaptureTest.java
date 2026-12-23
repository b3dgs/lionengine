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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.FakePointerCapture;
import com.b3dgs.lionengine.platform.PointerCapture;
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
 * Tests of Star Moth on a platform that captures the mouse (ADR-0306): captured in a flight, released on the pause, in
 * the menu and on {@code ESCAPE}; the moth follows the relative motion of the captured mouse, not the absolute
 * positions.
 */
final class CaptureTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the waves. */
    private static final long SEED = 3L;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The capture of the mouse. */
    private final FakePointerCapture capture = new FakePointerCapture();
    /** The platform. */
    private HeadlessPlatform platform;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    CaptureTest()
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
        platform.setCapability(PointerCapture.class, capture);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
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
     * The menu leaves the mouse free; a flight captures it, its pause releases it, the resume captures it again and
     * {@code ESCAPE} back to the menu releases it.
     */
    @Test
    void testCapturedInFlightOnly()
    {
        assertFalse(capture.isCaptured());

        play();
        assertTrue(capture.isCaptured());
        tap(Key.P);
        assertFalse(capture.isCaptured());
        tap(Key.P);
        assertTrue(capture.isCaptured());
        tap(Key.ESCAPE);

        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertFalse(capture.isCaptured());
        assertEquals(List.of(Boolean.TRUE, Boolean.FALSE, Boolean.TRUE, Boolean.FALSE), capture.getRequests());
    }

    /**
     * The moth follows the relative motion of the captured mouse, converted to pixels of the frame, and ignores the
     * absolute position of the pointer meanwhile.
     */
    @Test
    void testRelativeMotion()
    {
        final Stage stage = play();
        final double x = moth(stage).getX();
        final double y = moth(stage).getY();
        final double scale = platform.getPresentationGeometry().scaleX();

        game.getInput().setPointer(0, 10.0, 10.0, true);
        frames(2);
        game.getInput().setPointer(0, 300.0, 200.0, true);
        frames(2);
        capture.move(32.0 * scale, -32.0 * scale);
        frames(2);
        capture.move(32.0 * scale, -32.0 * scale);
        frames(8);

        assertEquals(x + 2.0, moth(stage).getX(), 1.0e-9);
        assertEquals(y + 2.0, moth(stage).getY(), 1.0e-9);
    }
}
