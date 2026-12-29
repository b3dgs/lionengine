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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.inventory.ItemDefinition;

/**
 * The numbers of a crop, read once from its item of the catalog; one its item does not give is {@code 0}.
 *
 * @since 11.0.0
 */
public final class CropData
{
    /** Attribute of the count of a crew at the start, given by the crops that are used up only. */
    private static final String STOCK = "stock";

    /**
     * Reads a number of an item.
     *
     * @param definition The item.
     * @param attribute The attribute.
     * @return Its number, {@code 0} without the attribute.
     */
    private static double read(ItemDefinition definition, String attribute)
    {
        return definition.hasAttribute(attribute) ? definition.getNumber(attribute) : 0.0;
    }

    /** What it does. */
    private final CropKind kind;
    /** Tells whether it is used up. */
    private final boolean limited;
    /** Count of a crew at the start. */
    private final int startStock;
    /** Factor of the speed. */
    private final double speed;
    /** Its blast. */
    private final Burst burst;
    /** Factor of the wind. */
    private final double wind;
    /** Berries it bursts into. */
    private final int berries;
    /** The blast of a berry. */
    private final Burst berry;
    /** Part of the speed kept by a bounce. */
    private final double restitution;
    /** Time from the shot to the burst, in seconds. */
    private final double fuse;
    /** Distance it bores, in meters. */
    private final double boreLength;
    /** Speed it bores at, in meters per second. */
    private final double boreSpeed;
    /** Radius of the tunnel it bores, in meters. */
    private final double boreRadius;

    /**
     * Reads the numbers of a crop.
     *
     * @param definition Its item.
     */
    CropData(ItemDefinition definition)
    {
        super();

        kind = CropKind.of(definition.getText("kind"));
        limited = definition.hasAttribute(STOCK);
        startStock = (int) read(definition, STOCK);
        speed = read(definition, "speed");
        burst = new Burst(read(definition, "radius"), read(definition, "damage"), read(definition, "push"));
        wind = read(definition, "wind");
        berries = (int) read(definition, "berries");
        berry = new Burst(read(definition, "berryRadius"),
                          read(definition, "berryDamage"),
                          read(definition, "berryPush"));
        restitution = read(definition, "restitution");
        fuse = read(definition, "fuse");
        boreLength = read(definition, "boreLength");
        boreSpeed = read(definition, "boreSpeed");
        boreRadius = read(definition, "boreRadius");
    }

    /**
     * Returns what the crop does.
     *
     * @return The kind.
     */
    public CropKind getKind()
    {
        return kind;
    }

    /**
     * Tells whether the crop is used up.
     *
     * @return {@code false} for a crop without stock, that a crew always has.
     */
    public boolean isLimited()
    {
        return limited;
    }

    /**
     * Returns the count of a crew at the start.
     *
     * @return The count, {@code 0} for a crop never used up.
     */
    int getStock()
    {
        return startStock;
    }

    /**
     * Returns the speed of a shot at full power.
     *
     * @return The speed at the muzzle, in meters per second.
     */
    public double getMuzzleSpeed()
    {
        return speed * Tuning.MUZZLE_SPEED;
    }

    /**
     * Returns the blast, or the disc of soil of a clod.
     *
     * @return The blast.
     */
    Burst getBurst()
    {
        return burst;
    }

    /**
     * Returns the radius of the ground changed.
     *
     * @return The radius, in meters.
     */
    public double getRadius()
    {
        return burst.radius();
    }

    /**
     * Returns the factor of the wind.
     *
     * @return The factor, {@code 0} for a crop the wind does not move.
     */
    double getWind()
    {
        return wind;
    }

    /**
     * Returns the berries the crop bursts into.
     *
     * @return Their number.
     */
    int getBerries()
    {
        return berries;
    }

    /**
     * Returns the blast of a berry.
     *
     * @return The blast.
     */
    Burst getBerry()
    {
        return berry;
    }

    /**
     * Returns the part of the speed a bounce keeps.
     *
     * @return The restitution, from {@code 0} to {@code 1}.
     */
    double getRestitution()
    {
        return restitution;
    }

    /**
     * Returns the time from the shot to the burst.
     *
     * @return The time, in seconds.
     */
    public double getFuse()
    {
        return fuse;
    }

    /**
     * Returns the distance bored.
     *
     * @return The distance, in meters.
     */
    double getBoreLength()
    {
        return boreLength;
    }

    /**
     * Returns the speed of the boring.
     *
     * @return The speed, in meters per second.
     */
    double getBoreSpeed()
    {
        return boreSpeed;
    }

    /**
     * Returns the radius of the tunnel bored.
     *
     * @return The radius, in meters.
     */
    double getBoreRadius()
    {
        return boreRadius;
    }
}
