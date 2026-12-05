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

import java.util.Locale;

import org.junit.jupiter.api.Test;

/**
 * Tests of the kinds of monsters: their names in the level, their families and their figures (REQ-DOC-001,
 * ADR-0183).
 */
final class KindTest
{
    /** Tolerance of the figures. */
    private static final double DELTA = 1.0e-9;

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

    /**
     * The troll is heavy, slow, far sturdier and stronger than every other kind, is its own elite and has the wider and
     * slower blows of the heavy kinds.
     */
    @Test
    void testTroll()
    {
        assertSame(Kind.TROLL, Kind.of("troll"));
        assertEquals("troll", Kind.TROLL.getLabel());
        assertEquals(240, Kind.TROLL.getHealth());
        assertEquals(34, Kind.TROLL.getDamage());
        assertEquals(1.3, Kind.TROLL.getSpeed(), DELTA);
        assertFalse(Kind.TROLL.isBony());
        assertFalse(Kind.TROLL.isElite());
        assertSame(Kind.TROLL, Kind.TROLL.getElite());
        assertTrue(Kind.TROLL.isHeavy());
        for (final Kind kind : Kind.values())
        {
            if (kind != Kind.TROLL)
            {
                assertTrue(Kind.TROLL.getHealth() > kind.getHealth());
                assertTrue(Kind.TROLL.getDamage() > kind.getDamage());
                assertTrue(Kind.TROLL.getSpeed() < kind.getSpeed());
            }
        }
    }

    /**
     * The blows of every kind: the heavy kind has the figures of the heavy blows, the others the usual ones, and a
     * monster starts a blow within its range and reaches farther than that.
     */
    @Test
    void testStrike()
    {
        for (final Kind kind : Kind.values())
        {
            final boolean heavy = kind == Kind.TROLL;
            assertEquals(heavy, kind.isHeavy());
            assertEquals(heavy ? Tuning.HEAVY_RANGE : Tuning.STRIKE_RANGE, kind.getStrikeRange(), DELTA);
            assertEquals(heavy ? Tuning.HEAVY_REACH : Tuning.STRIKE_REACH, kind.getStrikeReach(), DELTA);
            assertEquals(heavy ? Tuning.HEAVY_TIME : Tuning.STRIKE_TIME, kind.getStrikeTime(), DELTA);
            assertEquals(heavy ? Tuning.HEAVY_HIT : Tuning.STRIKE_HIT, kind.getStrikeHit(), DELTA);
            assertEquals(heavy ? Tuning.HEAVY_RECOVER : Tuning.RECOVER_TIME, kind.getRecover(), DELTA);
            assertTrue(kind.getStrikeReach() >= kind.getStrikeRange());
            assertTrue(kind.getStrikeHit() < kind.getStrikeTime());
            assertEquals(kind.name().toLowerCase(Locale.ROOT), kind.getLabel());
        }
    }
}
