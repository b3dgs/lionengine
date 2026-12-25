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
 * A soldier of a duel: where it stands, what it does, its health, its endurance and its shield.
 *
 * <p>
 * An attack is a {@link Move#WINDUP}, a {@link Move#STRIKE}, the only moment it lands, then a {@link Move#RECOVER},
 * which only a special attack cuts short. A
 * guard holds one zone, from the step it is raised; just after it is raised it parries. Attacking and blocking spend
 * endurance, which comes back after a moment without either: a soldier with none left can only move. A view reads the
 * state through the getters after each step of the {@link Duel}, which is the only one to change it. The combinations
 * and the counterattacks are in its {@link Technique}.
 * </p>
 *
 * @since 11.0.0
 */
public final class Soldier
{
    /** Side. */
    private final Side side;
    /** Place and motion. */
    private final Body body = new Body();
    /** What it carries. */
    private Loadout loadout = Loadout.DEFAULT;
    /** Health left. */
    private double health;
    /** Endurance left. */
    private double endurance;
    /** Damage the shield can still absorb, {@code 0} without a shield. */
    private double shield;
    /** What it does. */
    private Move move = Move.STAND;
    /** Zone of the attack, of the guard or of the blow taken. */
    private Zone zone = Zone.MID;
    /** Time spent in the move. */
    private double elapsed;
    /** Time the move takes, {@code 0} for a move without an end. */
    private double duration;
    /** Time since the last effort. */
    private double rest;
    /** Time left to the parry of the guard. */
    private double parry;
    /** Time before a guard can parry again. */
    private double pause;
    /** Time left held in the guard by a blow. */
    private double held;
    /** Attack and hop asked for. */
    private final Orders orders = new Orders();
    /** Combinations and counterattacks. */
    private final Technique technique = new Technique();
    /** Strength of the blow that killed it. */
    private double deathStrength;

    /**
     * Creates a soldier.
     *
     * @param side The side.
     */
    Soldier(Side side)
    {
        this.side = side;
    }

    /**
     * Replaces the soldier by a fresh one of the same army, at the edge of the arena.
     *
     * @param carried What it carries.
     */
    void enter(Loadout carried)
    {
        loadout = carried;
        body.reset(-getFacing() * Tuning.ENTER);
        health = Tuning.HEALTH;
        endurance = Tuning.ENDURANCE;
        shield = carried.shield() ? Tuning.SHIELD : 0.0;
        zone = Zone.MID;
        rest = 0.0;
        parry = 0.0;
        pause = 0.0;
        held = 0.0;
        deathStrength = 0.0;
        forget();
        change(Move.STAND, 0.0);
        technique.reset();
    }

    /**
     * Forgets the attack and the hop asked for.
     */
    void forget()
    {
        orders.forget();
    }

    /**
     * Puts the soldier at a place, on the ground.
     *
     * @param place The place, in meters.
     */
    void put(double place)
    {
        body.reset(place);
    }

    /**
     * Advances the soldier by one step: its move, what it is asked to do, its motion and its endurance.
     *
     * @param intent What it is asked to do.
     * @param step The step, in seconds.
     * @param events The events of the step.
     */
    void update(Intent intent, double step, EventList events)
    {
        body.keep();
        count(step);
        orders.keep(intent);
        advance(step, events);
        final Combo done = technique.takeOver();
        if (done != null)
        {
            final double landed = technique.isScored() ? 1.0 : 0.0;
            events.addFeat(FeatKind.SPECIAL_END, this, done, done.getZone(Combo.LENGTH - 1), landed);
        }
        if (move == Move.RECOVER && orders.isAttack() && pick(orders.getZone()) != null)
        {
            attack(events);
        }
        else if (move.isFree() && held <= 0.0 && !body.isAirborne())
        {
            act(intent, events);
        }
        travel(intent.getWalk(), step, events);
        recover(step);
    }

    /**
     * Counts the times left down.
     *
     * @param step The step, in seconds.
     */
    private void count(double step)
    {
        parry -= step;
        pause -= step;
        held -= step;
        orders.count(step);
        technique.count(move.isAttack(), step);
    }

    /**
     * Advances the move, and goes to the next one at its end.
     *
     * @param step The step, in seconds.
     * @param events The events of the step.
     */
    private void advance(double step, EventList events)
    {
        final boolean before = isOver();
        elapsed += step;
        if (isOver() && !before)
        {
            switch (move)
            {
                case WINDUP ->
                {
                    change(Move.STRIKE, loadout.weapon().getStrike());
                    events.add(EventKind.SWING, this, zone, getDamage() / Tuning.FULL_DAMAGE, zone.getHeight());
                }
                case STRIKE -> change(Move.RECOVER, loadout.weapon().getRecovery());
                case FALL -> events.add(EventKind.FALL, this, zone, deathStrength, 0.0);
                case VICTORY, GUARD -> elapsed = duration;
                default -> change(Move.STAND, 0.0);
            }
        }
    }

    /**
     * Tells whether the time of the move is over.
     *
     * @return {@code true} at the end of a move that has one.
     */
    private boolean isOver()
    {
        return duration > 0.0 && elapsed + Tuning.EPSILON >= duration;
    }

    /**
     * Starts what is asked for: an attack before a hop, a hop before a guard, a guard before a walk.
     *
     * @param intent What it is asked to do.
     * @param events The events of the step.
     */
    private void act(Intent intent, EventList events)
    {
        final boolean attacking = orders.isAttack() && attack(events);
        if (attacking)
        {
            orders.dropJump();
        }
        else if (orders.isJump())
        {
            hop(intent.getWalk(), events);
        }
        else if (intent.isBlock() && endurance >= Tuning.GUARD_MIN)
        {
            guard(intent.getAim());
        }
        else
        {
            final Move next = Math.abs(intent.getWalk()) < Tuning.WALK_MIN ? Move.STAND : Move.WALK;
            if (move != next)
            {
                change(next, 0.0);
            }
        }
    }

    /**
     * Starts the attack asked for, if the endurance it costs is left; without it the attack is forgotten. The last
     * attack of a combination is a special one, if its own cost is left; an attack soon after a blow stopped is a
     * counterattack.
     *
     * @param events The events of the step.
     * @return {@code true} if the attack starts.
     */
    private boolean attack(EventList events)
    {
        final Zone wanted = orders.getZone();
        final double cost = loadout.getAttackCost(wanted);
        final boolean able = endurance >= cost;
        if (able)
        {
            final Combo combo = pick(wanted);
            zone = wanted;
            technique.start(combo);
            endurance -= combo == null ? cost : cost * combo.getEffort();
            change(Move.WINDUP, loadout.getWindup(zone) * technique.getTempo());
            events.addStart(this, combo);
            if (combo != null && combo.getAdvance() > 0.0)
            {
                body.push(getFacing() * combo.getAdvance());
            }
        }
        else
        {
            events.add(EventKind.TIRED, this, wanted, 1.0, wanted.getHeight());
        }
        orders.dropAttack();
        return able;
    }

    /**
     * Tells the special attack that an attack would be.
     *
     * @param wanted The zone of the attack.
     * @return The combination, or {@code null} for a plain attack.
     */
    private Combo pick(Zone wanted)
    {
        return technique.pick(wanted, loadout.getAttackCost(wanted), endurance);
    }

    /**
     * Hops.
     *
     * @param walk The walk asked for, kept along the hop.
     * @param events The events of the step.
     */
    private void hop(double walk, EventList events)
    {
        orders.dropJump();
        body.hop(loadout.getJumpSpeed(), getSpeed(walk));
        change(Move.JUMP, 0.0);
        events.add(EventKind.JUMP, this, Zone.LOW, 1.0, 0.0);
    }

    /**
     * Holds a guard. A guard raised, or moved to another zone, parries for a moment, unless the last parry was tried
     * just before.
     *
     * @param aim The zone guarded.
     */
    private void guard(Zone aim)
    {
        if (move != Move.GUARD || zone != aim)
        {
            zone = aim;
            change(Move.GUARD, Tuning.GUARD_RAISE);
            parry = 0.0;
            if (pause <= 0.0)
            {
                parry = hasShield() ? Tuning.SHIELD_PARRY : Tuning.WEAPON_PARRY;
                pause = Tuning.PARRY_PAUSE;
            }
        }
    }

    /**
     * Moves the soldier: its walk at the pace of its move, then its hop and the push of the blows.
     *
     * @param walk The walk asked for.
     * @param step The step, in seconds.
     * @param events The events of the step.
     */
    private void travel(double walk, double step, EventList events)
    {
        final double pace = body.isAirborne() || held > 0.0 ? 0.0 : getPace();
        if (pace > 0.0 && body.walk(getSpeed(walk) * pace, getFacing(), step))
        {
            events.add(EventKind.STEP, this, Zone.LOW, pace, 0.0);
        }
        final double landing = body.fly(step);
        if (landing > 0.0)
        {
            events.add(EventKind.LAND, this, Zone.LOW, landing, 0.0);
            if (move == Move.JUMP)
            {
                change(Move.STAND, 0.0);
            }
        }
    }

    /**
     * Returns the pace of the move.
     *
     * @return The share of the speed of a walk, {@code 0} for a move that stays in place.
     */
    private double getPace()
    {
        return switch (move)
        {
            case WALK -> 1.0;
            case WINDUP -> Tuning.WINDUP_PACE;
            case GUARD -> Tuning.GUARD_PACE;
            case EXHAUSTED -> Tuning.EXHAUSTED_PACE;
            default -> 0.0;
        };
    }

    /**
     * Returns the speed of a walk, forward or backward.
     *
     * @param walk The walk asked for.
     * @return The speed, in meters per second, negative to the left.
     */
    private double getSpeed(double walk)
    {
        return walk * (walk * getFacing() > 0.0 ? loadout.getSpeed() : loadout.getBackSpeed());
    }

    /**
     * Gives endurance back after a moment without an effort.
     *
     * @param step The step, in seconds.
     */
    private void recover(double step)
    {
        if (move.isEffort())
        {
            rest = 0.0;
        }
        else
        {
            rest += step;
            if (rest >= Tuning.REST_DELAY)
            {
                endurance = Math.min(Tuning.ENDURANCE, endurance + loadout.getRest() * step);
            }
        }
    }

    /**
     * Goes to a move.
     *
     * @param next The move.
     * @param time The time it takes, {@code 0} for a move without an end.
     */
    private void change(Move next, double time)
    {
        move = next;
        elapsed = 0.0;
        duration = time;
        technique.follow(next);
    }

    /**
     * Takes a blow that no guard stopped.
     *
     * @param blow The zone hit.
     * @param damage The damage, the armor taken off.
     * @param strength The strength of the blow.
     * @param daze The time added to the stagger, in seconds.
     */
    void hurt(Zone blow, double damage, double strength, double daze)
    {
        lose(blow, damage, strength);
        if (isAlive())
        {
            zone = blow;
            change(Move.STAGGER, Tuning.STAGGER_TIME + damage * Tuning.STAGGER_DAMAGE + daze);
        }
        body.push(-getFacing() * (Tuning.PUSH + damage * Tuning.PUSH_DAMAGE));
    }

    /**
     * Loses health, and falls without any left.
     *
     * @param blow The zone hit.
     * @param damage The damage.
     * @param strength The strength of the blow.
     */
    private void lose(Zone blow, double damage, double strength)
    {
        rest = 0.0;
        health = Math.max(0.0, health - damage);
        if (health <= 0.0)
        {
            zone = blow;
            deathStrength = strength;
            change(Move.FALL, Tuning.FALL_TIME);
        }
    }

    /**
     * Stops a blow with the guard, which breaks when it costs more than the endurance left; a guard that holds gives a
     * moment for a counterattack.
     *
     * @param damage The damage of the blow.
     * @param strength The strength of the blow.
     * @param breaker {@code true} if the blow breaks any guard.
     * @return {@code true} if the guard broke.
     */
    boolean block(double damage, double strength, boolean breaker)
    {
        final double cost = damage * loadout.getGuardCost(hasShield());
        final boolean broken = breaker || cost > endurance;
        endurance = Math.max(0.0, endurance - cost);
        body.push(-getFacing() * Tuning.BLOCK_PUSH * (Tuning.PUSH + damage * Tuning.PUSH_DAMAGE));
        held = Tuning.GUARD_STUN;
        technique.open(Tuning.COUNTER_WINDOW);
        if (broken)
        {
            held = 0.0;
            change(Move.EXHAUSTED, Tuning.EXHAUSTED_TIME);
        }
        lose(zone, damage * loadout.getGuardLeak(hasShield()), strength);
        return broken;
    }

    /**
     * Wears the shield.
     *
     * @param damage The damage the shield absorbs.
     * @return {@code true} if the shield splintered.
     */
    boolean wear(double damage)
    {
        shield = Math.max(0.0, shield - damage);
        return shield <= 0.0;
    }

    /**
     * Spends what a parry costs; the guard is free at once to become a counterattack.
     */
    void deflect()
    {
        tire(Tuning.PARRY_COST);
        technique.open(Tuning.PARRY_WINDOW);
    }

    /**
     * Loses endurance to a blow, or wins some back.
     *
     * @param amount The endurance lost, negative for a gain.
     */
    void tire(double amount)
    {
        rest = 0.0;
        endurance = Math.clamp(endurance - amount, 0.0, Tuning.ENDURANCE);
    }

    /**
     * Loses its balance: its strike was parried.
     */
    void unbalance()
    {
        change(Move.PARRIED, Tuning.PARRIED_TIME);
    }

    /**
     * Is thrown back by a clash of weapons.
     */
    void clash()
    {
        technique.spend();
        change(Move.STAGGER, Tuning.CLASH_TIME);
        body.push(-getFacing() * Tuning.CLASH_PUSH);
    }

    /**
     * Raises its weapon, the round won, once it is free and on the ground.
     */
    void celebrate()
    {
        if (move.isFree() && !body.isAirborne())
        {
            change(Move.VICTORY, Tuning.VICTORY_TIME);
        }
    }

    /**
     * Moves the soldier along the ground, away from its opponent.
     *
     * @param distance The distance, in meters, negative to the left.
     */
    void shift(double distance)
    {
        body.shift(distance);
    }

    /**
     * Tells whether the guard was raised just now.
     *
     * @return {@code true} while the guard parries.
     */
    boolean isParrying()
    {
        return move == Move.GUARD && parry > Tuning.EPSILON;
    }

    /**
     * Returns the time left to the move.
     *
     * @return The time, in seconds, {@code 0} for a move without an end.
     */
    double getRemaining()
    {
        return Math.max(0.0, duration - elapsed);
    }

    /**
     * Returns the damage of the attack in its zone, before any armor.
     *
     * @return The damage, that of a special attack or of a counterattack included.
     */
    double getDamage()
    {
        return loadout.getDamage(zone) * technique.getPower();
    }

    /**
     * Returns the side.
     *
     * @return The side.
     */
    public Side getSide()
    {
        return side;
    }

    /**
     * Returns what the soldier carries at the start of a round; its shield may be broken since ({@link #hasShield()}).
     *
     * @return The loadout.
     */
    public Loadout getLoadout()
    {
        return loadout;
    }

    /**
     * Returns the combinations and the counterattacks of the soldier.
     *
     * @return The technique, always the same instance.
     */
    public Technique getTechnique()
    {
        return technique;
    }

    /**
     * Returns the place along the ground.
     *
     * @return The place, in meters, {@code 0} in the middle of the arena, positive to the right.
     */
    public double getX()
    {
        return body.getX();
    }

    /**
     * Returns the place before the last step, to draw between two steps.
     *
     * @return The place, in meters.
     */
    public double getPreviousX()
    {
        return body.getPreviousX();
    }

    /**
     * Returns the height of the feet above the ground.
     *
     * @return The height, in meters, {@code 0} on the ground.
     */
    public double getHeight()
    {
        return body.getHeight();
    }

    /**
     * Returns the height of the feet before the last step, to draw between two steps.
     *
     * @return The height, in meters.
     */
    public double getPreviousHeight()
    {
        return body.getPreviousHeight();
    }

    /**
     * Returns the direction faced, toward the opponent: the soldiers never pass each other, so it never changes.
     *
     * @return {@code 1} to the right, {@code -1} to the left.
     */
    public int getFacing()
    {
        return side.getFacing();
    }

    /**
     * Returns the health left.
     *
     * @return The health, from {@code 0} to {@value Tuning#HEALTH}.
     */
    public double getHealth()
    {
        return health;
    }

    /**
     * Returns the endurance left.
     *
     * @return The endurance, from {@code 0} to {@value Tuning#ENDURANCE}.
     */
    public double getEndurance()
    {
        return endurance;
    }

    /**
     * Tells whether the soldier still has a shield.
     *
     * @return {@code true} until its shield splinters, {@code false} if it carries none.
     */
    public boolean hasShield()
    {
        return shield > 0.0;
    }

    /**
     * Returns what the shield can still absorb.
     *
     * @return The damage, from {@code 0} to {@value Tuning#SHIELD}, {@code 0} without a shield.
     */
    public double getShield()
    {
        return shield;
    }

    /**
     * Returns what the soldier does.
     *
     * @return The move.
     */
    public Move getMove()
    {
        return move;
    }

    /**
     * Returns the zone of the move: the one attacked ({@link Move#WINDUP}, {@link Move#STRIKE}, {@link Move#RECOVER},
     * {@link Move#PARRIED}), guarded ({@link Move#GUARD}, {@link Move#EXHAUSTED}) or hit ({@link Move#STAGGER},
     * {@link Move#FALL}).
     *
     * @return The zone; for another move, the one of the last such move.
     */
    public Zone getZone()
    {
        return zone;
    }

    /**
     * Returns how far the move is.
     *
     * @return The progress, from {@code 0} at its start to {@code 1} at its end; {@code 1} once a guard is in place, a
     *         body on the ground or a weapon raised for the victory; {@code 0} for a move without an end
     *         ({@link Move#STAND}, {@link Move#WALK}, {@link Move#JUMP}).
     */
    public double getProgress()
    {
        return duration > 0.0 ? Math.min(1.0, elapsed / duration) : 0.0;
    }

    /**
     * Returns the time spent in the move, for a view that breathes.
     *
     * @return The time, in seconds.
     */
    public double getMoveTime()
    {
        return elapsed;
    }

    /**
     * Returns the part of a stride of two steps done, which follows the ground covered: it goes up when the soldier
     * walks forward and down when it walks backward, and a foot meets the ground at {@code 0} and at {@code 0.5}.
     *
     * @return The part, in {@code [0, 1)}.
     */
    public double getStride()
    {
        return body.getStride();
    }

    /**
     * Tells whether the soldier lives.
     *
     * @return {@code false} from the blow that killed it to the end of the round.
     */
    public boolean isAlive()
    {
        return health > 0.0;
    }

    /**
     * Returns the strength of the blow that killed the soldier; its zone is {@link #getZone()}.
     *
     * @return The strength, in {@code [0, 1]}, {@code 0} while it lives.
     */
    public double getDeathStrength()
    {
        return deathStrength;
    }
}
