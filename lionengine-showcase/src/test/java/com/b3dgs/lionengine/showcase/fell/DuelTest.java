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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Test {@link Duel}: the flow of the rounds and of the match, with its events, and its determinism.
 */
final class DuelTest
{
    /** Precision of a number. */
    private static final double PRECISION = 1.0e-6;
    /** Distance of an exchange. */
    private static final double NEAR = 1.2;
    /** Greataxe, no armor. */
    private static final Loadout GREATAXE = Loadout.of(Weapon.GREATAXE, false, ArmorGrade.NONE);
    /** Greataxe in full plate, the heaviest loadout. */
    private static final Loadout HEAVY = Loadout.of(Weapon.GREATAXE, false, ArmorGrade.PLATE);

    /**
     * Has a soldier kill the other one.
     *
     * @param fight The fight.
     * @param side The side of the winner.
     */
    private static void kill(Fights fight, Side side)
    {
        fight.until(duel -> duel.getPhase() == Phase.FIGHT);
        while (fight.getDuel().getPhase() == Phase.FIGHT)
        {
            fight.face(NEAR);
            fight.attack(side, Zone.HIGH);
            fight.steps(90);
        }
    }

    /**
     * Mixes a value into a trace.
     *
     * @param trace The trace.
     * @param value The value.
     * @return The trace with the value.
     */
    private static long mix(long trace, double value)
    {
        return trace * 31L + Double.doubleToLongBits(value);
    }

    /**
     * Plays a match between two computer players and traces every step.
     *
     * @param seed The seed.
     * @return The trace of the state and of the events.
     */
    private static long trace(long seed)
    {
        final Duel duel = new Duel();
        final Cpu left = new Cpu(Side.LEFT);
        final Cpu right = new Cpu(Side.RIGHT);
        final Intent one = new Intent();
        final Intent two = new Intent();
        left.start(Difficulty.HARD, seed);
        right.start(Difficulty.NORMAL, seed);
        duel.start(new MatchSettings(Loadout.DEFAULT, GREATAXE, Difficulty.HARD, Difficulty.NORMAL, 2, seed));
        long trace = 0L;
        while (duel.getPhase() != Phase.MATCH_END)
        {
            left.update(duel, one, Fights.STEP);
            right.update(duel, two, Fights.STEP);
            duel.update(one, two, Fights.STEP);
            for (final Side side : Side.values())
            {
                final Soldier soldier = duel.getSoldier(side);
                trace = mix(mix(trace, soldier.getX()), soldier.getHeight());
                trace = mix(mix(trace, soldier.getHealth()), soldier.getEndurance());
                trace = mix(mix(trace, soldier.getProgress()), soldier.getMove().ordinal());
            }
            for (int i = 0; i < duel.getEventCount(); i++)
            {
                trace = mix(trace, duel.getEvent(i).getKind().ordinal());
            }
            for (int i = 0; i < duel.getFeatCount(); i++)
            {
                trace = mix(trace, duel.getFeat(i).getKind().ordinal());
            }
        }
        return trace;
    }

    /**
     * Test the introduction: the soldiers walk in from their sides, the inputs are not read, then the fight starts.
     */
    @Test
    void testIntro()
    {
        final Duel duel = new Duel();
        final Intent left = new Intent();
        final Intent right = new Intent();
        duel.start(new MatchSettings(HEAVY, Loadout.DEFAULT, null, null, 2, 0L));

        assertEquals(Phase.INTRO, duel.getPhase());
        assertEquals(1, duel.getRound());
        assertEquals(0, duel.getEventCount());
        assertEquals(-Tuning.ENTER, duel.getSoldier(Side.LEFT).getX(), 0.0);
        assertEquals(Tuning.ENTER, duel.getSoldier(Side.RIGHT).getX(), 0.0);

        left.setAttack(true);
        right.setJump(true);
        duel.update(left, right, Fights.STEP);

        assertEquals(1, duel.getEventCount());
        assertEquals(EventKind.ROUND_START, duel.getEvent(0).getKind());
        assertNull(duel.getEvent(0).getSide());
        assertThrows(IndexOutOfBoundsException.class, () -> duel.getEvent(1));
        assertEquals(Move.WALK, duel.getSoldier(Side.LEFT).getMove());

        final int steps = (int) Math.round(Tuning.INTRO_TIME / Fights.STEP);
        for (int i = 1; i < steps - 1; i++)
        {
            duel.update(left, right, Fights.STEP);
        }

        assertEquals(Phase.INTRO, duel.getPhase());
        assertEquals(Tuning.INTRO_TIME - Fights.STEP, duel.getPhaseTime(), PRECISION);

        left.clear();
        right.clear();
        duel.update(left, right, Fights.STEP);

        assertEquals(Phase.FIGHT, duel.getPhase());
        assertEquals(EventKind.FIGHT_START, duel.getEvent(duel.getEventCount() - 1).getKind());
        assertEquals(0.0, duel.getPhaseTime(), 0.0);
        for (final Side side : Side.values())
        {
            final Soldier soldier = duel.getSoldier(side);

            assertEquals(-side.getFacing() * Tuning.START, soldier.getX(), 0.01);
            assertEquals(Move.STAND, soldier.getMove());
        }
        duel.update(left, right, Fights.STEP);

        assertEquals(Move.STAND, duel.getSoldier(Side.LEFT).getMove());
        assertEquals(Move.STAND, duel.getSoldier(Side.RIGHT).getMove());
        assertEquals(0, duel.getEventCount());
    }

