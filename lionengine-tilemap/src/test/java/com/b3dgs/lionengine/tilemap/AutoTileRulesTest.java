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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link AutoTileRules} and its builder: the neighbor bits, the first match, the care masks, no match, the
 * checks and the immutability (REQ-MAP-006, ADR-0032, ADR-0089).
 */
final class AutoTileRulesTest
{
    /**
     * Creates the test.
     */
    AutoTileRulesTest()
    {
        super();
    }

    /**
     * Bit 0 is north, then clockwise to north-west, bit 7; every bit is {@link AutoTileRules#ALL}.
     */
    @Test
    void testBits()
    {
        assertEquals(1, AutoTileRules.NORTH);
        assertEquals(2, AutoTileRules.NORTH_EAST);
        assertEquals(4, AutoTileRules.EAST);
        assertEquals(8, AutoTileRules.SOUTH_EAST);
        assertEquals(16, AutoTileRules.SOUTH);
        assertEquals(32, AutoTileRules.SOUTH_WEST);
        assertEquals(64, AutoTileRules.WEST);
        assertEquals(128, AutoTileRules.NORTH_WEST);
        assertEquals(255, AutoTileRules.ALL);
        assertEquals(-1, AutoTileRules.NONE.match(0));
    }

    /**
     * The empty list matches nothing.
     */
    @Test
    void testNone()
    {
        assertEquals(0, AutoTileRules.NONE.size());
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            assertEquals(AutoTileRules.NO_MATCH, AutoTileRules.NONE.match(mask));
        }
    }

    /**
     * The rules keep their values and order.
     */
    @Test
    void testValues()
    {
        final AutoTileRules rules = new AutoTileRules.Builder().add(3, 7, 2).add(0, 255, 5).build();

        assertEquals(2, rules.size());
        assertEquals(3, rules.getNeighbors(0));
        assertEquals(7, rules.getCare(0));
        assertEquals(2, rules.getTile(0));
        assertEquals(0, rules.getNeighbors(1));
        assertEquals(255, rules.getCare(1));
        assertEquals(5, rules.getTile(1));
    }

    /**
     * The first matching rule wins, even when a later one matches too.
     */
    @Test
    void testFirstMatch()
    {
        final AutoTileRules rules = new AutoTileRules.Builder().add(0, AutoTileRules.NORTH, 1)
                                                               .add(0, AutoTileRules.NORTH | AutoTileRules.SOUTH, 2)
                                                               .add(0, 0, 3)
                                                               .build();

        assertEquals(1, rules.match(0));
        assertEquals(1, rules.match(AutoTileRules.SOUTH));
        assertEquals(3, rules.match(AutoTileRules.NORTH));
        assertEquals(3, rules.match(AutoTileRules.ALL));
    }

    /**
     * Only the neighbors of the care mask matter, and the bits of the expected neighbors outside it are ignored.
     */
    @Test
    void testCare()
    {
        final int sides = AutoTileRules.NORTH | AutoTileRules.EAST | AutoTileRules.SOUTH | AutoTileRules.WEST;
        final AutoTileRules rules = new AutoTileRules.Builder().add(AutoTileRules.ALL & ~AutoTileRules.NORTH, sides, 4)
                                                               .build();

        assertEquals(4, rules.match(sides & ~AutoTileRules.NORTH));
        assertEquals(4, rules.match(AutoTileRules.ALL & ~AutoTileRules.NORTH));
        assertEquals(4,
                     rules.match(AutoTileRules.EAST
                                 | AutoTileRules.SOUTH
                                 | AutoTileRules.WEST
                                 | AutoTileRules.NORTH_EAST));
        assertEquals(AutoTileRules.NO_MATCH, rules.match(AutoTileRules.ALL));
        assertEquals(AutoTileRules.NO_MATCH, rules.match(AutoTileRules.EAST | AutoTileRules.SOUTH));
    }

    /**
     * Without a matching rule, the result is {@link AutoTileRules#NO_MATCH}.
     */
    @Test
    void testNoMatch()
    {
        final AutoTileRules rules = new AutoTileRules.Builder().add(AutoTileRules.ALL, AutoTileRules.ALL, 0).build();

        assertEquals(0, rules.match(AutoTileRules.ALL));
        assertEquals(AutoTileRules.NO_MATCH, rules.match(AutoTileRules.ALL - 1));
        assertEquals(AutoTileRules.NO_MATCH, rules.match(0));
    }

    /**
     * Masks outside {@code [0, 255]} and negative tiles are refused, and nothing is added.
     *
     * @param mask An invalid mask.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 256, Integer.MIN_VALUE, Integer.MAX_VALUE
    })
    void testInvalidMask(int mask)
    {
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();

        assertThrows(IllegalArgumentException.class, () -> builder.add(mask, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.add(0, mask, 0));
        assertThrows(IllegalArgumentException.class, () -> AutoTileRules.NONE.match(mask));
        assertEquals(0, builder.build().size());
    }

    /**
     * A negative tile is refused.
     */
    @Test
    void testNegativeTile()
    {
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();

        assertThrows(IllegalArgumentException.class, () -> builder.add(0, 0, -1));
        assertEquals(0, builder.build().size());
    }

    /**
     * The index of a rule is checked.
     *
     * @param index An invalid index.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        -1, 1
    })
    void testInvalidIndex(int index)
    {
        final AutoTileRules rules = new AutoTileRules.Builder().add(0, 0, 0).build();

        assertThrows(IndexOutOfBoundsException.class, () -> rules.getNeighbors(index));
        assertThrows(IndexOutOfBoundsException.class, () -> rules.getCare(index));
        assertThrows(IndexOutOfBoundsException.class, () -> rules.getTile(index));
    }

    /**
     * A built list does not change when the builder goes on, past its initial capacity.
     */
    @Test
    void testImmutable()
    {
        final AutoTileRules.Builder builder = new AutoTileRules.Builder().add(1, 1, 1);
        final AutoTileRules first = builder.build();
        for (int i = 0; i < 20; i++)
        {
            assertSame(builder, builder.add(i, AutoTileRules.ALL, i));
        }
        final AutoTileRules second = builder.build();

        assertEquals(1, first.size());
        assertEquals(1, first.getTile(0));
        assertEquals(21, second.size());
        for (int i = 0; i < 20; i++)
        {
            assertEquals(i, second.getNeighbors(i + 1));
            assertEquals(i, second.getTile(i + 1));
        }
        assertEquals(19, second.getMaxTile());
        assertEquals(AutoTileRules.NO_MATCH, AutoTileRules.NONE.getMaxTile());
    }
}
