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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.RandomSource;

/**
 * Test {@link Cpu}, and through it the balance of the rules: tournaments between computer players with fixed seeds, and
 * the computer against a player with one idea only.
 */
final class CpuTest
{
    /** Matches of a tournament. */
    private static final int MATCHES = 400;
    /** Seeds are that far from each other. */
    private static final long SEED = 7919L;
    /** Largest share of the matches a weapon wins against another. */
    private static final double BALANCED = 0.65;
    /** Shortest and longest average round, in seconds. */
    private static final double[] ROUND = {10.0, 45.0};
    /** Zones. */
    private static final Zone[] ZONES = Zone.values();

    /** Seconds of fight of the last tournament. */
    private double seconds;
    /** Rounds of the last tournament. */
    private int rounds;

    /**
     * A player with one idea.
     */
    @FunctionalInterface
    private interface Idea
    {
        /**
         * Fills the intent of the left soldier.
         *
         * @param intent The intent, cleared.
         * @param random A source of zones.
         */
        void fill(Intent intent, RandomSource random);
    }

    /**
     * Returns a loadout as it is best used: with a shield when a hand is left for it.
     *
     * @param weapon The weapon.
     * @param armor The armor.
     * @return The loadout.
     */
    private static Loadout complete(Weapon weapon, ArmorGrade armor)
    {
        return Loadout.of(weapon, !weapon.isTwoHanded(), armor);
    }

    /**
     * Plays a tournament, the sides swapped at each match.
     *
     * @param one The first loadout.
     * @param two The second loadout.
     * @param first The difficulty of the first computer player.
     * @param second The difficulty of the second one.
     * @return The share of the matches won by the first one.
     */
    private double fight(Loadout one, Loadout two, Difficulty first, Difficulty second)
    {
        final Duel duel = new Duel();
        int wins = 0;
        seconds = 0.0;
        rounds = 0;
        for (int i = 0; i < MATCHES; i++)
        {
            final long seed = i * SEED;
            final boolean swap = i % 2 == 1;
            seconds += Fights.play(duel,
                                   swap ? new MatchSettings(two, one, second, first, 2, seed)
                                        : new MatchSettings(one, two, first, second, 2, seed));
            wins += duel.getMatchWinner() == (swap ? Side.RIGHT : Side.LEFT) ? 1 : 0;
            rounds += duel.getRound();
        }
        return wins / (double) MATCHES;
    }

    /**
     * Plays a player with one idea against the normal computer player.
     *
     * @param loadout The loadout of both.
     * @param idea The idea.
     * @return The share of the matches won by the player.
     */
    private static double play(Loadout loadout, Idea idea)
    {
        final Duel duel = new Duel();
        final Cpu cpu = new Cpu(Side.RIGHT);
        final Intent left = new Intent();
        final Intent right = new Intent();
        final RandomSource random = new RandomSource(SEED);
        int wins = 0;
        for (int i = 0; i < MATCHES; i++)
        {
            cpu.start(Difficulty.NORMAL, i);
            duel.start(new MatchSettings(loadout, loadout, null, Difficulty.NORMAL, 2, i));
            while (duel.getPhase() != Phase.MATCH_END)
            {
                left.clear();
                idea.fill(left, random);
                cpu.update(duel, right, Fights.STEP);
                duel.update(left, right, Fights.STEP);
            }
            wins += duel.getMatchWinner() == Side.LEFT ? 1 : 0;
        }
        return wins / (double) MATCHES;
    }

    /**
     * Test that a round between equal soldiers is neither a flash nor a siege, whatever they carry.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource
    void testRoundTime(Weapon weapon)
    {
        for (final ArmorGrade armor : ArmorGrade.values())
        {
            final Loadout loadout = complete(weapon, armor);
            fight(loadout, loadout, Difficulty.NORMAL, Difficulty.NORMAL);
            final double time = seconds / rounds;
            final boolean light = weapon == Weapon.GREATAXE && armor == ArmorGrade.NONE;

            assertTrue(time > (light ? ROUND[0] / 2.0 : ROUND[0]) && time < ROUND[1], loadout + " " + time);
        }
    }

    /**
     * Test that no weapon beats another most of the time at equal armor.
     *
     * @param armor The armor.
     */
    @ParameterizedTest
    @EnumSource
    void testWeapons(ArmorGrade armor)
    {
        final Weapon[] weapons = Weapon.values();
        for (int i = 0; i < weapons.length; i++)
        {
            for (int j = i + 1; j < weapons.length; j++)
            {
                final double share = fight(complete(weapons[i], armor),
                                           complete(weapons[j], armor),
                                           Difficulty.NORMAL,
                                           Difficulty.NORMAL);

                assertTrue(share <= BALANCED && share >= 1.0 - BALANCED, weapons[i] + " " + weapons[j] + " " + share);
            }
        }
    }

