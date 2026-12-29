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
import com.b3dgs.lionengine.platform.Clipboard;

/**
 * Clipboard of the page (REQ-PLATFORM-011, ADR-0593): the browser lets a page copy shortly after an action of the
 * player, and gives what it pastes only to the text field, which then reaches the listeners as
 * {@link WebInputListener#onPaste(String)}. Plain Java, thread of the page.
 */
final class WebClipboard implements Clipboard
{
    /** Page. */
    private final Page page;

    /**
     * Creates the clipboard.
     *
     * @param page The page.
     */
    WebClipboard(Page page)
    {
        super();
        this.page = page;
    }

    @Override
    public void setText(String text)
    {
        page.copy(Checks.notNull(text, "Text"));
    }

    @Override
    public String getText()
    {
        return null;
    }
}
