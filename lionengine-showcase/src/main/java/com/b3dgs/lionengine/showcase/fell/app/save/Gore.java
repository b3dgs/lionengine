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
package com.b3dgs.lionengine.showcase.fell.app.save;

/**
 * What a blow shows of the soldier it hits.
 *
 * @since 11.0.0
 */
public enum Gore
{
    /** No blood: the soldiers just fall. */
    OFF,
    /** Blood, but nothing is cut off. */
    BLOOD,
    /** Blood, and the last blow of a round cuts off a head, an arm or a leg. */
    FULL;

    /**
     * Tells whether blood is shown.
     *
     * @return {@code true} if shown.
     */
    public boolean isBlood()
    {
        return this != OFF;
    }

    /**
     * Tells whether the cuts are shown.
     *
     * @return {@code true} if shown.
     */
    public boolean isCuts()
    {
        return this == FULL;
    }
}
