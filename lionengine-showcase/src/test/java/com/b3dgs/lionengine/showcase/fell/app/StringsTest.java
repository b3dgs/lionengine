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
package com.b3dgs.lionengine.showcase.fell.app;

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

import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.resources.StringTableLoader;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.showcase.fell.app.save.Device;
import com.b3dgs.lionengine.showcase.fell.app.save.Gore;
import com.b3dgs.lionengine.showcase.fell.app.save.Mode;
import com.b3dgs.lionengine.showcase.fell.app.save.Weather;

/**
 * Tests of the texts of Crimson Fell (ADR-0204): every label and value of the menu and every text of a match has its
 * text in every language and fits its place, no text of the files is unused, and the language option changes the texts
 * at once.
 */
final class StringsTest
{
    /** Keys of the texts of the scenes. */
    private static final List<String> TEXTS = List.of("page.arms.left",
                                                      "page.arms.right",
                                                      "page.keys.left",
                                                      "page.keys.right",
                                                      "page.buttons.left",
                                                      "page.buttons.right",
                                                      "shield.wooden",
                                                      "shield.none",
                                                      "menu.capture",
                                                      "menu.capture.pad",
                                                      "menu.help.touch",
                                                      "menu.help.main.pad",
                                                      "menu.help.pad",
                                                      "menu.keys.left",
                                                      "menu.keys.right",
                                                      "menu.pad",
                                                      "menu.aim",
                                                      "menu.moves",
                                                      "move.sequence",
                                                      "move.line",
                                                      "move.after",
                                                      "move.scythe",
                                                      "move.splitter",
                                                      "move.lunge",
                                                      "move.crusher",
                                                      "move.counter",
                                                      "page.moves",
                                                      "shout.counter",
                                                      "army.left",
                                                      "army.right",
                                                      "notice.round",
                                                      "notice.round.last",
                                                      "notice.fight",
                                                      "notice.time",
                                                      "notice.draw",
                                                      "notice.round.left",
                                                      "notice.round.right",
                                                      "notice.match.left",
                                                      "notice.match.right",
                                                      "shout.parry",
                                                      "shout.shield",
                                                      "shout.exhausted",
                                                      "play.paused",
                                                      "play.resume",
                                                      "play.resume.touch",
                                                      "play.resume.pad",
                                                      "play.again",
                                                      "play.again.touch",
                                                      "play.again.pad",
                                                      "touch.left",
                                                      "touch.right",
                                                      "touch.high",
                                                      "touch.low",
                                                      "touch.attack",
                                                      "touch.block",
                                                      "touch.jump",
                                                      "touch.pause");
    /** The values of the options. */
    private static final List<Enum<?>[]> CHOICES = List.of(Mode.values(),
                                                           Device.values(),
                                                           Difficulty.values(),
                                                           Weather.values(),
                                                           Weapon.values(),
                                                           ArmorGrade.values(),
                                                           Gore.values(),
                                                           Combo.values(),
                                                           Zone.values(),
                                                           Armory.Stat.values());
    /** Longest line across the frame, in pixels. */
    private static final int LINE = 600;
    /** Longest notice in the middle of the frame, in pixels, at a scale of {@code 4}. */
    private static final int NOTICE = 560;
    /** Longest line of a move under the pause, between the touch buttons, in pixels. */
    private static final int PAUSE = 280;
    /** Longest label of an arm of the touch cross, in pixels. */
    private static final int ARM = 52;
    /** Longest label of a touch button, in pixels. */
    private static final int BUTTON = 68;

