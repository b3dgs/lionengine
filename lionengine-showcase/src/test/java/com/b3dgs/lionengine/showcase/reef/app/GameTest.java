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
package com.b3dgs.lionengine.showcase.reef.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.reef.Maze;
import com.b3dgs.lionengine.showcase.reef.MazeLayouts;
import com.b3dgs.lionengine.showcase.reef.Round;
import com.b3dgs.lionengine.showcase.reef.RoundState;
import com.b3dgs.lionengine.showcase.reef.Side;
import com.b3dgs.lionengine.showcase.reef.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays Pearl Puff on the headless platform, with the recording renderer and the fake audio backend: the real game
 * code, driven by input events applied to its input state as the desktop adapter does (REQ-DOC-001, REQ-TEST-001,
 * ADR-0112).
 */
final class GameTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the first game. */
    private static final long SEED = 7L;
    /** A point of the row of the options of the main page, in logical-frame pixels. */
    private static final double OPTIONS_ROW_Y = 86.0 + 22.0 * 8 + 5.0;
    /** Display mode of the fake monitor. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);

    /** Time of the clock of the loop. */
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
     * Creates and starts the game on a fake monitor.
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
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()), SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        game.start();
        frames(2);
    }

    /**
     * Releases the game if a test left it open.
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
     * Runs frames, one update step each, the audio pulled as it plays.
     *
     * @param count The number of frames.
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
     * Presses and releases a key, with a frame after each.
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
     * Taps a key several times.
     *
     * @param code The key.
     * @param times The number of taps.
     */
    private void tap(int code, int times)
    {
        for (int i = 0; i < times; i++)
        {
            tap(code);
        }
    }

    /**
     * Returns the round of the game scene.
     *
     * @return The round.
     */
    private Round getRound()
    {
        return assertInstanceOf(MatchScene.class, game.getScenes().getActive()).getRound();
    }

    /**
     * Starts a game from the main page and waits for the end of the ready message.
     *
     * @return The round.
     */
    private Round play()
    {
        tap(Key.ENTER);
        final Round round = getRound();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(RoundState.PLAYING, round.getState());
        return round;
    }

    /**
     * The game opens on the menu in a window twice the logical frame, with the music streaming, and plays a sound when
     * an option is chosen.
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
     * The sea sways behind the maze: the picture of the background moves in its mesh from one frame to another, while
     * its vertices and its sea bed stay in place.
     */
    @Test
    void testSway()
    {
        final RecordedCommand first = renderer.getLastFrame().getFirst();
        frames(20);
        final RecordedCommand second = renderer.getLastFrame().getFirst();
        boolean moved = false;
        for (int vertex = 0; vertex < first.getMesh().getVertexCount(); vertex++)
        {
            assertEquals(first.getMesh().getX(vertex), second.getMesh().getX(vertex));
            moved |= first.getMesh().getU(vertex) != second.getMesh().getU(vertex);
        }

        assertTrue(moved);
        final int last = second.getMesh().getVertexCount() - 1;
        assertEquals(Game.WIDTH, second.getMesh().getU(last));
        assertEquals(Game.HEIGHT, second.getMesh().getV(last));
    }

    /**
     * A game starts on the first maze, waits, then the puffer eats pearls along the corridor it is sent in, which
     * scores and plays the pearl sound; the time counts.
     */
    @Test
    void testPlay()
    {
        final Round round = play();
        assertEquals("maze.coral", round.getMaze().getKey());
        assertEquals(Tuning.DEFAULT_LIVES, round.getLives());

        tap(Key.LEFT);
        frames(SECOND);

        assertTrue(round.getScore(0) >= Tuning.PEARL_POINTS * 3, "Score " + round.getScore(0));
        assertTrue(round.getTime() > 0.9);
        assertTrue(audio.getPlayed().size() > 3);
    }

    /**
     * A puffer that does not move is caught: a life is lost, the camera shakes and the screen flashes, then everyone
     * starts again.
     */
    @Test
    void testCaught()
    {
        final Round round = play();
        final MatchScene scene = assertInstanceOf(MatchScene.class, game.getScenes().getActive());
        boolean hit = false;
        for (int i = 0; i < SECOND * 30 && !hit; i++)
        {
            frames(1);
            hit = (round.getEvents() & Round.EVENT_HIT) != 0;
        }
        assertTrue(hit, "Caught within 30 s");
        assertEquals(RoundState.CAUGHT, round.getState());
        assertEquals(Tuning.DEFAULT_LIVES - 1, round.getLives());
        assertTrue(scene.getCamera().getShake().isRunning());

        frames((int) ((Tuning.CAUGHT_TIME + Tuning.RESTART_TIME) * SECOND) + 2);
        assertEquals(RoundState.PLAYING, round.getState());
    }

    /**
     * In the reverse mode the player is a jelly: the puffer of the computer eats pearls by itself.
     */
    @Test
    void testReverse()
    {
        tap(Key.UP, 5);
        tap(Key.RIGHT);
        assertEquals(Side.JELLY, game.getSettings().getSide());
        tap(Key.DOWN, 5);
        final Round round = play();
        assertTrue(round.isReverse());
        int pearls = 0;
        for (final boolean pearl : round.getPearls())
        {
            pearls += pearl ? 1 : 0;
        }

        frames(SECOND * 3);

        int left = 0;
        for (final boolean pearl : round.getPearls())
        {
            left += pearl ? 1 : 0;
        }
        assertTrue(left < pearls - 5, "Pearls eaten by the computer: " + (pearls - left));
    }

    /**
     * As a spectator the computer plays both sides: the puffer eats pearls by itself, the arrows move nothing, and no
     * player scores (ADR-0378).
     */
    @Test
    void testSpectator()
    {
        tap(Key.UP, 5);
        tap(Key.LEFT);
        assertEquals(Side.SPECTATOR, game.getSettings().getSide());
        tap(Key.DOWN, 5);
        final Round round = play();
        assertTrue(round.isSpectator());
        assertEquals(0, round.getPlayers());
        int total = 0;
        for (final boolean pearl : round.getPearls())
        {
            total += pearl ? 1 : 0;
        }

        game.getInput().press(Key.LEFT);
        frames(SECOND * 3);
        game.getInput().release(Key.LEFT);

        assertTrue(round.getTime() > 0.0);
        assertEquals(0, round.getScore(0));
        int pearls = 0;
        for (final boolean pearl : round.getPearls())
        {
            pearls += pearl ? 1 : 0;
        }
        assertTrue(pearls < total, "Pearls eaten by the computer");
    }

    /**
     * {@code P} pauses the game: the time stops; {@code ESCAPE} goes back to the menu.
     */
    @Test
    void testPause()
    {
        final Round round = play();
        final MatchScene scene = assertInstanceOf(MatchScene.class, game.getScenes().getActive());
        tap(Key.P);
        assertTrue(scene.isPaused());
        final double time = round.getTime();
        frames(SECOND);
        assertEquals(time, round.getTime(), 0.0);

        tap(Key.P);
        assertFalse(scene.isPaused());
        frames(SECOND);
        assertTrue(round.getTime() > time);

        tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * The options page changes the music volume at once, and the keys page binds a new key that moves player 1.
     */
    @Test
    void testOptionsAndKeys()
    {
        final Game context = game;
        tap(Key.DOWN);
        tap(Key.ENTER);
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(MenuScene.OPTIONS, menu.getPage());
        tap(Key.DOWN, 2);
        tap(Key.LEFT);
        assertEquals(5, context.getSettings().getMusic());

        tap(Key.DOWN, 4);
        tap(Key.ENTER);
        assertEquals(MenuScene.KEYS, menu.getPage());
        tap(Key.ENTER);
        assertTrue(context.getControls().getInput().isCapturing());
        tap(Key.I);
        assertEquals(Key.I, context.getSettings().getKeys().get(0));

        tap(Key.ESCAPE);
        tap(Key.ESCAPE);
        assertEquals(MenuScene.MAIN, menu.getPage());
        assertNotEquals(Key.UP, context.getSettings().getKeys().get(0));
    }

    /**
     * Seen from a corner, a round has the same rules: the puffer eats pearls, while the walls and what moves among them
     * are spread over the depths of the maze, and nothing of the display is hidden behind them.
     */
    @Test
    void testIsometric()
    {
        game.getSettings().cycleProjection(1);
        assertEquals(Projection.ISOMETRIC, game.getSettings().getProjection());
        final Round round = play();

        tap(Key.LEFT);
        frames(SECOND);

        assertTrue(round.getScore(0) >= Tuning.PEARL_POINTS * 3, "Score " + round.getScore(0));
        final int texture = game.getAssets().getPuffs().getImage().getTexture();
        final List<RecordedCommand> frame = renderer.getLastFrame();
        final RecordedCommand puffer = frame.stream()
                                            .filter(command -> command.getTexture() == texture
                                                               && command.getLayer() < Layers.ITEMS)
                                            .findFirst()
                                            .orElseThrow();
        assertTrue(puffer.getLayer() > Layers.WALLS);
        final long depths = frame.stream()
                                 .mapToInt(RecordedCommand::getLayer)
                                 .filter(layer -> layer >= Layers.WALLS && layer < Layers.ITEMS)
                                 .distinct()
                                 .count();
        assertTrue(depths > Maze.WIDTH, "Depths " + depths);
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
     * A random maze is chosen in the menu and played.
     */
    @Test
    void testRandomMaze()
    {
        tap(Key.UP, 3);
        tap(Key.LEFT);
        assertEquals(MazeLayouts.RANDOM, game.getSettings().getMaze());
        tap(Key.DOWN, 3);
        final Round round = play();
        assertEquals("maze.random", round.getMaze().getKey());
    }

    /**
     * The loop runs on another thread than the one that loaded the game, as on the desktop: it is created here, then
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
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()), SEED);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread runtime = new Thread(() ->
        {
            game.start();
            frames(2);
            play();
            tap(Key.LEFT);
            frames(SECOND);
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
     * Two players play two puffers: the keys of player 2 move the second one.
     */
    @Test
    void testTwoPlayers()
    {
        tap(Key.UP, 6);
        tap(Key.RIGHT);
        tap(Key.DOWN, 6);
        final Round round = play();
        assertEquals(2, round.getPlayers());

        tap(Key.D);
        frames(SECOND / 2);

        assertTrue(round.getScore(1) > 0);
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
        assertEquals(MenuScene.OPTIONS, menu.getPage());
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
        final Game second = Game.create(GameContexts.create(other, backend, () -> now[0], new Log()), SEED);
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
        assertEquals(44, menu.getBounds(6)[0] - menu.getBounds(5)[0]);
        assertEquals(22, menu.getBounds(5)[0] - menu.getBounds(4)[0]);
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 346);
        assertTrue(menu.getFrame()[3] >= menu.getBounds(menu.size() - 1)[1]);
        assertTrue(menu.getFrame()[1] <= menu.getBounds(0)[0]);

        tap(Key.DOWN);
        tap(Key.ENTER);
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 346);
        final int[] frame = menu.getFrame();
        final int last = menu.size() - 1;
        assertEquals(22 * 2, menu.getBounds(last)[0] - menu.getBounds(last - 1)[0], "One empty row before back");
        assertTrue(frame[1] <= menu.getBounds(0)[0]);
        assertTrue(frame[3] >= menu.getBounds(last)[1]);
        assertTrue(frame[3] < 346);
        tap(Key.ESCAPE);
    }
}
