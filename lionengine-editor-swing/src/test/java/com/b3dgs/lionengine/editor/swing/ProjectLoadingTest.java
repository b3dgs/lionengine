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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Tests the opening of a project away from the Swing event thread, without the bar: a window needs a display.
 */
final class ProjectLoadingTest
{
    /**
     * Creates the test.
     */
    ProjectLoadingTest()
    {
        super();
    }

    /**
     * Test that the project is opened by another thread, and that the call waits for it.
     */
    @Test
    void testThread()
    {
        final Thread[] thread = new Thread[1];
        assertNull(new ProjectLoading(progress ->
        {
            progress.advance(0, 1);
            thread[0] = Thread.currentThread();
            return null;
        }).load(null));
        assertNotEquals(Thread.currentThread(), thread[0]);
    }

    /**
     * Test that a refusal is the one of the project.
     */
    @Test
    void testRefused()
    {
        final IllegalArgumentException refusal = new IllegalArgumentException("Not a folder");
        final ProjectLoading loading = new ProjectLoading(progress ->
        {
            throw refusal;
        });
        final IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class, () -> loading.load(null));
        assertSame(refusal, thrown);
        assertEquals("Not a folder", thrown.getMessage());
    }
}
