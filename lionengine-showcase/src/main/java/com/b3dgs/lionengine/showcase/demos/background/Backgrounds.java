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
package com.b3dgs.lionengine.showcase.demos.background;

import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoFactory;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The demos of backgrounds.
 *
 * @since 11.0.0
 */
public enum Backgrounds implements DemoFactory
{
    /** Layers that follow parts of the scroll. */
    PARALLAX(ParallaxDemo::new),
    /** Colors that change at each line. */
    COPPER(CopperDemo::new),
    /** Lines moved and mirrored. */
    WATER(WaterDemo::new),
    /** Planes whose rows have their own scale. */
    PERSPECTIVE(PerspectiveDemo::new),
    /** The cycle of the day. */
    DAYTIME(DaytimeDemo::new);

    /** What creates the demo. */
    private final DemoFactory factory;

    /**
     * Creates an entry.
     *
     * @param factory What creates the demo.
     */
    Backgrounds(DemoFactory factory)
    {
        this.factory = factory;
    }

    @Override
    public Demo create(DemoKit kit)
    {
        return factory.create(kit);
    }
}
