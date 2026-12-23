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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.bog.Arena;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.showcase.bog.Match;

/**
 * Tests of the end of a match in the game (real-time-strategy.md, "End of a match"; ADR-0286): the banner of a victory
 * and of a defeat, and the way back to the menu after 3 s.
 */
final class BannerTest
{
    /** Steps the banner waits before a key goes back to the menu. */
    private static final int WAIT = (int) (Banner.WAIT * Harness.SECOND);

    /** The game. */
    private Harness harness;

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        if (harness != null)
        {
            harness.close();
        }
    }

    /**
     * A victory in the game: the banner of the victory with the statistics of both sides, kept as they were at the
     * end, a key before 3 s doing nothing and one after it going back to the menu.
     */
    @Test
    void testVictory()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        final Match match = scene.getMatch();
        Arena.ruin(match, Match.COMPUTER);
        harness.frames(2);
        final Banner banner = scene.getBanner();
        assertTrue(banner.isShown());
        assertEquals("VICTORY", banner.getTitle());
        assertEquals(Integer.toString(Fixtures.WORKERS), banner.getValue(1, Fixtures.LOST));
        assertEquals(Integer.toString(Fixtures.WORKERS), banner.getValue(0, Fixtures.SLAIN));
        harness.tap(Key.SPACE);
        assertEquals(scene, harness.play());
        harness.frames(WAIT);
        assertEquals(Integer.toString(Fixtures.WORKERS), banner.getValue(1, Fixtures.LOST));
        harness.tap(Key.SPACE);
        harness.frames(1);
        assertEquals(MenuScene.MAIN, harness.menu().getPage());
    }

    /**
     * A surrender from the pause page: {@code RESUME}, {@code SURRENDER}, {@code QUIT}; the banner of the defeat.
     */
    @Test
    void testPauseSurrender()
    {
        harness = new Harness(false);
        final PlayScene scene = harness.startMatch();
        harness.tap(Key.P);
        harness.tap(Key.DOWN);
        assertEquals("SURRENDER", scene.getPause().getChosen());
        harness.tap(Key.ENTER);
        harness.frames(2);
        assertEquals(Match.COMPUTER, scene.getMatch().getResult());
        assertEquals("DEFEAT", scene.getBanner().getTitle());
        assertEquals(Pointer.ARROW, scene.getCursor());
    }
}