    /**
     * Test that full plate helps, and is no sure win against no armor at all.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource
    void testPlate(Weapon weapon)
    {
        final double share = fight(complete(weapon, ArmorGrade.PLATE),
                                   complete(weapon, ArmorGrade.NONE),
                                   Difficulty.NORMAL,
                                   Difficulty.NORMAL);

        assertTrue(share > 0.5 && share < 0.9, "share " + share);
    }

    /**
     * Test that a better computer player wins most of the time.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource
    void testDifficulty(Weapon weapon)
    {
        final Loadout loadout = complete(weapon, ArmorGrade.LEATHER);

        assertTrue(fight(loadout, loadout, Difficulty.HARD, Difficulty.EASY) > 0.9);
        assertTrue(fight(loadout, loadout, Difficulty.HARD, Difficulty.NORMAL) > 0.6);
        assertTrue(fight(loadout, loadout, Difficulty.NORMAL, Difficulty.EASY) > 0.6);
    }

    /**
     * Test that a soldier who only holds a guard loses.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource
    void testOnlyGuard(Weapon weapon)
    {
        final double share = play(complete(weapon, ArmorGrade.LEATHER), (intent, random) -> intent.setBlock(true));

        assertTrue(share < 0.05, "share " + share);
    }

    /**
     * Test that a soldier who only attacks, in any zone or always in the same one, runs out of endurance and loses most
     * of the time.
     *
     * @param weapon The weapon.
     */
    @ParameterizedTest
    @EnumSource
    void testOnlyAttack(Weapon weapon)
    {
        final Loadout loadout = complete(weapon, ArmorGrade.LEATHER);
        final double varied = play(loadout, (intent, random) ->
        {
            intent.setWalk(1.0);
            intent.setAttack(true);
            intent.setAim(ZONES[random.nextInt(ZONES.length)]);
        });

        assertTrue(varied < 0.35, "varied " + varied);
        for (final Zone zone : ZONES)
        {
            final double same = play(loadout, (intent, random) ->
            {
                intent.setWalk(1.0);
                intent.setAttack(true);
                intent.setAim(zone);
            });

            assertTrue(same < 0.5, zone + " " + same);
        }
    }

    /**
     * Counts the feats of a kind in a tournament between two equal computer players.
     *
     * @param level Their difficulty.
     * @param kind The kind.
     * @return The feats, for each round.
     */
    private static double countFeats(Difficulty level, FeatKind kind)
    {
        final Loadout loadout = complete(Weapon.AXE, ArmorGrade.LEATHER);
        final Duel duel = new Duel();
        final Cpu left = new Cpu(Side.LEFT);
        final Cpu right = new Cpu(Side.RIGHT);
        final Intent one = new Intent();
        final Intent two = new Intent();
        int feats = 0;
        int played = 0;
        for (int i = 0; i < MATCHES / 4; i++)
        {
            left.start(level, i);
            right.start(level, i);
            duel.start(new MatchSettings(loadout, loadout, level, level, 2, i));
            while (duel.getPhase() != Phase.MATCH_END)
            {
                left.update(duel, one, Fights.STEP);
                right.update(duel, two, Fights.STEP);
                duel.update(one, two, Fights.STEP);
                assertTrue(duel.getFeatCount() <= EventList.MAX_FEATS);
                for (int j = 0; j < duel.getFeatCount(); j++)
                {
                    feats += duel.getFeat(j).getKind() == kind ? 1 : 0;
                }
            }
            played += duel.getRound();
        }
        return (double) feats / played;
    }

    /**
     * Test that a better computer player uses the special attacks and the counterattacks more often.
     *
     * @param kind The kind of feat.
     */
    @ParameterizedTest
    @EnumSource(names = {"SPECIAL_START", "SPECIAL_LANDED", "COUNTER_START", "COUNTER_LANDED"})
    void testFeats(FeatKind kind)
    {
        final double easy = countFeats(Difficulty.EASY, kind);

        assertTrue(easy > 0.0, "easy " + easy);
        assertTrue(countFeats(Difficulty.HARD, kind) > easy * 1.5, "easy " + easy);
    }

