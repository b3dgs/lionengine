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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;

/**
 * Title and icon of the page, those of its tab (REQ-PLATFORM-004, ADR-0545). The page keeps its own until the game sets
 * them. Plain Java, thread of the page.
 */
final class WebAppearance implements WindowAppearance
{
    /** Title. */
    private String title = "";
    /** Icon, {@code null} for the one of the engine. */
    private WindowIcon icon;
    /** Whether the title changed since it was applied. */
    private boolean titleChanged;
    /** Whether the icon changed since it was applied. */
    private boolean iconChanged;

    /**
     * Creates the appearance.
     */
    WebAppearance()
    {
        super();
    }

    /**
     * Applies the title and the icon to the page if they changed.
     *
     * @param page The page.
     */
    void apply(Page page)
    {
        if (titleChanged)
        {
            titleChanged = false;
            page.setTitle(title);
        }
        if (iconChanged)
        {
            iconChanged = false;
            page.setIcon(icon.getWidth(), icon.getHeight(), icon.getPixels());
        }
    }

    @Override
    public void setTitle(String title)
    {
        Checks.notNull(title, "Title");
        this.title = title;
        titleChanged = true;
    }

    @Override
    public String getTitle()
    {
        return title;
    }

    @Override
    public void setIcon(WindowIcon icon)
    {
        Checks.notNull(icon, "Icon");
        this.icon = icon;
        iconChanged = true;
    }

    @Override
    public WindowIcon getIcon()
    {
        return icon == null ? WindowIcon.getEngineIcon() : icon;
    }
}
