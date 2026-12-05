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
package com.b3dgs.lionengine.platform;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Contract suite of {@link WindowAppearance} (REQ-PLATFORM-003, ADR-0020, ADR-0045, ADR-0139).
 *
 * <p>
 * Published in the {@code platform-api} test JAR: an implementation binds it by extending this class and creating an
 * appearance with no title and no icon set by the game. The values given are read back as they were given; what the
 * window system does with them is checked by the platform tests of each implementation.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class WindowAppearanceContract
{
    /**
     * Creates the appearance under test, with nothing set.
     *
     * @return The appearance.
     */
    protected abstract WindowAppearance createAppearance();

    /**
     * Nothing is set at first: an empty title and the engine icon (ADR-0187).
     */
    @Test
    void testInitial()
    {
        final WindowAppearance appearance = createAppearance();

        assertEquals("", appearance.getTitle());
        assertSame(WindowIcon.getEngineIcon(), appearance.getIcon());
    }

    /**
     * The title is read back as given, an empty one included, and the last one wins.
     */
    @Test
    void testTitle()
    {
        final WindowAppearance appearance = createAppearance();

        appearance.setTitle("Neon Rally");
        assertEquals("Neon Rally", appearance.getTitle());
        appearance.setTitle("");
        assertEquals("", appearance.getTitle());
        appearance.setTitle("Fox Hop - é");
        assertEquals("Fox Hop - é", appearance.getTitle());
    }

    /**
     * The icon is read back, and the last one wins.
     */
    @Test
    void testIcon()
    {
        final WindowAppearance appearance = createAppearance();
        final WindowIcon first = new WindowIcon(2, 1, new int[]
        {
            0xFF112233, 0x80445566
        });
        final WindowIcon second = new WindowIcon(1, 1, new int[]
        {
            0xFFFFFFFF
        });

        appearance.setIcon(first);
        assertSame(first, appearance.getIcon());
        assertArrayEquals(new int[]
        {
            0xFF112233, 0x80445566
        }, appearance.getIcon().getPixels());
        appearance.setIcon(second);
        assertSame(second, appearance.getIcon());
    }

    /**
     * A {@code null} title or icon is refused and the values stay.
     */
    @Test
    void testRefusals()
    {
        final WindowAppearance appearance = createAppearance();
        final WindowIcon icon = new WindowIcon(1, 1, new int[]
        {
            1
        });
        appearance.setTitle("kept");
        appearance.setIcon(icon);

        assertThrows(IllegalArgumentException.class, () -> appearance.setTitle(null));
        assertThrows(IllegalArgumentException.class, () -> appearance.setIcon(null));
        assertEquals("kept", appearance.getTitle());
        assertSame(icon, appearance.getIcon());
    }
}
