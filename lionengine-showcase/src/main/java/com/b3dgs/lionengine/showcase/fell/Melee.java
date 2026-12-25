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
    /** Strike of the left soldier. */
    private final Blow leftBlow = new Blow();
    /** Strike of the right soldier. */
    private final Blow rightBlow = new Blow();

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
            leftBlow.read(left);
            rightBlow.read(right);
            if (leftLands)
            {
                land(left, right, leftBlow);
            }
            if (rightLands)
            {
                land(right, left, rightBlow);
            }
            follow(left, leftBlow, leftLands);
            follow(right, rightBlow, rightLands);
        }
    }

    /**
     * Adds a blow to the sequence of its soldier, once both blows of the step were judged: a soldier parried, or hit in
     * the same step, has lost its own.
     *
     * @param attacker The soldier.
     * @param blow Its blow.
     * @param landed {@code true} if the blow met something.
     */
    private void follow(Soldier attacker, Blow blow, boolean landed)
    {
        if (landed && attacker.getMove() == Move.STRIKE)
        {
            final Combo ready = attacker.getTechnique().add(blow.getZone());
            if (ready != null)
            {
                events.addFeat(FeatKind.COMBO_READY, attacker, ready, ready.getZone(Combo.LENGTH - 1), 1.0);
            }
        }
    }

    /**
     * Tells whether a strike is out that met nothing yet.
     *
     * @param soldier The soldier.
     * @return {@code true} during such a strike.
     */
    private static boolean isStriking(Soldier soldier)
    {
        return soldier.getMove() == Move.STRIKE && !soldier.getTechnique().isSpent();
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
        return isStriking(attacker) && !over && gap <= attacker.getLoadout().getReach() + Tuning.EPSILON;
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
        return soldier.getZone() == zone && (isStriking(soldier) || end);
    }

    /**
     * Throws both soldiers back, their weapons met.
     */
    private void clash()
    {
        final double strength = Math.max(left.getDamage(), right.getDamage()) / Tuning.FULL_DAMAGE;
        final double middle = (left.getX() + right.getX()) / 2.0;
        events.addAt(EventKind.CLASH, null, left.getZone(), strength, middle);
        left.clash();
        right.clash();
    }

    /**
     * Lands a strike on the opponent or on its guard.
     *
     * @param attacker The attacker.
     * @param target The opponent.
     * @param blow The strike.
     */
    private void land(Soldier attacker, Soldier target, Blow blow)
    {
        attacker.getTechnique().spend();
        final Zone zone = blow.getZone();
        final boolean guarded = target.getMove() == Move.GUARD && target.getZone() == zone;
        if (guarded && target.isParrying())
        {
            events.add(EventKind.PARRY, target, zone, blow.getStrength(), zone.getHeight());
            target.deflect();
            attacker.unbalance();
        }
        else
        {
            if (guarded)
            {
                block(attacker, target, blow);
            }
            else
            {
                hit(target, blow);
            }
            reward(attacker, target, blow);
        }
        if (!target.isAlive())
        {
            events.add(EventKind.DEATH, target, zone, target.getDeathStrength(), zone.getHeight());
        }
    }

    /**
     * Gives what a special attack or a counterattack does beyond its damage.
     *
     * @param attacker The attacker.
     * @param target The opponent.
     * @param blow The strike.
     */
    private void reward(Soldier attacker, Soldier target, Blow blow)
    {
        attacker.getTechnique().score();
        if (blow.getCombo() != null)
        {
            events.addLanding(FeatKind.SPECIAL_LANDED, blow, target);
            target.tire(blow.getCombo().getDrain());
        }
        if (blow.isCounter())
        {
            events.addLanding(FeatKind.COUNTER_LANDED, blow, target);
            attacker.tire(-Tuning.COUNTER_GAIN);
        }
    }

    /**
     * Lands a strike on a soldier.
     *
     * @param target The soldier.
     * @param blow The strike.
     */
    private void hit(Soldier target, Blow blow)
    {
        final Zone zone = blow.getZone();
        final ArmorGrade armor = target.getLoadout().getArmor(zone.getArmor());
        final double damage = blow.getDamage() * (target.getMove().isOpen() ? Tuning.OPEN_DAMAGE : 1.0);
        final double strength = Math.min(1.0, damage / Tuning.FULL_DAMAGE);
        final double daze = blow.getCombo() == null ? 0.0 : blow.getCombo().getDaze();
        final EventKind kind = switch (armor)
        {
            case PLATE -> EventKind.HIT_PLATE;
            case LEATHER -> EventKind.HIT_LEATHER;
            default -> EventKind.HIT_FLESH;
        };
        events.add(kind, target, zone, strength, zone.getHeight());
        target.hurt(zone, damage * (1.0 - armor.getProtection()), strength, daze);
    }

    /**
     * Stops a strike with a guard.
     *
     * @param attacker The attacker.
     * @param target The soldier that guards.
     * @param blow The strike.
     */
    private void block(Soldier attacker, Soldier target, Blow blow)
    {
        final Zone zone = blow.getZone();
        final double damage = blow.getDamage();
        final double strength = blow.getStrength();
        final boolean shielded = target.hasShield();
        final boolean breaker = blow.getCombo() != null && blow.getCombo().isBreaker();
        final EventKind kind = shielded ? EventKind.BLOCK_SHIELD : EventKind.BLOCK_WEAPON;
        events.add(kind, target, zone, strength, zone.getHeight());
        if (target.block(damage, strength, breaker))
        {
            events.add(EventKind.GUARD_BROKEN, target, zone, strength, zone.getHeight());
        }
        final boolean axe = attacker.getLoadout().weapon().isAxe();
        if (shielded && target.wear(damage * (axe ? Tuning.AXE_ON_SHIELD : 1.0)))
        {
            events.add(EventKind.SHIELD_BROKEN, target, zone, strength, zone.getHeight());
        }
    }
}
