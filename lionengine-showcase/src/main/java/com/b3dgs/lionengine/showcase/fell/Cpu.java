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
 * A computer player: fills the {@link Intent} of its side as a player would, from what a player sees.
 *
 * <p>
 * It keeps at the edge of its reach, attacks when it feels like it, and avoids the zone the opponent guards when it
 * reads it. When it sees an attack come, after a reaction time, it guards the zone it reads, sometimes for a parry,
 * hops over a down attack, or guesses wrong. It strikes back at an opponent parried, exhausted or slow to recover, and
 * backs off to get its breath back. It goes on with a {@link Combo} it started, expects the end of the one of its
 * opponent, and answers a blow it stopped with a counterattack, more or less often. How well it does all this is its
 * {@link Difficulty}. The same seed and the same duel give the same player.
 * </p>
 *
 * @since 11.0.0
 */
public final class Cpu
{
    /** What it answers an attack with. */
    private enum Answer
    {
        /** Nothing: it did not see it, or it is out of reach. */
        NONE,
        /** A guard. */
        GUARD,
        /** A guard raised at the last moment. */
        PARRY,
        /** A hop. */
        HOP
    }

    /** Zones. */
    private static final Zone[] ZONES = Zone.values();
    /** Combinations. */
    private static final Combo[] COMBOS = Combo.values();
    /** Difference between the seeds of the two sides of the same match. */
    private static final long SIDE_SEED = 0x5EED_FE11L;
    /** Shortest time between two decisions, in seconds. */
    private static final double DECISION_MIN = 0.08;
    /** Longest time between two decisions, in seconds. */
    private static final double DECISION_MAX = 0.24;
    /** Smallest part of the reaction time. */
    private static final double REACTION_MIN = 0.8;
    /** Largest part of the reaction time. */
    private static final double REACTION_MAX = 1.3;
    /** Distance beyond the reach of the opponent it answers an attack from: both may walk in during the windup. */
    private static final double ALERT = 0.9;
    /** Distance beyond the reach of the opponent it rests at. */
    private static final double SAFE = 0.7;
    /** Distance beyond its own reach it starts an attack from while it walks forward. */
    private static final double LUNGE = 0.15;
    /** Distance under its reach it stops walking at. */
    private static final double CLOSE = 0.1;
    /** Chance to hop over a down attack it reads. */
    private static final double HOP = 0.35;
    /** Chance to guard a zone at random when it does not read the attack. */
    private static final double GUESS = 0.5;
    /** Time before an attack lands a hop starts at, in seconds. */
    private static final double HOP_LEAD = 0.15;
    /** Time before an attack lands a guard starts at to parry, a part of the parry of the guard. */
    private static final double PARRY_LEAD = 0.07;
    /** Endurance it rests up to, above its reserve. */
    private static final double REST = 35.0;
    /** Chance to read an attack, and to parry it, added each time the opponent repeats its last zone. */
    private static final double HABIT = 0.15;
    /** Largest number of repeats that count. */
    private static final int HABIT_MAX = 3;
    /** Chance to attack added against an opponent too tired to answer. */
    private static final double BOLD = 0.3;
    /** Chance to hold a guard, among the decisions within reach that are no attack. */
    private static final double WATCHFUL = 0.5;
    /** Longest time it holds such a guard, in seconds. */
    private static final double WATCH_MAX = 0.6;
    /** Chance to step back, among the same decisions. */
    private static final double STEP_BACK = 0.25;

    /** Chance to read a special attack, and to parry it, added by the whole craft: its zone is expected. */
    private static final double EXPECT = 0.15;
    /** Chance to attack added by the whole craft when a combination is one blow from its end. */
    private static final double EAGER = 0.3;

