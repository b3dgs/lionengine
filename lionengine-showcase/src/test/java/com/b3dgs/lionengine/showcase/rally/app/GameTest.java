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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowSize;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.rally.Match;
import com.b3dgs.lionengine.showcase.rally.Paddle;
import com.b3dgs.lionengine.showcase.rally.Settings;
import com.b3dgs.lionengine.showcase.rally.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays Neon Rally on the headless platform, with the recording renderer and the fake audio backend: the real game
 * code, driven by input events applied to its input state as the desktop adapter does (REQ-DOC-001, REQ-TEST-001,
 * ADR-0104).
 */
final class GameTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Seed of the computer. */
    private static final long SEED = 42L;
    /** Most rows of a menu page. */
    private static final int MAX_ROWS = 12;
    /** Large display mode of the fake monitor. */
    private static final DisplayMode LARGE = new DisplayMode(1920, 1080, 60, 32);
    /** Small display mode of the fake monitor. */
    private static final DisplayMode SMALL = new DisplayMode(1280, 720, 60, 32);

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
     * Creates and starts the game on a fake monitor offering two display modes.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH, Game.HEIGHT, DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT), new Log().getSink());
        platform.setDisplayModes(List.of(SMALL, LARGE));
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
     * Presses and releases a key or a button, with a frame after each.
     *
     * @param code The input code.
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
     * Returns the menu, the active scene.
     *
     * @return The menu.
     */
    private MenuScene getMenu()
    {
        return assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * Moves the choice of the menu down with the arrow key until it is on an option of the page shown.
     *
     * @param option The option.
     */
    private void choose(MenuOption<Game> option)
    {
        for (int i = 0; i < MAX_ROWS && getMenu().getSelected() != option; i++)
        {
            tap(Key.DOWN);
        }
        assertEquals(option, getMenu().getSelected());
    }

    /**
     * Opens the options page from the main page with the keys.
     */
    private void openOptions()
    {
        choose(Options.OPTIONS);
        tap(Key.ENTER);
        assertEquals(MenuScene.OPTIONS, getMenu().getPage());
    }

    /**
     * Goes back from the options page to the main page and starts a match with the keys.
     */
    private void play()
    {
        tap(Key.ESCAPE);
        assertEquals(MenuScene.MAIN, getMenu().getPage());
        choose(Options.PLAY);
        tap(Key.ENTER);
    }

    /**
     * Returns the match scene's rules.
     *
     * @return The match.
     */
    private Match getMatch()
    {
        return assertInstanceOf(MatchScene.class, game.getScenes().getActive()).getMatch();
    }

    /**
     * The game opens on the menu in a window twice the logical frame, draws a frame with commands, and plays a sound
     * when an option is chosen.
     */
    @Test
    void testMenu()
    {
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(Game.WIDTH * 2, platform.getSurfaceWidth());
        assertEquals(Game.HEIGHT * 2, platform.getSurfaceHeight());
        assertFalse(renderer.getLastFrame().isEmpty());
        final int played = audio.getPlayed().size();

        tap(Key.DOWN);

        assertEquals(played + 1, audio.getPlayed().size());
    }

    /**
     * The main page offers who plays, the skill of the computer and the speed, then, after one empty row, the start,
     * the options and the end, the choice on {@code PLAY}; the options page gathers the technical settings; {@code BACK} and {@code ESCAPE} go back to the main
     * page, the choice on {@code OPTIONS}.
     */
    @Test
    void testPages()
    {
        final MenuScene menu = getMenu();
        assertEquals(MenuScene.MAIN, menu.getPage());
        assertEquals(List.of(Options.MODE,
                             Options.DIFFICULTY,
                             Options.SPEED,
                             Options.PLAY,
                             Options.OPTIONS,
                             Options.QUIT),
                     Options.offered(game, MenuScene.MAIN));
        assertEquals(Options.PLAY, menu.getSelected());

        openOptions();
        assertEquals(Options.SMOOTHNESS, menu.getSelected());
        assertEquals(List.of(Options.SMOOTHNESS,
                             Options.LENGTH,
                             Options.VIEW,
                             Options.DISPLAY,
                             Options.RESOLUTION,
                             Options.LANGUAGE,
                             Options.KEYS,
                             Options.BACK),
                     Options.offered(game, MenuScene.OPTIONS));
        choose(Options.BACK);
        tap(Key.ENTER);
        assertEquals(MenuScene.MAIN, menu.getPage());
        assertEquals(Options.OPTIONS, menu.getSelected());

        tap(Key.ENTER);
        tap(Key.ESCAPE);
        assertEquals(MenuScene.MAIN, menu.getPage());
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * The grid of the background scrolls and the neon breathes in the menu as in a match.
     */
    @Test
    void testBackgroundAnimated()
    {
        final int frame = game.getCourt().getGridFrame();
        frames(10);
        assertNotEquals(frame, game.getCourt().getGridFrame());

        tap(Key.ENTER);
        final int playing = game.getCourt().getGridFrame();
        frames(10);
        assertNotEquals(playing, game.getCourt().getGridFrame());
    }

    /**
     * The music loop is streamed from the start of the game, and its stream is pulled by the backend.
     */
    @Test
    void testMusic()
    {
        assertEquals(1, audio.getStreams().size());
        assertEquals(1, audio.getPlayingCount());

        audio.advance(4410);

        long pulled = 0L;
        for (int voice = 0; voice < audio.getMaxVoices(); voice++)
        {
            pulled += audio.getPulledFrames(voice);
        }
        assertTrue(pulled > 0L);
        assertEquals(1, audio.getPlayingCount());
    }

    /**
     * The language option cycles the languages, and the menu, its values and the texts of a match follow it at once.
     */
    @Test
    void testLanguage()
    {
        final MenuScene menu = getMenu();
        assertEquals(Language.ENGLISH, game.getStrings().getLanguage());
        assertEquals("A LIONENGINE SHOWCASE", game.getStrings().get(MenuScene.HEADINGS.get(MenuScene.MAIN)));
        openOptions();
        choose(Options.LANGUAGE);
        assertEquals("ENGLISH", Options.LANGUAGE.getValue(game));

        tap(Key.RIGHT);
        assertEquals(Language.FRENCH, game.getStrings().getLanguage());
        assertEquals("LANGUE", menu.getLabel(Options.offered(game, MenuScene.OPTIONS).indexOf(Options.LANGUAGE)));
        assertEquals("FRANÇAIS", Options.LANGUAGE.getValue(game));
        assertEquals("VITESSE", Options.SPEED.getLabel(game));
        assertEquals("STANDARD", Options.SPEED.getValue(game));
        assertEquals("NON", game.getDisplay().getCrtLabel(game.getStrings()));

        tap(Key.LEFT);
        tap(Key.LEFT);
        assertEquals(Language.ITALIAN, game.getStrings().getLanguage());
        assertEquals("VELOCITÀ", Options.SPEED.getLabel(game));
        tap(Key.RIGHT);
        assertEquals(Language.ENGLISH, game.getStrings().getLanguage());
    }

    /**
     * The new options show and cycle their values through the menu option API, and open the options page.
     */
    @Test
    void testOptionValues()
    {
        final Game context = game;

        assertEquals("STANDARD", Options.SPEED.getValue(context));
        assertEquals(List.of(Options.SMOOTHNESS, Options.LENGTH),
                     MenuScene.PAGES.get(MenuScene.OPTIONS).subList(0, 2));
        assertEquals("SMOOTHNESS", Options.SMOOTHNESS.getLabel(context));
        assertEquals("LOW", Options.SMOOTHNESS.getValue(context));
        Options.SMOOTHNESS.change().accept(context, 1);
        assertEquals("MEDIUM", Options.SMOOTHNESS.getValue(context));
        Options.SMOOTHNESS.change().accept(context, 1);
        assertEquals("HIGH", Options.SMOOTHNESS.getValue(context));
        Options.SMOOTHNESS.change().accept(context, 1);
        assertEquals("OFF", Options.SMOOTHNESS.getValue(context));

        assertEquals("NORMAL", Options.LENGTH.getValue(context));
        Options.LENGTH.change().accept(context, 1);
        assertEquals("LONG", Options.LENGTH.getValue(context));
        Options.LENGTH.change().accept(context, 1);
        assertEquals("SHRINK", Options.LENGTH.getValue(context));
        Options.LENGTH.change().accept(context, -1);
        Options.LENGTH.change().accept(context, -1);
        Options.LENGTH.change().accept(context, -1);
        assertEquals("SHORT", Options.LENGTH.getValue(context));
        assertTrue(Options.SMOOTHNESS.isActive(context));
        assertTrue(Options.LENGTH.isActive(context));
    }

    /**
     * The difficulty applies only against the computer.
     */
    @Test
    void testDifficultyActive()
    {
        final Game context = game;

        assertTrue(Options.DIFFICULTY.isActive(context));
        Options.MODE.change().accept(context, 1);
        assertFalse(Options.DIFFICULTY.isActive(context));
        assertEquals("TWO PLAYERS", Options.MODE.getValue(context));
    }

    /**
     * The menu options of the paddle smoothness and length change the settings of the next match, and the match uses
     * them.
     */
    @Test
    void testPaddleOptions()
    {
        openOptions();
        choose(Options.SMOOTHNESS);
        tap(Key.LEFT);
        assertEquals(Settings.Smoothness.OFF, game.getSettings().getSmoothness());
        tap(Key.DOWN);
        tap(Key.RIGHT);
        assertEquals(Settings.Length.LONG, game.getSettings().getLength());
        play();

        final Paddle paddle = getMatch().getPaddle(Match.FIRST);
        assertFalse(paddle.isSmooth());
        assertEquals(Tuning.LONG_LENGTH, paddle.getLength(), 0.0);
    }

    /**
     * {@code ENTER} on {@code PLAY} starts a match where player 1 holds the ball; the serve key launches it toward the
     * computer, which plays, a ribbon of light behind the ball; {@code ESCAPE} goes back to the menu.
     */
    @Test
    void testMatch()
    {
        tap(Key.ENTER);
        final Match match = getMatch();
        assertTrue(match.isServing());
        assertEquals(Match.FIRST, match.getServer());

        tap(Key.SPACE);
        assertFalse(match.isServing());
        final double x = match.getBall().getX();
        frames(10);
        assertTrue(match.getBall().getX() > x);
        assertEquals(1L, renderer.getLastFrame().stream().filter(command -> command.getMesh() != null).count());
        assertTrue(match.getTime() > 0.0);

        frames(600);
        assertTrue(match.getFirstScore() + match.getSecondScore() > 0, "A point within 10 s");
        assertFalse(audio.getPlayed().isEmpty());

        tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * {@code TAB} turns the court during a match; the arrow keys then follow the vertical view: left moves the paddle of
     * player 1 toward a smaller {@code y}, up no longer moves it.
     */
    @Test
    void testRotate()
    {
        tap(Key.ENTER);
        tap(Key.TAB);
        assertEquals(Settings.View.VERTICAL, game.getSettings().getView());
        final Paddle paddle = getMatch().getPaddle(Match.FIRST);
        final double y = paddle.getY();

        game.getInput().press(Key.UP);
        frames(10);
        game.getInput().release(Key.UP);
        frames(1);
        assertEquals(y, paddle.getY(), 0.0);

        game.getInput().press(Key.LEFT);
        frames(10);
        game.getInput().release(Key.LEFT);
        frames(1);
        assertTrue(paddle.getY() < y);
    }

    /**
     * The mouse moves the paddle of player 1 to the pointer and a click serves.
     */
    @Test
    void testMouse()
    {
        game.getSettings().cycleSmoothness(-1);
        tap(Key.ENTER);
        final Match match = getMatch();
        final InputState input = game.getInput();
        input.setPointer(0, Game.WIDTH / 2.0, Game.HEIGHT / 2.0 + 50.0, true);
        frames(30);
        assertEquals(Tuning.WIDTH / 2.0 + 50.0, match.getPaddle(Match.FIRST).getY(), 1.0E-9);

        tap(PointerButton.LEFT);
        assertFalse(match.isServing());
    }

    /**
     * The display options request a larger window, a full window, then full screen in the largest display mode.
     */
    @Test
    void testDisplay()
    {
        openOptions();
        choose(Options.RESOLUTION);
        tap(Key.RIGHT);
        DisplayRequest effective = platform.getEffectiveResult().effective();
        assertEquals(new WindowSize(1920, 1080), effective.windowSize());
        assertEquals(1920, platform.getSurfaceWidth());

        tap(Key.UP);
        tap(Key.RIGHT);
        assertEquals(ScreenMode.FULL_WINDOW, platform.getEffectiveResult().effective().screenMode());

        tap(Key.RIGHT);
        effective = platform.getEffectiveResult().effective();
        assertEquals(ScreenMode.FULL_SCREEN, effective.screenMode());
        assertEquals(LARGE, effective.displayMode());
        assertEquals("1920X1080@60", game.getDisplay().getResolutionLabel(game.getStrings()));
    }

    /**
     * A key option waits for the next key, which then serves in a match.
     */
    @Test
    void testKeyBinding()
    {
        openOptions();
        choose(Options.KEYS);
        tap(Key.ENTER);
        assertEquals(MenuScene.KEYS, getMenu().getPage());
        choose(Options.SERVE);
        tap(Key.ENTER);
        assertTrue(game.getControls().getInput().isCapturing());
        tap(Key.W);
        assertFalse(game.getControls().getInput().isCapturing());
        assertEquals(Key.W, game.getSettings().getKeys().get(Settings.KEY_SERVE));

        tap(Key.ESCAPE);
        assertEquals(MenuScene.OPTIONS, getMenu().getPage());
        assertEquals(Options.KEYS, getMenu().getSelected());
        play();
        tap(Key.W);
        assertFalse(getMatch().isServing());
    }

    /**
     * In the two-player mode the keyboard plays player 2, who serves after losing a point.
     */
    @Test
    void testTwoPlayers()
    {
        choose(Options.MODE);
        tap(Key.RIGHT);
        assertEquals(Settings.Mode.TWO_PLAYERS, game.getSettings().getMode());
        choose(Options.PLAY);
        tap(Key.ENTER);
        final Match match = getMatch();
        final InputState input = game.getInput();
        input.setPointer(0, Game.WIDTH / 2.0, 0.0, true);
        frames(2);
        tap(PointerButton.LEFT);
        input.press(Key.UP);
        frames(400);
        input.release(Key.UP);
        frames(1);
        assertTrue(match.getFirstScore() + match.getSecondScore() > 0, "A point within 7 s");
    }

    /**
     * The demo mode plays a match with no input, starts a new one a few seconds after its end, and {@code ENTER} goes
     * back to the menu (ADR-0378).
     */
    @Test
    void testDemo()
    {
        choose(Options.MODE);
        tap(Key.RIGHT);
        tap(Key.RIGHT);
        assertEquals(Settings.Mode.CPU_VS_CPU, game.getSettings().getMode());
        assertEquals("CPU VS CPU", Options.MODE.getValue(game));
        assertTrue(Options.DIFFICULTY.isActive(game));
        choose(Options.PLAY);
        tap(Key.ENTER);
        final Match match = getMatch();
        for (int i = 0; i < 100_000 && !match.isOver(); i++)
        {
            frames(1);
        }
        assertTrue(match.isOver(), "The demo plays a whole match");

        frames((int) (MatchScene.DEMO_RESTART * 60.0) + 2);
        assertFalse(match.isOver());
        assertEquals(0, match.getFirstScore() + match.getSecondScore());
        assertInstanceOf(MatchScene.class, game.getScenes().getActive());

        tap(Key.ENTER);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * {@code QUIT} stops the loop; closing the game releases its textures.
     */
    @Test
    void testQuit()
    {
        final int texture = game.getAssets().getBall().getImage().getTexture();
        choose(Options.QUIT);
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
        final MenuScene menu = getMenu();
        assertEquals(46, menu.getBounds(3)[0] - menu.getBounds(2)[0]);
        assertEquals(23, menu.getBounds(2)[0] - menu.getBounds(1)[0]);
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 344);
        assertTrue(menu.getFrame()[3] >= menu.getBounds(menu.size() - 1)[1]);
        assertTrue(menu.getFrame()[1] <= menu.getBounds(0)[0]);

        openOptions();
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 344);
        final int[] frame = menu.getFrame();
        final int last = menu.size() - 1;
        assertEquals(23 * 2, menu.getBounds(last)[0] - menu.getBounds(last - 1)[0], "One empty row before back");
        assertTrue(frame[1] <= menu.getBounds(0)[0]);
        assertTrue(frame[3] >= menu.getBounds(last)[1]);
        assertTrue(frame[3] < 344);
        tap(Key.ESCAPE);
    }
}
