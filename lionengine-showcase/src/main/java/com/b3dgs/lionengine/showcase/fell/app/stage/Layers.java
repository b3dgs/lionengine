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
package com.b3dgs.lionengine.showcase.fell.app.stage;

/**
 * The layers of the stage, from the back to the front, counted from the first one the caller gives: those behind the
 * soldiers, then those over them. The sky of the hours is on a layer of its own, under every other.
 */
final class Layers
{
    /** The stars. */
    static final int STARS = 0;
    /** The glows of the sun and of the moon. */
    static final int SKY_GLOWS = 1;
    /** The sun and the moon. */
    static final int SKY_LIGHTS = 2;
    /** The low clouds of a bad weather, over the sun, the moon and the stars. */
    static final int OVERCAST = 3;
    /** The lightnings. */
    static final int BOLT = 4;
    /** The clouds. */
    static final int CLOUDS = 5;
    /** The mountains. */
    static final int MOUNTAINS = 6;
    /** The hills. */
    static final int HILLS = 7;
    /** The ground. */
    static final int GROUND = 8;
    /** The forest, over the far edge of the ground. */
    static final int FOREST = 9;
    /** The shadows of the things. */
    static final int SHADOWS = 10;
    /** The light of the torches on the ground. */
    static final int POOLS = 11;
    /** The splashes of the rain. */
    static final int SPLASHES = 12;
    /** The far rain and the far snow. */
    static final int FAR_FALL = 13;
    /** The things that stand on the moor, and the crows. */
    static final int PROPS = 14;
    /** The flames of the torches. */
    static final int FLAMES = 15;
    /** The light of the torches around them, over what stands near. */
    static final int HALOS = 16;
    /** The rain and the snow just behind the soldiers. */
    static final int MIDDLE_FALL = 17;
    /** The embers, the leaves and the fireflies. */
    static final int MOTES = 18;

    /** The things nearer than the soldiers, from the first layer over them. */
    static final int NEAR_PROPS = 0;
    /** The rain and the snow nearer than the soldiers. */
    static final int NEAR_FALL = 1;
    /** The leaves nearer than the soldiers. */
    static final int NEAR_MOTES = 2;

    /**
     * Private constructor.
     */
    private Layers()
    {
        throw new UnsupportedOperationException();
    }
}
