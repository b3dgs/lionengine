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
package com.b3dgs.lionengine.graphics;

import java.util.Map;

/**
 * Content of a file a sheet is read from, for {@link SheetGroup}: the check of the image before the sheet is created,
 * and the animations and templates the sheet keeps (ADR-0033, ADR-0195). Implemented by {@link SheetDefinition} for
 * {@link SheetLoader}, by {@link FontDefinition} for {@link FontLoader}, by {@link AsepriteDefinition} for
 * {@link AsepriteLoader}, and by {@link SheetCode} for a sheet added in code.
 */
interface SheetContent
{
    /**
     * Checks the image of the sheet, after it is loaded and before the sheet is created.
     *
     * @param width The width of the image in pixels.
     * @param height The height of the image in pixels.
     * @throws com.b3dgs.lionengine.DefinitionException If the image does not suit the file.
     */
    void check(int width, int height);

    /**
     * Returns the animations.
     *
     * @return The animations by name, in the order of the file, unmodifiable; empty if none.
     */
    Map<String, Animation> getAnimations();

    /**
     * Returns the templates.
     *
     * @return The color mappings by name, in the order of the file, unmodifiable; empty if none.
     */
    Map<String, ColorMapping> getTemplates();
}
