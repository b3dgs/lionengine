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
package com.b3dgs.lionengine.platform;

/**
 * Fake window appearance for the tests of the code that sets a title and an icon: it keeps what it is given (ADR-0045,
 * ADR-0139). Register it on a headless platform as the capability {@link WindowAppearance}.
 *
 * @since 11.0.0
 */
public final class FakeWindowAppearance implements WindowAppearance
{
    /** Title. */
    private String title = "";
    /** Icon, the engine icon until one is set (ADR-0187). */
    private WindowIcon icon = WindowIcon.getEngineIcon();

    /**
     * Creates an appearance with no title and the engine icon.
     */
    public FakeWindowAppearance()
    {
        super();
    }

    @Override
    public void setTitle(String title)
    {
        if (title == null)
        {
            throw new IllegalArgumentException("Title must not be null");
        }
        this.title = title;
    }

    @Override
    public String getTitle()
    {
        return title;
    }

    @Override
    public void setIcon(WindowIcon icon)
    {
        if (icon == null)
        {
            throw new IllegalArgumentException("Icon must not be null");
        }
        this.icon = icon;
    }

    @Override
    public WindowIcon getIcon()
    {
        return icon;
    }
}