    /**
     * Test a match won in two rounds: the winner celebrates, fresh soldiers step in, and the match ends with its last
     * blow.
     */
    @Test
    void testMatch()
    {
        final Fights fight = new Fights(GREATAXE, Loadout.DEFAULT, 2);
        final Duel duel = fight.getDuel();
        kill(fight, Side.LEFT);

        assertEquals(Phase.ROUND_END, duel.getPhase());
        assertEquals(Side.LEFT, duel.getRoundWinner());
        assertNull(duel.getMatchWinner());
        assertEquals(1, duel.getWins(Side.LEFT));
        assertEquals(0, duel.getWins(Side.RIGHT));
        assertEquals(1, fight.count(EventKind.ROUND_WON, Side.LEFT));

        fight.until(d -> fight.getLeft().getProgress() >= 1.0 && fight.getLeft().getMove() == Move.VICTORY);

        assertEquals(Move.FALL, fight.getRight().getMove());

        fight.forget();
        fight.until(d -> d.getPhase() == Phase.INTRO);

        assertEquals(2, duel.getRound());
        assertNull(duel.getRoundWinner());
        assertTrue(fight.getRight().isAlive());
        assertEquals(Tuning.HEALTH, fight.getRight().getHealth(), 0.0);
        assertEquals(Tuning.SHIELD, fight.getRight().getShield(), 0.0);
        assertEquals(Tuning.ROUND_TIME, duel.getTimeLeft(), 0.0);

        fight.step();

        assertEquals(1, fight.count(EventKind.ROUND_START));

        kill(fight, Side.LEFT);

        assertEquals(Phase.MATCH_END, duel.getPhase());
        assertEquals(Side.LEFT, duel.getMatchWinner());
        assertEquals(1, fight.count(EventKind.MATCH_WON, Side.LEFT));

        fight.steps(1200);

        assertEquals(Phase.MATCH_END, duel.getPhase());
        assertEquals(1, fight.count(EventKind.FALL));
        assertEquals(1, fight.count(EventKind.MATCH_WON));
        assertEquals(2, duel.getRound());
    }

    /**
     * Test that both sides can win a round, and that three wins may be asked for.
     */
    @Test
    void testThreeRounds()
    {
        final Fights fight = new Fights(GREATAXE, GREATAXE, Tuning.MAX_ROUNDS);
        for (final Side side : new Side[] {Side.LEFT, Side.RIGHT, Side.RIGHT, Side.LEFT, Side.RIGHT})
        {
            assertNull(fight.getDuel().getMatchWinner());
            kill(fight, side);
        }

        assertEquals(Side.RIGHT, fight.getDuel().getMatchWinner());
        assertEquals(2, fight.getDuel().getWins(Side.LEFT));
        assertEquals(3, fight.getDuel().getWins(Side.RIGHT));
        assertEquals(5, fight.getDuel().getRound());
    }

