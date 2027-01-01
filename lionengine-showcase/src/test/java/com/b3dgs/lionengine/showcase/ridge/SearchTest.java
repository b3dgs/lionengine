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
package com.b3dgs.lionengine.showcase.ridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the search of a shot: its parts are of the same size, and change nothing to what it finds (ADR-0633).
 */
final class SearchTest
{
    /** The most shots of a part: those asked, then the halvings of the last power for every target. */
    private static final int MOST = Tuning.SEARCH_SHOTS + Tuning.SEARCH_HALVINGS * Tuning.CREW_CARTS;

    /** The data. */
    private Fixtures fixtures;
    /** The search. */
    private Search search;
    /** The match. */
    private Match match;

    /**
     * Creates a search with every crop on the flat ground.
     */
    @BeforeEach
    void before()
    {
        fixtures = new Fixtures();
        match = fixtures.startFlat(Seat.COMPUTER, Skill.HARD);
        final Field field = match.getField();
        search = new Search(field, fixtures.getData().getCrops(), new Scout(field));
    }

    /**
     * Closes the data.
     */
    @AfterEach
    void after()
    {
        fixtures.close();
    }

    /**
     * Starts the search of the first cart.
     */
    private void start()
    {
        search.start(match.getCart(0), match.getPouch(0), true, true, Fixtures.STEP);
    }

    /**
     * Test that no part follows many more shots than asked, and that each goes on.
     */
    @Test
    void testParts()
    {
        start();
        int before = 0;
        int parts = 0;
        while (!search.isOver())
        {
            search.advance(Tuning.SEARCH_SHOTS);
            final int shots = search.getShots() - before;
            before = search.getShots();
            parts++;
            assertTrue(shots <= MOST, "Shots " + shots);
        }

        assertTrue(parts > 1, "Parts " + parts);
    }

    /**
     * Test that the shot found does not depend on the size of the parts.
     */
    @Test
    void testSameShot()
    {
        start();
        search.advance(Integer.MAX_VALUE / 2);
        assertTrue(search.isOver());
        final Solution whole = search.choose(Double.MAX_VALUE);
        assertNotNull(whole);
        final Crop crop = whole.getCrop();
        final double angle = whole.getAngle();
        final double power = whole.getPower();
        final int shots = search.getShots();

        start();
        while (!search.isOver())
        {
            search.advance(1);
        }
        final Solution parts = search.choose(Double.MAX_VALUE);

        assertEquals(crop, parts.getCrop());
        assertEquals(angle, parts.getAngle());
        assertEquals(power, parts.getPower());
        assertEquals(shots, search.getShots());
    }
}
