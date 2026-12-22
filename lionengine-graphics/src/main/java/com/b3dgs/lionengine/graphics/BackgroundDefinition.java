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
package com.b3dgs.lionengine.graphics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The definition of a background read from its file by {@link BackgroundLoader}: a horizon, parallax layers and
 * planes in perspective, each with every value of the setters of its layer (REQ-EDIT-002, REQ-DEF-002, ADR-0355).
 *
 * <p>
 * Every rule of the file holds: the names of the layers are unique among both lists, a layer that follows a plane
 * names one and has no horizontal factor. A {@link Background} is built from it, and takes a new definition of the
 * same layers while it runs ({@link Background#setDefinition(BackgroundDefinition)}).
 * </p>
 *
 * <p>
 * Immutable: any thread may read it, and one definition may build several backgrounds.
 * </p>
 *
 * @since 11.0.0
 */
public final class BackgroundDefinition
{
    /** Horizon, in pixels from the top of the frame. */
    private final int horizon;
    /** The parallax layers, in drawing order. */
    private final List<BackgroundParallax> parallax;
    /** The planes, in drawing order. */
    private final List<BackgroundPlane> planes;

    /**
     * Creates a definition.
     *
     * @param horizon The horizon, in pixels from the top of the frame.
     * @param parallax The parallax layers, in drawing order, copied.
     * @param planes The planes, in drawing order, copied.
     */
    BackgroundDefinition(int horizon, List<BackgroundParallax> parallax, List<BackgroundPlane> planes)
    {
        this.horizon = horizon;
        this.parallax = Collections.unmodifiableList(new ArrayList<>(parallax));
        this.planes = Collections.unmodifiableList(new ArrayList<>(planes));
    }

    /**
     * Returns the horizon: the screen row the layers anchored to it are placed from.
     *
     * @return The horizon, in pixels from the top of the frame, Y down, at least {@code 0}.
     */
    public int getHorizon()
    {
        return horizon;
    }

    /**
     * Returns the number of parallax layers.
     *
     * @return The number of layers of the {@code parallax} list, at least {@code 0}.
     */
    public int getParallaxCount()
    {
        return parallax.size();
    }

    /**
     * Returns the number of perspective layers.
     *
     * @return The number of layers of the {@code perspective} list, at least {@code 0}.
     */
    public int getPerspectiveCount()
    {
        return planes.size();
    }

    /**
     * Returns a parallax layer.
     *
     * @param index The index, in {@code [0, getParallaxCount())}.
     * @return The layer.
     */
    BackgroundParallax getParallax(int index)
    {
        return parallax.get(index);
    }

    /**
     * Returns a plane.
     *
     * @param index The index, in {@code [0, getPerspectiveCount())}.
     * @return The plane.
     */
    BackgroundPlane getPlane(int index)
    {
        return planes.get(index);
    }

    /**
     * Finds a plane by name.
     *
     * @param name The name.
     * @return The index of the plane, {@code -1} if none has the name.
     */
    int indexOfPlane(String name)
    {
        int index = -1;
        final int count = planes.size();
        for (int i = 0; index < 0 && i < count; i++)
        {
            if (planes.get(i).name.equals(name))
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Finds a parallax layer by name.
     *
     * @param name The name.
     * @return The index of the layer, {@code -1} if none has the name.
     */
    int indexOfParallax(String name)
    {
        int index = -1;
        final int count = parallax.size();
        for (int i = 0; index < 0 && i < count; i++)
        {
            if (parallax.get(i).name.equals(name))
            {
                index = i;
            }
        }
        return index;
    }
}
