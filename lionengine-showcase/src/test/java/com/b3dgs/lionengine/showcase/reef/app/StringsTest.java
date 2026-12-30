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
package com.b3dgs.lionengine.showcase.reef.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import com.b3dgs.lionengine.showcase.reef.Difficulty;
import com.b3dgs.lionengine.showcase.reef.MazeLayouts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the texts of Pearl Puff (ADR-0204): every label, value and line of the menu and of a round has its text in
 * every language, so that no text of the game is missing whatever the language chosen.
 */
final class StringsTest
{
    /** Seed of the matches. */
    private static final long SEED = 1L;
    /** Keys of the texts of the heads-up display and of the board. */
    private static final String[] PLAY =
    {
        "hud.p1", "hud.p2", "hud.level", "hud.ready", "hud.clear", "hud.caught", "hud.over", "hud.escaped", "hud.back",
        "hud.paused", "hud.resume", "hud.eat", "hud.hunt", "board.p1", "board.p2"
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
     * Every option, its value, every choice, side and maze, every heading and every text of a round has a text in
     * every language.
     */
    @Test
    void testTexts()
    {
        final GameStrings strings = game.getStrings();
        final Settings settings = game.getSettings();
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
            for (final Difficulty difficulty : Difficulty.values())
            {
                assertFalse(strings.getChoice(difficulty).isEmpty(), difficulty.name());
            }
            for (int maze = 0; maze <= MazeLayouts.RANDOM; maze++)
            {
                assertFalse(strings.get(settings.getMazeKey()).isEmpty(), settings.getMazeKey());
                settings.cycleMaze(1);
                settings.cycleSide(1);
                assertFalse(strings.getChoice(settings.getSide()).isEmpty(), settings.getSide().name());
            }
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
        assertEquals("PLAY", Options.PLAY.getLabel(game));
        Options.LANGUAGE.change().accept(game, 1);
        assertEquals("FRANÇAIS", Options.LANGUAGE.getValue(game));
        assertEquals("JOUER", Options.PLAY.getLabel(game));
        assertEquals("CORAIL", Options.MAZE.getValue(game));
        assertEquals("POISSON-GLOBE", Options.SIDE.getValue(game));
        Options.LANGUAGE.change().accept(game, -2);
        assertEquals(Language.ITALIAN, game.getStrings().getLanguage());
        assertEquals("CORALLO", Options.MAZE.getValue(game));
    }
}
