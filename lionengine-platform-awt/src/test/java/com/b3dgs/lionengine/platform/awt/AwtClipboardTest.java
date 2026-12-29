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
package com.b3dgs.lionengine.platform.awt;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.ClipboardContract;

/**
 * Binds {@link ClipboardContract} to {@link AwtClipboard} (REQ-PLATFORM-011, ADR-0593).
 */
final class AwtClipboardTest extends ClipboardContract
{
    @Override
    protected Clipboard createClipboard()
    {
        final java.awt.datatransfer.Clipboard system = new java.awt.datatransfer.Clipboard("test");
        return new AwtClipboard(() -> system);
    }

    /**
     * A clipboard the system refuses copies nothing and gives no text.
     */
    @Test
    void testRefused()
    {
        final Clipboard clipboard = new AwtClipboard(() ->
        {
            throw new IllegalStateException("cannot open system clipboard");
        });
        assertDoesNotThrow(() -> clipboard.setText("lost"));
        assertNull(clipboard.getText());
    }
}
