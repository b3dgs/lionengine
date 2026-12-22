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
package com.b3dgs.lionengine.showcase.coast;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The objects that stand beside the road, each one image drawn at {@value #PIXELS_PER_METER} pixels a meter, the
 * middle of its bottom edge on the ground (ADR-0455).
 *
 * @since 11.0.0
 */
public enum Prop
{
    /** A tall palm. */
    PALM("palm", 0.4),
    /** A young palm. */
    PALM_SMALL("palm-small", 0.3),
    /** A beach umbrella with its deck chair. */
    UMBRELLA("umbrella", 1.0),
    /** A flowering bush. */
    BUSH("bush", 1.0),
    /** A bend warning pointing left. */
    SIGN_LEFT("sign-left", 0.4),
    /** A bend warning pointing right. */
    SIGN_RIGHT("sign-right", 0.4),
    /** A billboard: a sun over waves. */
    BILLBOARD_A("billboard-a", 3.2),
    /** A billboard: an ice-cream cone. */
    BILLBOARD_B("billboard-b", 3.2),
    /** A saguaro cactus. */
    CACTUS("cactus", 0.5),
    /** A sandstone boulder. */
    ROCK("rock", 1.3),
    /** A sandstone pillar. */
    BUTTE("butte", 2.6),
    /** A bare tree. */
    DEAD_TREE("dead-tree", 0.4),
    /** A street lamp of the left side. */
    LAMP_LEFT("lamp-left", 0.25),
    /** A street lamp of the right side. */
    LAMP_RIGHT("lamp-right", 0.25),
    /** A harbor house. */
    HOUSE("house", 3.4),
    /** A tall building. */
    TOWER("tower", 2.4),
    /** A harbor crane. */
    CRANE("crane", 3.6),
    /** A mooring bollard. */
    BOLLARD("bollard", 0.4),
    /** The gantry of the start. */
    GANTRY_START("gantry-start", 0.0),
    /** The gantry of a checkpoint. */
    GANTRY_CHECK("gantry-check", 0.0),
    /** The gantry of the goal. */
    GANTRY_GOAL("gantry-goal", 0.0);

    /** Pixels of an image for a meter of the world. */
    public static final double PIXELS_PER_METER = 32.0;
    /** Folder and extension of the images. */
    private static final String FOLDER = "images/";
    /** Extension of the images. */
    private static final String EXTENSION = ".png";

    /** Key of the image. */
    private final ResourceKey key;
    /** Half the width the car hits, in meters; {@code 0} for an object the car passes under. */
    private final double halfWidth;

    /**
     * Creates an object.
     *
     * @param name The name of its image file, without its folder and extension.
     * @param halfWidth Half the width the car hits, in meters; {@code 0} for an object the car passes under.
     */
    Prop(String name, double halfWidth)
    {
        key = new ResourceKey(FOLDER + name + EXTENSION);
        this.halfWidth = halfWidth;
    }

    /**
     * Returns the key of the image.
     *
     * @return The key.
     */
    public ResourceKey getKey()
    {
        return key;
    }

    /**
     * Returns half the width the car hits.
     *
     * @return The half width, in meters; {@code 0} for an object the car passes under.
     */
    double getHalfWidth()
    {
        return halfWidth;
    }
}
