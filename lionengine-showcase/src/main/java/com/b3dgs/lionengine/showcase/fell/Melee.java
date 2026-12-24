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
 * What happens between the two soldiers of a duel in a step, once both have moved: their bodies stay apart, and their
 * strikes land, are blocked, are parried or clash. Both sides are judged from the same state before anything changes,
 * so no side has an advantage and two blows of the same step both land.
 */
final class Melee
{
    /** Soldier of the left army. */
    private final Soldier left;
    /** Soldier of the right army. */
    private final Soldier right;
    /** Events of the step. */
    private final EventList events;

    /**
     * Creates the melee.
     *
     * @param left The soldier of the left army.
     * @param right The soldier of the right army.
     * @param events The events of the step.
     */
    Melee(Soldier left, Soldier right, EventList events)
    {
        this.left = left;
        this.right = right;
        this.events = events;
    }

    /**
     * Keeps the bodies apart: each gives half of the way, and the one with the end of the arena behind it none.
     */
    void part()
    {
        final double overlap = Tuning.BODY - (right.getX() - left.getX());
        if (overlap > 0.0)
        {
            left.shift(-overlap / 2.0);
            right.shift(overlap / 2.0);
            right.shift(left.getX() + Tuning.BODY - right.getX());
            left.shift(right.getX() - Tuning.BODY - left.getX());
        }
    }

    /**
     * Resolves the strikes of the step.
     */
    void strike()
    {
        final boolean leftLands = isLanding(left, right);
        final boolean rightLands = isLanding(right, left);
        if (leftLands && isSwinging(right, left.getZone()) || rightLands && isSwinging(left, right.getZone()))
        {
            clash();
        }
        else
        {
            final Zone leftZone = left.getZone();
            final Zone rightZone = right.getZone();
            if (leftLands)
            {
                land(left, right, leftZone);
            }
            if (rightLands)
            {
                land(right, left, rightZone);
            }
        }
    }

    /**
     * Tells whether a strike meets the opponent in this step.
     *
     * @param attacker The attacker.
     * @param target The opponent.
     * @return {@code true} if the opponent is within reach and not above a down attack.
     */
    private static boolean isLanding(Soldier attacker, Soldier target)
    {
        final double gap = (target.getX() - attacker.getX()) * attacker.getFacing();
        final boolean over = attacker.getZone() == Zone.LOW && target.getHeight() > Tuning.LOW_CLEARANCE;
        return attacker.isStriking() && !over && gap <= attacker.getLoadout().getReach() + Tuning.EPSILON;
    }

    /**
     * Tells whether the weapon of a soldier swings toward a zone: during a strike, or at the end of the windup.
     *
     * @param soldier The soldier.
     * @param zone The zone.
     * @return {@code true} if a strike of that zone meets this weapon.
     */
    private static boolean isSwinging(Soldier soldier, Zone zone)
    {
        final boolean end = soldier.getMove() == Move.WINDUP
                            && soldier.getRemaining() <= Tuning.CLASH_WINDOW + Tuning.EPSILON;
        return soldier.getZone() == zone && (soldier.isStriking() || end);
    }

    /**
     * Throws both soldiers back, their weapons met.
     */
    private void clash()
    {
        final double middle = (left.getX() + right.getX()) / 2.0;
        events.addAt(EventKind.CLASH, null, left.getZone(), Math.max(left.getForce(), right.getForce()), middle);
        left.clash();
        right.clash();
    }

    /**
     * Lands a strike on the opponent or on its guard.
     *
     * @param attacker The attacker.
     * @param target The opponent.
     * @param zone The zone attacked.
     */
    private void land(Soldier attacker, Soldier target, Zone zone)
    {
        attacker.spend();
        final double damage = attacker.getLoadout().getDamage(zone);
        final int direction = attacker.getFacing();
        final boolean guarded = target.getMove() == Move.GUARD && target.getZone() == zone;
        if (guarded && target.isParrying())
        {
            events.add(EventKind.PARRY, target, zone, damage / Tuning.FULL_DAMAGE, zone.getHeight());
            target.deflect();
            attacker.unbalance();
        }
        else if (guarded)
        {
            block(attacker, target, zone, direction);
        }
        else
        {
            hit(target, zone, damage, direction);
        }
        if (!target.isAlive())
        {
            events.add(EventKind.DEATH, target, zone, target.getDeathStrength(), zone.getHeight());
        }
    }

    /**
     * Lands a strike on a soldier.
     *
     * @param target The soldier.
     * @param zone The zone.
     * @param damage The damage, before its armor.
     * @param direction The direction the blow pushes to.
     */
    private void hit(Soldier target, Zone zone, double damage, int direction)
    {
        final ArmorGrade armor = target.getLoadout().getArmor(zone.getArmor());
        final double open = target.getMove().isOpen() ? Tuning.OPEN_DAMAGE : 1.0;
        final double real = damage * open * (1.0 - armor.getProtection());
        final double strength = damage * open / Tuning.FULL_DAMAGE;
        final EventKind kind = switch (armor)
        {
            case PLATE -> EventKind.HIT_PLATE;
            case LEATHER -> EventKind.HIT_LEATHER;
            default -> EventKind.HIT_FLESH;
        };
        events.add(kind, target, zone, strength, zone.getHeight());
        target.hurt(zone, real, Math.min(1.0, strength), direction);
    }

    /**
     * Stops a strike with a guard.
     *
     * @param attacker The attacker.
     * @param target The soldier that guards.
     * @param zone The zone.
     * @param direction The direction the blow pushes to.
     */
    private void block(Soldier attacker, Soldier target, Zone zone, int direction)
    {
        final Loadout loadout = attacker.getLoadout();
        final double damage = loadout.getDamage(zone);
        final double strength = Math.min(1.0, damage / Tuning.FULL_DAMAGE);
        final boolean shielded = target.hasShield();
        final EventKind kind = shielded ? EventKind.BLOCK_SHIELD : EventKind.BLOCK_WEAPON;
        events.add(kind, target, zone, strength, zone.getHeight());
        if (target.block(damage, strength, direction))
        {
            events.add(EventKind.GUARD_BROKEN, target, zone, strength, zone.getHeight());
        }
        if (shielded && target.wear(damage * (loadout.weapon().isAxe() ? Tuning.AXE_ON_SHIELD : 1.0)))
        {
            events.add(EventKind.SHIELD_BROKEN, target, zone, strength, zone.getHeight());
        }
    }
}
