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
package com.b3dgs.lionengine.editor.swing.color;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test the editor of a copper list.
 */
final class GradientEditorTest
{
    /** The highest line of a key. */
    private static final int LAST = 4095;

    /** The last keys given, {@code null} for none. */
    private List<ColorKey> given;

    /**
     * Test that no key leaves the lines a sky can fill, moved or added after the last one.
     */
    @Test
    void testLimits()
    {
        final GradientEditor editor = new GradientEditor(new GradientEditor.Listener()
        {
            @Override
            public void change(List<ColorKey> keys, boolean held)
            {
                given = new ArrayList<>(keys);
            }

            @Override
            public void refresh()
            {
                // Nothing shown
            }
        });
        editor.show(List.of(new ColorKey(0, 0), new ColorKey(LAST - 1, 0xFFFFFF)), LAST, true, List.of());

        editor.getHand().add(LAST + 10);

        assertEquals(List.of(0, LAST - 1, LAST), given.stream().map(ColorKey::line).toList());

        given = null;
        editor.show(List.of(new ColorKey(0, 0), new ColorKey(LAST, 0xFFFFFF)), LAST, true, List.of());
        editor.getHand().add(LAST + 10);

        assertNull(given);
    }
}
