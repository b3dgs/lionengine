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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.reef.Difficulty;
import com.b3dgs.lionengine.showcase.reef.Direction;
import com.b3dgs.lionengine.showcase.reef.MazeLayouts;
import com.b3dgs.lionengine.showcase.reef.RoundOptions;
import com.b3dgs.lionengine.showcase.reef.Side;
import com.b3dgs.lionengine.showcase.reef.Tuning;

/**
 * Test {@link Settings} and {@link Controls}: the default options, the values wrapping around, the keys swapped when
 * taken by another slot, and the keys of the players read as directions (ADR-0112).
 */
final class SettingsTest
{
    /**
     * The defaults: one player as the puffer, four jellies, the first maze, normal, three lives, the arrows and WASD.
     */
    @Test
    void testDefaults()
    {
        final Settings settings = new Settings();

        assertEquals(1, settings.getPlayers());
        assertEquals(Side.PUFFER, settings.getSide());
        assertFalse(settings.getSide().isReverse());
        assertEquals(Tuning.DEFAULT_HUNTERS, settings.getHunters());
        assertEquals(0, settings.getMaze());
        assertEquals("maze.coral", settings.getMazeKey());
        assertEquals(Difficulty.NORMAL, settings.getDifficulty());
        assertEquals(Tuning.DEFAULT_LIVES, settings.getLives());
        assertEquals(Key.UP, settings.getKeys().get(0));
        assertEquals(Key.D, settings.getKeys().get(Settings.KEY_COUNT - 1));
        assertEquals("UP", settings.getKeys().getLabel(0));
        assertEquals("10", Settings.number(Settings.MAX_VOLUME));
        assertEquals(new RoundOptions(1,
                                      Side.PUFFER,
                                      Tuning.DEFAULT_HUNTERS,
                                      0,
                                      Difficulty.NORMAL,
                                      Tuning.DEFAULT_LIVES),
                     settings.toRoundOptions());
    }

    /**
     * Every value wraps around its range, both ways.
     */
    @Test
    void testCycles()
    {
        final Settings settings = new Settings();
        settings.cyclePlayers(1);
        settings.cycleSide(-1);
        settings.cycleHunters(Tuning.MAX_HUNTERS - Tuning.DEFAULT_HUNTERS + 1);
        settings.cycleMaze(-1);
        settings.cycleDifficulty(-2);
        settings.cycleLives(Tuning.MAX_LIVES - Tuning.DEFAULT_LIVES + 1);
        settings.cycleMusic(Settings.MAX_VOLUME);
        settings.cycleEffects(1);

        assertEquals(2, settings.getPlayers());
        assertEquals(Side.SPECTATOR, settings.getSide());
        assertTrue(settings.getSide().isReverse());
        settings.cycleSide(-1);
        assertEquals(Side.JELLY, settings.getSide());
        assertTrue(settings.getSide().isReverse());
        assertEquals(Tuning.MIN_HUNTERS, settings.getHunters());
        assertEquals(MazeLayouts.RANDOM, settings.getMaze());
        assertEquals("maze.random", settings.getMazeKey());
        assertEquals(Difficulty.HARD, settings.getDifficulty());
        assertEquals(1, settings.getLives());
        assertEquals(5, settings.getMusic());
        assertEquals(9, settings.getEffects());
        assertTrue(Difficulty.HARD.getSpeed() > Difficulty.EASY.getSpeed());
        assertEquals(new RoundOptions(2,
                                      Side.JELLY,
                                      Tuning.MIN_HUNTERS,
                                      MazeLayouts.RANDOM,
                                      Difficulty.HARD,
                                      1),
                     settings.toRoundOptions());
    }

    /**
     * A key taken by another slot moves the previous key of the slot to it.
     */
    @Test
    void testSwap()
    {
        final Settings settings = new Settings();
        settings.getKeys().set(0, Key.W);

        assertEquals(Key.W, settings.getKeys().get(0));
        assertEquals(Key.UP, settings.getKeys().get(Settings.MOVES));
        assertEquals("UP", settings.getKeys().getLabel(Settings.MOVES));
    }

    /**
     * The keys of a player give its direction; alone, player 1 also reads the keys of player 2; a rebinding applies.
     */
    @Test
    void testControls()
    {
        final Settings settings = new Settings();
        final Controls controls = new Controls(settings);
        controls.getInput().getState().press(Key.A);
        controls.getInput().advance();

        assertEquals(Direction.LEFT, controls.getPressed(0, true));
        assertEquals(Direction.NONE, controls.getPressed(0, false));
        assertEquals(Direction.LEFT, controls.getPressed(1, false));

        settings.getKeys().set(Settings.MOVES - 1, Key.L);
        controls.apply(settings);
        controls.getInput().getState().press(Key.L);
        controls.getInput().advance();
        assertEquals(Direction.RIGHT, controls.getPressed(0, false));
    }
}
