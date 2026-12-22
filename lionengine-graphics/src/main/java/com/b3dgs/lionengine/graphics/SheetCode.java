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

import java.util.Collections;
import java.util.Map;

/**
 * Content of a sheet added in code, which has no file: every image suits it, and it has neither animation nor template.
 */
enum SheetCode implements SheetContent
{
    /** The only one. */
    INSTANCE;

    @Override
    public void check(int width, int height)
    {
        // Nothing but the cells to check, which are when the image is cut.
    }

    @Override
    public Map<String, Animation> getAnimations()
    {
        return Collections.emptyMap();
    }

    @Override
    public Map<String, ColorMapping> getTemplates()
    {
        return Collections.emptyMap();
    }
}
