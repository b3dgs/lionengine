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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.RandomSource;

/**
 * A row of the far battle: the companies of the two armies, one behind the other on each side of a front. They stand
 * apart, charge, clash, until a company gives way, leaves its fallen and runs behind the others, which step back; then
 * the front has moved, and they form again. An army without ardour flees, and comes back when it has some again.
 */
final class Row
{
    /** Companies of an army. */
    static final int COMPANY_COUNT = 4;
    /** Farthest place of the front from the middle, in meters. */
    static final double REACH = 5.5;
    /** Place an army flees to, from the middle, in meters: out of the widest view. */
    static final double AWAY = 32.0;
    /** No army. */
    static final int NONE = -1;

    /** Ardour of both armies under which they stand apart. */
    private static final double CALM = 0.35;
    /** Ardour from which an army cheers. */
    static final double PROUD = 0.75;
    /** Difference of ardour that decides a clash soon. */
    private static final double DECIDED = 0.5;
    /** Seconds of a clash that is decided. */
    private static final double SOON = 2.5;
    /** Ground between the armies that stand apart, in meters. */
    private static final double GAP = 5.0;
    /** Half the ground a company takes at the front, in meters. */
    private static final double HALF = 0.95;
    /** Ground from a company to the next one, in meters. */
    private static final double SPACE = 2.9;
    /** The same to the second one in a clash: it fights too. */
    private static final double CLOSE = 1.7;
    /** Meters in a second the front goes by, for a whole difference of ardour. */
    private static final double PUSH = 0.6;
    /** Pace of an army that follows one that flees, in meters per second. */
    private static final double FOLLOW = 1.4;
    /** How much sooner a company gives way for each meter its army went forward. */
    private static final double TIRED = 0.07;
    /** How much sooner for a whole difference of ardour. */
    private static final double SCARED = 0.9;
    /** Least chance to give way. */
    private static final double LUCK = 0.04;
    /** Flashes of steel in a second of a clash. */
    private static final double GLINTS = 3.2;
    /** Puffs of dust in a second of a clash. */
    private static final double PUFFS = 1.3;
    /** Puffs when two companies meet. */
    private static final int CRASH = 4;
    /** Highest line of a flash above the ground. */
    private static final double BLADE = 10.0;
    /** Seconds apart, the shortest and the longest. */
    private static final double[] REST =
    {
        1.5, 5.0
    };
    /** Seconds of a clash. */
    private static final double[] BLOWS =
    {
        5.0, 13.0
    };
    /** Meters the front goes by when a company gives way. */
    private static final double[] LOSS =
    {
        1.4, 3.4
    };

    /** The number of the row, from the farthest. */
    private final int number;
    /** What is drawn from the seed. */
    private final RandomSource random;
    /** The traces. */
    private final Traces traces;
    /** The companies of each army, from the front to the rear. */
    private final Company[][] companies = new Company[2][COMPANY_COUNT];
    /** The front, in meters. */
    private double front;
    /** What the row does. */
    private State state = State.APART;
    /** Seconds it still does it. */
    private double left;
    /** The army whose enemy gave way in the last step. */
    private int winner = NONE;

    /**
     * Creates a row.
     *
     * @param number The number of the row, from the farthest.
     * @param random What is drawn from the seed of the match, shared with the other rows.
     * @param traces The traces.
     */
    Row(int number, RandomSource random, Traces traces)
    {
        super();

        this.number = number;
        this.random = random;
        this.traces = traces;
        for (int army = 0; army < companies.length; army++)
        {
            for (int i = 0; i < COMPANY_COUNT; i++)
            {
                companies[army][i] = new Company(getLook(army), (i + number + army) % 2);
            }
        }
    }

    /**
     * Returns the way an army looks.
     *
     * @param army {@code 0} for the crimson one, {@code 1} for the azure one.
     * @return {@code 1} to the right, {@code -1} to the left.
     */
    static int getLook(int army)
    {
        return 1 - 2 * army;
    }

    /**
     * Forms the row again, the armies apart.
     */
    void start()
    {
        front = random.nextDouble(-REACH, REACH) / 2.0;
        change(State.APART, REST);
        winner = NONE;
        for (int army = 0; army < companies.length; army++)
        {
            for (int i = 0; i < COMPANY_COUNT; i++)
            {
                companies[army][i].start(getPlace(army, i));
            }
        }
    }

    /**
     * Changes what the row does.
     *
     * @param next What it does.
     * @param range The shortest and the longest time it does it, in seconds.
     */
    private void change(State next, double... range)
    {
        state = next;
        left = random.nextDouble(range[0], range[1]);
    }

    /**
     * Returns the place of a company behind the front.
     *
     * @param army The army.
     * @param rank The rank of the company, from the front.
     * @return The place, in meters.
     */
    private double getPlace(int army, int rank)
    {
        final double gap = state == State.APART ? GAP / 2.0 : 0.0;
        final double near = state == State.CLASH && rank > 0 ? SPACE - CLOSE : 0.0;
        return front - getLook(army) * (gap + HALF + rank * SPACE - near);
    }