    /** Side. */
    private final Side side;
    /** Source of its choices. */
    private final RandomSource random = new RandomSource(0L);
    /** How well it fights. */
    private Difficulty difficulty = Difficulty.NORMAL;
    /** Time before the next decision. */
    private double decision;
    /** Walk decided: {@code 1} forward, {@code -1} backward. */
    private int walk;
    /** {@code true} if it decided to hold a guard. */
    private boolean watching;
    /** Zone aimed at. */
    private Zone aim;
    /** {@code true} while it backs off to rest. */
    private boolean resting;
    /** Attacks of the opponent already seen. */
    private int seen;
    /** Zone of the last attack of the opponent, {@code null} before the first one of the round. */
    private Zone last;
    /** Times the opponent repeated that zone in a row. */
    private int repeats;
    /** Answer to the attack that comes. */
    private Answer answer = Answer.NONE;
    /** Zone guarded by the answer. */
    private Zone cover = Zone.MID;
    /** Time before it reacts. */
    private double reaction;
    /** {@code true} if it saw the opponent open to an attack. */
    private boolean opening;
    /** {@code true} if it punishes this opening. */
    private boolean punishing;
    /** {@code true} if it saw the moment for a counterattack. */
    private boolean riposte;
    /** {@code true} if it takes that moment. */
    private boolean countering;

    /**
     * Creates a computer player; {@link #start(Difficulty, long)} readies it for a match.
     *
     * @param side The side it plays.
     */
    public Cpu(Side side)
    {
        this.side = side;
    }

    /**
     * Readies the player for a match.
     *
     * @param level How well it fights.
     * @param seed The seed of its choices, the one of the match: the two sides of a match choose differently.
     */
    public void start(Difficulty level, long seed)
    {
        difficulty = level;
        random.reseed(seed + side.ordinal() * SIDE_SEED);
        forget();
    }

    /**
     * Forgets the round before.
     */
    private void forget()
    {
        decision = 0.0;
        walk = 0;
        watching = false;
        aim = Zone.MID;
        resting = false;
        seen = 0;
        last = null;
        repeats = 0;
        answer = Answer.NONE;
        reaction = 0.0;
        opening = false;
        punishing = false;
        riposte = false;
        countering = false;
    }

    /**
     * Chooses what its soldier does in the next step.
     *
     * @param duel The duel, before the step.
     * @param intent The intent of its side, filled.
     * @param stepSeconds The step, in seconds.
     */
    public void update(Duel duel, Intent intent, double stepSeconds)
    {
        intent.clear();
        if (duel.getPhase() == Phase.FIGHT)
        {
            final Soldier me = duel.getSoldier(side);
            final Soldier foe = duel.getSoldier(side.getOther());
            final double gap = Math.abs(foe.getX() - me.getX());
            decision -= stepSeconds;
            reaction -= stepSeconds;
            watch(me, foe, gap);
            if (answer != Answer.NONE && reaction <= 0.0)
            {
                defend(me, foe, intent);
            }
            else if (punishing || countering)
            {
                punish(me, foe, gap, intent);
            }
            else
            {
                roam(me, foe, gap, intent);
            }
        }
        else
        {
            forget();
        }
    }

    /**
     * Watches the opponent: an attack that starts or ends, and an opening.
     *
     * @param me Its soldier.
     * @param foe The opponent.
     * @param gap The distance between them.
     */
    private void watch(Soldier me, Soldier foe, double gap)
    {
        if (foe.getTechnique().getAttacks() != seen)
        {
            seen = foe.getTechnique().getAttacks();
            repeats = foe.getZone() == last ? Math.min(HABIT_MAX, repeats + 1) : 0;
            last = foe.getZone();
            reaction = difficulty.getReaction() * random.nextDouble(REACTION_MIN, REACTION_MAX);
            answer = gap > foe.getLoadout().getReach() + ALERT ? Answer.NONE : choose(foe);
        }
        if (foe.getMove() != Move.WINDUP && foe.getMove() != Move.STRIKE)
        {
            answer = Answer.NONE;
        }
        spot(me, foe);
    }

