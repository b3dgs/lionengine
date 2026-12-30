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
package com.b3dgs.lionengine.platform.android;

import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;

/**
 * Link between the input method, such as the on-screen keyboard, and the platform (REQ-PLATFORM-010, ADR-0550).
 *
 * <p>
 * The input method is told of no text around the caret, since only the game knows it: it corrects the word it composes,
 * never one already typed. What it gives goes to the input listeners of the platform. Main thread.
 * </p>
 */
final class AndroidConnection extends BaseInputConnection
{
    /** No text composed. */
    private static final String NONE = "";

    /**
     * Computes the caret from the position an input method gives relative to a text.
     *
     * @param length The length of the text.
     * @param position The position: from its end if positive, {@code 1} being just after, from its start otherwise.
     * @return The index in the text.
     */
    static int getCaret(int length, int position)
    {
        final int caret = position > 0 ? length + position - 1 : position;
        return Math.max(0, Math.min(caret, length));
    }

    /** Platform told what the input method gives. */
    private final AndroidPlatform platform;
    /** Menu that gives the actions on a text. */
    private final AndroidEditMenu menu;
    /** Text composed, empty if none. */
    private String composed = NONE;
    /** Whether what the input method gives is ignored. */
    private boolean cancelled;

    /**
     * Creates the link.
     *
     * @param view The view of the surface.
     * @param platform The platform.
     * @param menu The menu that gives the actions on a text.
     */
    AndroidConnection(View view, AndroidPlatform platform, AndroidEditMenu menu)
    {
        super(view, false);
        this.platform = platform;
        this.menu = menu;
    }

    /**
     * Drops what is composed, and ignores what the input method still gives: it accepts its text when it closes.
     */
    void cancel()
    {
        compose(NONE, 0);
        cancelled = true;
    }

    /**
     * Gives the text composed to the platform, if it is not empty again.
     *
     * @param text The text.
     * @param caret The caret in the text.
     */
    private void compose(String text, int caret)
    {
        if (!cancelled && !(text.isEmpty() && composed.isEmpty()))
        {
            composed = text;
            platform.composition(text, caret);
        }
    }

    /**
     * Gives an accepted text to the platform, in the place of the one composed.
     *
     * @param text The text.
     */
    private void accept(String text)
    {
        if (!cancelled)
        {
            platform.text(text);
            compose(NONE, 0);
        }
    }

    @Override
    public boolean commitText(CharSequence text, int newCursorPosition)
    {
        accept(text.toString());
        return true;
    }

    @Override
    public boolean setComposingText(CharSequence text, int newCursorPosition)
    {
        compose(text.toString(), getCaret(text.length(), newCursorPosition));
        return true;
    }

    @Override
    public boolean setComposingRegion(int start, int end)
    {
        // Nothing already typed is composed again.
        return true;
    }

    @Override
    public boolean finishComposingText()
    {
        if (!composed.isEmpty())
        {
            accept(composed);
        }
        return true;
    }

    @Override
    public boolean deleteSurroundingText(int beforeLength, int afterLength)
    {
        if (!cancelled && beforeLength > 0)
        {
            platform.erase(beforeLength);
        }
        return true;
    }

    @Override
    public boolean deleteSurroundingTextInCodePoints(int beforeLength, int afterLength)
    {
        return deleteSurroundingText(beforeLength, afterLength);
    }

    @Override
    public boolean performEditorAction(int actionCode)
    {
        if (!cancelled)
        {
            platform.key(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
            platform.key(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER));
        }
        return true;
    }

    @Override
    public boolean performContextMenuAction(int id)
    {
        // Some keyboards have their own buttons to cut, copy, paste and select.
        return !cancelled && menu.perform(id);
    }
}
