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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test {@link RegistryIds} (REQ-DEF-003, ADR-0032, ADR-0458).
 */
final class RegistryIdsTest
{
    /**
     * Creates the test.
     */
    RegistryIdsTest()
    {
        super();
    }

    /**
     * An id is a namespace and a name, a name one part.
     *
     * @param text The text.
     * @param id Whether it is an id.
     * @param name Whether it is a name.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "game:hero, true, false",
        "g:h, true, false",
        "my-game_2:big_hero-3, true, false",
        "hero, false, true",
        "h, false, true",
        "hero-2_b, false, true",
        "'', false, false",
        "':', false, false",
        "game:, false, false",
        "':hero', false, false",
        "game:hero:two, false, false",
        "Game:hero, false, false",
        "game:Hero, false, false",
        "2game:hero, false, false",
        "game:-hero, false, false",
        "game: hero, false, false",
        "Hero, false, false",
        "2hero, false, false",
        "_hero, false, false",
        "he ro, false, false",
        "h.ero, false, false"
    })
    void testForm(String text, boolean id, boolean name)
    {
        assertEquals(id, RegistryIds.isValid(text));
        assertEquals(name, RegistryIds.isValidName(text));
    }

    /**
     * {@code null} and letters and digits that are not ASCII are refused.
     */
    @Test
    void testRefused()
    {
        final String accented = "h" + (char) 0xE9 + "ro";
        final String wide = "hero" + (char) 0xFF11;

        assertFalse(RegistryIds.isValid(null));
        assertFalse(RegistryIds.isValidName(null));
        assertFalse(RegistryIds.isValid("game:" + accented));
        assertFalse(RegistryIds.isValidName(accented));
        assertFalse(RegistryIds.isValidName(wide));
    }
}
