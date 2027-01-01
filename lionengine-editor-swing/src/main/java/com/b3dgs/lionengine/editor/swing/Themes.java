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

import java.util.Map;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;

/**
 * The themes of the window (ADR-0334 decision 1): the light and the dark theme of FlatLaf, with the
 * rounded widgets of its macOS themes on every system (ADR-0630), which also follow the scale of the screen; and the
 * size of the texts, as a part of that of the system.
 */
final class Themes
{
    /** The background of the entries selected: soft, so that their icons keep their colors. */
    private static final String SELECTION = "mix(@accentBaseColor,@componentBackground,28%)";

    /**
     * Installs a theme as the look and feel, before the components are created.
     *
     * @param theme {@link EditorState#DARK} for the dark theme, the light theme otherwise.
     * @return {@code true} if the look and feel was installed.
     */
    static boolean install(String theme)
    {
        if (FlatLaf.getGlobalExtraDefaults() == null)
        {
            setTextSize(EditorState.TEXT_SIZES.get(0).intValue());
        }
        final boolean installed;
        if (EditorState.DARK.equals(theme))
        {
            installed = FlatMacDarkLaf.setup();
        }
        else
        {
            installed = FlatMacLightLaf.setup();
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
     * Sets the size of the texts for the next theme installed or switched to; icons and rows follow it.
     *
     * @param percent The size, in percents of that of the system.
     */
    static void setTextSize(int percent)
    {
        FlatLaf.setGlobalExtraDefaults(Map.of("defaultFont",
                                              percent + "%",
                                              "Tree.selectionBackground",
                                              SELECTION,
                                              "Tree.selectionForeground",
                                              "$Tree.foreground",
                                              "List.selectionBackground",
                                              SELECTION,
                                              "List.selectionForeground",
                                              "$List.foreground"));
    }

    /**
     * Private constructor.
     */
    private Themes()
    {
        throw new UnsupportedOperationException();
    }
}