    /** The game. */
    private FellRig rig;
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
        rig = new FellRig();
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
     * Every text of the game exists in every language.
     */
    @Test
    void testTexts()
    {
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            for (final MenuOption<Game> option : Options.all())
            {
                assertFalse(option.getLabel(rig.getGame()).isEmpty(), language + " " + option.label());
                option.getValue(rig.getGame());
            }
            for (final String key : TEXTS)
            {
                assertFalse(strings.get(key).isEmpty(), language + " " + key);
            }
            for (final Enum<?>[] choices : CHOICES)
            {
                for (final Enum<?> choice : choices)
                {
                    assertFalse(strings.getChoice(choice).isEmpty(), language + " " + choice);
                }
            }
        }
    }

    /**
     * The files of the game hold no text the game does not use.
     */
    @Test
    void testUsed()
    {
        final Set<String> used = new HashSet<>(TEXTS);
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
        final StringTable table = loader.load(GameStrings.gameKey(Language.ENGLISH));
        final Set<String> unused = new TreeSet<>(table.getKeys());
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
            checkRow(language, room, "option.mode", Mode.values());
            checkRow(language, room, "option.device", Device.values());
            checkRow(language, room, "option.difficulty", Difficulty.values());
            checkRow(language, room, "option.weather", Weather.values());
            checkRow(language, room, "option.soldier.left", Weapon.values());
            checkRow(language, room, "option.soldier.right", Weapon.values());
            checkRow(language, room, "option.weapon", Weapon.values());
            checkRow(language, room, "option.gore", Gore.values());
            for (final String piece : List.of("helmet", "cuirass", "gauntlets", "greaves"))
            {
                checkRow(language, room, "option." + piece, ArmorGrade.values());
            }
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
     * @param language The language.
     * @param room The room of the label and of the value, in pixels.
     * @param label The key of the label.
     * @param values The values.
     */
    private void checkRow(Language language, int room, String label, Enum<?>... values)
    {
        final int scale = MenuScene.LAYOUT.scale();
        for (final Enum<?> value : values)
        {
            final int width = text.width(strings.get(label), scale) + text.width(strings.getChoice(value), scale);
            assertTrue(width <= room, language + " " + label + " " + value + ": " + width);
        }
    }

    /**
     * In every language the lines and the notices fit the frame, the names of the bars the panel, and the labels their
     * touch button.
     */
    @Test
    void testLinesFit()
    {
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            rig.frames(1);
            for (final Side side : Side.values())
            {
                assertTrue(text.width(rig.getMenu().getKeyLine(side), 1) <= LINE, language.name());
            }
            final String buttons = strings.append(new StringBuilder(), "menu.pad", "RB", "RT", "RS").toString();
            assertTrue(text.width(buttons, 1) <= LINE, language + " " + buttons);
            for (final String key : TEXTS)
            {
                final int width = text.width(strings.get(key), 1);
                final int room = switch (key.substring(0, key.indexOf('.')))
                {
                    case "menu", "move" -> LINE;
                    case "play" -> LINE / 2;
                    case "notice" -> NOTICE / 4;
                    case "touch" -> key.endsWith("high") || key.endsWith("low") ? ARM : BUTTON;
                    default -> Integer.MAX_VALUE;
                };
                assertTrue(width <= room, language + " " + key + ": " + width);
            }
            final Moves moves = rig.getGame().getMoves();
            for (int i = 0; i < moves.getLineCount(); i++)
            {
                assertTrue(text.width(moves.getLine(i), 1) < PAUSE, language + " " + moves.getLine(i));
            }
            for (final Armory.Stat stat : Armory.Stat.values())
            {
                assertTrue(text.width(strings.getChoice(stat), 1) < Armory.LABEL_WIDTH, language + " " + stat);
            }
        }
    }

    /**
     * The language option cycles the languages and the menu follows at once, its line of keys included.
     */
    @Test
    void testLanguage()
    {
        assertEquals(Language.ENGLISH, strings.getLanguage());
        rig.openPage(Options.OPTIONS);
        rig.choose(Options.LANGUAGE);
        rig.tap(Key.RIGHT);
        assertEquals(Language.FRENCH, strings.getLanguage());
        rig.tap(Key.ESCAPE);
        assertEquals("JOUER", rig.getMenu().getLabel(6));
        assertTrue(rig.getMenu().getKeyLine(Side.LEFT).startsWith("CRAMOISI : W A S D   ATTAQUER : F"));
    }
}
