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
package com.b3dgs.lionengine.platform.web;

import com.b3dgs.lionengine.platform.SystemCursor;

/**
 * System cursor over the canvas (REQ-PLATFORM-004, ADR-0545). Plain Java, thread of the page.
 */
final class WebCursor implements SystemCursor
{
    /** Whether the cursor shows. */
    private boolean visible = true;
    /** Whether the value changed since it was applied. */
    private boolean changed;

    /**
     * Creates the cursor, visible.
     */
    WebCursor()
    {
        super();
    }

    /**
     * Applies the value to the page if it changed.
     *
     * @param page The page.
     */
    void apply(Page page)
    {
        if (changed)
        {
            changed = false;
            page.setCursorVisible(visible);
        }
    }

    @Override
    public void setVisible(boolean visible)
    {
        if (visible != this.visible)
        {
            this.visible = visible;
            changed = !changed;
        }
    }

    @Override
    public boolean isVisible()
    {
        return visible;
    }
}
