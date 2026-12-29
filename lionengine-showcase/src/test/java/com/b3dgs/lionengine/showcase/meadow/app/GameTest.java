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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;
import com.b3dgs.lionengine.Log;

/**
 * Headless tests of the whole game, through the platform, the loop, the scenes, the input state and the fake audio
 * backend: the menu, a game, running and jumping, a hit with the shake and the flash, the pause, the options and the
 * keys, the display, the mouse, the loop on another thread, the run and the quit (REQ-DOC-001, ADR-0133).
 */
final class GameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Top of the options row of the main menu, in the middle of its line. */
    private static final double OPTIONS_ROW_Y = 104.0 + 22.0 * 4 + 5.0;
    /** A display mode of the monitor. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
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
     * Creates and starts the game on the headless platform, the menu shown.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.setDisplayModes(List.of(MODE));
        renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()));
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
     * Starts a game from the menu and waits for the end of the ready pause.
     *
     * @return The stage.
     */
    private Stage play()
    {
        tap(Key.ENTER);
        final Stage stage = assertInstanceOf(PlayScene.class, game.getScenes().getActive()).getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(StageState.PLAYING, stage.getState());
        return stage;
    }

    /**
     * The menu is shown at the start, in a window twice the frame, with the music streaming; a choice plays its sound.
     */
    @Test
    void testMenu()
    {
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(Game.WIDTH * 2, platform.getSurfaceWidth());
        assertFalse(renderer.getLastFrame().isEmpty());
        assertEquals(1, audio.getStreams().size());
        final int played = audio.getPlayed().size();

        tap(Key.DOWN);

        assertEquals(played + 1, audio.getPlayed().size());
    }

    /**
     * A game starts with the lives and the health of the settings; the fox runs right with the arrow and jumps with
     * the space bar, and the jump plays its sound.
     */
    @Test
    void testPlay()
    {
        final Stage stage = play();
        assertEquals(Tuning.DEFAULT_LIVES, stage.getLives());
        assertEquals(Tuning.DEFAULT_HEALTH, stage.getHealth());
        final Actors actors = stage.getActors();
        final double startX = actors.getTransformables().get(actors.getHero()).getX();
        final int played = audio.getPlayed().size();

        game.getInput().press(Key.RIGHT);
        frames(SECOND / 2);
        game.getInput().press(Key.SPACE);
        frames(10);

        assertTrue(actors.getTransformables().get(actors.getHero()).getX() > startX + 2.0);
        assertTrue(actors.getMovables().get(actors.getHero()).getVelocityY() > 0.0);
        assertTrue(audio.getPlayed().size() > played);
        assertTrue(stage.getTime() > 0.5);
    }

    /**
     * The up arrow jumps as well as the jump key: held on the ground, it lifts the fox.
     */
    @Test
    void testPlayUpArrowJumps()
    {
        final Stage stage = play();
        final Actors actors = stage.getActors();
        final long hero = actors.getHero();

        game.getInput().press(Key.UP);
        frames(5);

        assertTrue(actors.getMovables().get(hero).getVelocityY() > 0.0);
    }

    /**
     * Running into the first hedgehog hurts the fox: the camera shakes and the screen flashes.
     */
    @Test
    void testHit()
    {
        final Stage stage = play();
        game.getInput().press(Key.RIGHT);
        int frames = 0;
        while (stage.getHealth() == Tuning.DEFAULT_HEALTH && frames < SECOND * 10)
        {
            frames(1);
            frames++;
        }
        final PlayScene scene = assertInstanceOf(PlayScene.class, game.getScenes().getActive());

        assertEquals(Tuning.DEFAULT_HEALTH - 1, stage.getHealth());
        assertTrue(scene.getCamera().getShake().isRunning());
    }

    /**
     * The iris closes on the fox at the end of a life that is not the last one, then opens on the next one, and is not
     * drawn while the fox is played.
     */
    @Test
    void testIris()
    {
        final Stage stage = play();
        assertEquals(0.0F, hole());

        final Actors actors = stage.getActors();
        final Transformable fox = actors.getTransformables().get(actors.getHero());
        fox.setPosition(fox.getX(), -10.0);
        boolean closed = false;
        for (int i = 0; i < SECOND * 5 && stage.getState() != StageState.READY; i++)
        {
            frames(1);
            closed |= stage.getState() == StageState.DYING && hole() > 0.0F && hole() < 20.0F;
        }
        assertTrue(closed);
        frames(10);
        final float opening = hole();
        frames(10);
        assertTrue(hole() > opening);
        frames(SECOND);
        assertEquals(0.0F, hole());
    }

    /**
     * Returns the width of the hole of the iris in the last frame.
     *
     * @return The width, in pixels, {@code 0} without an iris.
     */
    private float hole()
    {
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == Iris.LAYER && command.getMesh() != null)
            {
                final int opposite = command.getMesh().getVertexCount() / 2;
                return command.getMesh().getX(0) - command.getMesh().getX(opposite);
            }
        }
        return 0.0F;
    }

    /**
     * Reaching the den shows the level cleared and {@code ENTER} goes back to the menu; with one life and one health, a
     * hit ends the game with the long flash, and {@code ENTER} goes back to the menu.
     */
    @Test
    void testClearAndOver()
    {
        game.getSettings().cycleLives(-2);
        game.getSettings().cycleHealth(-2);
        Stage stage = play();
        final Actors actors = stage.getActors();
        final double y = actors.getTransformables().get(actors.getHero()).getY();
        actors.getTransformables().get(actors.getHero()).setPosition(204.0, y);
        actors.getTransformables().get(actors.getHero()).setPreviousPosition(204.0, y);
        game.getInput().press(Key.RIGHT);
        frames((int) ((Tuning.GOAL_TIME + 1.0) * SECOND));
        game.getInput().release(Key.RIGHT);
        assertEquals(StageState.CLEARED, stage.getState());
        tap(Key.ENTER);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());

        stage = play();
        assertEquals(1, stage.getLives());
        game.getInput().press(Key.RIGHT);
        int frames = 0;
        while (stage.getState() != StageState.OVER && frames < SECOND * 15)
        {
            frames(1);
            frames++;
        }
        game.getInput().release(Key.RIGHT);
        assertEquals(StageState.OVER, stage.getState());
        frames(SECOND);
        tap(Key.ENTER);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * {@code P} pauses and resumes; {@code ESCAPE} goes back to the menu.
     */
    @Test
    void testPause()
    {
        final Stage stage = play();
        tap(Key.P);
        final PlayScene scene = assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        assertTrue(scene.isPaused());
        final double time = stage.getTime();
        frames(SECOND);
        assertEquals(time, stage.getTime());

        tap(Key.P);
        frames(2);
        assertFalse(scene.isPaused());
        assertTrue(stage.getTime() > time);

        tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * The running fox kicks up dust at its feet, drawn under it; the pause stops the dust as it is, which the step
     * clears again once resumed (ADR-0311).
     */
    @Test
    void testDustPaused()
    {
        play();
        final Dust dust = game.getParticles().getDust();
        game.getInput().press(Key.RIGHT);
        frames(SECOND / 2);
        final int puffs = dust.getRunEmitter().getCount();
        assertTrue(puffs > 0);
        final int monsters = game.getAssets().getMonsters().getImage().getTexture();
        final long drawn = renderer.getLastFrame()
                                   .stream()
                                   .filter(command -> command.getLayer() == View.MONSTER_LAYER
                                                      && command.getTexture() != monsters)
                                   .count();
        assertEquals(puffs + dust.getLandingEmitter().getCount(), drawn);

        tap(Key.P);
        final int paused = dust.getRunEmitter().getCount();
        frames(SECOND);
        assertEquals(paused, dust.getRunEmitter().getCount());

        game.getInput().release(Key.RIGHT);
        tap(Key.P);
        frames(SECOND);
        assertEquals(0, dust.getRunEmitter().getCount());
    }

    /**
     * The options change the lives, the health and the music volume; the keys page binds a new jump key, used in a
     * game.
     */
    @Test
    void testOptionsAndKeys()
    {
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(0, menu.getPage());
        tap(Key.UP, 2);
        tap(Key.RIGHT, 2);
        tap(Key.DOWN);
        tap(Key.LEFT);
        tap(Key.DOWN, 2);
        tap(Key.ENTER);
        assertEquals(1, menu.getPage());
        tap(Key.DOWN, 2);
        tap(Key.LEFT);
        assertEquals(Tuning.DEFAULT_LIVES + 2, game.getSettings().getLives());
        assertEquals(Tuning.DEFAULT_HEALTH - 1, game.getSettings().getHealth());
        assertEquals(5, game.getSettings().getMusic());

        tap(Key.DOWN, 4);
        tap(Key.ENTER);
        assertEquals(2, menu.getPage());
        tap(Key.DOWN, 2);
        tap(Key.ENTER);
        assertTrue(game.getControls().getInput().isCapturing());
        tap(Key.X);
        assertEquals(Key.X, game.getSettings().getKeys().get(Settings.JUMP));

        tap(Key.ESCAPE);
        assertEquals(1, menu.getPage());
        tap(Key.ESCAPE);
        assertEquals(0, menu.getPage());
        tap(Key.UP);
        final Stage stage = play();
        assertEquals(Tuning.DEFAULT_LIVES + 2, stage.getLives());
        game.getInput().press(Key.X);
        frames(5);
        assertTrue(stage.getActors().getMovables().get(stage.getActors().getHero()).getVelocityY() > 0.0);
    }

    /**
     * The display option switches to full screen in the display mode of the monitor.
     */
    @Test
    void testDisplay()
    {
        tap(Key.DOWN);
        tap(Key.ENTER);
        tap(Key.RIGHT, 2);
        assertEquals(ScreenMode.FULL_SCREEN, platform.getEffectiveResult().effective().screenMode());
    }

    /**
     * The mouse chooses the option under the pointer and a click activates it.
     */
    @Test
    void testMouse()
    {
        final InputState input = game.getInput();
        input.setPointer(0, Game.WIDTH / 2.0, OPTIONS_ROW_Y, true);
        frames(2);
        tap(PointerButton.LEFT);

        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(1, menu.getPage());
    }

    /**
     * The game runs on another thread than the one that loaded it, as the desktop loop does: it is created here, then
     * started and run by the other thread, which owns the screen of its menu (ADR-0018).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testRuntimeThread() throws InterruptedException
    {
        game.close();
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.setDisplayModes(List.of(MODE));
        renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()));
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread runtime = new Thread(() ->
        {
            game.start();
            frames(2);
            play();
            game.getInput().press(Key.RIGHT);
            frames(SECOND * 3);
            tap(Key.ESCAPE);
            tap(Key.ENTER);
            frames(SECOND);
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
        final HeadlessPlatform other = new HeadlessPlatform(Game.WIDTH,
                                                            Game.HEIGHT,
                                                            DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                            new Log().getSink());
        final RecordingBackend backend = new RecordingBackend();
        other.attach(backend);
        final Game second = Game.create(GameContexts.create(other, backend, () -> now[0], new Log()));
        final int texture = second.getAssets().getWhite().getTexture();

        second.run();

        assertNull(second.getScenes().getActive());
        assertFalse(backend.isAlive(texture));
    }

    /**
     * {@code QUIT} stops the loop; closing the game releases its textures.
     */
    @Test
    void testQuit()
    {
        final int texture = game.getAssets().getWhite().getTexture();
        tap(Key.DOWN, 2);
        game.getInput().press(Key.ENTER);
        frames(1);
        assertThrows(IllegalStateException.class, platform::iterate);

        game.close();
        game = null;
        assertFalse(renderer.isAlive(texture));
    }

    /**
     * The main page leaves one empty row between the gameplay settings and the main choices, the options page one
     * before back, neither page reaches the help line at the default resolution, and the frame holds the rows and
     * stops above the help line.
     */
    @Test
    void testMenuLayout()
    {
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(44, menu.getBounds(2)[0] - menu.getBounds(1)[0]);
        assertEquals(22, menu.getBounds(1)[0] - menu.getBounds(0)[0]);
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 340);
        assertTrue(menu.getFrame()[3] >= menu.getBounds(menu.size() - 1)[1]);
        assertTrue(menu.getFrame()[1] <= menu.getBounds(0)[0]);

        tap(Key.DOWN);
        tap(Key.ENTER);
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 340);
        final int[] frame = menu.getFrame();
        final int last = menu.size() - 1;
        assertEquals(22 * 2, menu.getBounds(last)[0] - menu.getBounds(last - 1)[0], "One empty row before back");
        assertTrue(frame[1] <= menu.getBounds(0)[0]);
        assertTrue(frame[3] >= menu.getBounds(last)[1]);
        assertTrue(frame[3] < 340);
        tap(Key.ESCAPE);
    }
}
