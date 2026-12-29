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

import java.awt.HeadlessException;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.IOException;
import java.util.function.Supplier;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.platform.Clipboard;

/**
 * Clipboard of the system through AWT (REQ-PLATFORM-011, ADR-0593): a system that refuses it, because another program
 * holds it, copies nothing and gives no text. Any thread.
 */
final class AwtClipboard implements Clipboard
{
    /** Gives the clipboard of the system. */
    private final Supplier<java.awt.datatransfer.Clipboard> system;

    /**
     * Creates the clipboard.
     *
     * @param system Gives the clipboard of the system, asked at each use.
     */
    AwtClipboard(Supplier<java.awt.datatransfer.Clipboard> system)
    {
        this.system = system;
    }

    // Held by another program, or no screen: nothing is copied, as documented, nothing to log or rethrow (S1166)
    @SuppressWarnings("java:S1166")
    @Override
    public void setText(String text)
    {
        final StringSelection selection = new StringSelection(Checks.notNull(text, "Text"));
        try
        {
            system.get().setContents(selection, selection);
        }
        catch (@SuppressWarnings("unused") final IllegalStateException | HeadlessException exception)
        {
            // Held by another program, or no screen: nothing is copied, as documented.
        }
    }

    // Held by another program, or no screen: no text, as documented, nothing to log or rethrow (S1166)
    @SuppressWarnings("java:S1166")
    @Override
    public String getText()
    {
        String text = null;
        try
        {
            final java.awt.datatransfer.Clipboard clipboard = system.get();
            if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor))
            {
                text = (String) clipboard.getData(DataFlavor.stringFlavor);
            }
        }
        catch (@SuppressWarnings("unused") final IllegalStateException | HeadlessException | IOException
                                                 | UnsupportedFlavorException exception)
        {
            // Held by another program, changed meanwhile, or no screen: no text, as documented.
        }
        return text;
    }
}
