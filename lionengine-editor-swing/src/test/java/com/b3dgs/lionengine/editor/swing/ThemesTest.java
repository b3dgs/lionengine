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
import static org.junit.jupiter.api.Assertions.assertTrue;

import javax.swing.UIManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;

/**
 * Test the {@link Themes}: the light and the dark theme of FlatLaf installed and switched, without a display.
 */
final class ThemesTest
{
    /**
     * Installs the light theme again.
     */
    @AfterEach
    void restore()
    {
        Themes.install(EditorState.LIGHT);
    }

    /**
     * Test the themes installed and switched.
     */
    @Test
    void testThemes()
    {
        assertTrue(Themes.install(EditorState.DARK));
        assertEquals(FlatMacDarkLaf.class, UIManager.getLookAndFeel().getClass());
        assertEquals(EditorState.DARK, Themes.getInstalled());

        assertTrue(Themes.switchTo(EditorState.LIGHT));
        assertEquals(FlatMacLightLaf.class, UIManager.getLookAndFeel().getClass());
        assertEquals(EditorState.LIGHT, Themes.getInstalled());
    }
}
