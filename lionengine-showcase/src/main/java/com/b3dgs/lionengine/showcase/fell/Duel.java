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
 * A match between two soldiers: its rounds, their clock, and what happens in each step.
 *
 * <p>
 * {@link #start(MatchSettings)} begins a match, then each step takes the intents of the two sides. A round opens with
 * an introduction during which a fresh soldier of each army walks in; it ends when a soldier falls or when its clock
 * reaches zero, the healthier soldier winning it. Equal, or both killed by the same step, it is drawn and played again.
 * The rounds follow each other until a side has won the number of the settings; the duel then stays in
 * {@link Phase#MATCH_END}, from the last blow, until another match is started.
 * </p>
 *
 * <p>
 * The state of a step depends on the previous one, the intents and the step only: the same inputs give the same match
 * on every platform. A step allocates nothing, nor does reading the state. The events of a step are readable until the
 * next one; those of {@link #start(MatchSettings)} come with the first step.
 * </p>
 *
 * @since 11.0.0
 */
public final class Duel
{
    /** Events of the step. */
    private final EventList events = new EventList();
    /** Soldier of the left army. */
    private final Soldier left = new Soldier(Side.LEFT);
    /** Soldier of the right army. */
    private final Soldier right = new Soldier(Side.RIGHT);
    /** What happens between them. */
    private final Melee melee = new Melee(left, right, events);
    /** What a soldier that no one controls is asked to do. */
    private final Intent own = new Intent();
    /** What the match is played with. */
    private MatchSettings settings;
    /** Phase. */
    private Phase phase = Phase.MATCH_END;
    /** Time spent in the phase. */
    private double time;
    /** {@code true} until the first step of a phase that is announced. */
    private boolean announced;
    /** Time left on the clock. */
    private double clock;
    /** Seconds of the clock already told. */
    private int warned;
    /** Number of the round. */
    private int round;
    /** Rounds won by the left army. */
    private int leftWins;
    /** Rounds won by the right army. */
    private int rightWins;
    /** Winner of the last round, {@code null} if it was drawn. */
    private Side roundWinner;

    /**
     * Creates a duel, with a match over between two soldiers of the default loadout: {@link #start(MatchSettings)}
     * begins one.
     */
    public Duel()
    {
        super();
        settings = new MatchSettings(Loadout.DEFAULT, Loadout.DEFAULT, null, null, 1, 0L);
        reset();
    }

    /**
     * Starts a match at the introduction of its first round.
     *
     * @param match What it is played with.
     */
    public void start(MatchSettings match)
    {
        settings = match;
        round = 0;
        leftWins = 0;
        rightWins = 0;
        events.clear();
        introduce();
    }

    /**
     * Opens the next round, or the same one again after a draw.
     */
    private void introduce()
    {
        if (round == 0 || roundWinner != null)
        {
            round++;
        }
        reset();
        change(Phase.INTRO);
        announced = true;
    }

    /**
     * Brings two fresh soldiers in and winds the clock.
     */
    private void reset()
    {
        roundWinner = null;
        clock = Tuning.ROUND_TIME;
        warned = Tuning.WARNING_SECONDS + 1;
        left.enter(settings.left());
        right.enter(settings.right());
    }

    /**
     * Goes to a phase.
     *
     * @param next The phase.
     */
    private void change(Phase next)
    {
        phase = next;
        time = 0.0;
    }

    /**
     * Advances the match by one step.
     *
     * @param leftIntent What the left soldier is asked to do, read during the fight only.
     * @param rightIntent What the right soldier is asked to do, read during the fight only.
     * @param stepSeconds The step, in seconds, positive: {@code 1.0 / 60.0} for the pace of the game, less for a slow
     *            motion.
     */
    public void update(Intent leftIntent, Intent rightIntent, double stepSeconds)
    {
        events.clear();
        if (announced)
        {
            announced = false;
            events.addAt(EventKind.ROUND_START, null, Zone.MID, 1.0, 0.0);
        }
        time += stepSeconds;
        switch (phase)
        {
            case INTRO -> introduction(stepSeconds);
            case FIGHT -> fight(leftIntent, rightIntent, stepSeconds);
            default -> end(stepSeconds);
        }
    }

    /**
     * Walks the soldiers in until the fight starts.
     *
     * @param step The step, in seconds.
     */
    private void introduction(double step)
    {
        walkIn(left, step);
        walkIn(right, step);
        if (time + Tuning.EPSILON >= Tuning.INTRO_TIME)
        {
            left.forget();
            right.forget();
            change(Phase.FIGHT);
            events.addAt(EventKind.FIGHT_START, null, Zone.MID, 1.0, 0.0);
        }
    }

    /**
     * Walks a soldier to the place it starts the fight at.
     *
     * @param soldier The soldier.
     * @param step The step, in seconds.
     */
    private void walkIn(Soldier soldier, double step)
    {
        final int direction = soldier.getSide().getFacing();
        final double way = -Tuning.START - soldier.getX() * direction;
        own.clear();
        own.setWalk(direction * Math.min(1.0, way / (soldier.getLoadout().getSpeed() * step)));
        soldier.update(own, step, events);
    }

    /**
     * Fights for a step: the soldiers, then what happens between them, then the clock.
     *
     * @param leftIntent What the left soldier is asked to do.
     * @param rightIntent What the right soldier is asked to do.
     * @param step The step, in seconds.
     */
    private void fight(Intent leftIntent, Intent rightIntent, double step)
    {
        left.update(leftIntent, step, events);
        right.update(rightIntent, step, events);
        melee.part();
        melee.strike();
        if (left.isAlive() && right.isAlive())
        {
            tick(step);
        }
        else
        {
            close();
        }
    }

    /**
     * Counts the clock down: the last seconds are told, and zero ends the round.
     *
     * @param step The step, in seconds.
     */
    private void tick(double step)
    {
        clock = Math.max(0.0, clock - step);
        if (clock <= Tuning.EPSILON)
        {
            clock = 0.0;
            events.addAt(EventKind.TIME_UP, null, Zone.MID, 1.0, 0.0);
            close();
        }
        else if (clock <= warned - 1.0 + Tuning.EPSILON)
        {
            warned--;
            final double strength = (Tuning.WARNING_SECONDS + 1.0 - warned) / Tuning.WARNING_SECONDS;
            events.addAt(EventKind.TIME_WARNING, null, Zone.MID, strength, 0.0);
        }
    }

    /**
     * Ends the round: the healthier soldier wins it, and the match with the last round it needs.
     */
    private void close()
    {
        left.forget();
        right.forget();
        change(Phase.ROUND_END);
        final int order = Double.compare(left.getHealth(), right.getHealth());
        if (order == 0)
        {
            events.addAt(EventKind.ROUND_DRAWN, null, Zone.MID, 1.0, 0.0);
        }
        else
        {
            win(order > 0 ? left : right);
        }
    }

    /**
     * Gives the round to a soldier.
     *
     * @param winner The soldier.
     */
    private void win(Soldier winner)
    {
        roundWinner = winner.getSide();
        if (roundWinner == Side.LEFT)
        {
            leftWins++;
        }
        else
        {
            rightWins++;
        }
        events.add(EventKind.ROUND_WON, winner, Zone.MID, 1.0, Zone.MID.getHeight());
        if (getMatchWinner() != null)
        {
            change(Phase.MATCH_END);
            events.add(EventKind.MATCH_WON, winner, Zone.MID, 1.0, Zone.MID.getHeight());
        }
    }

    /**
     * Lets the soldiers end their moves after a round: the loser falls and the winner raises its weapon; then the next
     * round opens, unless the match is over.
     *
     * @param step The step, in seconds.
     */
    private void end(double step)
    {
        own.clear();
        left.update(own, step, events);
        right.update(own, step, events);
        melee.part();
        if (roundWinner != null)
        {
            getSoldier(roundWinner).celebrate();
        }
        if (phase == Phase.ROUND_END && time + Tuning.EPSILON >= Tuning.ROUND_END_TIME)
        {
            introduce();
        }
    }

    /**
     * Returns what the match is played with.
     *
     * @return The settings.
     */
    public MatchSettings getSettings()
    {
        return settings;
    }

    /**
     * Returns the phase of the match.
     *
     * @return The phase.
     */
    public Phase getPhase()
    {
        return phase;
    }

    /**
     * Returns the time spent in the phase.
     *
     * @return The time, in seconds.
     */
    public double getPhaseTime()
    {
        return time;
    }

    /**
     * Returns the number of the round.
     *
     * @return The number, from {@code 1}; a round played again after a draw keeps its number.
     */
    public int getRound()
    {
        return round;
    }

    /**
     * Returns the rounds won by a side.
     *
     * @param side The side.
     * @return The number of rounds.
     */
    public int getWins(Side side)
    {
        return side == Side.LEFT ? leftWins : rightWins;
    }

    /**
     * Returns the time left on the clock of the round.
     *
     * @return The time, in seconds, from {@value Tuning#ROUND_TIME} to {@code 0}.
     */
    public double getTimeLeft()
    {
        return clock;
    }

    /**
     * Returns the winner of the round that just ended.
     *
     * @return The side, or {@code null} after a draw and until the end of a round.
     */
    public Side getRoundWinner()
    {
        return roundWinner;
    }

    /**
     * Returns the winner of the match, known from its last blow.
     *
     * @return The side, or {@code null} while the match goes on.
     */
    public Side getMatchWinner()
    {
        final Side winner;
        if (leftWins >= settings.rounds())
        {
            winner = Side.LEFT;
        }
        else if (rightWins >= settings.rounds())
        {
            winner = Side.RIGHT;
        }
        else
        {
            winner = null;
        }
        return winner;
    }

    /**
     * Returns the soldier of a side, the same instance in every round and every match.
     *
     * @param side The side.
     * @return The soldier.
     */
    public Soldier getSoldier(Side side)
    {
        return side == Side.LEFT ? left : right;
    }

    /**
     * Returns the number of events of the last step.
     *
     * @return The number.
     */
    public int getEventCount()
    {
        return events.getCount();
    }

    /**
     * Returns an event of the last step, in the order they happened.
     *
     * @param index The rank, from {@code 0} to {@link #getEventCount()} excluded.
     * @return The event, written again at the next step.
     * @throws IndexOutOfBoundsException If the step has no such event.
     */
    public DuelEvent getEvent(int index)
    {
        return events.get(index);
    }

    /**
     * Returns the number of feats of the last step: what the soldiers did of a combination or of a counterattack,
     * beside the events of their blows.
     *
     * @return The number.
     */
    public int getFeatCount()
    {
        return events.getFeatCount();
    }

    /**
     * Returns a feat of the last step, in the order they happened.
     *
     * @param index The rank, from {@code 0} to {@link #getFeatCount()} excluded.
     * @return The feat, written again at the next step.
     * @throws IndexOutOfBoundsException If the step has no such feat.
     */
    public Feat getFeat(int index)
    {
        return events.getFeat(index);
    }
}
