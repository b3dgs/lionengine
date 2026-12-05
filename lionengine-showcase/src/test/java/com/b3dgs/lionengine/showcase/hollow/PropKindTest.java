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
 * Tests of the kinds of props: their names in the level and whether they stand in the way (REQ-DOC-001, ADR-0185).
 */
final class PropKindTest
{
    /**
     * Creates the test.
     */
    PropKindTest()
    {
        super();
    }

    /**
     * Each name of the level gives its kind, and a name that no kind has is refused with the name in the message.
     */
    @Test
    void testOf()
    {
        assertSame(PropKind.TREE, PropKind.of("tree"));
        assertSame(PropKind.DEAD_TREE, PropKind.of("dead_tree"));
        assertSame(PropKind.BARREL, PropKind.of("barrel"));
        assertSame(PropKind.FIRE, PropKind.of("fire"));

        final IllegalArgumentException unknown = assertThrows(IllegalArgumentException.class,
                                                              () -> PropKind.of("chest"));
        assertTrue(unknown.getMessage().contains("chest"));
        assertThrows(IllegalArgumentException.class, () -> PropKind.of(""));
        assertThrows(IllegalArgumentException.class, () -> PropKind.of("TREE"));
    }

    /**
     * Each kind tells its name, and only the fire does not stand.
     */
    @Test
    void testFigures()
    {
        assertEquals("tree", PropKind.TREE.getLabel());
        assertEquals("dead_tree", PropKind.DEAD_TREE.getLabel());
        assertEquals("barrel", PropKind.BARREL.getLabel());
        assertEquals("fire", PropKind.FIRE.getLabel());
        assertTrue(PropKind.TREE.isStanding());
        assertTrue(PropKind.DEAD_TREE.isStanding());
        assertTrue(PropKind.BARREL.isStanding());
        assertFalse(PropKind.FIRE.isStanding());
    }
}
