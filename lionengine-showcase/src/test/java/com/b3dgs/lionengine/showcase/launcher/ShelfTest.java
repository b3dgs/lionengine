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
package com.b3dgs.lionengine.showcase.launcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of the shelf of the launcher: the choice goes round, and the strip scrolls just enough to show it whole.
 */
final class ShelfTest
{
    /** Width of a picture, in pixels. */
    private static final int WIDTH = 90;
    /** Gap between two pictures, in pixels. */
    private static final int GAP = 10;
    /** Width of the view: three pictures and a part of the next one, in pixels. */
    private static final int VIEW = 320;
    /** The games. */
    private static final List<CatalogGame> GAMES = List.of(CatalogGame.FOX_HOP,
                                                           CatalogGame.CRIMSON_FELL,
                                                           CatalogGame.GRIM_HOLLOW,
                                                           CatalogGame.STAR_MOTH,
                                                           CatalogGame.NEON_RALLY);

    /** The shelf. */
    private final Shelf shelf = new Shelf(GAMES, WIDTH, GAP, VIEW);

    /**
     * Creates the test.
     */
    ShelfTest()
    {
        super();
    }

    /**
     * Lets the strip reach its place.
     */
    private void settle()
    {
        for (int i = 0; i < 120; i++)
        {
            shelf.update(1.0 / 60.0);
        }
    }

    /**
     * The first game is chosen at the start, the last one is on its left and the first one on the right of the last.
     */
    @Test
    void testMove()
    {
        assertEquals(CatalogGame.FOX_HOP, shelf.getGame());
        shelf.move(-1);
        assertEquals(CatalogGame.NEON_RALLY, shelf.getGame());
        assertEquals(4, shelf.getIndex());
        shelf.move(1);
        assertEquals(CatalogGame.FOX_HOP, shelf.getGame());
    }

    /**
     * The strip stands still while the chosen game is whole in the view, then shows it at the edge it comes from.
     */
    @Test
    void testScroll()
    {
        shelf.choose(2);
        settle();
        assertEquals(0.0, shelf.getLeft(0));

        shelf.choose(4);
        shelf.update(1.0 / 60.0);
        assertTrue(shelf.getLeft(0) < 0.0 && shelf.getLeft(4) > VIEW - WIDTH, "The strip slides");
        settle();
        assertEquals((double) VIEW - WIDTH, shelf.getLeft(4));

        shelf.choose(3);
        settle();
        assertEquals((double) VIEW - WIDTH, shelf.getLeft(4));

        shelf.choose(0);
        settle();
        assertEquals(0.0, shelf.getLeft(0));
    }

    /**
     * The strip follows the pointer that holds it up to its two ends, the same game chosen, and slides on once it is
     * let go.
     */
    @Test
    void testDrag()
    {
        final double end = (double) VIEW - WIDTH;
        shelf.drag(-50.0);
        assertEquals(-50.0, shelf.getLeft(0));
        shelf.drag(80.0);
        assertEquals(0.0, shelf.getLeft(0));
        shelf.drag(-5_000.0);
        assertEquals(end, shelf.getLeft(4));
        assertEquals(0, shelf.getIndex());

        shelf.release(200.0);
        assertEquals(end, shelf.getLeft(4));
        settle();
        assertEquals(end + 50.0, shelf.getLeft(4));
        shelf.release(-9_000.0);
        settle();
        assertEquals(end, shelf.getLeft(4));
    }

    /**
     * A strip whose games all fit in the view does not move.
     */
    @Test
    void testDragShort()
    {
        final Shelf small = new Shelf(GAMES.subList(0, 2), WIDTH, GAP, VIEW);
        small.drag(-50.0);
        assertEquals(0.0, small.getLeft(0));
    }

    /**
     * A shelf opens on a game without sliding, and ignores a game it does not hold.
     */
    @Test
    void testOpen()
    {
        shelf.open(CatalogGame.NEON_RALLY);
        assertEquals(CatalogGame.NEON_RALLY, shelf.getGame());
        assertEquals((double) VIEW - WIDTH, shelf.getLeft(4));

        shelf.open(CatalogGame.MOONLIT_COLONNADE);
        assertEquals(CatalogGame.NEON_RALLY, shelf.getGame());
    }

    /**
     * A shelf without a game is refused.
     */
    @Test
    void testEmpty()
    {
        final List<CatalogGame> none = List.of();
        assertThrows(IllegalArgumentException.class, () -> new Shelf(none, WIDTH, GAP, VIEW));
    }
}
