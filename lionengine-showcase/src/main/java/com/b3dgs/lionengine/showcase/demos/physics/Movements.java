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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoFactory;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The demos of movement and physics.
 *
 * @since 11.0.0
 */
public enum Movements implements DemoFactory
{
    /** Slopes, lifts and crates. */
    PLATFORMS(PlatformsDemo::new),
    /** Bodies with a weight. */
    BODIES(BodiesDemo::new),
    /** Hinges, a spring and a motor. */
    ROPES(RopesDemo::new),
    /** The way of a crowd. */
    PATHS(PathsDemo::new),
    /** A school of fish. */
    FLOCK(FlockDemo::new),
    /** The rays of an eye. */
    SIGHT(SightDemo::new);

    /** What creates the demo. */
    private final DemoFactory factory;

    /**
     * Creates an entry.
     *
     * @param factory What creates the demo.
     */
    Movements(DemoFactory factory)
    {
        this.factory = factory;
    }

    @Override
    public Demo create(DemoKit kit)
    {
        return factory.create(kit);
    }
}
