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
package com.b3dgs.lionengine.showcase.ridge.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.resources.StringTableLoader;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.Skill;
import com.b3dgs.lionengine.showcase.ridge.app.save.Land;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;

/**
 * Tests of the texts of Windfall Ridge: every label and value of the menu and every text of a match has its text in
 * every language and fits its place, no text of the files is unused, and the language option changes the texts at once.
 */
final class StringsTest
{
    /** Keys of the names of the crews. */
    private static final List<String> CREWS = List.of("crew.russets", "crew.damsons");
    /** Keys of the banners. */
    private static final List<String> BANNERS = List.of("banner.turn",
                                                        "banner.supply",
                                                        "banner.tide",
                                                        "banner.win",
                                                        "banner.draw");
    /** Keys of the lines of the panel of the pause. */
    private static final List<String> PANEL = List.of("help.cart",
                                                      "help.shot",
                                                      "help.mouse",
                                                      "help.pad.cart",
                                                      "help.pad.shot",
                                                      "help.pad.map",
                                                      "help.touch.cart",
                                                      "help.touch.shot",
                                                      "help.touch.map",
                                                      "play.resume",
                                                      "play.resume.pad",
                                                      "play.resume.touch");
    /** Keys of the lines across the frame. */
    private static final List<String> LINES = List.of("menu.help.main.pad",
                                                      "menu.help.pad",
                                                      "menu.help.touch",
                                                      "play.again",
                                                      "play.again.pad",
                                                      "play.again.touch",
                                                      "net.searching",
                                                      "net.late",
                                                      "net.leave",
                                                      "net.leave.pad",
                                                      "net.leave.touch",
                                                      "replay.help",
                                                      "replay.help.pad",
                                                      "replay.help.touch",
                                                      "replay.again",
                                                      "replay.again.pad",
                                                      "replay.again.touch",
                                                      "replay.different");
    /** Lines of the panel of a match between two machines. */
    private static final List<String> ROOM = List.of("net.waiting",
                                                     "net.joining",
                                                     "net.next",
                                                     "trouble.closed",
                                                     "trouble.full",
                                                     "trouble.version",
                                                     "trouble.left",
                                                     "trouble.silent",
                                                     "trouble.different");
    /** How to go back to the menu from a match between two machines, written after a line of the room. */
    private static final List<String> MENU = List.of("net.menu", "net.menu.pad", "net.menu.touch");
    /** Keys of the other texts. */
    private static final List<String> TEXTS = List.of("menu.wins",
                                                      "hud.power",
                                                      "play.paused",
                                                      "net.crew",
                                                      "net.code",
                                                      "page.network");
    /** The values of the options and the crops. */
    private static final List<Enum<?>[]> CHOICES = List.of(Mode.values(), Skill.values(), Land.values(), Crop.values());
    /** Longest line of the panel, in pixels. */
    private static final int PANEL_WIDTH = 464;
    /** Longest line across the frame, in pixels. */
    private static final int LINE = 600;
    /** Longest line inside the frame of the menu, in pixels. */
    private static final int FRAME = 340;
    /** Longest banner, in pixels. */
    private static final int BANNER = 320;
    /** Longest name of a crew, as wide as its health, in pixels. */
    private static final int CREW = 100;
    /** Longest label of the power, over its gauge with a number of three digits, in pixels. */
    private static final int POWER = 70;

    /** The game. */
    private RidgeRig rig;
    /** The texts. */
    private GameStrings strings;
    /** The text drawer. */
    private GameText text;

