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
package com.b3dgs.lionengine.examples.resources;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.StringTable;

/**
 * Runs {@link LocalizationExample} (REQ-DOC-001, REQ-L10N-001 to REQ-L10N-003).
 */
final class LocalizationExampleTest
{
    /**
     * Creates the test.
     */
    LocalizationExampleTest()
    {
        super();
    }

    /**
     * English uses its own plural rule.
     */
    @Test
    void testEnglish()
    {
        assertEquals(List.of("Score: 120", "0 lives left", "1 life left", "2 lives left", "Start", "Quit"),
                     LocalizationExample.lines(LocalizationExample.load("en"), "120"));
    }

    /**
     * French says 0 in the singular, and reads the key it lacks from English.
     */
    @Test
    void testFrench()
    {
        final StringTable french = LocalizationExample.load("fr");

        assertEquals(List.of("Score : 120", "0 vie restante", "1 vie restante", "2 vies restantes", "Commencer", "Quit"),
                     LocalizationExample.lines(french, "120"));
        assertEquals(List.of("menu.quit"), french.findMissing(LocalizationExample.load("en")));
    }

    /**
     * A language not shipped is refused; the example runs.
     */
    @Test
    void testMain()
    {
        assertThrows(IllegalArgumentException.class, () -> LocalizationExample.load("de"));
        assertDoesNotThrow(() -> LocalizationExample.main(new String[0]));
        assertDoesNotThrow(() -> LocalizationExample.main(new String[]
        {
            LocalizationExample.FR
        }));
    }
}
