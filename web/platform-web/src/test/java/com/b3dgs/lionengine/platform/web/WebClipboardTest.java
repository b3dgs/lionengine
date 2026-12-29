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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.ClipboardContract;

/**
 * Binds {@link ClipboardContract} to {@link WebClipboard} (REQ-PLATFORM-011, ADR-0593).
 */
final class WebClipboardTest extends ClipboardContract
{
    /** Page of the tests. */
    private final FakePage page = new FakePage(320, 240, true);

    @Override
    protected Clipboard createClipboard()
    {
        return new WebClipboard(page);
    }

    @Override
    protected boolean isReadable()
    {
        return false;
    }

    /**
     * A copy is given to the page.
     */
    @Test
    void testPage()
    {
        createClipboard().setText("one");
        assertEquals("copy one;", page.takeCalls());
    }
}