    /**
     * Spots an opponent open to an attack, and the moment for a counterattack, and decides once to take each or not.
     *
     * @param me Its soldier.
     * @param foe The opponent.
     */
    private void spot(Soldier me, Soldier foe)
    {
        final Move move = foe.getMove();
        final boolean slow = move == Move.RECOVER && foe.getRemaining() > me.getLoadout().getWindup(Zone.LOW);
        final boolean open = move.isOpen() || slow;
        if (open && !opening)
        {
            punishing = random.nextDouble() < difficulty.getPunishing();
        }
        opening = open;
        punishing = punishing && open;
        final boolean ready = me.getTechnique().isCounterReady();
        if (ready && !riposte)
        {
            countering = random.nextDouble() < difficulty.getCraft();
        }
        riposte = ready;
        countering = countering && ready;
    }

    /**
     * Chooses the answer to an attack that starts, and the zone of a guard. An opponent that repeats itself, or that
     * ends a combination, is easier to read and to parry.
     *
     * @param foe The opponent.
     * @return The answer.
     */
    private Answer choose(Soldier foe)
    {
        final Answer choice;
        final Zone zone = foe.getZone();
        final double expected = foe.getTechnique().getSpecial() == null ? 0.0 : difficulty.getCraft() * EXPECT;
        final double habit = repeats * HABIT + expected;
        if (random.nextDouble() < difficulty.getReading() + habit)
        {
            cover = zone;
            if (zone == Zone.LOW && random.nextDouble() < HOP)
            {
                choice = Answer.HOP;
            }
            else
            {
                choice = random.nextDouble() < difficulty.getParrying() + habit ? Answer.PARRY : Answer.GUARD;
            }
        }
        else
        {
            cover = draw();
            choice = random.nextDouble() < GUESS ? Answer.GUARD : Answer.NONE;
        }
        return choice;
    }

    /**
     * Draws a zone.
     *
     * @return The zone.
     */
    private Zone draw()
    {
        return ZONES[random.nextInt(ZONES.length)];
    }

    /**
     * Answers the attack that comes.
     *
     * @param me Its soldier.
     * @param foe The opponent.
     * @param intent The intent, filled.
     */
    private void defend(Soldier me, Soldier foe, Intent intent)
    {
        final double time = foe.getMove() == Move.WINDUP ? foe.getRemaining() : 0.0;
        intent.setAim(cover);
        switch (answer)
        {
            case HOP -> intent.setJump(time <= HOP_LEAD && me.getHeight() <= 0.0);
            case PARRY -> intent.setBlock(time <= PARRY_LEAD);
            default -> intent.setBlock(true);
        }
    }

    /**
     * Strikes back at an opponent open to an attack, with the strongest attack that lands in time.
     *
     * @param me Its soldier.
     * @param foe The opponent.
     * @param gap The distance between them.
     * @param intent The intent, filled.
     */
    private void punish(Soldier me, Soldier foe, double gap, Intent intent)
    {
        final Loadout loadout = me.getLoadout();
        final double tempo = me.getTechnique().isCounterReady() ? Tuning.COUNTER_TEMPO : 1.0;
        intent.setWalk(side.getFacing());
        if (gap <= loadout.getReach() + LUNGE && me.getMove().isFree())
        {
            final double time = foe.getRemaining();
            Zone zone = Zone.LOW;
            if (time > loadout.getWindup(Zone.HIGH) * tempo)
            {
                zone = Zone.HIGH;
            }
            else if (time > loadout.getWindup(Zone.MID) * tempo)
            {
                zone = Zone.MID;
            }
            intent.setAim(zone);
            intent.setAttack(me.getEndurance() >= loadout.getAttackCost(zone));
        }
    }

    /**
     * Fights at its own pace: decides from time to time, and does what it decided in between.
     *
     * @param me Its soldier.
     * @param foe The opponent.
     * @param gap The distance between them.
     * @param intent The intent, filled.
     */
    private void roam(Soldier me, Soldier foe, double gap, Intent intent)
    {
        if (decision <= 0.0)
        {
            decision = random.nextDouble(DECISION_MIN, DECISION_MAX);
            rest(me);
            final double reach = me.getLoadout().getReach();
            walk = 0;
            watching = false;
            if (resting)
            {
                backOff(foe, gap);
            }
            else if (gap > reach + LUNGE)
            {
                walk = 1;
            }
            else
            {
                engage(me, foe, gap, intent);
            }
        }
        intent.setWalk((double) walk * side.getFacing());
        intent.setBlock(watching);
        if (!intent.isAttack())
        {
            intent.setAim(aim);
        }
    }

