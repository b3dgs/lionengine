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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.platform.SafeArea;
import com.b3dgs.lionengine.platform.SafeAreaContract;

/**
 * Test the insets of the system gestures on the JVM, bound to {@link SafeAreaContract}: less what the surface leaves,
 * and changed at the frame boundary only (ADR-0144).
 */
final class AndroidSafeAreaTest extends SafeAreaContract
{
    /** Gestures of a phone in landscape: back on the sides, the status bar at the top, home at the bottom. */
    private static final int[] GESTURES =
    {
        84, 63, 84, 84
    };

    /**
     * Creates the test.
     */
    AndroidSafeAreaTest()
    {
        super();
    }

    @Override
    protected SafeArea createArea()
    {
        return new AndroidSafeArea();
    }

    @Override
    protected void change(SafeArea area, int left, int top, int right, int bottom)
    {
        final AndroidSafeArea android = (AndroidSafeArea) area;
        android.measure(new int[]
        {
            left, top, right, bottom
        }, new int[AndroidInsets.SIDES]);
        android.apply();
    }

    /**
     * What the surface leaves on a side is taken off the inset of that side, never below zero: a camera hole narrower
     * than the gesture of back, a system bar as deep as the gesture, a wider margin.
     */
    @Test
    void testOutside()
    {
        final AndroidSafeArea area = new AndroidSafeArea();

        area.measure(GESTURES, new int[]
        {
            60, 63, 0, 126
        });
        area.apply();

        assertEquals(24, area.getLeft());
        assertEquals(0, area.getTop());
        assertEquals(84, area.getRight());
        assertEquals(0, area.getBottom());
    }

    /**
     * A measure of the main thread is read after the next frame boundary, and the last one wins; a boundary without a
     * new measure keeps the insets.
     */
    @Test
    void testFrameBoundary()
    {
        final AndroidSafeArea area = new AndroidSafeArea();
        final int[] none = new int[AndroidInsets.SIDES];
        area.measure(GESTURES, none);
        assertEquals(0, area.getLeft());

        area.apply();
        area.apply();
        assertEquals(84, area.getLeft());
        area.measure(none, none);
        area.measure(new int[]
        {
            0, 0, 0, 48
        }, none);
        assertEquals(84, area.getLeft());
        area.apply();

        assertEquals(0, area.getLeft());
        assertEquals(48, area.getBottom());
    }
}
