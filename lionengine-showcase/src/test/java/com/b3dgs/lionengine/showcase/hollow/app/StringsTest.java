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
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.inventory.DescriptionLine;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ItemDescriber;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the texts of Grim Hollow (ADR-0204): every label and value of the menu, every line of a hunt and every name
 * and description of an item has its text in every language, the lines drawn fit in the frame, and the language option
 * changes the texts at once.
 */
final class StringsTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Row of the language in the options, without the CRT. */
    private static final int LANGUAGE_ROW = 7;
    /** Keys of the messages of the display, drawn large. */
    private static final String[] MESSAGES =
    {
        "hud.ready", "hud.paused", "hud.cleansed", "hud.fallen"
    };
    /** Keys of the other texts of a hunt. */
    private static final String[] TEXTS =
    {
        "hud.breath", "hud.slain", "hud.gold", "hud.prompt", "notice.no_room", "touch.run", "touch.info",
        "touch.split", "menu.guard", "map.hollow", "map.random", "loot.low", "loot.normal", "loot.high", "loot.plenty"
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
     * Every row of the main page, of the options and of the keys has a text in every language.
     */
    @Test
    void testMenu()
    {
        checkPage();
        tap(Key.DOWN, 1);
        tap(Key.ENTER, 1);
        assertEquals(MenuScene.OPTIONS, menu().getPage());
        checkPage();
        tap(Key.DOWN, LANGUAGE_ROW + 1);
        tap(Key.ENTER, 1);
        assertEquals(MenuScene.KEYS, menu().getPage());
        checkPage();
    }

    /**
     * Every text of a hunt has a text in every language, and the lines drawn fit in the frame: the messages and the
     * help line of the default keys; the line of the monsters to slay gives their number.
     */
    @Test
    void testHunt()
    {
        final GameStrings strings = game.getStrings();
        final StringBuilder line = new StringBuilder();
        final BitmapFont font = game.getAssets().getMessageFont();
        final String[] keys = new String[Settings.KEY_COUNT];
        for (int slot = 0; slot < keys.length; slot++)
        {
            keys[slot] = game.getSettings().getKeys().getLabel(slot);
        }
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            for (final String key : MESSAGES)
            {
                final String text = strings.get(key);
                assertTrue(font.getWidth(text, 1) <= Game.WIDTH, language + " " + key);
                assertTrue(text.chars().allMatch(c -> font.has((char) c)), language + " " + key);
            }
            for (final String key : TEXTS)
            {
                assertFalse(strings.get(key).isEmpty(), key);
            }
            line.setLength(0);
            strings.append(line, "menu.hunt", keys);
            assertTrue(game.getText().width(line, 1) <= Game.WIDTH, line::toString);
            assertTrue(game.getText().width(strings.get("menu.guard"), 1) <= Game.WIDTH, language::toString);
            for (final long count : new long[]
            {
                1L, 2L, 30L
            })
            {
                line.setLength(0);
                strings.getTable().appendPlural(line, "hud.slay", count);
                assertTrue(line.indexOf(Long.toString(count)) >= 0, line::toString);
            }
        }
    }

    /**
     * Every item of the catalog has a name and a description in every language; the tooltip gives the name, the
     * attributes and the description, the ammunition of the bow by its name.
     */
    @Test
    void testItems()
    {
        final GameStrings strings = game.getStrings();
        final ItemStrings items = game.getItems();
        final ItemCatalog catalog = game.getAssets().getWares().getCatalog();
        final ItemDescriber describer = ItemDescriber.createDefault(catalog, items);
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            for (final ItemDefinition definition : catalog.getDefinitions())
            {
                final List<DescriptionLine> lines = describer.describe(new Item(definition));
                assertEquals(items.getName(definition), lines.get(0).text());
                assertEquals(2 + definition.getAttributeIds().size(), lines.size(), definition.getId());
                for (final DescriptionLine line : lines)
                {
                    assertFalse(line.text().isEmpty(), definition.getId());
                }
            }
        }
        strings.setLanguage(Language.FRENCH);
        final List<DescriptionLine> bow = describer.describe(new Item(catalog.getDefinition("short_bow")));
        assertTrue(bow.stream().anyMatch(line -> "TIRE : FLÈCHE".equals(line.text())), bow::toString);
        assertEquals("ARC COURT", bow.get(0).text());
        strings.setLanguage(Language.ENGLISH);
        assertEquals("SHORT BOW", items.getName(catalog.getDefinition("short_bow")));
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
        assertEquals("LANGUAGE", menu().getChosen());
        tap(Key.RIGHT, 1);
        assertEquals(Language.FRENCH, game.getStrings().getLanguage());
        assertEquals("LANGUE", menu().getChosen());
        assertEquals("BUTIN", menu().getLabel(0));
        assertEquals("MÉTÉO", menu().getLabel(1));
        tap(Key.LEFT, 2);
        assertEquals(Language.ITALIAN, game.getStrings().getLanguage());
        assertEquals("BOTTINO", menu().getLabel(0));
    }
}
