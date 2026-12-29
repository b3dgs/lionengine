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

import com.b3dgs.lionengine.Checks;

/**
 * Clipboard of a test, in memory. Published in the {@code platform-api} test JAR.
 *
 * @since 11.0.0
 */
public final class FakeClipboard implements Clipboard
{
    /** Text held, {@code null} if none. */
    private String text;

    /**
     * Creates an empty clipboard.
     */
    public FakeClipboard()
    {
        super();
    }

    @Override
    public void setText(String text)
    {
        this.text = Checks.notNull(text, "Text");
    }

    @Override
    public String getText()
    {
        return text;
    }
}
