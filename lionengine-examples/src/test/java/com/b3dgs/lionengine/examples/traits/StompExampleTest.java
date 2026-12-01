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
package com.b3dgs.lionengine.examples.traits;

import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.traits.ContactSide;

/**
 * Tests of {@link StompExample}: the falling hero comes from above, the walking one from the left (REQ-STD-013,
 * REQ-DOC-001).
 */
final class StompExampleTest
{
    /**
     * Creates the test.
     */
    StompExampleTest()
    {
        super();
    }

    /**
     * The sides of the two contacts.
     */
    @Test
    void testRun()
    {
        final ContactSide[] sides = StompExample.run();

        assertSame(ContactSide.ABOVE, sides[0]);
        assertSame(ContactSide.LEFT, sides[1]);
    }
}
