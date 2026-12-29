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
package com.b3dgs.lionengine.platform.lwjgl;

import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.ClipboardContract;

/**
 * Binds {@link ClipboardContract} to {@link LwjglClipboard} (REQ-PLATFORM-011, ADR-0593).
 */
final class LwjglClipboardTest extends ClipboardContract
{
    /** GLFW of the tests. */
    private final FakeGlfw glfw = new FakeGlfw();

    @Override
    protected Clipboard createClipboard()
    {
        final LwjglClipboard clipboard = new LwjglClipboard(glfw);
        clipboard.setWindow(1L);
        return clipboard;
    }

    /**
     * Without a window, nothing is copied nor read.
     */
    @Test
    void testNoWindow()
    {
        final LwjglClipboard clipboard = new LwjglClipboard(glfw);
        clipboard.setText("lost");
        assertNull(clipboard.getText());
        assertNull(createClipboard().getText());
    }
}