    /**
     * Plays a match between two computer players to its end and writes down what they asked at each step.
     *
     * @param left The left computer player.
     * @param right The right computer player.
     * @param seed The seed of the match.
     * @return The intents, step after step.
     */
    private static String trace(Cpu left, Cpu right, long seed)
    {
        final Loadout loadout = complete(Weapon.AXE, ArmorGrade.LEATHER);
        final Duel duel = new Duel();
        final Intent one = new Intent();
        final Intent two = new Intent();
        final StringBuilder trace = new StringBuilder();
        left.start(Difficulty.HARD, seed);
        right.start(Difficulty.HARD, seed);
        duel.start(new MatchSettings(loadout, loadout, Difficulty.HARD, Difficulty.HARD, 2, seed));
        while (duel.getPhase() != Phase.MATCH_END)
        {
            left.update(duel, one, Fights.STEP);
            right.update(duel, two, Fights.STEP);
            write(trace, one);
            write(trace, two);
            duel.update(one, two, Fights.STEP);
        }
        return trace.toString();
    }

    /**
     * Writes down an intent.
     *
     * @param trace The text to add to.
     * @param intent The intent.
     */
    private static void write(StringBuilder trace, Intent intent)
    {
        trace.append(intent.getWalk())
             .append(intent.getAim())
             .append(intent.isAttack())
             .append(intent.isBlock())
             .append(intent.isJump())
             .append(';');
    }

    /**
     * Test that a computer player which played a match before plays the next one as a new one would: the same seed
     * gives the same intents.
     */
    @Test
    void testForgetsMatchBefore()
    {
        final Cpu left = new Cpu(Side.LEFT);
        final Cpu right = new Cpu(Side.RIGHT);
        for (int seed = 0; seed < MATCHES; seed++)
        {
            trace(left, right, seed - 1L);
            final boolean same = trace(left, right, seed).equals(trace(new Cpu(Side.LEFT), new Cpu(Side.RIGHT), seed));

            assertTrue(same, "seed " + seed);
        }
    }

    /**
     * Test that a computer player asks for nothing out of the fight.
     */
    @Test
    void testOutOfFight()
    {
        final Duel duel = new Duel();
        final Cpu cpu = new Cpu(Side.LEFT);
        final Intent intent = new Intent();
        cpu.start(Difficulty.HARD, 1L);
        duel.start(new MatchSettings(Loadout.DEFAULT, Loadout.DEFAULT, Difficulty.HARD, null, 1, 1L));
        intent.setWalk(1.0);
        intent.setBlock(true);
        cpu.update(duel, intent, Fights.STEP);

        assertEquals(0.0, intent.getWalk(), 0.0);
        assertFalse(intent.isBlock());
    }

    /**
     * Test that the exchanges of a tournament use every rule: shields break, guards break, strikes clash and are
     * parried.
     */
    @Test
    void testExchanges()
    {
        final int[] counts = new int[EventKind.values().length];
        final Duel duel = new Duel();
        final Cpu left = new Cpu(Side.LEFT);
        final Cpu right = new Cpu(Side.RIGHT);
        final Intent one = new Intent();
        final Intent two = new Intent();
        for (int i = 0; i < MATCHES / 4; i++)
        {
            left.start(Difficulty.NORMAL, i);
            right.start(Difficulty.HARD, i);
            duel.start(new MatchSettings(complete(Weapon.GREATAXE, ArmorGrade.LEATHER),
                                         complete(Weapon.AXE, ArmorGrade.PLATE),
                                         Difficulty.NORMAL,
                                         Difficulty.HARD,
                                         2,
                                         i));
            while (duel.getPhase() != Phase.MATCH_END)
            {
                left.update(duel, one, Fights.STEP);
                right.update(duel, two, Fights.STEP);
                duel.update(one, two, Fights.STEP);
                assertTrue(duel.getEventCount() < EventList.CAPACITY / 2);
                for (int j = 0; j < duel.getEventCount(); j++)
                {
                    counts[duel.getEvent(j).getKind().ordinal()]++;
                }
            }
        }
        for (final EventKind kind : new EventKind[] {EventKind.PARRY,
                                                     EventKind.CLASH,
                                                     EventKind.BLOCK_SHIELD,
                                                     EventKind.BLOCK_WEAPON,
                                                     EventKind.SHIELD_BROKEN,
                                                     EventKind.GUARD_BROKEN,
                                                     EventKind.JUMP})
        {
            assertTrue(counts[kind.ordinal()] > 0, kind.name());
        }
    }
}
