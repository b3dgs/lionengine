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

import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Plays {@link Duel}s without a scene, for the tests that need two soldiers face to face or a match in a given state.
 */
public final class Fights
{
    /** An update step, in seconds. */
    public static final double STEP = 1.0 / 60.0;

    /** Steps after which a wait is given up: ten minutes of play. */
    private static final int LIMIT = 10 * 60 * 60;

    /** Duel. */
    private final Duel duel = new Duel();
    /** Intent of the left soldier. */
    private final Intent left = new Intent();
    /** Intent of the right soldier. */
    private final Intent right = new Intent();
    /** Kinds of the events since the last {@link #forget()}. */
    private final List<EventKind> seen = new ArrayList<>();
    /** Sides of these events. */
    private final List<Side> sides = new ArrayList<>();

    /**
     * Starts a match of one round between two players and goes to its fight.
     *
     * @param left The loadout of the left soldier.
     * @param right The loadout of the right soldier.
     */
    public Fights(Loadout left, Loadout right)
    {
        this(left, right, 1);
    }

    /**
     * Starts a match between two players and goes to its fight.
     *
     * @param left The loadout of the left soldier.
     * @param right The loadout of the right soldier.
     * @param rounds The rounds to win.
     */
    public Fights(Loadout left, Loadout right, int rounds)
    {
        duel.start(new MatchSettings(left, right, null, null, rounds, 0L));
        until(d -> d.getPhase() == Phase.FIGHT);
        forget();
    }

    /**
     * Plays a match between two computer players to its end.
     *
     * @param duel The duel.
     * @param settings The settings, with two difficulties.
     * @return The seconds of fight of the match.
     */
    public static double play(Duel duel, MatchSettings settings)
    {
        final Cpu first = new Cpu(Side.LEFT);
        final Cpu second = new Cpu(Side.RIGHT);
        final Intent one = new Intent();
        final Intent two = new Intent();
        first.start(settings.leftCpu(), settings.seed());
        second.start(settings.rightCpu(), settings.seed());
        duel.start(settings);
        int steps = 0;
        while (duel.getPhase() != Phase.MATCH_END)
        {
            steps += duel.getPhase() == Phase.FIGHT ? 1 : 0;
            first.update(duel, one, STEP);
            second.update(duel, two, STEP);
            duel.update(one, two, STEP);
        }
        return steps * STEP;
    }

    /**
     * Returns the steps a time takes.
     *
     * @param seconds The time, in seconds.
     * @return The number of steps, rounded up.
     */
    public static int count(double seconds)
    {
        return (int) Math.ceil((seconds - Tuning.EPSILON) / STEP);
    }

    /**
     * Puts the two soldiers at a distance, around the middle.
     *
     * @param gap The distance, in meters.
     */
    public void face(double gap)
    {
        getLeft().put(-gap / 2.0);
        getRight().put(gap / 2.0);
    }

    /**
     * Advances the duel by one step with the intents held; an attack and a hop are asked for once.
     */
    public void step()
    {
        duel.update(left, right, STEP);
        left.setAttack(false);
        left.setJump(false);
        right.setAttack(false);
        right.setJump(false);
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            seen.add(duel.getEvent(i).getKind());
            sides.add(duel.getEvent(i).getSide());
        }
    }

    /**
     * Advances the duel by several steps.
     *
     * @param count The number of steps.
     */
    public void steps(int count)
    {
        for (int i = 0; i < count; i++)
        {
            step();
        }
    }

    /**
     * Advances the duel until it is in a state.
     *
     * @param state The state.
     */
    public void until(Predicate<Duel> state)
    {
        for (int i = 0; i < LIMIT; i++)
        {
            if (state.test(duel))
            {
                return;
            }
            step();
        }
        fail("Not reached in " + duel.getPhase());
    }

    /**
     * Advances the duel until something happens, at least one step.
     *
     * @param kind What happens.
     * @return The event, as the duel has it.
     */
    public DuelEvent until(EventKind kind)
    {
        for (int i = 0; i < LIMIT; i++)
        {
            step();
            for (int j = 0; j < duel.getEventCount(); j++)
            {
                if (duel.getEvent(j).getKind() == kind)
                {
                    return duel.getEvent(j);
                }
            }
        }
        return fail("Never " + kind);
    }

    /**
     * Asks for an attack at the next step.
     *
     * @param side The side.
     * @param zone The zone.
     */
    public void attack(Side side, Zone zone)
    {
        final Intent intent = getIntent(side);
        intent.setAim(zone);
        intent.setAttack(true);
    }

    /**
     * Has the two soldiers attack so that their strikes start in the same step, and plays until then.
     *
     * @param slow The side of the slower attack.
     * @param first The zone of the slower attack.
     * @param second The zone of the faster attack.
     */
    public void strikeTogether(Side slow, Zone first, Zone second)
    {
        final Side fast = slow.getOther();
        final int late = count(duel.getSoldier(slow).getLoadout().getWindup(first))
                         - count(duel.getSoldier(fast).getLoadout().getWindup(second));
        attack(slow, first);
        steps(late);
        attack(fast, second);
        until(EventKind.SWING);
    }

    /**
     * Holds a guard from the next step.
     *
     * @param side The side.
     * @param zone The zone.
     */
    public void guard(Side side, Zone zone)
    {
        final Intent intent = getIntent(side);
        intent.setAim(zone);
        intent.setBlock(true);
    }

    /**
     * Forgets the events seen.
     */
    public void forget()
    {
        seen.clear();
        sides.clear();
    }

    /**
     * Counts the events of a kind seen since the last {@link #forget()}.
     *
     * @param kind The kind.
     * @return The number.
     */
    public int count(EventKind kind)
    {
        return (int) seen.stream().filter(kind::equals).count();
    }

    /**
     * Counts the events of a kind and of a side seen since the last {@link #forget()}.
     *
     * @param kind The kind.
     * @param side The side.
     * @return The number.
     */
    public int count(EventKind kind, Side side)
    {
        int count = 0;
        for (int i = 0; i < seen.size(); i++)
        {
            count += seen.get(i) == kind && sides.get(i) == side ? 1 : 0;
        }
        return count;
    }

    /**
     * Returns the duel.
     *
     * @return The duel.
     */
    public Duel getDuel()
    {
        return duel;
    }

    /**
     * Returns the intent of a side.
     *
     * @param side The side.
     * @return The intent, held from step to step.
     */
    public Intent getIntent(Side side)
    {
        return side == Side.LEFT ? left : right;
    }

    /**
     * Returns the left soldier.
     *
     * @return The soldier.
     */
    public Soldier getLeft()
    {
        return duel.getSoldier(Side.LEFT);
    }

    /**
     * Returns the right soldier.
     *
     * @return The soldier.
     */
    public Soldier getRight()
    {
        return duel.getSoldier(Side.RIGHT);
    }
}
