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

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

/**
 * The themes of the window (ADR-0334 decision 1): the light and the dark theme of FlatLaf, which also follows the
 * scale of the screen.
 */
final class Themes
{
    /**
     * Installs a theme as the look and feel, before the components are created.
     *
     * @param theme {@link EditorState#DARK} for the dark theme, the light theme otherwise.
     * @return {@code true} if the look and feel was installed.
     */
    static boolean install(String theme)
    {
        final boolean installed;
        if (EditorState.DARK.equals(theme))
        {
            installed = FlatDarkLaf.setup();
        }
        else
        {
            installed = FlatLightLaf.setup();
        }
        return installed;
    }

    /**
     * Switches every window to a theme.
     *
     * @param theme {@link EditorState#DARK} for the dark theme, the light theme otherwise.
     * @return {@code true} if the look and feel was installed.
     */
    static boolean switchTo(String theme)
    {
        final boolean installed = install(theme);
        FlatLaf.updateUI();
        return installed;
    }

    /**
     * Returns the theme of the look and feel installed.
     *
     * @return {@link EditorState#DARK} when a dark FlatLaf theme is installed, {@link EditorState#LIGHT} otherwise.
     */
    static String getInstalled()
    {
        return FlatLaf.isLafDark() ? EditorState.DARK : EditorState.LIGHT;
    }

    /**
     * Private constructor.
     */
    private Themes()
    {
        throw new UnsupportedOperationException();
    }
}
