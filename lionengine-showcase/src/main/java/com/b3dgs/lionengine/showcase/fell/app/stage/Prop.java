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
 * The things that stand on the moor, and the distance their picture is drawn for: at that distance of the camera, a
 * pixel of the picture is a pixel of the frame.
 */
enum Prop
{
    /** A high standing stone, far. */
    STONE_TALL("stone-tall", 24.0),
    /** A bent standing stone, far. */
    STONE_BENT("stone-bent", 24.0),
    /** A low standing stone, far. */
    STONE_LOW("stone-low", 24.0),
    /** The great stone carved with rings. */
    STONE_RING("stone-ring", 17.0),
    /** The dead tree. */
    DEAD_TREE("dead-tree", 18.0),
    /** A stretch of palisade. */
    PALISADE("palisade", 15.0),
    /** The tent of the crimson army. */
    TENT_CRIMSON("tent-crimson", 16.0),
    /** The tent of the azure army. */
    TENT_AZURE("tent-azure", 16.0),
    /** Rocks. */
    ROCKS("rocks", 14.0),
    /** A tuft of high grass. */
    TUFT("tuft", 14.0),
    /** A low tuft of grass. */
    TUFT_LOW("tuft-low", 14.0),
    /** The spears of the crimson army. */
    SPEARS_CRIMSON("spears-crimson", 13.0),
    /** The spears of the azure army. */
    SPEARS_AZURE("spears-azure", 13.0),
    /** A torch, without its flame. */
    TORCH("torch", 12.0),
    /** Rocks near the viewer. */
    NEAR_ROCKS("near-rocks", 7.5),
    /** Low rocks near the viewer. */
    NEAR_ROCK("near-rock", 7.5),
    /** High grass near the viewer. */
    NEAR_GRASS("near-grass", 7.5),
    /** Low grass near the viewer. */
    NEAR_TUFT("near-tuft", 7.5),
    /** A broken wheel. */
    NEAR_WHEEL("near-wheel", 7.5),
    /** A lost shield. */
    NEAR_SHIELD("near-shield", 7.5),
    /** The great tree at the edge of the arena. */
    NEAR_TREE("near-tree", 7.0);

    /** Every thing. */
    private static final Prop[] VALUES = values();

    /**
     * Returns the number of things.
     *
     * @return The number.
     */
    static int count()
    {
        return VALUES.length;
    }

    /**
     * Returns a thing.
     *
     * @param index Its ordinal.
     * @return The thing.
     */
    static Prop get(int index)
    {
        return VALUES[index];
    }

    /** Name of its picture. */
    private final String picture;
    /** Distance its picture is drawn for, in meters. */
    private final double distance;

    /**
     * Creates a thing.
     *
     * @param picture The name of its picture.
     * @param distance The distance its picture is drawn for, in meters.
     */
    Prop(String picture, double distance)
    {
        this.picture = picture;
        this.distance = distance;
    }

    /**
     * Returns the picture.
     *
     * @return The name of its file, without folder and extension.
     */
    String getPicture()
    {
        return picture;
    }

    /**
     * Returns the distance the picture is drawn for.
     *
     * @return The distance, in meters.
     */
    double getDistance()
    {
        return distance;
    }
}
