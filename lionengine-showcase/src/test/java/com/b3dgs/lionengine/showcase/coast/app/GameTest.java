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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.coast.Difficulty;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the frame of Copper Coast, through the platform, the loop, the scenes, the input state and the fake
 * audio backend: the menu and its pages, the difficulty, the display and the volumes, the mouse, the race entered and
 * left, the best score, the background, the loop on another thread, the run and the quit (REQ-DOC-001, ADR-0455).
 */
final class GameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames of a drive: the count of the start, then the road. */
    private static final int DRIVE_FRAMES = 240;
    /** Top of the best score. */
    private static final int BEST_Y = 66;
    /** Top of the heading, under the best score. */
    private static final int HEADING_Y = 82;
    /** Top of the line of the driving keys. */
    private static final int DRIVE_Y = 324;
    /** Middle of the row of the difficulty in the menu, the first one. */
    private static final double DIFFICULTY_ROW_Y = 110.0 + 6.0;
    /** A display mode of the monitor. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer, which implements the CRT. */
    private RecordingBackend renderer;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    GameTest()
    {
        super();
    }

    /**
     * Creates a platform with its renderer attached.
     *
     * @param backend The renderer.
     * @return The platform.
     */
    private static HeadlessPlatform platform(RecordingBackend backend)
    {
        final HeadlessPlatform created = new HeadlessPlatform(Game.WIDTH,
                                                              Game.HEIGHT,
                                                              DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                              new Log().getSink());
        created.setDisplayModes(List.of(MODE));
        created.attach(backend);
        return created;
    }

    /**
     * Creates and starts the game on the headless platform, the menu shown, with the CRT offered.
     */
    @BeforeEach
    void start()
    {
        renderer = new RecordingBackend(OutputFilter.CRT);
        platform = platform(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()), Assets.createResources());
        game.enableCrt();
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
     * Presses and releases a key or a button.
     *
     * @param code The code.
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
     * Presses and releases a key several times.
     *
     * @param code The code.
     * @param times The times.
     */
    private void tap(int code, int times)
    {
        for (int i = 0; i < times; i++)
        {
            tap(code);
        }
    }

    /**
     * Returns the menu shown.
     *
     * @return The menu.
     */
    private MenuScene menu()
    {
        return assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * Counts the glyphs of the small scale drawn on a line of the last frame.
     *
     * @param top The top of the line, in pixels.
     * @param color The color of the text.
     * @return The number of glyphs.
     */
    private long drawn(int top, int color)
    {
        return renderer.getLastFrame()
                       .stream()
                       .filter(command -> command.getLayer() == Assets.TEXT_LAYER)
                       .filter(command -> command.getTint() == color && command.getScaleY() < 2.0F)
                       .filter(command -> Math.abs(command.getY() - top) < 4.0F)
                       .count();
    }

    /**
     * The menu is shown at the start, in a window twice the frame, with the music streaming; a choice plays its sound,
     * and the choice wraps.
     */
    @Test
    void testMenu()
    {
        assertEquals(Options.PLAY, menu().getSelected());
        assertEquals(Game.WIDTH * 2, platform.getSurfaceWidth());
        assertFalse(renderer.getLastFrame().isEmpty());
        assertEquals(1, audio.getStreams().size());
        final int played = audio.getPlayed().size();

        tap(Key.DOWN);

        assertEquals(Options.OPTIONS, menu().getSelected());
        assertEquals(played + 1, audio.getPlayed().size());
        tap(Key.UP, 2);
        assertEquals(Options.TARGET, menu().getSelected());
        assertEquals("ASK", menu().getValue(1));
        tap(Key.UP);
        assertEquals(Options.DIFFICULTY, menu().getSelected());
        tap(Key.UP);
        assertEquals(Options.QUIT, menu().getSelected());
    }

    /**
     * The main page holds the difficulty, the score to beat, one empty row, then play, the options and quit, inside its
     * frame and above the help lines; the options page is a page of its own with the way back, its last row above the
     * help line.
     */
    @Test
    void testPages()
    {
        final MenuScene menu = menu();
        assertTrue(menu.isMain());
        assertEquals(5, menu.size());
        assertEquals("DIFFICULTY", menu.getLabel(0));
        assertEquals("SCORE TO BEAT", menu.getLabel(1));
        assertEquals("PLAY", menu.getLabel(2));
        final int gap = menu.getBounds(2)[0] - menu.getBounds(1)[1];
        assertEquals(MenuScene.LAYOUT.row(), gap, "One empty row between the score to beat and play");
        assertTrue(menu.getFrame()[1] <= menu.getBounds(0)[0]);
        assertTrue(menu.getFrame()[3] >= menu.getBounds(4)[1]);
        assertTrue(menu.getFrame()[3] < DRIVE_Y);
        assertTrue(drawn(DRIVE_Y, Palette.SAND) > 0L);

        tap(Key.DOWN);
        tap(Key.ENTER);

        assertFalse(menu.isMain());
        assertEquals(8, menu.size());
        assertTrue(menu.getFrame()[3] >= menu.getBounds(7)[1]);
        assertTrue(menu.getFrame()[3] < 340);
        tap(Key.UP);
        assertEquals(Options.BACK, menu.getSelected());
        tap(Key.ENTER);
        assertTrue(menu.isMain());
        assertEquals(Options.OPTIONS, menu.getSelected());

        tap(Key.ENTER);
        tap(Key.ESCAPE);
        assertTrue(menu.isMain());
    }

    /**
     * The difficulty is changed with the arrows and with a confirmation, wrapping around; play has no value to change.
     */
    @Test
    void testDifficulty()
    {
        final MenuScene menu = menu();
        final int played = audio.getPlayed().size();
        tap(Key.RIGHT);
        assertEquals(played, audio.getPlayed().size());
        assertEquals("", menu.getValue(2));

        tap(Key.UP, 2);
        assertEquals("NORMAL", menu.getValue(0));
        tap(Key.RIGHT);
        assertEquals(Difficulty.HARD, game.getSettings().getDifficulty());
        assertEquals("HARD", menu.getValue(0));
        tap(Key.ENTER);
        assertEquals(Difficulty.EASY, game.getSettings().getDifficulty());
        tap(Key.LEFT);
        assertEquals(Difficulty.HARD, game.getSettings().getDifficulty());
    }

    /**
     * The options change the CRT, the volumes and the rumble, each shown as its value and applied at once: the music
     * turned off is silent.
     */
    @Test
    void testOptions()
    {
        final MenuScene menu = menu();
        tap(Key.DOWN);
        tap(Key.ENTER);
        tap(Key.DOWN, 2);
        assertEquals(Options.CRT, menu.getSelected());
        tap(Key.RIGHT);
        assertTrue(game.getDisplay().isCrtOn());
        assertEquals("ON", menu.getValue(2));

        tap(Key.DOWN);
        assertEquals("6", menu.getValue(3));
        final double loud = game.getSounds().getAudio().getGroup(MixerGroup.MUSIC).getGain();
        tap(Key.LEFT, 6);
        assertEquals(0, game.getSettings().getMusic());
        assertTrue(loud > 0.0);
        assertEquals(0.0, game.getSounds().getAudio().getGroup(MixerGroup.MUSIC).getGain());
        tap(Key.DOWN);
        tap(Key.RIGHT, 3);
        assertEquals(0, game.getSettings().getEffects());
        assertEquals("0", menu.getValue(4));
        tap(Key.DOWN);
        assertEquals("ON", menu.getValue(5));
        tap(Key.RIGHT);
        assertFalse(game.getSettings().isRumble());
        assertFalse(game.getPlayer().isRumbleEnabled());
        assertEquals("OFF", menu.getValue(5));
    }

    /**
     * The mouse chooses the option under the pointer and a click activates it.
     */
    @Test
    void testMouse()
    {
        final InputState input = game.getInput();
        input.setPointer(0, Game.WIDTH / 2.0, DIFFICULTY_ROW_Y, true);
        frames(2);
        assertEquals(Options.DIFFICULTY, menu().getSelected());

        tap(PointerButton.LEFT);

        assertEquals(Difficulty.HARD, game.getSettings().getDifficulty());
    }

    /**
     * Without CRT on the platform, the menu lists no CRT option.
     */
    @Test
    void testNoCrt()
    {
        final RecordingBackend backend = new RecordingBackend();
        final HeadlessPlatform other = platform(backend);
        final Game plain = Game.create(GameContexts.create(other, backend, () -> now[0], new Log()));
        plain.start();
        other.iterate();
        final MenuScene menu = assertInstanceOf(MenuScene.class, plain.getScenes().getActive());

        assertFalse(Options.CRT.isAvailable(plain));
        assertTrue(Options.DISPLAY.isAvailable(plain));
        menu.open(MenuScene.OPTIONS);
        assertEquals(7, menu.size());
        plain.close();
    }

    /**
     * Play opens the race; the way back pauses it, then returns to the menu, its choice on play.
     */
    @Test
    void testPlay()
    {
        assertEquals(Options.PLAY, menu().getSelected());
        tap(Key.ENTER);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        assertFalse(game.getControls().isTouch());

        tap(Key.ESCAPE);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        tap(Key.ESCAPE);

        assertEquals(Options.PLAY, menu().getSelected());
        assertTrue(menu().isMain());
    }

    /**
     * The best score is never lowered, and is shown under the title of the main page once a run gave one.
     */
    @Test
    void testBest()
    {
        assertEquals(0, game.getBest());
        assertFalse(menu().isBestShown());
        assertEquals(0L, drawn(BEST_Y, Palette.SAND));
        tap(Key.ENTER);

        game.keepBest(1200);
        game.keepBest(300);

        assertEquals(1200, game.getBest());
        assertEquals(1200, game.getSettings().getBest());
        tap(Key.ESCAPE, 2);
        assertTrue(menu().isBestShown());
        assertEquals("BEST1200".length(), drawn(BEST_Y, Palette.SAND));
        assertTrue(drawn(HEADING_Y, Palette.WHITE) > 0L);
        tap(Key.DOWN);
        tap(Key.ENTER);
        assertEquals(0L, drawn(BEST_Y, Palette.SAND));
    }

    /**
     * The game declares its actions for the editor, and gives its scenes what they share.
     */
    @Test
    void testShared()
    {
        final List<Action> driving = List.of(Controls.STEER, Controls.GAS, Controls.BRAKE, Controls.TURBO);
        assertTrue(Game.getActions().containsAll(driving));
        assertNotNull(game.getMotor());
        assertNotNull(game.getAttract());
    }

    /**
     * The display option switches to full screen in the display mode of the monitor; in a full window the resolution
     * does not apply and is skipped.
     */
    @Test
    void testDisplay()
    {
        final MenuScene menu = menu();
        tap(Key.DOWN);
        tap(Key.ENTER);
        assertEquals(Options.DISPLAY, menu.getSelected());
        assertEquals(game.getDisplay().getScreenLabel(game.getStrings()), menu.getValue(0));
        assertEquals(game.getDisplay().getResolutionLabel(game.getStrings()), menu.getValue(1));

        tap(Key.RIGHT);
        assertFalse(menu.isActive(1));
        tap(Key.DOWN);
        assertEquals(Options.CRT, menu.getSelected());

        tap(Key.UP);
        tap(Key.RIGHT);
        assertEquals(ScreenMode.FULL_SCREEN, platform.getEffectiveResult().effective().screenMode());
        tap(Key.DOWN);
        assertEquals(Options.RESOLUTION, menu.getSelected());
        tap(Key.RIGHT);
        assertTrue(menu.isActive(1));
    }

    /**
     * The application going to the background pauses the output of the audio backend, coming back resumes it
     * (ADR-0147, ADR-0153); each frame is measured.
     */
    @Test
    void testAudioPausedAndFrameTimes()
    {
        platform.post(PlatformEvent.Kind.BACKGROUND);
        frames(1);
        assertTrue(audio.isOutputPaused());
        platform.post(PlatformEvent.Kind.FOREGROUND);
        frames(1);
        assertFalse(audio.isOutputPaused());
        final long count = game.getFrameTimes().getCount();

        frames(3);

        assertEquals(count + 3, game.getFrameTimes().getCount());
    }

    /**
     * The game runs on another thread than the one that loaded it, as the desktop loop does: it is created here, then
     * started and run by the other thread, which owns the screen of its menu, and drives.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testRuntimeThread() throws InterruptedException
    {
        game.close();
        renderer = new RecordingBackend(OutputFilter.CRT);
        platform = platform(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()), Assets.createResources());
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread runtime = new Thread(() ->
        {
            game.start();
            frames(2);
            tap(Key.ENTER);
            game.getInput().press(Key.UP);
            frames(DRIVE_FRAMES);
            game.getInput().release(Key.UP);
            tap(Key.ESCAPE, 2);
            tap(Key.ENTER);
            frames(DRIVE_FRAMES);
        });
        runtime.setUncaughtExceptionHandler((thread, exception) -> failure.set(exception));
        runtime.start();
        runtime.join();

        assertNull(failure.get());
    }

    /**
     * Running a game on the headless platform starts it and releases it at once.
     */
    @Test
    void testRun()
    {
        final RecordingBackend backend = new RecordingBackend();
        final Game second = Game.create(GameContexts.create(platform(backend), backend, () -> now[0], new Log()));
        final int texture = second.getAssets().getWhite().getTexture();
        final int glow = second.getAssets().getGlow().getTexture();

        second.run();

        assertNull(second.getScenes().getActive());
        assertFalse(backend.isAlive(texture));
        assertFalse(backend.isAlive(glow));
    }

    /**
     * {@code QUIT} stops the loop, as {@code ESCAPE} in the menu; closing the game releases its textures.
     */
    @Test
    void testQuit()
    {
        final int texture = game.getAssets().getWhite().getTexture();
        tap(Key.DOWN, 2);
        assertEquals(Options.QUIT, menu().getSelected());
        game.getInput().press(Key.ENTER);
        frames(1);
        assertThrows(IllegalStateException.class, platform::iterate);

        game.close();
        game = null;
        assertFalse(renderer.isAlive(texture));

        final RecordingBackend backend = new RecordingBackend();
        final HeadlessPlatform other = platform(backend);
        final Game second = Game.create(GameContexts.create(other, backend, () -> now[0], new Log()));
        second.start();
        other.iterate();
        second.getInput().press(Key.ESCAPE);
        now[0] += FRAME;
        other.iterate();
        assertThrows(IllegalStateException.class, other::iterate);
        second.close();
    }
}
