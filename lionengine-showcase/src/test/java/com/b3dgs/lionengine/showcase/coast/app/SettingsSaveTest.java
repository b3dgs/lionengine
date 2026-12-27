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
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.coast.Difficulty;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that Copper Coast keeps its settings between two runs: the options, the best score, the display and the CRT
 * come back from the file of the last run, a file that cannot be read gives the defaults with a warning, and the file
 * is written when the menu is entered or left after a change and when the application goes to the background, never
 * during play (REQ-SAVE-006, REQ-SAVE-007, ADR-0193).
 */
final class SettingsSaveTest
{
    /** Name of the game: the folder of its settings file. */
    private static final String NAME = "coast";
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** A best score. */
    private static final int BEST = 12_340;
    /** Most rows of the menu. */
    private static final int MAX_ROWS = 12;
    /** Frames of a run. */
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
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()),
                           Assets.createResources());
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
     * Moves the choice of the menu down with the arrow key until it is on an entry of the menu, going to
     * the page of the entry.
     *
     * @param entry The entry.
     */
    private void choose(MenuOption<Game> entry)
    {
        final MenuScene menu = getMenu();
        if (menu.isMain() != Options.isMain(entry))
        {
            if (Options.isMain(entry))
            {
                tap(Key.ESCAPE);
            }
            else
            {
                choose(Options.OPTIONS);
                tap(Key.ENTER);
            }
        }
        for (int i = 0; i < MAX_ROWS && menu.getSelected() != entry; i++)
        {
            tap(Key.DOWN);
        }
        assertEquals(entry, menu.getSelected());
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
     * nothing is written while the menu is shown.
     *
     * @param text The content of the file.
     */
    private void startOn(String text)
    {
        saves.put(NAME, text);
        start();
        assertEquals(1, saves.getWarnings(), saves.getMessages().toString());
        assertEquals(Difficulty.NORMAL, game.getSettings().getDifficulty());
        assertEquals(6, game.getSettings().getMusic());
        tap(Key.DOWN);
        deliver(PlatformEvent.Kind.BACKGROUND);
        assertEquals(0, saves.getWrites(NAME));
    }

    /**
     * Without a file the game starts on its defaults without warning, and moving in the menu without a change writes
     * nothing.
     */
    @Test
    void testFirstStart()
    {
        start();

        assertEquals(0, saves.getWarnings());
        assertEquals(Difficulty.NORMAL, game.getSettings().getDifficulty());
        tap(Key.DOWN);
        deliver(PlatformEvent.Kind.BACKGROUND);
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertEquals(0, saves.getWrites(NAME));
        assertFalse(saves.has(NAME));
    }

    /**
     * The options, the display and the CRT changed in the menu are written when their page is left, as in the other
     * games, and found by the next start.
     */
    @Test
    void testOptionsComeBack()
    {
        start();
        choose(Options.DIFFICULTY);
        tap(Key.RIGHT);
        assertEquals(0, saves.getWrites(NAME));
        choose(Options.MUSIC);
        assertEquals(1, saves.getWrites(NAME));
        tap(Key.LEFT);
        game.getDisplay().cycleResolution(1);
        game.getDisplay().toggleCrt();
        game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_SCANLINE, 1);
        assertEquals(1, saves.getWrites(NAME));

        choose(Options.PLAY);
        assertEquals(2, saves.getWrites(NAME));
        tap(Key.ENTER);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        assertEquals(2, saves.getWrites(NAME));
        stop();
        final int warnings = saves.getWarnings();

        start();
        assertEquals(warnings, saves.getWarnings());
        assertEquals(Difficulty.HARD, game.getSettings().getDifficulty());
        assertEquals(5, game.getSettings().getMusic());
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
        game.getSettings().cycleDifficulty(1);
        assertEquals(0, saves.getWrites(NAME));

        deliver(PlatformEvent.Kind.BACKGROUND);
        assertEquals(1, saves.getWrites(NAME));
        assertTrue(saves.get(NAME).contains("\"difficulty\": \"HARD\""));
        deliver(PlatformEvent.Kind.FOREGROUND);
        deliver(PlatformEvent.Kind.BACKGROUND);
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertEquals(1, saves.getWrites(NAME));
    }

    /**
     * Nothing is written during a run, whatever the application does: the file was written when the application
     * went to the background, and the background of a run changes nothing in it.
     */
    @Test
    void testNothingDuringPlay()
    {
        start();
        choose(Options.DIFFICULTY);
        tap(Key.RIGHT);
        deliver(PlatformEvent.Kind.BACKGROUND);
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertEquals(1, saves.getWrites(NAME));

        choose(Options.PLAY);
        tap(Key.ENTER);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        frames(PLAY_FRAMES);
        deliver(PlatformEvent.Kind.BACKGROUND);
        deliver(PlatformEvent.Kind.FOREGROUND);
        frames(PLAY_FRAMES);
        assertEquals(1, saves.getWrites(NAME));
    }

    /**
     * Starting a run after a change writes the file once, as the options page is left.
     */
    @Test
    void testChangeBeforePlay()
    {
        start();
        choose(Options.EFFECTS);
        tap(Key.RIGHT);
        assertEquals(0, saves.getWrites(NAME));

        choose(Options.PLAY);
        tap(Key.ENTER);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        assertEquals(1, saves.getWrites(NAME));
        frames(PLAY_FRAMES);
        assertEquals(1, saves.getWrites(NAME));
        stop();

        start();
        assertEquals(9, game.getSettings().getEffects());
    }

    /**
     * The best score is written as soon as the menu is back after a run, and found by the next start.
     */
    @Test
    void testBestComesBack()
    {
        start();
        choose(Options.PLAY);
        tap(Key.ENTER);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        game.keepBest(BEST);
        frames(PLAY_FRAMES);
        assertEquals(0, saves.getWrites(NAME));

        tap(Key.ESCAPE);
        assertEquals(0, saves.getWrites(NAME));
        tap(Key.ESCAPE);
        assertTrue(getMenu().isBestShown());
        assertEquals(1, saves.getWrites(NAME));
        stop();

        start();
        assertEquals(BEST, game.getBest());
        assertTrue(getMenu().isBestShown());
        assertEquals(1, saves.getWrites(NAME));
    }

    /**
     * A file cut in the middle gives the defaults and a warning.
     */
    @Test
    void testCorruptFile()
    {
        startOn("{\n  \"format\": \"showcase.coast.settings\",\n  \"version\": 1,\n  \"difficulty\": ");
    }

    /**
     * A file of a newer version gives the defaults and a warning.
     */
    @Test
    void testNewerFile()
    {
        startOn("{\"format\": \"showcase.coast.settings\", \"version\": 2, \"difficulty\": \"HARD\"}");
    }

    /**
     * A file of another game gives the defaults and a warning.
     */
    @Test
    void testOtherFormat()
    {
        startOn("{\"format\": \"showcase.rally.settings\", \"version\": 1, \"difficulty\": \"HARD\"}");
    }

    /**
     * A value the game no longer offers gives the default of that option and a warning each; the others are kept.
     */
    @Test
    void testValueNoLongerOffered()
    {
        saves.put(NAME,
                  "{\"format\": \"showcase.coast.settings\", \"version\": 1, \"difficulty\": \"LEGEND\", \"music\": 3,"
                        + " \"effects\": \"loud\","
                        + " \"display\": {\"screen\": \"HOLOGRAM\", \"windowWidth\": 777, \"windowHeight\": 5,"
                        + " \"crt\": {\"scanline\": 99}}}");
        start();

        assertEquals(5, saves.getWarnings(), saves.getMessages().toString());
        assertEquals(Difficulty.NORMAL, game.getSettings().getDifficulty());
        assertEquals(3, game.getSettings().getMusic());
        assertEquals(8, game.getSettings().getEffects());
        assertEquals("1280X720", game.getDisplay().getResolutionLabel(game.getStrings()));
        assertEquals("30%", game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_SCANLINE));
        assertFalse(game.getDisplay().isCrtOn());
        assertEquals(0, saves.getWrites(NAME));
    }
}
