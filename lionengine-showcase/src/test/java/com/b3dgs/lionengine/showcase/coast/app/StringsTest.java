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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.coast.Difficulty;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the texts of Copper Coast (ADR-0204): every label and value of the menu and every line of a run has its text
 * in every language and fits its place, and the language option changes the texts at once.
 */
final class StringsTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Keys of the texts of the heads-up display, of the touch buttons and of the menu. */
    private static final String[] TEXTS =
    {
        "hud.speed", "hud.time", "hud.score", "hud.best", "hud.stage.1", "hud.stage.2", "hud.stage.3", "hud.go",
        "hud.checkpoint", "hud.turbo", "hud.timeup", "hud.over", "hud.goal", "hud.record", "hud.paused",
        "hud.resume", "hud.resume.touch", "hud.prompt", "hud.prompt.touch", "touch.left", "touch.right",
        "touch.brake", "touch.turbo", "touch.pause", "menu.help", "menu.help.main", "menu.help.touch", "menu.drive",
        "page.main", "page.options"
    };
    /** Keys of the texts that hold a number. */
    private static final String[] NUMBERS =
    {
        "hud.extended", "hud.close", "hud.bonus", "menu.best"
    };
    /** Keys of the lines drawn across the frame, which leave a margin on each side. */
    private static final String[] LINES =
    {
        "hud.resume", "hud.resume.touch", "hud.prompt", "hud.prompt.touch", "menu.help", "menu.help.main",
        "menu.help.touch", "menu.drive"
    };
    /** Longest line across the frame, in pixels. */
    private static final int LINE_WIDTH = 600;
    /** Longest label of a touch button, inside its 84 pixels. */
    private static final int BUTTON_WIDTH = 76;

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
     * Every row of the menu and every text of a run has a text in every language.
     */
    @Test
    void testTexts()
    {
        final GameStrings strings = game.getStrings();
        for (final Language language : Language.EVERY_GAME)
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
            for (final String key : NUMBERS)
            {
                assertTrue(strings.append(new StringBuilder(), key, "1250").toString().contains("1250"), key);
            }
            for (final Difficulty difficulty : Difficulty.values())
            {
                assertFalse(strings.getChoice(difficulty).isEmpty(), difficulty.name());
            }
        }
    }

    /**
     * In every language the lines fit the frame, the labels their touch button, and the difficulty its row of the menu.
     */
    @Test
    void testFit()
    {
        final GameStrings strings = game.getStrings();
        final GameText text = game.getText();
        final int scale = MenuScene.LAYOUT.scale();
        final int row = MenuScene.LAYOUT.valueX() - MenuScene.LAYOUT.labelX() - text.width("< ", scale) * 2;
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            for (final String key : LINES)
            {
                assertTrue(text.width(strings.get(key), 1) <= LINE_WIDTH, language + " " + key);
            }
            assertTrue(text.width(strings.get("touch.brake"), 1) <= BUTTON_WIDTH, language.name());
            assertTrue(text.width(strings.get("touch.turbo"), 1) <= BUTTON_WIDTH, language.name());
            final int label = text.width(Options.DIFFICULTY.getLabel(game), scale);
            for (final Difficulty difficulty : Difficulty.values())
            {
                assertTrue(label + text.width(strings.getChoice(difficulty), scale) <= row,
                           language + " " + difficulty);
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
        assertEquals("DIFFICULT" + (char) 0xC9, Options.DIFFICULTY.getLabel(game));
        assertEquals("OPTIONS", Options.OPTIONS.getLabel(game));
        tap(Key.LEFT);
        tap(Key.LEFT);
        assertEquals(Language.ITALIAN, game.getStrings().getLanguage());
        assertEquals("DIFFICOLT" + (char) 0xC0, Options.DIFFICULTY.getLabel(game));
    }
}
