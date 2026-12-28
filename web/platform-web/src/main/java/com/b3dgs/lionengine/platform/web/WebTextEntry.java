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

import com.b3dgs.lionengine.platform.AbstractTextEntry;
import com.b3dgs.lionengine.platform.PresentationGeometry;

/**
 * Text entry of the page (REQ-PLATFORM-010, ADR-0550): a text field the player does not see, over the caret of the
 * game, takes the focus of the canvas while the entry is started. Plain Java, thread of the page.
 */
final class WebTextEntry extends AbstractTextEntry
{
    /** Whether a start or a stop waits for the next frame. */
    private boolean asked;
    /** Whether the caret moved since it was placed. */
    private boolean moved = true;
    /** Geometry the caret was placed with, {@code null} if none. */
    private PresentationGeometry placed;

    /**
     * Creates the entry, not started.
     */
    WebTextEntry()
    {
        super();
    }

    /**
     * Applies what the game asked to the page, and measures the keyboard.
     *
     * @param page The page.
     * @param geometry The presentation geometry.
     */
    void apply(Page page, PresentationGeometry geometry)
    {
        final boolean started = isStarted();
        if (started && (moved || !geometry.equals(placed)))
        {
            moved = false;
            placed = geometry;
            page.setCaret(getCaretX(geometry), getCaretY(geometry), getCaretHeight(geometry));
        }
        if (asked)
        {
            asked = false;
            page.setTextEntry(started);
        }
        setCoveredHeight(started ? page.getCoveredHeight() : 0);
    }

    @Override
    protected void onStarted()
    {
        asked = true;
    }

    @Override
    protected void onStopped()
    {
        asked = true;
    }

    @Override
    protected void onCaretMoved()
    {
        moved = true;
    }
}
