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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.awt.im.InputMethodRequests;
import java.text.CharacterIterator;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.TextEntryContract;

/**
 * Binds {@link TextEntryContract} to {@link AwtTextEntry} (REQ-PLATFORM-010, ADR-0550).
 */
final class AwtTextEntryTest extends TextEntryContract
{
    /** Presentation of the tests. */
    private static final PresentationGeometry GEOMETRY = new PresentationGeometry(10, 20, 640, 480, 2.0, 2.0);

    /** Canvas, without a window. */
    private final AwtCanvas canvas = new AwtCanvas();

    @Override
    protected TextEntry createEntry()
    {
        return new AwtTextEntry(canvas, () -> GEOMETRY, Runnable::run);
    }

    /**
     * The canvas answers the input method only while the entry is started; a stop empties the composition of the
     * listeners.
     */
    @Test
    void testRequests()
    {
        final List<InputMethodEvent> events = new ArrayList<>();
        canvas.addInputMethodListener(new InputMethodListener()
        {
            @Override
            public void inputMethodTextChanged(InputMethodEvent event)
            {
                events.add(event);
            }

            @Override
            public void caretPositionChanged(InputMethodEvent event)
            {
                throw new AssertionError(event);
            }
        });
        final TextEntry entry = createEntry();
        assertNull(canvas.getInputMethodRequests());
        entry.start();
        assertSame(entry, canvas.getInputMethodRequests());
        assertTrue(events.isEmpty());
        entry.stop();
        assertNull(canvas.getInputMethodRequests());
        assertEquals(1, events.size());
        assertNull(events.get(0).getText());
    }

    /**
     * The input method is told the place of the caret and that there is no text around it.
     */
    @Test
    void testAnswers()
    {
        final TextEntry entry = createEntry();
        entry.setCaret(5.0, 6.0, 8.0);
        entry.start();
        final InputMethodRequests requests = canvas.getInputMethodRequests();

        assertEquals(new Rectangle(20, 32, 0, 16), requests.getTextLocation(null));
        assertNull(requests.getLocationOffset(0, 0));
        assertEquals(0, requests.getInsertPositionOffset());
        assertEquals(0, requests.getCommittedTextLength());
        assertEquals(CharacterIterator.DONE, requests.getCommittedText(0, 0, null).first());
        assertNull(requests.cancelLatestCommittedText(null));
        assertNull(requests.getSelectedText(null));
    }
}
