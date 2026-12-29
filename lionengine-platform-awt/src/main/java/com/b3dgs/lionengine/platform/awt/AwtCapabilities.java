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

import java.awt.EventQueue;
import java.awt.Toolkit;
import java.util.function.Supplier;

import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.platform.WindowAppearance;

/**
 * Capabilities of the AWT platform (ADR-0020): its surface ({@link AwtSurface}), the title and the icon of its window
 * ({@link WindowAppearance}, ADR-0139), the system cursor over its canvas ({@link SystemCursor}, ADR-0277), the
 * capture of the pointer to it ({@link PointerCapture}, ADR-0306), the text entry with the input method
 * ({@link TextEntry}, ADR-0550) and the clipboard ({@link Clipboard}, ADR-0593), all usable from the creation of the
 * platform.
 */
final class AwtCapabilities
{
    /** Surface capability. */
    private final AwtSurface surface;
    /** Title and icon of the window. */
    private final WindowAppearance appearance;
    /** System cursor over the canvas. */
    private final AwtCursor cursor;
    /** Capture of the pointer to the canvas. */
    private final AwtPointerCapture capture;
    /** Text entry. */
    private final AwtTextEntry textEntry;
    /** Clipboard. */
    private final AwtClipboard clipboard = new AwtClipboard(() -> Toolkit.getDefaultToolkit().getSystemClipboard());

    /**
     * Creates the capabilities of a window.
     *
     * @param geometry Gives the presentation geometry.
     * @param window The window, not opened yet.
     */
    AwtCapabilities(AwtWindow window, Supplier<PresentationGeometry> geometry)
    {
        surface = window::getCanvas;
        appearance = window.getAppearance();
        cursor = new AwtCursor(window.getCanvas(), EventQueue::invokeLater);
        textEntry = new AwtTextEntry(window.getCanvas(), geometry, EventQueue::invokeLater);
        capture = new AwtPointerCapture(new AwtPointerScreen(window.getCanvas()), cursor);
    }

    /**
     * Returns a capability.
     *
     * @param <T> The capability type.
     * @param type The capability type.
     * @return The capability, {@code null} for another type.
     */
    <T> T get(Class<T> type)
    {
        final T capability;
        if (AwtSurface.class.equals(type))
        {
            capability = type.cast(surface);
        }
        else if (WindowAppearance.class.equals(type))
        {
            capability = type.cast(appearance);
        }
        else if (SystemCursor.class.equals(type))
        {
            capability = type.cast(cursor);
        }
        else if (PointerCapture.class.equals(type))
        {
            capability = type.cast(capture);
        }
        else if (TextEntry.class.equals(type))
        {
            capability = type.cast(textEntry);
        }
        else if (Clipboard.class.equals(type))
        {
            capability = type.cast(clipboard);
        }
        else
        {
            capability = null;
        }
        return capability;
    }
}
