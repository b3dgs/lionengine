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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.bog.Kind;

/**
 * Tests of the texts of Bog and Bone (ADR-0204, real-time-strategy.md, "Files and formats"): every label and value of
 * the menu and of the pause page, every name of a faction, a map, a unit and a town hall has its text in every
 * language, the lines drawn fit in the frame, and the language option changes the texts at once.
 */
final class StringsTest
{
    /** Row of the language in the options. */
    private static final int LANGUAGE_ROW = 5;
    /** Keys of the names the game shows. */
    private static final String[] NAMES =
    {
        "faction.goblins", "faction.skeletons", "map.crossing", "map.barrows", "map.random", "page.pause",
        "option.resume", "option.surrender", "option.fog", "fog.off", "fog.explored", "fog.full", "message.attacked",
        "end.victory", "end.defeat", "end.draw", "end.time", "end.trained", "end.lost", "end.slain", "end.built",
        "end.razed", "end.gold", "end.wood", "end.continue", "option.network", "page.network", "option.host",
        "option.join", "option.address", "option.name", "page.join", "join.game", "page.lobby", "option.ready",
        "option.chat", "option.start", "option.leave", "lobby.yes", "lobby.no", "lobby.ready", "lobby.not_ready",
        "lobby.searching", "lobby.joining", "lobby.port", "lobby.invalid", "lobby.mismatch", "lobby.full",
        "lobby.refused", "lobby.timeout", "lobby.gone", "lobby.lost", "message.left"
    };

    /** The game. */
    private Harness harness;

    /**
     * Creates and starts the game, on its menu.
     */
    @BeforeEach
    void create()
    {
        harness = new Harness(false);
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        harness.close();
    }

    /**
     * Checks that every row of the current page has a label and a value in every language, and that a row fits.
     */
    private void checkPage()
    {
        final GameStrings strings = harness.getGame().getStrings();
        final MenuScene menu = harness.menu();
        for (final Language language : Language.values())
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
        harness.tap(Key.DOWN, 3);
        harness.tap(Key.ENTER);
        assertEquals(MenuScene.OPTIONS, harness.menu().getPage());
        checkPage();
        harness.tap(Key.DOWN, LANGUAGE_ROW + 2);
        harness.tap(Key.ENTER);
        assertEquals(MenuScene.KEYS, harness.menu().getPage());
        checkPage();
    }

    /**
     * Every name of a faction, a map, a unit and a town hall has a text in every language; the help line of the
     * default keys fits in the frame and gives them.
     */
    @Test
    void testTexts()
    {
        final GameStrings strings = harness.getGame().getStrings();
        final StringBuilder line = new StringBuilder();
        final String[] keys = new String[Settings.KEY_COUNT];
        for (int slot = 0; slot < keys.length; slot++)
        {
            keys[slot] = harness.getGame().getSettings().getKeys().getLabel(slot);
        }
        for (final Language language : Language.values())
        {
            strings.setLanguage(language);
            for (final String key : NAMES)
            {
                assertFalse(strings.get(key).isEmpty(), key);
            }
            for (final Kind kind : Kind.values())
            {
                assertFalse(strings.get(kind.getKey()).isEmpty(), kind.getKey());
                assertTrue(harness.getGame().getText().width(strings.get(kind.getKey()), 1) <= Lens.X, kind::name);
            }
            line.setLength(0);
            strings.append(line, "menu.play", keys);
            assertTrue(harness.getGame().getText().width(line, 1) <= Game.WIDTH, line::toString);
            assertTrue(line.indexOf(keys[Settings.PAUSE]) >= 0, line::toString);
            assertTrue(harness.getGame().getText().width(strings.get("page.pause"), 2) <= Lens.WIDTH);
            for (final String end : new String[]
            {
                "end.victory", "end.defeat", "end.draw"
            })
            {
                assertTrue(harness.getGame().getText().width(strings.get(end), 3) <= Lens.WIDTH, end);
            }
            for (final String row : new String[]
            {
                "end.trained", "end.lost", "end.slain", "end.built", "end.razed", "end.gold", "end.wood"
            })
            {
                assertTrue(harness.getGame().getText().width(strings.get(row), 1) <= Banner.LABEL_WIDTH, row);
            }
            assertTrue(harness.getGame().getText().width(strings.get("message.attacked"), 1) <= Lens.WIDTH);
            assertTrue(harness.getGame().getText().width(strings.get("message.left"), 1) <= Lens.WIDTH);
            assertTrue(harness.getGame().getText().width(strings.get("lobby.help_typing"), 1) <= Game.WIDTH);
            line.setLength(0);
            strings.append(line,
                           "lobby.player",
                           "PLAYER 2",
                           strings.get("faction.skeletons"),
                           strings.get("lobby.not_ready"));
            assertTrue(harness.getGame().getText().width(line, 1) <= Game.WIDTH, line::toString);
            line.setLength(0);
            strings.append(line, "chat.typed", "W".repeat(Chat.LENGTH));
            assertTrue(harness.getGame().getText().width(line, 1) <= Lens.WIDTH, line::toString);
        }
    }

    /**
     * Every row of the pages of network play has a text in every language: the page {@code NETWORK}, then the lobby
     * of a host on a loopback network.
     */
    @Test
    void testNetwork()
    {
        harness.getGame().setLan(new Loopback(Loopback.LAN, harness.getTime()));
        harness.tap(Key.DOWN, 2);
        harness.tap(Key.ENTER);
        assertEquals(MenuScene.NETWORK, harness.menu().getPage());
        checkPage();
        harness.tap(Key.ENTER);
        assertEquals(MenuScene.ROOM, harness.menu().getPage());
        harness.frames(2);
        checkPage();
    }

    /**
     * The language option cycles the languages and the menu follows at once.
     */
    @Test
    void testLanguage()
    {
        assertEquals(Language.ENGLISH, harness.getGame().getStrings().getLanguage());
        harness.tap(Key.DOWN, 3);
        harness.tap(Key.ENTER);
        harness.tap(Key.DOWN, LANGUAGE_ROW);
        assertEquals("LANGUAGE", harness.menu().getChosen());
        harness.tap(Key.RIGHT);
        assertEquals(Language.FRENCH, harness.getGame().getStrings().getLanguage());
        assertEquals("BROUILLARD", harness.menu().getLabel(0));
        harness.tap(Key.ESCAPE);
        assertEquals("ORDINATEUR", harness.menu().getLabel(1));
        assertEquals("CARTE", harness.menu().getLabel(2));
        assertEquals("GOBELINS", harness.menu().getValue(0));
        assertEquals("NORMAL", harness.menu().getValue(1));
        assertEquals("GUÉ DU BOURBIER", harness.menu().getValue(2));
        harness.tap(Key.ENTER);
        harness.tap(Key.DOWN, LANGUAGE_ROW);
        harness.tap(Key.LEFT, 2);
        assertEquals(Language.ITALIAN, harness.getGame().getStrings().getLanguage());
        assertEquals("NEBBIA", harness.menu().getLabel(0));
        harness.tap(Key.ESCAPE);
        assertEquals("FAZIONE", harness.menu().getLabel(0));
    }
}
