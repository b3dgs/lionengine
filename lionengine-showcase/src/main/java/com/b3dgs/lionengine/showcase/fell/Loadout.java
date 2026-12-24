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
package com.b3dgs.lionengine.showcase.fell;

import com.b3dgs.lionengine.RandomSource;

/**
 * What a soldier carries: a weapon, a shield or not, and the grade of each piece of armor. Immutable, with the numbers
 * that a menu compares. Only a one-hand weapon leaves a hand for a shield.
 *
 * <p>
 * The weight of the whole is the price of protection: it slows the walk and the hop, raises the endurance each attack
 * costs and slows the return of the endurance.
 * </p>
 *
 * @param weapon The weapon.
 * @param shield {@code true} with a wooden shield, on the other arm than the weapon.
 * @param helmet The grade of the helmet, {@link ArmorGrade#NONE} for a bare head.
 * @param cuirass The grade of the cuirass.
 * @param greaves The grade of the greaves.
 * @param gauntlets The grade of the gauntlets.
 *
 * @since 11.0.0
 */
public record Loadout(Weapon weapon,
                      boolean shield,
                      ArmorGrade helmet,
                      ArmorGrade cuirass,
                      ArmorGrade greaves,
                      ArmorGrade gauntlets)
{
    /** The loadout of a soldier who chose nothing yet: a sword, a shield and leather. */
    public static final Loadout DEFAULT = of(Weapon.SWORD, true, ArmorGrade.LEATHER);

    /** Weapons. */
    private static final Weapon[] WEAPONS = Weapon.values();
    /** Grades. */
    private static final ArmorGrade[] GRADES = ArmorGrade.values();

    /**
     * Creates a loadout.
     *
     * @param weapon The weapon.
     * @param shield {@code true} with a shield.
     * @param helmet The grade of the helmet.
     * @param cuirass The grade of the cuirass.
     * @param greaves The grade of the greaves.
     * @param gauntlets The grade of the gauntlets.
     * @throws IllegalArgumentException If a shield is carried with a two-hand weapon.
     */
    public Loadout
    {
        if (shield && weapon.isTwoHanded())
        {
            throw new IllegalArgumentException("No hand left for a shield with " + weapon);
        }
    }

    /**
     * Returns a loadout with the same grade for each piece of armor.
     *
     * @param weapon The weapon.
     * @param shield {@code true} with a shield.
     * @param armor The grade of the four pieces.
     * @return The loadout.
     * @throws IllegalArgumentException If a shield is carried with a two-hand weapon.
     */
    public static Loadout of(Weapon weapon, boolean shield, ArmorGrade armor)
    {
        return new Loadout(weapon, shield, armor, armor, armor, armor);
    }

    /**
     * Draws a loadout: any weapon, a shield half of the time with a one-hand weapon, any grade for each piece.
     *
     * @param random The source of the draw.
     * @return The loadout.
     */
    public static Loadout draw(RandomSource random)
    {
        final Weapon weapon = WEAPONS[random.nextInt(WEAPONS.length)];
        final boolean shield = random.nextBoolean() && !weapon.isTwoHanded();
        return new Loadout(weapon, shield, grade(random), grade(random), grade(random), grade(random));
    }

    /**
     * Draws a grade.
     *
     * @param random The source of the draw.
     * @return The grade.
     */
    private static ArmorGrade grade(RandomSource random)
    {
        return GRADES[random.nextInt(GRADES.length)];
    }

    /**
     * Returns this loadout with another weapon; a two-hand weapon leaves the shield.
     *
     * @param other The weapon.
     * @return The loadout.
     */
    public Loadout withWeapon(Weapon other)
    {
        return new Loadout(other, shield && !other.isTwoHanded(), helmet, cuirass, greaves, gauntlets);
    }

    /**
     * Returns this loadout with or without a shield.
     *
     * @param carried {@code true} with a shield.
     * @return The loadout.
     * @throws IllegalArgumentException If a shield is asked for with a two-hand weapon ({@link Weapon#isTwoHanded()}).
     */
    public Loadout withShield(boolean carried)
    {
        return new Loadout(weapon, carried, helmet, cuirass, greaves, gauntlets);
    }

    /**
     * Returns this loadout with another grade for a piece of armor.
     *
     * @param slot The piece.
     * @param grade The grade.
     * @return The loadout.
     */
    public Loadout withArmor(ArmorSlot slot, ArmorGrade grade)
    {
        return new Loadout(weapon,
                           shield,
                           getArmor(ArmorSlot.HELMET, slot, grade),
                           getArmor(ArmorSlot.CUIRASS, slot, grade),
                           getArmor(ArmorSlot.GREAVES, slot, grade),
                           getArmor(ArmorSlot.GAUNTLETS, slot, grade));
    }

    /**
     * Returns the grade of a piece once another grade is given to one of them.
     *
     * @param piece The piece.
     * @param changed The piece that takes the other grade.
     * @param grade The other grade.
     * @return The grade of the piece.
     */
    private ArmorGrade getArmor(ArmorSlot piece, ArmorSlot changed, ArmorGrade grade)
    {
        return piece == changed ? grade : getArmor(piece);
    }

    /**
     * Returns the grade of a piece of armor.
     *
     * @param slot The piece.
     * @return The grade.
     */
    public ArmorGrade getArmor(ArmorSlot slot)
    {
        return switch (slot)
        {
            case HELMET -> helmet;
            case CUIRASS -> cuirass;
            case GREAVES -> greaves;
            default -> gauntlets;
        };
    }

    /**
     * Returns the protection of a zone.
     *
     * @param zone The zone.
     * @return The share of the damage of a hit taken away, in {@code [0, 1)}.
     */
    public double getProtection(Zone zone)
    {
        return getArmor(zone.getArmor()).getProtection();
    }

    /**
     * Returns the whole weight.
     *
     * @return The weight, from {@code 1} for a sword alone to {@code 12.6} for a greataxe in full plate.
     */
    public double getWeight()
    {
        return weapon.getWeight()
               + (shield ? Tuning.SHIELD_WEIGHT : 0.0)
               + helmet.getWeight()
               + cuirass.getWeight()
               + greaves.getWeight()
               + gauntlets.getWeight();
    }

    /**
     * Returns the damage of an attack.
     *
     * @param zone The zone.
     * @return The damage, before the armor of the soldier hit; a fresh soldier has {@value Tuning#HEALTH} of health.
     */
    public double getDamage(Zone zone)
    {
        return weapon.getDamage() * zone.getPower();
    }

    /**
     * Returns the reach of an attack.
     *
     * @return The distance between the places of two soldiers it lands from, in meters.
     */
    public double getReach()
    {
        return weapon.getReach();
    }

    /**
     * Returns the time from the key of an attack to its strike.
     *
     * @param zone The zone.
     * @return The time, in seconds.
     */
    public double getWindup(Zone zone)
    {
        return weapon.getWindup() * zone.getTempo();
    }

    /**
     * Returns the time of a whole attack: the windup, the strike and the recovery.
     *
     * @param zone The zone.
     * @return The time, in seconds.
     */
    public double getAttackTime(Zone zone)
    {
        return getWindup(zone) + weapon.getStrike() + weapon.getRecovery();
    }

    /**
     * Returns the endurance an attack costs, which must be left for it to start.
     *
     * @param zone The zone.
     * @return The endurance.
     */
    public double getAttackCost(Zone zone)
    {
        return weapon.getCost() * zone.getEffort() * (1.0 + getWeight() * Tuning.WEIGHT_ON_COST);
    }

    /**
     * Returns the speed of a walk forward.
     *
     * @return The speed, in meters per second.
     */
    public double getSpeed()
    {
        return Tuning.FORWARD_SPEED / getSlowness();
    }

    /**
     * Returns the endurance that comes back in a second of rest.
     *
     * @return The endurance per second.
     */
    public double getRest()
    {
        return Tuning.REST_RATE / (1.0 + getWeight() * Tuning.WEIGHT_ON_REST);
    }

    /**
     * Returns the endurance a guard spends for each point of damage it stops, the gauntlets included.
     *
     * @return The endurance per point of damage.
     */
    public double getGuardCost()
    {
        return getGuardCost(shield);
    }

    /**
     * Returns the share of the damage that passes the guard, the gauntlets included.
     *
     * @return The share, in {@code [0, 1)}, {@code 0} with a shield.
     */
    public double getGuardLeak()
    {
        return getGuardLeak(shield);
    }

    /**
     * Returns the endurance a guard spends for each point of damage it stops.
     *
     * @param shielded {@code true} while the soldier still has its shield.
     * @return The endurance per point of damage.
     */
    double getGuardCost(boolean shielded)
    {
        final double bare = weapon.isTwoHanded() ? Tuning.TWO_HAND_COST : Tuning.ONE_HAND_COST;
        return (shielded ? Tuning.SHIELD_COST : bare) * (1.0 - gauntlets.getProtection());
    }

    /**
     * Returns the share of the damage that passes the guard.
     *
     * @param shielded {@code true} while the soldier still has its shield.
     * @return The share, in {@code [0, 1)}.
     */
    double getGuardLeak(boolean shielded)
    {
        final double bare = weapon.isTwoHanded() ? Tuning.TWO_HAND_LEAK : Tuning.ONE_HAND_LEAK;
        return shielded ? 0.0 : bare * (1.0 - gauntlets.getProtection());
    }

    /**
     * Returns the speed of a walk backward.
     *
     * @return The speed, in meters per second.
     */
    double getBackSpeed()
    {
        return Tuning.BACKWARD_SPEED / getSlowness();
    }

    /**
     * Returns the vertical speed of a hop at its start.
     *
     * @return The speed, in meters per second.
     */
    double getJumpSpeed()
    {
        return Tuning.JUMP_SPEED / (1.0 + getWeight() * Tuning.WEIGHT_ON_JUMP);
    }

    /**
     * Returns what the weight divides the walk by.
     *
     * @return The divisor, at least {@code 1}.
     */
    private double getSlowness()
    {
        return 1.0 + getWeight() * Tuning.WEIGHT_ON_SPEED;
    }
}
