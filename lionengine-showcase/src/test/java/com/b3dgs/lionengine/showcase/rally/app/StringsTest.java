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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.rally.Settings;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the texts of Neon Rally (ADR-0204): every label, value and line of the menu and of a match has its text in
 * every language, so that no text of the game is missing whatever the language chosen.
 */
final class StringsTest
{
    /** Seed of the matches. */
    private static final long SEED = 1L;
    /** The choices of the settings shown by the menu. */
    private static final Enum<?>[][] CHOICES =
    {
        Settings.Mode.values(),
        Settings.Difficulty.values(),
        Settings.Speed.values(),
        Settings.Smoothness.values(),
        Settings.Length.values(),
        Settings.View.values()
    };

    /** The game. */
    private Game game;

    /**
     * Creates the game, not started.
     */
    @BeforeEach
    void create()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(Game.WIDTH,
                                                               Game.HEIGHT,
                                                               DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                               new Log().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> 0L, new Log()), SEED);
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
     * Every option, its value, every choice of the settings and every heading has a text in every language.
     */
    @Test
    void testMenu()
    {
        final GameStrings strings = game.getStrings();
        for (final Language language : Language.EVERY_GAME)
        {
            strings.setLanguage(language);
            for (final MenuOption<Game> option : Options.all())
            {
                assertFalse(option.getLabel(game).isEmpty(), option.label());
                option.getValue(game);
            }
            for (final String heading : MenuScene.HEADINGS)
            {
                assertFalse(strings.get(heading).isEmpty(), heading);
            }
            for (final Enum<?>[] choices : CHOICES)
            {
                for (final Enum<?> choice : choices)
                {
                    assertFalse(strings.getChoice(choice).isEmpty(), choice.name());
                }
            }
        }
    }

    /**
     * The labels, hints and banners of a match are built in every language and every mode: a missing text would throw.
     */
    @Test
    void testHud()
    {
        final Settings settings = new Settings();
        final Hud hud = new Hud(game.getText(), game.getStrings());
        for (final Language language : Language.EVERY_GAME)
        {
            game.getStrings().setLanguage(language);
            for (final Settings.Mode mode : Settings.Mode.values())
            {
                while (settings.getMode() != mode)
                {
                    settings.cycleMode(1);
                }
                assertDoesNotThrow(() -> hud.prepare(settings), language + " " + mode);
            }
        }
    }
}
