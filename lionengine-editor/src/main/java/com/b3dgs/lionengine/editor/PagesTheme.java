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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * Creates the theme a game draws its interface pages with, for the view of the page files in the editor
 * ({@link PagesData#setTheme(PagesTheme)}, ADR-0594).
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface PagesTheme
{
    /**
     * Creates the theme.
     *
     * @param sheets The sheets to load the font into, released with the view.
     * @param resources The resources of the page file, its key relative to their root.
     * @return The theme (never {@code null}); its images are read from the same resources.
     */
    UiTheme create(SheetGroup sheets, Resources resources);
}