    /**
     * Advances the row by a step.
     *
     * @param step The step, in seconds.
     * @param crimson The ardour of the crimson army, in {@code [0, 1]}.
     * @param azure The ardour of the azure army, in {@code [0, 1]}.
     */
    void update(double step, double crimson, double azure)
    {
        winner = NONE;
        left -= step;
        if (crimson <= 0.0 || azure <= 0.0)
        {
            state = State.APART;
            front = Math.clamp(front + Math.signum(crimson - azure) * FOLLOW * step, -REACH, REACH);
        }
        else if (state == State.CLASH)
        {
            clash(step, crimson, azure);
        }
        else if (state == State.APART && left <= 0.0 && Math.max(crimson, azure) >= CALM)
        {
            state = State.CHARGE;
            companies[0][0].run();
            companies[1][0].run();
        }
        else if (state == State.CHARGE && companies[0][0].isThere() && companies[1][0].isThere())
        {
            crash();
        }
        move(step, 0, crimson);
        move(step, 1, azure);
    }

    /**
     * Makes the first companies meet.
     */
    private void crash()
    {
        change(State.CLASH, BLOWS);
        for (int i = 0; i < CRASH; i++)
        {
            throwOne(Trace.PUFF, 1.0);
            throwOne(Trace.GLINT, BLADE);
        }
    }

    /**
     * Throws a trace at the front.
     *
     * @param kind What it is.
     * @param high The highest line above the ground.
     */
    private void throwOne(Trace kind, double high)
    {
        traces.add(kind, number, front + random.nextDouble(-SPACE, SPACE) / 2.0, random.nextDouble(0.0, high), 0.0);
    }

    /**
     * Makes the first companies fight, until one gives way.
     *
     * @param step The step, in seconds.
     * @param crimson The ardour of the crimson army.
     * @param azure The ardour of the azure army.
     */
    private void clash(double step, double crimson, double azure)
    {
        final double more = crimson - azure;
        front = Math.clamp(front + more * PUSH * step, -REACH, REACH);
        if (Math.max(crimson, azure) < CALM || Math.abs(more) > DECIDED)
        {
            left = Math.min(left, SOON);
        }
        if (random.nextDouble() < GLINTS * step)
        {
            throwOne(Trace.GLINT, BLADE);
        }
        if (random.nextDouble() < PUFFS * step)
        {
            throwOne(Trace.PUFF, 1.0);
        }
        if (left <= 0.0)
        {
            final double chance = 1.0 / 2.0 + front * TIRED - more * SCARED;
            giveWay(random.nextDouble() < Math.clamp(chance, LUCK, 1.0 - LUCK) ? 0 : 1);
        }
    }

    /**
     * Makes the first company of an army give way: it leaves its fallen, runs behind the others, and the front goes.
     *
     * @param army The army.
     */
    private void giveWay(int army)
    {
        final int fallen = 2 + (int) (random.nextDouble() * 2.0);
        for (int i = 0; i < fallen; i++)
        {
            fall(army);
        }
        winner = 1 - army;
        fall(winner);
        final Company[] ranks = companies[army];
        final Company first = ranks[0];
        System.arraycopy(ranks, 1, ranks, 0, COMPANY_COUNT - 1);
        ranks[COMPANY_COUNT - 1] = first;
        first.run();
        front = Math.clamp(front - getLook(army) * random.nextDouble(LOSS[0], LOSS[1]), -REACH, REACH);
        change(State.APART, REST);
    }

    /**
     * Leaves a fallen man near the front.
     *
     * @param army His army.
     */
    private void fall(int army)
    {
        final double place = front - getLook(army) * random.nextDouble(0.0, SPACE);
        traces.add(army == 0 ? Trace.CRIMSON : Trace.AZURE,
                   number,
                   place,
                   random.nextDouble(-1.0, 1.0),
                   random.nextDouble());
    }

    /**
     * Moves the companies of an army.
     *
     * @param step The step, in seconds.
     * @param army The army.
     * @param ardour Its ardour.
     */
    private void move(double step, int army, double ardour)
    {
        for (int i = 0; i < COMPANY_COUNT; i++)
        {
            final Company company = companies[army][i];
            if (ardour <= 0.0)
            {
                company.run();
                company.update(step, -getLook(army) * (AWAY - i * SPACE), Pose.STAND);
            }
            else
            {
                company.update(step, getPlace(army, i), getPose(i, ardour));
            }
        }
    }

    /**
     * Returns what a company does at its place.
     *
     * @param rank Its rank, from the front.
     * @param ardour The ardour of its army.
     * @return The pose.
     */
    private Pose getPose(int rank, double ardour)
    {
        final Pose pose;
        if (state == State.CLASH && rank < 2)
        {
            pose = Pose.FIGHT;
        }
        else
        {
            pose = ardour >= PROUD ? Pose.CHEER : Pose.STAND;
        }
        return pose;
    }

    /**
     * Returns a company.
     *
     * @param army Its army.
     * @param rank Its rank, from the front.
     * @return The company.
     */
    Company getCompany(int army, int rank)
    {
        return companies[army][rank];
    }

    /**
     * Returns the front.
     *
     * @return The place, in meters.
     */
    double getFront()
    {
        return front;
    }

    /**
     * Returns the army whose enemy gave way in the last step.
     *
     * @return {@code 0} for the crimson one, {@code 1} for the azure one, {@link #NONE} for none.
     */
    int getWinner()
    {
        return winner;
    }

    /**
     * Tells whether two companies are at blows.
     *
     * @return {@code true} in a clash.
     */
    boolean isClashing()
    {
        return state == State.CLASH;
    }

    /**
     * Tells whether the armies are at each other.
     *
     * @return {@code true} in a charge and in a clash.
     */
    boolean isFighting()
    {
        return state != State.APART;
    }

    /**
     * What a row does.
     */
    private enum State
    {
        /** The armies stand apart. */
        APART,
        /** The first companies run against each other. */
        CHARGE,
        /** They fight. */
        CLASH;
    }
}
