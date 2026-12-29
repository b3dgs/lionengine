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

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.platform.Clipboard;

/**
 * Clipboard of the Android platform (REQ-PLATFORM-011, ADR-0593). From API 29 the system gives its text only to the
 * application that has the focus. Created on the main thread, used on any thread.
 */
final class AndroidClipboard implements Clipboard
{
    /** Label of what is copied, which the player does not see. */
    private static final String LABEL = "text";

    /** Clipboard of the system, {@code null} on a device without any. */
    private final ClipboardManager manager;

    /**
     * Creates the clipboard.
     *
     * @param context The activity.
     */
    AndroidClipboard(Context context)
    {
        super();
        manager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
    }

    @Override
    public void setText(String text)
    {
        Checks.notNull(text, "Text");
        if (manager != null)
        {
            manager.setPrimaryClip(ClipData.newPlainText(LABEL, text));
        }
    }

    @Override
    public String getText()
    {
        final ClipData data = manager == null ? null : manager.getPrimaryClip();
        final CharSequence text = data == null || data.getItemCount() == 0 ? null : data.getItemAt(0).getText();
        return text == null ? null : text.toString();
    }
}