    /**
     * Creates the game, the menu shown.
     */
    @BeforeEach
    void create()
    {
        rig = new RidgeRig();
        strings = rig.getGame().getStrings();
        text = rig.getGame().getText();
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Returns the keys of the texts of the scenes.
     *
     * @return The keys.
     */
    private static Set<String> getKeys()
    {
        final Set<String> keys = new HashSet<>(TEXTS);
        List.of(CREWS, BANNERS, PANEL, LINES, ROOM, MENU).forEach(keys::addAll);
        return keys;
    }

    /**
     * Checks that texts are not empty and fit a width.
     *
     * @param keys The keys of the texts.
     * @param width The width, in pixels.
     * @param arguments The arguments of the texts.
     */
    private void check(List<String> keys, int width, CharSequence... arguments)
    {
        for (final String key : keys)
        {
            final String value = strings.append(new StringBuilder(), key, arguments).toString();
            assertFalse(value.isEmpty(), key);
            assertTrue(text.width(value, 1) <= width,
                       strings.getLanguage() + " " + key + ": " + text.width(value, 1) + " > " + width);
        }
    }

    /**
     * Every text of a match exists in every language and fits its place, the longest name of a crew in the banners.
     */
    @Test
    void testFit()
    {
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            check(CREWS, CREW);
            check(BANNERS, BANNER, strings.get("crew.russets"));
            check(BANNERS, BANNER, strings.get("crew.damsons"));
            check(PANEL, PANEL_WIDTH);
            check(LINES, LINE);
            check(ROOM, PANEL_WIDTH);
            check(MENU, LINE - PANEL_WIDTH);
            check(List.of("net.crew"), LINE * 3 / 4, strings.get("crew.damsons"));
            check(List.of("net.code"), LINE / 4, "FFFF-FFFF");
            check(List.of("menu.wins"), FRAME, "9999", "9999", "9999");
            check(List.of("hud.power"), POWER);
            check(List.of("play.paused"), LINE);
            for (final Crop crop : Crop.values())
            {
                assertFalse(strings.getChoice(crop).isEmpty(), language + " " + crop);
            }
        }
    }

    /**
     * The files of the game hold no text the game does not use.
     */
    @Test
    void testUsed()
    {
        final Set<String> used = getKeys();
        Options.all().forEach(option -> used.add(option.label()));
        for (final Enum<?>[] choices : CHOICES)
        {
            for (final Enum<?> choice : choices)
            {
                final String key = choice.getDeclaringClass().getSimpleName() + '.' + choice.name();
                used.add(key.toLowerCase(Locale.ROOT));
            }
        }
        final StringTableLoader loader = new StringTableLoader(Assets.createResources());
        final Set<String> unused = new TreeSet<>(loader.load(GameStrings.gameKey(Language.ENGLISH)).getKeys());
        unused.removeAll(used);
        assertEquals(Set.of(), unused);
    }

    /**
     * In every language each row of the menu fits its width with the markers of its value, whatever it is.
     */
    @Test
    void testRowsFit()
    {
        final int scale = MenuScene.LAYOUT.scale();
        final int row = MenuScene.LAYOUT.valueX() - MenuScene.LAYOUT.labelX();
        final int room = row - text.width("< ", scale) - 5 * scale;
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            checkRow(room, "option.mode", Mode.values());
            checkRow(room, "option.skill", Skill.values());
            checkRow(room, "option.land", Land.values());
            for (final MenuOption<Game> option : Options.all())
            {
                final int width = text.width(option.getLabel(rig.getGame()), scale)
                                  + text.width(option.getValue(rig.getGame()), scale);
                assertTrue(width <= room, language + " " + option.label());
            }
        }
    }

    /**
     * Checks that a label fits its row beside each value of its option.
     *
     * @param room The room of the label and of the value, in pixels.
     * @param label The key of the label.
     * @param values The values.
     */
    private void checkRow(int room, String label, Enum<?>... values)
    {
        final int scale = MenuScene.LAYOUT.scale();
        for (final Enum<?> value : values)
        {
            final int width = text.width(strings.get(label), scale) + text.width(strings.getChoice(value), scale);
            assertTrue(width <= room, strings.getLanguage() + " " + label + " " + value + ": " + width);
        }
    }

    /**
     * The language option cycles the languages, and the menu and the names of the next match follow at once.
     */
    @Test
    void testLanguage()
    {
        rig.openPage(Options.OPTIONS);
        rig.choose(Options.LANGUAGE);
        rig.tap(Key.RIGHT);
        assertEquals(Language.FRENCH, strings.getLanguage());
        rig.tap(Key.ESCAPE);
        assertEquals("JOUER", rig.getMenu().getLabel(MenuPages.PLAY_ROW));
        assertTrue(rig.isDrawn("VICTOIRES   FACILE 0   NORMAL 0   DIFFICILE 0", Palette.CREAM));
        rig.play();
        rig.frames(2);
        assertTrue(rig.isDrawn("REINETTES", 0xFFFFC8A0));
        assertTrue(rig.isDrawn("QUETSCHES", 0xFFD8DEFF));
    }
}
