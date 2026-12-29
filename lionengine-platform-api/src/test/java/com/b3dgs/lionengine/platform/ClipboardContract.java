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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Contract suite of {@link Clipboard} (REQ-PLATFORM-011, ADR-0020, ADR-0045, ADR-0593).
 *
 * <p>
 * Published in the {@code platform-api} test JAR: an implementation binds it by extending this class and creating a
 * clipboard over a double of the system, which holds nothing.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class ClipboardContract
{
    /**
     * Creates the clipboard under test, empty.
     *
     * @return The clipboard.
     */
    protected abstract Clipboard createClipboard();

    /**
     * Tells whether the platform can read the clipboard.
     *
     * @return {@code true} by default, {@code false} if the text is always {@code null}.
     */
    protected boolean isReadable()
    {
        return true;
    }

    /**
     * An empty clipboard has no text, and a text copied replaces the one before, its line breaks and characters kept.
     */
    @Test
    void testCopy()
    {
        final Clipboard clipboard = createClipboard();
        assertNull(clipboard.getText());
        clipboard.setText("one");
        final String text = "two\n" + new String(Character.toChars(0x1F600));
        clipboard.setText(text);
        if (isReadable())
        {
            assertEquals(text, clipboard.getText());
        }
        else
        {
            assertNull(clipboard.getText());
        }
    }

    /**
     * No text is refused.
     */
    @Test
    void testCopyInvalid()
    {
        final Clipboard clipboard = createClipboard();
        assertThrows(IllegalArgumentException.class, () -> clipboard.setText(null));
    }
}