    /**
     * Test that the clock gives the round to the healthier soldier, after its last seconds were told one by one.
     */
    @Test
    void testTimeUp()
    {
        final Fights fight = new Fights(GREATAXE, GREATAXE);
        fight.face(NEAR);
        fight.attack(Side.RIGHT, Zone.LOW);
        fight.until(EventKind.HIT_FLESH);

        assertEquals(1.0, fight.until(EventKind.TIME_WARNING).getStrength() * Tuning.WARNING_SECONDS, PRECISION);
        assertEquals(Tuning.WARNING_SECONDS, fight.getDuel().getTimeLeft(), PRECISION);

        fight.until(EventKind.TIME_UP);

        assertEquals(Tuning.WARNING_SECONDS, fight.count(EventKind.TIME_WARNING));
        assertEquals(0.0, fight.getDuel().getTimeLeft(), 0.0);
        assertEquals(Side.RIGHT, fight.getDuel().getMatchWinner());
        assertTrue(fight.getLeft().isAlive());
        assertEquals(0, fight.count(EventKind.DEATH));
    }

    /**
     * Test that a round without a better soldier at its end is played again.
     */
    @Test
    void testDrawOnTime()
    {
        final Fights fight = new Fights(GREATAXE, GREATAXE);
        final DuelEvent event = fight.until(EventKind.ROUND_DRAWN);

        assertNull(event.getSide());
        assertEquals(Phase.ROUND_END, fight.getDuel().getPhase());
        assertNull(fight.getDuel().getRoundWinner());

        fight.until(duel -> duel.getPhase() == Phase.FIGHT);

        assertEquals(1, fight.getDuel().getRound());
        assertEquals(0, fight.getDuel().getWins(Side.LEFT) + fight.getDuel().getWins(Side.RIGHT));

        kill(fight, Side.RIGHT);

        assertEquals(Side.RIGHT, fight.getDuel().getMatchWinner());
    }

    /**
     * Test that two soldiers who kill each other in the same step draw the round.
     */
    @Test
    void testDrawOnDeaths()
    {
        final Fights fight = new Fights(GREATAXE, GREATAXE);
        while (fight.getDuel().getPhase() == Phase.FIGHT)
        {
            fight.face(NEAR);
            fight.strikeTogether(Side.LEFT, Zone.MID, Zone.LOW);
            fight.steps(150);
            if (fight.getDuel().getPhase() == Phase.FIGHT)
            {
                fight.face(NEAR);
                fight.strikeTogether(Side.RIGHT, Zone.MID, Zone.LOW);
                fight.steps(150);
            }
        }

        assertEquals(1, fight.count(EventKind.DEATH, Side.LEFT));
        assertEquals(1, fight.count(EventKind.DEATH, Side.RIGHT));
        assertEquals(1, fight.count(EventKind.ROUND_DRAWN));
        assertEquals(0, fight.count(EventKind.ROUND_WON));
    }

    /**
     * Test that a duel is over until it is started, and that it starts again from nothing.
     */
    @Test
    void testRestart()
    {
        final Duel idle = new Duel();
        idle.update(new Intent(), new Intent(), Fights.STEP);

        assertEquals(Phase.MATCH_END, idle.getPhase());
        assertNull(idle.getMatchWinner());

        final Fights fight = new Fights(GREATAXE, GREATAXE);
        kill(fight, Side.LEFT);
        final MatchSettings settings = new MatchSettings(HEAVY, GREATAXE, null, null, 1, 0L);
        fight.getDuel().start(settings);

        assertSame(settings, fight.getDuel().getSettings());
        assertNull(fight.getDuel().getMatchWinner());
        assertEquals(1, fight.getDuel().getRound());
        assertEquals(HEAVY, fight.getLeft().getLoadout());
        assertTrue(fight.getRight().isAlive());
    }

    /**
     * Test that the same seed gives the same match, and another seed another one.
     */
    @Test
    void testDeterminism()
    {
        final long trace = trace(7L);

        assertEquals(trace, trace(7L));
        assertNotEquals(trace, trace(8L));
    }

    /**
     * Test that a slow motion only slows the duel down: the blow lands at the same time of the duel.
     */
    @Test
    void testSlowMotion()
    {
        final Fights fight = new Fights(GREATAXE, GREATAXE);
        fight.face(NEAR);
        final Intent attack = new Intent();
        attack.setAttack(true);
        final Intent none = new Intent();
        final Duel duel = fight.getDuel();
        final double slow = Fights.STEP / 4.0;
        duel.update(attack, none, slow);
        int steps = 0;
        while (fight.getRight().getHealth() >= Tuning.HEALTH)
        {
            duel.update(none, none, slow);
            steps++;
        }

        assertEquals(GREATAXE.getWindup(Zone.MID), steps * slow, slow + PRECISION);
    }
}
