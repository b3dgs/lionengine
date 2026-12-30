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
package com.b3dgs.lionengine.showcase.hollow.app;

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
import com.b3dgs.lionengine.camera.CameraZoom;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.hollow.Phase;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the pinch zoom of the hunt played by touch (ADR-0353): two free fingers moving apart zoom in,
 * coming together zoom out, the zoom clamps to the range of the camera, a finger on a button and a free finger aim and
 * do not pinch, the fingers of a pinch never swing, the one left after a pinch is ignored until lifted, no pinch in the
 * pause nor over the open backpack, each hunt starts at zoom 1, and a game not played by touch never pinches
 * (REQ-IN-011, REQ-DOC-001).
 */
final class PinchTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the hunts. */
    private static final long SEED = 4L;
    /** A display mode of the device. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);
    /** Middle of the frame, in pixels. */
    private static final double CENTER_X = Game.WIDTH / 2.0;
    /** Height of the fingers on the world, in pixels: off every button. */
    private static final double FINGER_Y = 150.0;
    /** Top of the first option of the menu, in pixels. */
    private static final double FIRST_Y = 104.0;
    /** Height of an option of the menu, in pixels. */
    private static final double ROW = 19.0;
    /** Middle of the strip walking left, in pixels. */
    private static final double[] PAD_LEFT =
    {
        32.0, 288.0
    };
    /** Tolerance of the zooms. */
    private static final double EPSILON = 1E-9;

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
    PinchTest()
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
        platform.setDisplayModes(List.of(MODE));
        final RecordingBackend renderer = new RecordingBackend();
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
        if (game != null)
        {
            game.close();
        }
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
            audio.advance(FakeAudioBackend.PULL_FRAMES);
        }
    }

    /**
     * Puts a finger on the frame, or moves it, as the touch adapter posts it: the first finger is the left button too.
     *
     * @param pointer The pointer of the finger.
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     */
    private void down(int pointer, double x, double y)
    {
        final InputState input = game.getInput();
        if (pointer == 0 && !input.isPointerInside(0))
        {
            input.press(PointerButton.LEFT);
        }
        input.setPointer(pointer, x, y, true);
    }

    /**
     * Lifts a finger.
     *
     * @param pointer The pointer of the finger.
     */
    private void up(int pointer)
    {
        final InputState input = game.getInput();
        input.setPointer(pointer, input.getPointerX(pointer), input.getPointerY(pointer), false);
        if (pointer == 0)
        {
            input.release(PointerButton.LEFT);
        }
    }

    /**
     * Puts the fingers 1 and 2 on the world, or moves them, apart by a distance around the middle of the frame.
     *
     * @param distance The distance between the fingers, in pixels.
     */
    private void fingers(double distance)
    {
        down(1, CENTER_X - distance / 2.0, FINGER_Y);
        down(2, CENTER_X + distance / 2.0, FINGER_Y);
    }

    /**
     * Presses and releases a key.
     *
     * @param code The code.
     */
    private void key(int code)
    {
        game.getInput().press(code);
        frames(1);
        game.getInput().release(code);
        frames(1);
    }

    /**
     * Returns the hunt shown.
     *
     * @return The scene of the hunt.
     */
    private PlayScene scene()
    {
        return assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Returns the zoom of the camera of the hunt.
     *
     * @return The zoom.
     */
    private double zoom()
    {
        return scene().getCamera().getZoom().getValue();
    }

    /**
     * Tells whether the soldier swings.
     *
     * @return {@code true} while it swings.
     */
    private boolean swinging()
    {
        return scene().getStage().getSoldier().isSwinging();
    }

    /**
     * Starts a hunt with a tap on play, waits for the end of the ready pause and removes the monsters.
     */
    private void play()
    {
        down(0, CENTER_X, FIRST_Y + ROW * 3 + ROW / 2.0);
        frames(2);
        up(0);
        frames(2);
        final Stage stage = scene().getStage();
        final Query query = stage.getRealm().getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            stage.getRealm().remove(query.getId(i));
        }
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(Phase.HUNTING, stage.getPhase());
    }

    /**
     * Two free fingers moving apart zoom in by the ratio of their distances, coming together zoom out, and neither
     * swings; the zoom stays once they are lifted.
     */
    @Test
    void testPinchOutAndIn()
    {
        play();

        fingers(100.0);
        frames(1);
        assertTrue(game.getControls().getTouch().isPinching());
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom());
        fingers(150.0);
        frames(1);
        assertEquals(1.5, zoom(), EPSILON);
        assertFalse(swinging());
        assertFalse(game.getControls().isPointerDown());

        fingers(120.0);
        frames(1);
        assertEquals(1.2, zoom(), EPSILON);
        fingers(108.0);
        frames(1);
        assertEquals(1.08, zoom(), EPSILON);
        assertFalse(swinging());

        up(1);
        up(2);
        frames(2);
        assertFalse(game.getControls().getTouch().isPinching());
        assertEquals(1.08, zoom(), EPSILON);
    }

    /**
     * The zoom stays in the range of the camera, however far the fingers go.
     */
    @Test
    void testClamp()
    {
        play();

        fingers(20.0);
        frames(1);
        fingers(300.0);
        frames(1);
        assertEquals(PlayScene.ZOOM_MAX, zoom(), EPSILON);

        fingers(30.0);
        frames(1);
        assertEquals(PlayScene.ZOOM_MIN, zoom(), EPSILON);
        up(1);
        up(2);
        frames(1);
    }

    /**
     * A finger on the pad and a free finger do not pinch: the free finger aims and swings as before, the zoom stays.
     */
    @Test
    void testButtonFingerAndFreeFinger()
    {
        play();

        down(0, PAD_LEFT[0], PAD_LEFT[1]);
        down(1, CENTER_X + 40.0, FINGER_Y);
        frames(2);
        assertTrue(swinging());
        down(1, CENTER_X + 160.0, FINGER_Y);
        frames(2);

        assertFalse(game.getControls().getTouch().isPinching());
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom());
        assertTrue(game.getControls().isPointerDown());
        up(1);
        up(0);
        frames(1);
    }

    /**
     * The finger left after a pinch is ignored until lifted: it neither aims nor swings, nor starts another pinch with
     * a new finger; once lifted, a finger aims and swings again.
     */
    @Test
    void testNoSwingAfterPinch()
    {
        play();

        fingers(100.0);
        frames(1);
        fingers(140.0);
        frames(1);
        up(2);
        frames(1);
        down(1, CENTER_X + 60.0, FINGER_Y + 30.0);
        frames(SECOND / 4);
        assertFalse(swinging());
        assertFalse(game.getControls().isPointerDown());

        down(3, CENTER_X + 100.0, FINGER_Y);
        frames(1);
        assertFalse(game.getControls().getTouch().isPinching());
        down(3, CENTER_X + 150.0, FINGER_Y);
        frames(1);
        assertEquals(1.4, zoom(), EPSILON);
        assertTrue(game.getControls().isPointerDown());
        up(3);
        up(1);
        frames(1);

        down(1, CENTER_X + 60.0, FINGER_Y);
        frames(2);
        assertTrue(swinging());
        up(1);
        frames(1);
    }

    /**
     * No pinch over the open backpack nor in the pause; each hunt starts at zoom 1.
     */
    @Test
    void testOnlyWhileHunting()
    {
        play();

        key(Key.I);
        assertTrue(scene().getScreen().isOpen());
        fingers(60.0);
        frames(1);
        fingers(120.0);
        frames(1);
        assertFalse(game.getControls().getTouch().isPinching());
        up(1);
        up(2);
        frames(1);
        key(Key.I);

        key(Key.P);
        assertTrue(scene().isPaused());
        fingers(60.0);
        frames(1);
        fingers(120.0);
        frames(1);
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom());
        up(1);
        up(2);
        frames(1);
        key(Key.P);

        fingers(60.0);
        frames(1);
        fingers(90.0);
        frames(1);
        assertEquals(1.5, zoom(), EPSILON);
        up(1);
        up(2);
        key(Key.ESCAPE);
        key(Key.ENTER);
        assertEquals(CameraZoom.DEFAULT_VALUE, zoom());
    }

    /**
     * The touch play disabled, as on the desktop, two pointers never pinch.
     */
    @Test
    void testNotTouch()
    {
        final InputState state = new InputState(Controls.bindings(new Settings()));
        final TouchPad pad = new TouchPad(state);
        pad.setPinchable(true);
        state.setPointer(1, 100.0, FINGER_Y, true);
        state.setPointer(2, 200.0, FINGER_Y, true);
        state.advance();
        pad.update();
        state.setPointer(2, 300.0, FINGER_Y, true);
        state.advance();
        pad.update();

        assertFalse(pad.isPinching());
        assertEquals(1.0, pad.getPinchScale());
        assertFalse(pad.isAimDown());
    }
}
