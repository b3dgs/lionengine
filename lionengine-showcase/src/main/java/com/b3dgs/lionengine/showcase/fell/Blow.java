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

/**
 * A strike that lands, as it was before the step changed anything: two blows of the same step both keep what they are,
 * although each hurts the soldier that gives the other.
 */
final class Blow
{
    /** Zone struck. */
    private Zone zone = Zone.MID;
    /** Damage, before any armor or guard. */
    private double damage;
    /** Combination of a special attack, {@code null} otherwise. */
    private Combo combo;
    /** {@code true} for a counterattack. */
    private boolean counter;

    /**
     * Creates a blow.
     */
    Blow()
    {
        super();
    }

    /**
     * Reads the strike of a soldier.
     *
     * @param attacker The soldier.
     */
    void read(Soldier attacker)
    {
        final Technique technique = attacker.getTechnique();
        zone = attacker.getZone();
        damage = attacker.getDamage();
        combo = technique.getSpecial();
        counter = technique.isCounter();
    }

    /**
     * Returns the zone struck.
     *
     * @return The zone.
     */
    Zone getZone()
    {
        return zone;
    }

    /**
     * Returns the damage.
     *
     * @return The damage, before any armor or guard.
     */
    double getDamage()
    {
        return damage;
    }

    /**
     * Returns the strength.
     *
     * @return The strength, in {@code [0, 1]}.
     */
    double getStrength()
    {
        return Math.min(1.0, damage / Tuning.FULL_DAMAGE);
    }

    /**
     * Returns the combination of a special attack.
     *
     * @return The combination, or {@code null} for another attack.
     */
    Combo getCombo()
    {
        return combo;
    }

    /**
     * Tells whether it is a counterattack.
     *
     * @return {@code true} for a counterattack.
     */
    boolean isCounter()
    {
        return counter;
    }
}
