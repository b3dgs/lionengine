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
package com.b3dgs.lionengine.editor.swing.ground;

import java.util.List;

/**
 * What is held by a tool, at a place.
 * 
 * @param cells Its cells there.
 * @param after The map with it there, {@code null} if it does not fit.
 */
record Spot(List<GroundThing.Cell> cells, GroundMap after)
{
    /**
     * Tell whether it fits.
     * 
     * @return {@code true} if it does.
     */
    boolean isFitting()
    {
        return after != null;
    }
}
