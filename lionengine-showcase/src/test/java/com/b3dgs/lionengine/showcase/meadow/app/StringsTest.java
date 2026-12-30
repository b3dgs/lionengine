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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the texts of Fox Hop (ADR-0204): every label and value of the menu and every line of a level has its text in
 * every language, and the language option changes the texts at once.
 */
final class StringsTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Row of the language in the options, after the rumble, without the CRT. */
    private static final int LANGUAGE_ROW = 5;
    /** Keys of the texts of the heads-up display and of the virtual buttons. */
    private static final String[] PLAY =
    {
        "hud.score", "hud.press_enter", "hud.paused", "hud.ready", "hud.over", "hud.clear.start", "hud.clear.end",
        "touch.jump", "menu.capture"
    };

    /** Time of the clock of the loop. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The game. */
    private Game game;

    /**
     * Creates and starts the game, on its menu.
     */
    @BeforeEach
    void create()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()));
        game.attach(new SilentAudioBackend());
        game.start();
        frames(2);
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Runs frames.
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
     * @param code The key.
     * @param times The number of times.
     */
    private void tap(int code, int times)
    {
        for (int i = 0; i < times; i++)
        {
            game.getInput().press(code);
            frames(1);
            game.getInput().release(code);
            frames(1);
        }
    }

    /**
     * Returns the menu.
     *
     * @return The menu, the active scene.
     */
    private MenuScene menu()
    {
        return assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * Checks that every row of the current page has a label and a value in every language.
     */
    private void checkPage()
    {
        final GameStrings strings = game.getStrings();
        final MenuScene menu = menu();
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            for (int row = 0; row < menu.size(); row++)
            {
                assertFalse(menu.getLabel(row).isEmpty(), language + " " + row);
                menu.getValue(row);
            }
        }
        strings.setLanguage(Language.ENGLISH);
    }

    /**
     * Every row of the main page, of the options and of the keys, and every text of a level, has a text in every
     * language.
     */
    @Test
    void testTexts()
    {
        checkPage();
        tap(Key.DOWN, 1);
        tap(Key.ENTER, 1);
        assertEquals(1, menu().getPage());
        checkPage();
        tap(Key.DOWN, LANGUAGE_ROW + 1);
        tap(Key.ENTER, 1);
        assertEquals(2, menu().getPage());
        checkPage();

        final GameStrings strings = game.getStrings();
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            for (final String key : PLAY)
            {
                assertFalse(strings.get(key).isEmpty(), key);
            }
        }
    }

    /**
     * The language option cycles the languages and the menu follows at once.
     */
    @Test
    void testLanguage()
    {
        assertEquals(Language.ENGLISH, game.getStrings().getLanguage());
        assertEquals("PLAY", menu().getLabel(2));
        tap(Key.DOWN, 1);
        tap(Key.ENTER, 1);
        tap(Key.DOWN, LANGUAGE_ROW);
        assertEquals("ENGLISH", menu().getValue(LANGUAGE_ROW));
        tap(Key.RIGHT, 1);
        assertEquals(Language.FRENCH, game.getStrings().getLanguage());
        assertEquals("FRANÇAIS", menu().getValue(LANGUAGE_ROW));
        assertEquals("AFFICHAGE", menu().getLabel(0));
        tap(Key.LEFT, 2);
        assertEquals(Language.ITALIAN, game.getStrings().getLanguage());
        assertEquals("SCHERMO", menu().getLabel(0));
    }
}
