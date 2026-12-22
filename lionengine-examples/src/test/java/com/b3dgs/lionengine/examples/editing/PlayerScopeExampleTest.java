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
package com.b3dgs.lionengine.examples.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.edit.live.PlayerScope;

/**
 * Test {@link PlayerScopeExample}.
 */
final class PlayerScopeExampleTest
{
    /**
     * The crates are moved and placed, a removal and a painted cell refused.
     */
    @Test
    void testRun()
    {
        assertEquals(List.of("move a crate: allowed",
                             "place a crate: allowed",
                             "remove a crate: Not allowed for a player: remove /layers/1/objects/0",
                             "paint a cell: Not allowed for a player: replace /layers/0/rows/2"),
                     PlayerScopeExample.run());
    }

    /**
     * The scope is closed and holds the yard.
     */
    @Test
    void testScope()
    {
        final PlayerScope scope = PlayerScopeExample.createScope();

        assertTrue(scope.isClosed());
        assertTrue(scope.isLevel(LevelEditExample.LEVEL));
    }
}
