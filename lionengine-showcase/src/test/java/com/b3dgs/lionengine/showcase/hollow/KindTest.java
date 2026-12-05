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
package com.b3dgs.lionengine.showcase.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the kinds of monsters: their names in the level, their families and their figures (REQ-DOC-001,
 * ADR-0183).
 */
final class KindTest
{
    /**
     * Creates the test.
     */
    KindTest()
    {
        super();
    }

    /**
     * Each name of the level gives its kind, and a name that no kind has is refused with the name in the message.
     */
    @Test
    void testOf()
    {
        assertSame(Kind.SKELETON, Kind.of("skeleton"));
        assertSame(Kind.KNIGHT, Kind.of("knight"));
        assertSame(Kind.GOBLIN, Kind.of("goblin"));
        assertSame(Kind.BRUTE, Kind.of("brute"));

        final IllegalArgumentException unknown = assertThrows(IllegalArgumentException.class, () -> Kind.of("dragon"));
        assertTrue(unknown.getMessage().contains("dragon"));
        assertThrows(IllegalArgumentException.class, () -> Kind.of(""));
        assertThrows(IllegalArgumentException.class, () -> Kind.of("SKELETON"));
    }

    /**
     * The elite of a family is its stronger kind, and an elite is its own elite.
     */
    @Test
    void testElite()
    {
        assertSame(Kind.KNIGHT, Kind.SKELETON.getElite());
        assertSame(Kind.KNIGHT, Kind.KNIGHT.getElite());
        assertSame(Kind.BRUTE, Kind.GOBLIN.getElite());
        assertSame(Kind.BRUTE, Kind.BRUTE.getElite());
        assertFalse(Kind.SKELETON.isElite());
        assertTrue(Kind.KNIGHT.isElite());
        assertFalse(Kind.GOBLIN.isElite());
        assertTrue(Kind.BRUTE.isElite());
        for (final Kind kind : Kind.values())
        {
            assertEquals(kind.isBony(), kind.getElite().isBony());
            assertTrue(kind.getElite().getHealth() >= kind.getHealth());
            assertTrue(kind.getElite().getDamage() >= kind.getDamage());
        }
    }

    /**
     * The skeletons are bony, slow and sturdy; the goblins are not, quick and frail; every figure is positive.
     */
    @Test
    void testFigures()
    {
        assertTrue(Kind.SKELETON.isBony());
        assertTrue(Kind.KNIGHT.isBony());
        assertFalse(Kind.GOBLIN.isBony());
        assertFalse(Kind.BRUTE.isBony());
        assertTrue(Kind.GOBLIN.getSpeed() > Kind.SKELETON.getSpeed());
        assertTrue(Kind.SKELETON.getHealth() > Kind.GOBLIN.getHealth());
        assertTrue(Kind.KNIGHT.getHealth() > Kind.SKELETON.getHealth());
        assertTrue(Kind.BRUTE.getDamage() > Kind.GOBLIN.getDamage());
        for (final Kind kind : Kind.values())
        {
            assertTrue(kind.getHealth() > 0);
            assertTrue(kind.getDamage() > 0);
            assertTrue(kind.getSpeed() > 0.0);
        }
    }
}
