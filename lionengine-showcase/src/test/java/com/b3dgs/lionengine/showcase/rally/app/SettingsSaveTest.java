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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.rally.Settings;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that Neon Rally keeps its settings between two runs: the options, the keys, the display and the CRT come back
 * from the file of the last run, a file that cannot be read gives the defaults with a warning, and the file is written
 * when a page of the menu is left after a change and when the application goes to the background, never during play
 * (REQ-SAVE-006, REQ-SAVE-007, ADR-0193).
 */
final class SettingsSaveTest
{
    /** Name of the game: the folder of its settings file. */
    private static final String NAME = "rally";
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Seed of the computer. */
    private static final long SEED = 42L;
    /** Most rows of a menu page. */
    private static final int MAX_ROWS = 12;
    /** Frames of a match. */
    private static final int PLAY_FRAMES = 120;
    /** Large display mode of the fake monitor. */
    private static final DisplayMode LARGE = new DisplayMode(1920, 1080, 60, 32);
    /** Small display mode of the fake monitor. */
    private static final DisplayMode SMALL = new DisplayMode(1280, 720, 60, 32);

    /** The saves, which stay between the starts of a test. */
    private final SettingsFixture saves = new SettingsFixture();
    /** Time of the clock of the loop. */
    private final long[] now = new long[1];
    /** The platform of the run. */
    private HeadlessPlatform platform;
    /** The game of the run. */
    private Game game;

    /**
     * Closes the game if a test left it open.
     */
    @AfterEach
    void close()
    {
        stop();
    }

