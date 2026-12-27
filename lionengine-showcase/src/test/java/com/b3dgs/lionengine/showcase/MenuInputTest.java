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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.Key;

/**
 * Test {@link MenuInput}.
 */
final class MenuInputTest
{
    /** The input. */
    private final MenuInput input = new MenuInput(new BindingsBuilder().build());
    /** The keys, one slot. */
    private final KeySlots keys = new KeySlots(Key.F);

    /**
     * Creates the test.
     */
    MenuInputTest()
    {
        super();
    }

    /**
     * Captures a key pressed at the next step.
     *
     * @param code The key.
     * @return {@code true} if the capture ended.
     */
    private boolean capture(int code)
    {
        input.startCapture();
        input.getState().press(code);
        input.advance();
        return input.capture(keys, 0);
    }

    /**
     * {@code ESCAPE} and the back key of Android give up the capture: the slot keeps its key.
     *
     * @param code The key that cancels.
     */
    @ParameterizedTest
    @ValueSource(ints = {Key.ESCAPE, Key.BACK})
    void testCancel(int code)
    {
        assertTrue(capture(code));

        assertEquals(Key.F, keys.get(0));
        assertFalse(input.isCapturing());
    }

    /**
     * Any other key is bound to the slot.
     */
    @Test
    void testBind()
    {
        assertTrue(capture(Key.G));

        assertEquals(Key.G, keys.get(0));
        assertFalse(input.isCapturing());
    }
}
