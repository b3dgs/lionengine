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
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.ScriptFonts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the texts of Star Moth (ADR-0204): every label and value of the menu and every line of a flight has its text
 * in every language, and the language option changes the texts at once.
 */
final class StringsTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Keys of the texts of the heads-up display and of the menu. */
    private static final String[] TEXTS =
    {
        "hud.power", "hud.score", "hud.ready", "hud.paused", "hud.crossed", "hud.lost", "hud.prompt", "page.main",
        "menu.help.main", "weapon.bolt", "weapon.spread", "weapon.around"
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
     */
    private void tap(int code)
    {
        game.getInput().press(code);
        frames(1);
        game.getInput().release(code);
        frames(1);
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
     * Every row of the menu and every text of a flight has a text in every language.
     */
    @Test
    void testTexts()
    {
        final GameStrings strings = game.getStrings();
        menu();
        for (final Language language : Language.values())
        {
            strings.setLanguage(language);
            for (final MenuOption<Game> entry : Options.all())
            {
                assertFalse(entry.getLabel(game).isEmpty(), language + " " + entry.label());
                entry.getValue(game);
            }
            for (final String key : TEXTS)
            {
                assertFalse(strings.get(key).isEmpty(), key);
            }
            assertFalse(strings.append(new StringBuilder(), "menu.best", "1").isEmpty());
        }
    }

    /**
     * Every letter of the texts and of the names of Arabic, Hebrew and Hindi is in their fonts, whatever the size.
     */
    @Test
    void testScripts()
    {
        final GameStrings strings = game.getStrings();
        final ScriptFonts fonts = game.getAssets().getScripts();
        for (final Language language : Language.values())
        {
            if (language.isShaped())
            {
                checkLetters(fonts, language.getLabel());
                strings.setLanguage(language);
                for (final String key : strings.getTable().getKeys())
                {
                    checkLetters(fonts, strings.append(new StringBuilder(), key, "0", "0").toString());
                }
            }
        }
    }

    /**
     * Checks that the fonts have the letters of a text.
     *
     * @param fonts The fonts.
     * @param text The text.
     */
    private static void checkLetters(ScriptFonts fonts, String text)
    {
        for (final char character : text.toCharArray())
        {
            for (int scale = 1; scale <= 3; scale++)
            {
                assertTrue(fonts.get(scale).has(character), character + " of " + text);
            }
        }
    }

    /**
     * Holding the choice of the language steps once for each repeat, not once more when the menu changes its font, and
     * the menu keeps its page, its option and the way back.
     */
    @Test
    void testLanguageHeld()
    {
        final GameStrings strings = game.getStrings();
        tap(Key.DOWN);
        tap(Key.ENTER);
        while (menu().getSelected() != Options.LANGUAGE)
        {
            tap(Key.DOWN);
        }
        game.getInput().press(Key.LEFT);
        frames(10);
        assertEquals(Language.HINDI, strings.getLanguage());
        assertEquals(Options.LANGUAGE, menu().getSelected());
        game.getInput().release(Key.LEFT);
        frames(1);
        game.getInput().press(Key.RIGHT);
        frames(10);
        assertEquals(Language.ENGLISH, strings.getLanguage());
        game.getInput().release(Key.RIGHT);
        frames(1);
        tap(Key.LEFT);
        tap(Key.ESCAPE);
        assertTrue(menu().isMain());
        assertEquals(Options.OPTIONS, menu().getSelected());
        assertEquals(Language.HINDI, strings.getLanguage());
    }

    /**
     * The language option cycles the languages and the menu follows at once.
     */
    @Test
    void testLanguage()
    {
        assertEquals(Language.ENGLISH, game.getStrings().getLanguage());
        assertEquals("PLAY", Options.PLAY.getLabel(game));
        tap(Key.DOWN);
        tap(Key.ENTER);
        assertFalse(menu().isMain());
        while (menu().getSelected() != Options.LANGUAGE)
        {
            tap(Key.DOWN);
        }
        tap(Key.RIGHT);
        assertEquals(Language.FRENCH, game.getStrings().getLanguage());
        assertEquals("JOUER", Options.PLAY.getLabel(game));
        assertEquals("BOUCLIERS", Options.SHIELDS.getLabel(game));
        assertEquals("OPTIONS", Options.OPTIONS.getLabel(game));
        tap(Key.LEFT);
        tap(Key.LEFT);
        assertEquals(Language.HINDI, game.getStrings().getLanguage());
        while (game.getStrings().getLanguage() != Language.ITALIAN)
        {
            tap(Key.LEFT);
        }
        assertEquals("SCUDI", Options.SHIELDS.getLabel(game));
    }
}
