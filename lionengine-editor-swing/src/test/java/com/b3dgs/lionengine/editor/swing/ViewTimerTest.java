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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.editor.EditorRegistry;

/**
 * Test of the {@link ViewTimer} without display (desktop-editor.md, "Lifecycle and threads", ADR-0364): its views, its
 * ticks, and a hidden view never iterated.
 */
final class ViewTimerTest
{
    /** Opaque blue. */
    private static final int BLUE = 0xFF0000FF;

    /** The timer tested. */
    private final ViewTimer timer = new ViewTimer();
    /** A view, never shown. */
    private final ViewPanel view = new ViewPanel(new EditorRegistry(),
                                                 backend -> new SquareScene(backend, BLUE, 0, 0),
                                                 System::nanoTime,
                                                 new Log());

    /**
     * Stops the timer and closes the view.
     */
    @AfterEach
    void close()
    {
        timer.stop();
        view.close();
    }

    /**
     * Test the views added and removed.
     */
    @Test
    void testViews()
    {
        timer.add(view);
        timer.add(view);
        assertEquals(1, timer.size());
        timer.remove(view);
        timer.remove(view);
        assertEquals(0, timer.size());
        assertThrows(IllegalArgumentException.class, () -> timer.add(null));
    }

    /**
     * Test a tick: a view not shown is not iterated, its scene not updated and nothing presented.
     */
    @Test
    void testHiddenView()
    {
        timer.add(view);
        timer.tick();
        timer.tick();

        assertFalse(view.isShowing());
        assertEquals(0L, view.getView().getSteps());
        assertEquals(0xFF000000, view.getFrame().getRGB(0, 0));
    }

    /**
     * Test the start and the stop of the ticks.
     */
    @Test
    void testStartStop()
    {
        assertFalse(timer.isRunning());
        timer.stop();
        timer.start();
        timer.start();
        assertTrue(timer.isRunning());
        timer.stop();
        assertFalse(timer.isRunning());
    }
}
