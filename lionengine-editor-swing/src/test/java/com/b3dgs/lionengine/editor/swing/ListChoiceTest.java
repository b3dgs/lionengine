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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of the {@link ListChoice} without display.
 */
final class ListChoiceTest
{
    /** The number of times the choice was left. */
    private int left;
    /** The choice. */
    private final ListChoice choice = new ListChoice(List.of("a/hero.png", "a/tree.png", "b/hero.json"), () -> left++);

    /**
     * Test the values that hold the words, the selection moved within its ends and the value taken.
     */
    @Test
    void testChoose()
    {
        assertEquals(3, choice.getList().getModel().getSize());
        choice.getField().setText("HERO");
        assertEquals(2, choice.getList().getModel().getSize());
        assertEquals("a/hero.png", choice.getList().getSelectedValue());

        choice.move(5);
        assertEquals("b/hero.json", choice.getList().getSelectedValue());
        choice.move(-5);
        choice.move(1);
        assertNull(choice.getChosen());
        choice.choose();
        assertEquals("b/hero.json", choice.getChosen());
        assertEquals(1, left);
    }

    /**
     * Test words no value holds: nothing to take.
     */
    @Test
    void testNone()
    {
        choice.getField().setText("none");
        choice.move(1);
        choice.choose();

        assertNull(choice.getChosen());
        assertEquals(0, left);
    }
}