    /**
     * Starts the game as a launcher does: its settings kept first, then the CRT offered, the sounds attached.
     */
    private void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        platform.setDisplayModes(List.of(SMALL, LARGE));
        final RecordingBackend renderer = new RecordingBackend(OutputFilter.CRT);
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()), SEED);
        game.keepSettings(saves.getStore());
        game.enableCrt();
        game.attach(new FakeAudioBackend(game.getInbox()));
        game.start();
        frames(2);
    }

    /**
     * Ends the run: the game is closed, the saves stay.
     */
    private void stop()
    {
        if (game != null)
        {
            game.close();
            game = null;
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
     * Presses and releases a key, with a frame after each.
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
     * Delivers an event of the application to the game, on the runtime thread.
     *
     * @param kind The background or the foreground.
     */
    private void deliver(PlatformEvent.Kind kind)
    {
        platform.post(kind);
        platform.iterate();
    }

    /**
     * Starts the game on a file that is not valid and checks that it plays with its defaults and one warning, and that
     * leaving a page without a change writes nothing.
     *
     * @param text The content of the file.
     */
    private void startOn(String text)
    {
        saves.put(NAME, text);
        start();
        assertEquals(1, saves.getWarnings(), saves.getMessages().toString());
        assertEquals(Settings.Mode.VS_CPU, game.getSettings().getMode());
        assertEquals(Settings.Speed.STANDARD, game.getSettings().getSpeed());
        assertEquals(Key.SPACE, game.getSettings().getKeys().get(Settings.KEY_SERVE));
        openOptions();
        tap(Key.ESCAPE);
        assertEquals(0, saves.getWrites(NAME));
    }

    /**
     * Without a file the game starts on its defaults without warning, and opening and leaving the options page without
     * a change writes nothing.
     */
    @Test
    void testFirstStart()
    {
        start();

        assertEquals(0, saves.getWarnings());
        assertEquals(Settings.Mode.VS_CPU, game.getSettings().getMode());
        openOptions();
        tap(Key.ESCAPE);
        assertEquals(0, saves.getWrites(NAME));
        assertFalse(saves.has(NAME));
    }

    /**
     * The options, the language, the keys, the display and the CRT changed in the menu are written when the page is
     * left, and found by the next start.
     */
    @Test
    void testOptionsComeBack()
    {
        start();
        choose(Options.SPEED);
        tap(Key.RIGHT);
        openOptions();
        assertEquals(1, saves.getWrites(NAME));
        choose(Options.LENGTH);
        tap(Key.RIGHT);
        choose(Options.LANGUAGE);
        tap(Key.RIGHT);
        game.getSettings().getKeys().set(Settings.KEY_SERVE, Key.ENTER);
        game.getDisplay().cycleResolution(1);
        game.getDisplay().toggleCrt();
        game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_SCANLINE, 1);
        assertEquals(1, saves.getWrites(NAME));

        tap(Key.ESCAPE);
        assertEquals(MenuScene.MAIN, getMenu().getPage());
        assertEquals(2, saves.getWrites(NAME));
        stop();
        final int warnings = saves.getWarnings();

        start();
        assertEquals(warnings, saves.getWarnings());
        assertEquals(Settings.Speed.FAST, game.getSettings().getSpeed());
        assertEquals(Settings.Length.LONG, game.getSettings().getLength());
        assertEquals(Language.FRENCH, game.getStrings().getLanguage());
        assertEquals(Key.ENTER, game.getSettings().getKeys().get(Settings.KEY_SERVE));
        assertEquals("1920X1080", game.getDisplay().getResolutionLabel(game.getStrings()));
        assertTrue(game.getDisplay().isCrtOn());
        assertEquals("40%", game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_SCANLINE));
        assertEquals(2, saves.getWrites(NAME));
    }

    /**
     * An option changed is written when the application goes to the background, once, and the foreground and a
     * background with nothing new write nothing.
     */
    @Test
    void testBackground()
    {
        start();
        game.getSettings().cycleMode(1);
        assertEquals(0, saves.getWrites(NAME));

        deliver(PlatformEvent.Kind.BACKGROUND);
        assertEquals(1, saves.getWrites(NAME));
        assertTrue(saves.get(NAME).contains("\"mode\": \"" + Settings.Mode.TWO_PLAYERS.name() + "\""));
        deliver(PlatformEvent.Kind.FOREGROUND);
        deliver(PlatformEvent.Kind.BACKGROUND);
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertEquals(1, saves.getWrites(NAME));
    }

    /**
     * Nothing is written during a match, whatever the application does: the file was written when the page was left,
     * and the background of a match changes nothing in it.
     */
    @Test
    void testNothingDuringPlay()
    {
        start();
        choose(Options.SPEED);
        tap(Key.RIGHT);
        openOptions();
        tap(Key.ESCAPE);
        assertEquals(1, saves.getWrites(NAME));

        choose(Options.PLAY);
        tap(Key.ENTER);
        assertInstanceOf(MatchScene.class, game.getScenes().getActive());
        frames(PLAY_FRAMES);
        deliver(PlatformEvent.Kind.BACKGROUND);
        deliver(PlatformEvent.Kind.FOREGROUND);
        frames(PLAY_FRAMES);
        assertEquals(1, saves.getWrites(NAME));
    }

    /**
     * Starting a match after a change in the main page writes the file as the menu ends.
     */
    @Test
    void testChangeOnTheMainPage()
    {
        start();
        choose(Options.MODE);
        tap(Key.RIGHT);
        assertEquals(0, saves.getWrites(NAME));

        choose(Options.PLAY);
        tap(Key.ENTER);
        assertEquals(1, saves.getWrites(NAME));
        frames(PLAY_FRAMES);
        assertEquals(1, saves.getWrites(NAME));
        stop();

        start();
        assertEquals(Settings.Mode.TWO_PLAYERS, game.getSettings().getMode());
    }

    /**
     * A file cut in the middle gives the defaults and a warning.
     */
    @Test
    void testCorruptFile()
    {
        startOn("{\n  \"format\": \"showcase.rally.settings\",\n  \"version\": 1,\n  \"mode\": ");
    }

    /**
     * A file of a newer version gives the defaults and a warning.
     */
    @Test
    void testNewerFile()
    {
        startOn("{\"format\": \"showcase.rally.settings\", \"version\": 2, \"mode\": \"TWO_PLAYERS\"}");
    }

    /**
     * A file of another game gives the defaults and a warning.
     */
    @Test
    void testOtherFormat()
    {
        startOn("{\"format\": \"showcase.reef.settings\", \"version\": 1, \"mode\": \"TWO_PLAYERS\"}");
    }

    /**
     * A value the game no longer offers gives the default of that option and a warning each; the others are kept.
     */
    @Test
    void testValueNoLongerOffered()
    {
        saves.put(NAME,
                  "{\"format\": \"showcase.rally.settings\", \"version\": 1, \"mode\": \"SOLO_CEILING\","
                        + " \"difficulty\": \"HARD\", \"view\": 3, \"keys\": [\"KEY_UP\"],"
                        + " \"display\": {\"screen\": \"HOLOGRAM\", \"windowWidth\": 777, \"windowHeight\": 5,"
                        + " \"crt\": {\"scanline\": 99}}}");
        start();

        assertEquals(6, saves.getWarnings(), saves.getMessages().toString());
        assertEquals(Settings.Mode.VS_CPU, game.getSettings().getMode());
        assertEquals(Settings.Difficulty.HARD, game.getSettings().getDifficulty());
        assertEquals(Settings.View.HORIZONTAL, game.getSettings().getView());
        assertEquals(Key.SPACE, game.getSettings().getKeys().get(Settings.KEY_SERVE));
        assertEquals("1280X720", game.getDisplay().getResolutionLabel(game.getStrings()));
        assertEquals("30%", game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_SCANLINE));
        assertFalse(game.getDisplay().isCrtOn());
        assertEquals(0, saves.getWrites(NAME));
    }
}