    /**
     * Tells itself to rest when its endurance is low, until it has some back.
     *
     * @param me Its soldier.
     */
    private void rest(Soldier me)
    {
        final double low = difficulty.getReserve();
        if (me.getEndurance() < low)
        {
            resting = true;
        }
        else if (me.getEndurance() > low + REST)
        {
            resting = false;
        }
    }

    /**
     * Backs off to rest, out of the reach of the opponent.
     *
     * @param foe The opponent.
     * @param gap The distance between them.
     */
    private void backOff(Soldier foe, double gap)
    {
        if (gap < foe.getLoadout().getReach() + SAFE)
        {
            walk = -1;
        }
    }

    /**
     * Decides within reach: an attack, a guard, a step back or a wait.
     *
     * @param me Its soldier.
     * @param foe The opponent.
     * @param gap The distance between them.
     * @param intent The intent, whose attack is filled.
     */
    private void engage(Soldier me, Soldier foe, double gap, Intent intent)
    {
        final boolean tired = foe.getEndurance() < foe.getLoadout().getAttackCost(Zone.LOW);
        final double eager = me.getTechnique().getReady() == null ? 0.0 : difficulty.getCraft() * EAGER;
        final double chance = random.nextDouble();
        final Combo threat = foe.getTechnique().getReady();
        if (threat != null && random.nextDouble() < difficulty.getCraft())
        {
            await(threat);
        }
        else if (chance < difficulty.getAggression() + eager + (tired ? BOLD : 0.0))
        {
            aim = random.nextDouble() < difficulty.getCraft() ? plan(me.getTechnique(), foe) : target(foe);
            walk = gap > me.getLoadout().getReach() - CLOSE ? 1 : 0;
            intent.setAim(aim);
            intent.setAttack(me.getEndurance() >= me.getLoadout().getAttackCost(aim));
        }
        else
        {
            final double other = random.nextDouble();
            if (other < WATCHFUL)
            {
                watching = true;
                aim = draw();
                decision = random.nextDouble(DECISION_MAX, WATCH_MAX);
            }
            else if (other < WATCHFUL + STEP_BACK)
            {
                walk = -1;
            }
        }
    }

    /**
     * Awaits the special attack of an opponent one blow from it: behind a guard of its zone, or a step back from the
     * one that breaks the guards.
     *
     * @param threat The combination.
     */
    private void await(Combo threat)
    {
        watching = !threat.isBreaker();
        walk = watching ? 0 : -1;
        aim = threat.getZone(Combo.LENGTH - 1);
    }

    /**
     * Chooses the zone of an attack that goes on with a combination.
     *
     * @param technique What it landed.
     * @param foe The opponent.
     * @return The next zone of a combination already started, any zone without one.
     */
    private Zone plan(Technique technique, Soldier foe)
    {
        final Combo ready = technique.getReady();
        Zone zone = null;
        if (ready != null)
        {
            zone = ready.getZone(Combo.LENGTH - 1);
        }
        else if (technique.getLanded() > 0)
        {
            final int from = random.nextInt(COMBOS.length);
            for (int i = 0; i < COMBOS.length; i++)
            {
                final Combo combo = COMBOS[(from + i) % COMBOS.length];
                zone = technique.getProgress(combo) == 1 ? combo.getZone(1) : zone;
            }
        }
        return zone == null ? target(foe) : zone;
    }

    /**
     * Chooses the zone of an attack: any, but not the one it reads the opponent guards.
     *
     * @param foe The opponent.
     * @return The zone.
     */
    private Zone target(Soldier foe)
    {
        Zone zone = draw();
        if (foe.getMove() == Move.GUARD && zone == foe.getZone() && random.nextDouble() < difficulty.getReading())
        {
            zone = ZONES[(zone.ordinal() + random.nextInt(1, 2)) % ZONES.length];
        }
        return zone;
    }
}
