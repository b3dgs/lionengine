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
package com.b3dgs.lionengine.showcase.demos.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that the texts of the demos fit their place in each language.
 */
final class TextsTest
{
    /** The space of a button on each side of its label. */
    private static final int MARGIN = 2;

    /** The program, for its font. */
    private Game game;

    /**
     * Creates the test.
     */
    TextsTest()
    {
        super();
    }

    /**
     * Creates the program.
     */
    @BeforeEach
    void create()
    {
        final SettingsFixture saves = new SettingsFixture();
        final HeadlessPlatform platform = new HeadlessPlatform(Game.WIDTH,
                                                               Game.HEIGHT,
                                                               DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                               saves.getLog().getSink());
        game = Game.create(GameContexts.create(platform, new RecordingBackend(), () -> 0L, saves.getLog()));
    }

    /**
     * Releases the program.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Tells whether a text is shown whole, without a word cut.
     *
     * @param text The text.
     * @param width The width of its box, in pixels.
     * @param lines The most lines.
     * @return Whether the whole text is shown.
     */
    private boolean fits(String text, int width, int lines)
    {
        final TextBox box = new TextBox(game.getAssets().getFont(), width, Game.HEIGHT, lines);
        game.getCommands().clear();
        box.draw(game.getCommands(), text, 0, 0.0, 0.0);
        boolean whole = box.getEnd() == text.length();
        for (final String word : text.split(" "))
        {
            whole &= game.getText().width(word, 1) <= width;
        }
        return whole;
    }

    /**
     * Test the texts of the demos in a language.
     *
     * @param language The language.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    void testFit(Language language)
    {
        final List<String> wrong = new ArrayList<>();
        if (Language.EVERY_GAME.contains(language))
        {
            final GameStrings strings = game.getStrings();
            strings.setLanguage(language);
            for (final DemoEntry entry : DemoEntry.values())
            {
                check(wrong, fits(strings.get(entry.getKey()), MenuScene.CELL_WIDTH - 2 * MenuScene.CELL_MARGIN, 2),
                      entry.getKey());
                check(wrong, fits(strings.get(entry.getTextKey()), MenuScene.TEXT_WIDTH, MenuScene.TEXT_LINES),
                      entry.getTextKey() + " in the menu");
                check(wrong, fits(strings.get(entry.getTextKey()), Panel.TEXT_WIDTH, Panel.TEXT_LINES),
                      entry.getTextKey() + " beside the demo");
                game.getChoice().set(entry);
                checkButtons(wrong, entry);
            }
        }

        assertEquals(List.of(), wrong);
    }

    /**
     * Checks the labels of the buttons of a demo.
     *
     * @param wrong What does not fit.
     * @param entry The demo.
     */
    private void checkButtons(List<String> wrong, DemoEntry entry)
    {
        final Panel panel = new Panel(game);
        for (int button = 0; button < 2; button++)
        {
            final String label = panel.getLabel(button);
            check(wrong, label == null || game.getText().width(label, 1) <= Panel.ACTION_WIDTH - 2 * MARGIN,
                  entry + " button " + button);
        }
    }

    /**
     * Notes what does not fit.
     *
     * @param wrong What does not fit.
     * @param fit Whether the text fits.
     * @param where The text.
     */
    private static void check(List<String> wrong, boolean fit, String where)
    {
        if (!fit)
        {
            wrong.add(where);
        }
    }

    /**
     * Test the keys the demos ask for: each name of a value or of a word written in the sources is in the texts.
     *
     * @param prefix The start of the keys.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "demo.", "family."
    })
    void testKeys(String prefix)
    {
        final Pattern name = Pattern.compile("[a-z.]+");
        int count = 0;
        for (final String key : game.getStrings().getTable().getKeys())
        {
            if (key.startsWith(prefix))
            {
                count++;

                assertTrue(name.matcher(key).matches(), key);
            }
        }

        assertTrue(count > 0, prefix);
    }

    /**
     * Test that no text is left of a demo that is not there.
     */
    @Test
    void testNoneLeft()
    {
        final List<String> left = new ArrayList<>();
        for (final String key : game.getStrings().getTable().getKeys())
        {
            final String[] parts = key.split("\\.");
            if ("demo".equals(parts[0]))
            {
                final String demo = parts[1].toUpperCase(Locale.ROOT);
                if (List.of(DemoEntry.values()).stream().noneMatch(entry -> entry.name().equals(demo)))
                {
                    left.add(key);
                }
            }
        }

        assertEquals(List.of(), left);
    }
}
