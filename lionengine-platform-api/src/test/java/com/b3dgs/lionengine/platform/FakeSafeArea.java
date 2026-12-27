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
package com.b3dgs.lionengine.platform;

/**
 * Fake safe area for the tests of a game on the JVM: set on the headless platform with
 * {@code setCapability(SafeArea.class, area)}, it tells the insets the test set, so that a test checks where the game
 * puts its touch controls, and that they move when the insets change (ADR-0045). Published in the
 * {@code platform-api} test JAR. Not thread-safe: the test sets it on its runtime thread.
 *
 * @since 11.0.0
 */
public final class FakeSafeArea implements SafeArea
{
    /** Left inset, in device pixels. */
    private int left;
    /** Top inset, in device pixels. */
    private int top;
    /** Right inset, in device pixels. */
    private int right;
    /** Bottom inset, in device pixels. */
    private int bottom;

    /**
     * Creates an area without inset, as a system that takes no gesture.
     */
    public FakeSafeArea()
    {
        super();
    }

    /**
     * Sets the insets, as a rotation or another navigation mode of the device changes them.
     *
     * @param left The left inset, in device pixels ({@code 0} or more).
     * @param top The top inset, in device pixels ({@code 0} or more).
     * @param right The right inset, in device pixels ({@code 0} or more).
     * @param bottom The bottom inset, in device pixels ({@code 0} or more).
     */
    public void setInsets(int left, int top, int right, int bottom)
    {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    @Override
    public int getLeft()
    {
        return left;
    }

    @Override
    public int getTop()
    {
        return top;
    }

    @Override
    public int getRight()
    {
        return right;
    }

    @Override
    public int getBottom()
    {
        return bottom;
    }
}
