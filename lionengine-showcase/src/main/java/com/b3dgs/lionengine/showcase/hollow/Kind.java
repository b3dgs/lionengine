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
 * The monsters of the hollow.
 */
enum Kind
{
    /** A skeleton: slow, sturdy, it roams far. */
    SKELETON("skeleton", 30, 10, 1.9, true, false),
    /** A skeleton in armor: slower, much sturdier, a heavy hand. */
    KNIGHT("knight", 75, 17, 1.7, true, true),
    /** A goblin: quick and frail. */
    GOBLIN("goblin", 18, 6, 3.1, false, false),
    /** A goblin brute: quick enough, and it hits hard. */
    BRUTE("brute", 48, 12, 2.7, false, true),
    /** A troll: few, slow, and far stronger than the others; no blow throws it back (ADR-0188). */
    TROLL("troll", 240, 34, 1.3, false, false);

    /**
     * Returns the kind of a name of the level.
     *
     * @param name The value of the property {@code kind} of a monster or a lair.
     * @return The kind.
     * @throws IllegalArgumentException If no kind has this name.
     */
    static Kind of(String name)
    {
        for (final Kind kind : values())
        {
            if (kind.label.equals(name))
            {
                return kind;
            }
        }
        throw new IllegalArgumentException("Unknown monster: " + name);
    }

    /** Name in the level. */
    private final String label;
    /** Health. */
    private final int health;
    /** Damage of a blow, before the armor of the soldier. */
    private final int damage;
    /** Speed after the soldier, in meters per second. */
    private final double speed;
    /** {@code true} for the skeletons. */
    private final boolean bony;
    /** {@code true} for the stronger of the two of its family, drawn with the color template of its sheet. */
    private final boolean elite;

    /**
     * Creates a kind.
     *
     * @param label Its name in the level.
     * @param health Its health.
     * @param damage The damage of its blows.
     * @param speed Its speed, in meters per second.
     * @param bony {@code true} for a skeleton.
     * @param elite {@code true} for the stronger one of its family.
     */
    Kind(String label, int health, int damage, double speed, boolean bony, boolean elite)
    {
        this.label = label;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.bony = bony;
        this.elite = elite;
    }

    /**
     * Returns the stronger kind of the same family.
     *
     * @return The knight for the skeletons, the brute for the goblins.
     */
    Kind getElite()
    {
        final Kind stronger;
        if (this == TROLL)
        {
            stronger = TROLL;
        }
        else
        {
            stronger = bony ? KNIGHT : BRUTE;
        }
        return stronger;
    }

    /**
     * Tells whether the monster is heavy: a wider body, slower and longer blows, and no blow throws it back.
     *
     * @return {@code true} for the troll.
     */
    boolean isHeavy()
    {
        return this == TROLL;
    }

    /**
     * Returns the distance at which the monster starts a blow.
     *
     * @return The distance, in meters.
     */
    double getStrikeRange()
    {
        return isHeavy() ? Tuning.HEAVY_RANGE : Tuning.STRIKE_RANGE;
    }

    /**
     * Returns the reach of the blow of the monster when it lands.
     *
     * @return The reach, in meters.
     */
    double getStrikeReach()
    {
        return isHeavy() ? Tuning.HEAVY_REACH : Tuning.STRIKE_REACH;
    }

    /**
     * Returns the duration of a blow of the monster.
     *
     * @return The duration, in seconds.
     */
    double getStrikeTime()
    {
        return isHeavy() ? Tuning.HEAVY_TIME : Tuning.STRIKE_TIME;
    }

    /**
     * Returns the time of a blow of the monster at which it lands.
     *
     * @return The time, in seconds.
     */
    double getStrikeHit()
    {
        return isHeavy() ? Tuning.HEAVY_HIT : Tuning.STRIKE_HIT;
    }

    /**
     * Returns the rest of the monster after a blow.
     *
     * @return The rest, in seconds.
     */
    double getRecover()
    {
        return isHeavy() ? Tuning.HEAVY_RECOVER : Tuning.RECOVER_TIME;
    }

    /**
     * Returns the name of the monster in the level.
     *
     * @return The name.
     */
    String getLabel()
    {
        return label;
    }

    /**
     * Returns the health.
     *
     * @return The health of a monster of this kind when it appears.
     */
    int getHealth()
    {
        return health;
    }

    /**
     * Returns the damage.
     *
     * @return The damage of a blow, before the armor.
     */
    int getDamage()
    {
        return damage;
    }

    /**
     * Returns the speed.
     *
     * @return The speed after the soldier, in meters per second.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Tells whether this is a skeleton.
     *
     * @return {@code true} for a skeleton or a knight, {@code false} for a goblin or a brute.
     */
    boolean isBony()
    {
        return bony;
    }

    /**
     * Tells whether this is the stronger kind of its family.
     *
     * @return {@code true} for a knight or a brute.
     */
    boolean isElite()
    {
        return elite;
    }
}
