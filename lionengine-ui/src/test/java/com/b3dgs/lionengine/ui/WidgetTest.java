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
package com.b3dgs.lionengine.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the common state of {@link Widget}, of {@link Label} and of {@link Button}: defaults, setters and refusals
 * (REQ-UI-005, ADR-0198 decision 6, ADR-0201).
 */
final class WidgetTest
{
    /**
     * A label is enabled, visible, at {@code (0, 0)} of size 1 by 1, without value text, in no page, and never
     * focusable.
     */
    @Test
    void testLabelDefaults()
    {
        final Label label = new Label("title", "TITLE");

        assertEquals("title", label.getId());
        assertEquals("TITLE", label.getLabel());
        assertEquals("", label.getValueText().toString());
        assertEquals(0, label.getX());
        assertEquals(0, label.getY());
        assertEquals(1, label.getWidth());
        assertEquals(1, label.getHeight());
        assertTrue(label.isEnabled());
        assertTrue(label.isVisible());
        assertFalse(label.isFocusable());
        assertNull(label.getPage());
        assertNull(label.target());
    }

    /**
     * A button is focusable while enabled and visible, and opens the page it was given.
     */
    @Test
    void testButton()
    {
        try (UiFixture fixture = new UiFixture(); UiScreen screen = fixture.createScreen())
        {
            final Page page = new Page(screen);
            final Button plain = new Button("plain", "");
            final Button opener = new Button("opener", "", page);

            assertTrue(plain.isFocusable());
            assertFalse(plain.hasTargetPage());
            assertNull(plain.getTargetPage());
            assertTrue(opener.hasTargetPage());
            assertSame(page, opener.getTargetPage());
            assertSame(page, opener.target());

            plain.setEnabled(false);
            assertFalse(plain.isEnabled());
            assertFalse(plain.isFocusable());
            plain.setEnabled(true);
            plain.setVisible(false);
            assertFalse(plain.isVisible());
            assertFalse(plain.isFocusable());
        }
    }

    /**
     * The rectangle is set; a size below 1 is refused and nothing changes.
     */
    @Test
    void testBounds()
    {
        final Button button = new Button("button", "");

        button.setBounds(-4, 7, 30, 12);

        assertEquals(-4, button.getX());
        assertEquals(7, button.getY());
        assertEquals(30, button.getWidth());
        assertEquals(12, button.getHeight());
        assertThrows(IllegalArgumentException.class, () -> button.setBounds(0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> button.setBounds(0, 0, 1, 0));
        assertEquals(-4, button.getX());
        assertEquals(30, button.getWidth());
    }

    /**
     * The label and the value text are kept by reference, so that a reused builder changes what is drawn; {@code null}
     * is refused and nothing changes.
     */
    @Test
    void testTexts()
    {
        final Button button = new Button("button", "KEY");
        final StringBuilder key = new StringBuilder("A");

        button.setValueText(key);
        button.setLabel(key);

        assertSame(key, button.getValueText());
        assertSame(key, button.getLabel());
        assertThrows(IllegalArgumentException.class, () -> button.setLabel(null));
        assertThrows(IllegalArgumentException.class, () -> button.setValueText(null));
        assertSame(key, button.getLabel());
        assertSame(key, button.getValueText());
    }

    /**
     * A {@code null} or empty id, a {@code null} label and a {@code null} page are refused.
     */
    @Test
    void testCreationRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new Label(null, ""));
        assertThrows(IllegalArgumentException.class, () -> new Label("", ""));
        assertThrows(IllegalArgumentException.class, () -> new Label("label", null));
        assertThrows(IllegalArgumentException.class, () -> new Button(null, ""));
        assertThrows(IllegalArgumentException.class, () -> new Button("", ""));
        assertThrows(IllegalArgumentException.class, () -> new Button("button", null));
        assertThrows(IllegalArgumentException.class, () -> new Button("button", "", null));
    }
}
