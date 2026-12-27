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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.ScalingPolicy;

/**
 * Test of {@link FakeSafeArea}, bound to {@link SafeAreaContract}, and of the conversion to logical-frame pixels the
 * capability describes.
 */
final class FakeSafeAreaTest extends SafeAreaContract
{
    /** Tolerance of the positions, in logical-frame pixels. */
    private static final double EPSILON = 1.0e-9;

    @Override
    protected SafeArea createArea()
    {
        return new FakeSafeArea();
    }

    @Override
    protected void change(SafeArea area, int left, int top, int right, int bottom)
    {
        ((FakeSafeArea) area).setInsets(left, top, right, bottom);
    }

    /**
     * The presentation geometry converts the insets of the surface to the free part of the logical frame: the bars
     * beside the frame take their part of the insets of the sides, the bottom has none.
     */
    @Test
    void testLogical()
    {
        final FakeSafeArea area = new FakeSafeArea();
        area.setInsets(330, 0, 105, 90);
        final PresentationGeometry geometry = PresentationGeometry.of(ScalingPolicy.FIT, 320, 240, 2040, 1080);

        assertEquals(300, geometry.x());
        assertEquals(30.0 / 4.5, geometry.toLogicalX(area.getLeft()), EPSILON);
        assertEquals(1635.0 / 4.5, geometry.toLogicalX(2040 - area.getRight()), EPSILON);
        assertEquals(220.0, geometry.toLogicalY(1080 - area.getBottom()), EPSILON);
    }
}
