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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.Cursor;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.platform.SystemCursorContract;

/**
 * Binds {@link SystemCursorContract} to {@link AwtCursor} over a canvas with no window, its changes caught by the
 * event-thread hook, and tests what it posts (REQ-PLATFORM-004, ADR-0277). The blank cursor needs a display: the
 * platform test {@code AwtPlatformWindowTest.testSystemCursor} checks it.
 */
final class AwtCursorTest extends SystemCursorContract
{
    @Override
    protected SystemCursor createCursor()
    {
        return new AwtCursor(new Canvas(), task ->
        {
            // Not run: the hidden cursor needs a display
        });
    }

    /**
     * A change posts one task to the AWT event thread, a value already set posts nothing, and the task of a shown
     * cursor gives the canvas the default cursor.
     */
    @Test
    void testPosted()
    {
        final Canvas canvas = new Canvas();
        final List<Runnable> tasks = new ArrayList<>();
        final AwtCursor cursor = new AwtCursor(canvas, tasks::add);

        cursor.setVisible(true);
        assertTrue(tasks.isEmpty());

        cursor.setVisible(false);
        cursor.setVisible(false);
        assertEquals(1, tasks.size());

        cursor.setVisible(true);
        assertEquals(2, tasks.size());
        canvas.setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        tasks.get(1).run();

        assertSame(Cursor.getDefaultCursor(), canvas.getCursor());
    }
}
