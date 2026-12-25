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
 * One feat of the last step of a {@link Duel}: a step of a combination, of a special attack or of a counterattack. The
 * instances belong to the duel, which writes them again at each step: read them right after the update and keep none.
 *
 * @since 11.0.0
 */
public final class Feat
{
    /** Kind. */
    private FeatKind kind = FeatKind.COMBO_READY;
    /** Side of the soldier that attacks. */
    private Side side = Side.LEFT;
    /** Combination, {@code null} for a counterattack. */
    private Combo combo;
    /** Zone attacked. */
    private Zone zone = Zone.MID;
    /** Strength. */
    private double strength;
    /** Place along the ground, in meters. */
    private double x;
    /** Height, in meters. */
    private double height;

    /**
     * Creates a feat.
     */
    Feat()
    {
        super();
    }

    /**
     * Writes what was done.
     *
     * @param newKind The kind.
     * @param newSide The side of the soldier that attacks.
     * @param newCombo The combination, {@code null} for a counterattack.
     * @param newZone The zone attacked.
     * @param newStrength The strength, in {@code [0, 1]}.
     */
    void set(FeatKind newKind, Side newSide, Combo newCombo, Zone newZone, double newStrength)
    {
        kind = newKind;
        side = newSide;
        combo = newCombo;
        zone = newZone;
        strength = newStrength;
    }

    /**
     * Writes where it was done.
     *
     * @param soldier The soldier it is told on: the attacker, or the opponent for a blow that lands.
     */
    void place(Soldier soldier)
    {
        x = soldier.getX();
        height = soldier.getHeight() + zone.getHeight();
    }

    /**
     * Returns what was done.
     *
     * @return The kind.
     */
    public FeatKind getKind()
    {
        return kind;
    }

    /**
     * Returns who did it.
     *
     * @return The side of the soldier that attacks, for every kind.
     */
    public Side getSide()
    {
        return side;
    }

    /**
     * Returns the combination.
     *
     * @return The combination, or {@code null} for a counterattack.
     */
    public Combo getCombo()
    {
        return combo;
    }

    /**
     * Returns the zone attacked.
     *
     * @return The zone; for {@link FeatKind#COMBO_READY}, the third one of the combination.
     */
    public Zone getZone()
    {
        return zone;
    }

    /**
     * Returns the place along the ground: of the opponent for a blow that lands, of the attacker otherwise.
     *
     * @return The place, in meters, {@code 0} in the middle of the arena.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the height of the zone on that soldier.
     *
     * @return The height above the ground, in meters.
     */
    public double getHeight()
    {
        return height;
    }

    /**
     * Returns the strength of the attack, before any armor or guard; {@link FeatKind#SPECIAL_END} gives it another
     * meaning.
     *
     * @return The strength, in {@code [0, 1]}, {@code 1} for {@link FeatKind#COMBO_READY}.
     */
    public double getStrength()
    {
        return strength;
    }
}
