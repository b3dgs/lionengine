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
package com.b3dgs.lionengine.input.awt;

import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.awt.font.TextHitInfo;
import java.text.AttributedCharacterIterator;
import java.text.CharacterIterator;

import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.TypedText;

/**
 * Text of the input method of the system on the canvas: what it accepts is typed, what it still composes is the
 * composition (REQ-IN-018, ADR-0550). Called on the AWT event thread, while the text entry of the platform is started.
 */
final class AwtComposer implements InputMethodListener
{
    /** Events of the keyboard. */
    private final DeviceEvents events;

    /**
     * Creates the listener.
     *
     * @param events The events of the keyboard.
     */
    AwtComposer(DeviceEvents events)
    {
        super();
        this.events = events;
    }

    /**
     * Reads the characters of the input method.
     *
     * @param iterator The characters, {@code null} if none.
     * @return The characters.
     */
    private static String read(AttributedCharacterIterator iterator)
    {
        final StringBuilder text = new StringBuilder();
        if (iterator != null)
        {
            for (char read = iterator.first(); read != CharacterIterator.DONE; read = iterator.next())
            {
                text.append(read);
            }
        }
        return text.toString();
    }

    @Override
    public void inputMethodTextChanged(InputMethodEvent event)
    {
        final String text = read(event.getText());
        final int accepted = Math.min(event.getCommittedCharacterCount(), text.length());
        text.substring(0, accepted).codePoints().filter(TypedText::isTypable).forEach(events::type);
        final TextHitInfo caret = event.getCaret();
        final String composed = text.substring(accepted);
        events.compose(composed, caret == null ? composed.length() : caret.getInsertionIndex());
        // Otherwise the system types it again as keys.
        event.consume();
    }

    @Override
    public void caretPositionChanged(InputMethodEvent event)
    {
        event.consume();
    }
}
