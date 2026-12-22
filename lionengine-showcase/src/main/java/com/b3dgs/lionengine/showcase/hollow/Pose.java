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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * What a fighter is doing, as its sheet names it.
 *
 * @since 11.0.0
 */
public enum Pose
{
    /** Standing. */
    IDLE("idle", true),
    /** Walking or running. */
    WALK("walk", true),
    /** Swinging its weapon. */
    ATTACK("attack", true),
    /** Struck. */
    HURT("hurt", true),
    /** Falling, then lying. */
    DIE("die", false);

    /** Name of the animation of the pose for each side faced, by ordinal. */
    private final String[] names;

    /**
     * Creates a pose.
     *
     * @param label Its name in the animations.
     * @param sided {@code true} if the sheet draws it for each side, {@code false} if once for every side.
     */
    Pose(String label, boolean sided)
    {
        final Facing[] sides = Facing.values();
        names = new String[sides.length];
        for (int i = 0; i < sides.length; i++)
        {
            names[i] = sided ? label + '-' + sides[i].getLabel() : label;
        }
    }

    /**
     * Returns the name of the animation of this pose.
     *
     * @param facing The side faced.
     * @return The name: the pose alone for the fall, drawn once for every side, else the pose and the side.
     */
    public String getAnimation(Facing facing)
    {
        return names[facing.ordinal()];
    }
}
