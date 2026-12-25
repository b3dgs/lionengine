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
 * What a soldier makes of its attacks: the blows it landed in a row, the special attack they lead to, and the
 * counterattack a successful guard gives it a moment for (ADR-0516).
 *
 * <p>
 * A blow counts once it lands, on the opponent or on its guard. A miss, a parry, a clash, a hit taken or a guard broken
 * ends the sequence, and so does the time: the next attack must start within {@value Tuning#COMBO_WINDOW} s of the end
 * of the last one. A view reads the state through the getters after each step of the {@link Duel}.
 * </p>
 *
 * @since 11.0.0
 */
public final class Technique
{
    /** Combinations. */
    private static final Combo[] COMBOS = Combo.values();

    /** Zone of the last blow landed. */
    private Zone last = Zone.MID;
    /** Zone of the blow landed before it. */
    private Zone before = Zone.MID;
    /** Blows landed in a row, at most those a special attack asks for. */
    private int landed;
    /** Time left to go on, in seconds. */
    private double time;
    /** Special attack that goes on, {@code null} for none. */
    private Combo special;
    /** Special attack that just ended, not told yet, {@code null} for none. */
    private Combo over;
    /** {@code true} during a counterattack. */
    private boolean counter;
    /** Time left to start a counterattack, in seconds. */
    private double opening;
    /** Length of the last moment given for a counterattack, in seconds. */
    private double window = 1.0;
    /** {@code true} once the strike met something: a strike lands once. */
    private boolean spent;
    /** {@code true} once the attack landed on the opponent or on its guard. */
    private boolean scored;
    /** Attacks started in the round, for an opponent that watches. */
    private int attacks;

    /**
     * Creates the technique of a soldier that did nothing yet.
     */
    Technique()
    {
        super();
    }

    /**
     * Forgets everything, for a fresh soldier.
     */
    void reset()
    {
        fail();
        special = null;
        over = null;
        counter = false;
        spent = false;
        scored = false;
        attacks = 0;
    }

    /**
     * Counts the times left down.
     *
     * @param attacking {@code true} during an attack, which gives its whole time to the next one.
     * @param step The step, in seconds.
     */
    void count(boolean attacking, double step)
    {
        opening = Math.max(0.0, opening - step);
        if (!attacking && landed > 0)
        {
            time -= step;
            if (time <= Tuning.EPSILON)
            {
                breakUp();
            }
        }
    }

    /**
     * Tells the special attack that an attack would be.
     *
     * @param zone The zone of the attack.
     * @param cost The endurance of a plain attack of that zone.
     * @param endurance The endurance left.
     * @return The combination, or {@code null} for a plain attack: without the endurance it costs, there is none.
     */
    Combo pick(Zone zone, double cost, double endurance)
    {
        final Combo ready = getReady();
        final boolean able = ready != null
                             && ready.getZone(Combo.LENGTH - 1) == zone
                             && endurance >= cost * ready.getEffort();
        return able ? ready : null;
    }

    /**
     * Starts an attack: a special one, a counterattack if the moment for it is not over, or a plain one.
     *
     * @param combo The combination of a special attack, {@code null} otherwise.
     */
    void start(Combo combo)
    {
        special = combo;
        counter = combo == null && isCounterReady();
        opening = 0.0;
        spent = false;
        scored = false;
        attacks++;
    }

    /**
     * Follows the move of the soldier: the end of an attack, a miss, and what ends a sequence.
     *
     * @param move The move that starts.
     */
    void follow(Move move)
    {
        switch (move)
        {
            case WINDUP, STRIKE ->
            {
                // The attack goes on
            }
            case RECOVER -> recover();
            case PARRIED, STAGGER, EXHAUSTED, FALL ->
            {
                finish();
                fail();
            }
            default -> finish();
        }
    }

    /**
     * Follows the recovery of an attack: an attack that touched nothing breaks the sequence.
     */
    private void recover()
    {
        if (!spent)
        {
            breakUp();
        }
    }

    /**
     * Ends the attack.
     */
    private void finish()
    {
        if (special != null)
        {
            over = special;
            special = null;
        }
        counter = false;
    }

    /**
     * Loses the sequence and the moment for a counterattack.
     */
    private void fail()
    {
        breakUp();
        opening = 0.0;
    }

    /**
     * Loses the sequence.
     */
    private void breakUp()
    {
        landed = 0;
        time = 0.0;
    }

    /**
     * Marks the strike as spent: it meets nothing more.
     */
    void spend()
    {
        spent = true;
    }

    /**
     * Marks the attack as landed.
     */
    void score()
    {
        scored = true;
    }

    /**
     * Adds the blow that just landed to the sequence; a special attack ends its own.
     *
     * @param zone The zone struck.
     * @return The combination whose special attack comes next, or {@code null} for none.
     */
    Combo add(Zone zone)
    {
        if (special == null)
        {
            before = last;
            last = zone;
            landed = Math.min(landed + 1, Combo.LENGTH - 1);
            time = Tuning.COMBO_WINDOW;
        }
        else
        {
            breakUp();
        }
        return getReady();
    }

    /**
     * Gives a moment for a counterattack, after a blow stopped.
     *
     * @param seconds Its length from the blow, in seconds.
     */
    void open(double seconds)
    {
        opening = seconds;
        window = seconds;
    }

    /**
     * Takes the special attack that just ended, once.
     *
     * @return The combination, or {@code null} if none ended since the last call.
     */
    Combo takeOver()
    {
        final Combo done = over;
        over = null;
        return done;
    }

    /**
     * Tells whether the strike met something.
     *
     * @return {@code true} once it did.
     */
    boolean isSpent()
    {
        return spent;
    }

    /**
     * Tells whether the last attack landed, on the opponent or on its guard.
     *
     * @return {@code true} once it did.
     */
    boolean isScored()
    {
        return scored;
    }

    /**
     * Returns the attacks started since the start of the round.
     *
     * @return The number.
     */
    int getAttacks()
    {
        return attacks;
    }

    /**
     * Returns the factor of the damage of the attack.
     *
     * @return The factor, {@code 1} for a plain attack.
     */
    double getPower()
    {
        final double plain = counter ? Tuning.COUNTER_POWER : 1.0;
        return special == null ? plain : special.getPower();
    }

    /**
     * Returns the factor of the windup of the attack, whose time is that of {@link Loadout#getWindup(Zone)} multiplied
     * by it.
     *
     * @return The factor, {@code 1} for a plain attack.
     */
    public double getTempo()
    {
        final double plain = counter ? Tuning.COUNTER_TEMPO : 1.0;
        return special == null ? plain : special.getTempo();
    }

    /**
     * Returns the special attack that goes on.
     *
     * @return The combination, from the windup to the end of the recovery, or {@code null} for none.
     */
    public Combo getSpecial()
    {
        return special;
    }

    /**
     * Tells whether the attack that goes on is a counterattack.
     *
     * @return {@code true} from its windup to the end of its recovery.
     */
    public boolean isCounter()
    {
        return counter;
    }

    /**
     * Returns the number of blows landed in a row that may lead to a special attack.
     *
     * @return The number, {@code 0}, {@code 1} or {@code 2}: a third one that ends no combination leaves the last two.
     */
    public int getLanded()
    {
        return landed;
    }

    /**
     * Returns the zone of a blow landed in a row, in their order.
     *
     * @param index The rank, from {@code 0} for the oldest to {@link #getLanded()} excluded.
     * @return The zone.
     * @throws IndexOutOfBoundsException If there is no such blow.
     */
    public Zone getLandedZone(int index)
    {
        if (index < 0 || index >= landed)
        {
            throw new IndexOutOfBoundsException(index);
        }
        return index == landed - 1 ? last : before;
    }

    /**
     * Returns how far a combination is, from the last blows landed.
     *
     * @param combo The combination.
     * @return The number of its blows already landed, from {@code 0} to {@code 2}.
     */
    public int getProgress(Combo combo)
    {
        final int progress;
        if (landed > 1 && before == combo.getZone(0) && last == combo.getZone(1))
        {
            progress = 2;
        }
        else if (landed > 0 && last == combo.getZone(0))
        {
            progress = 1;
        }
        else
        {
            progress = 0;
        }
        return progress;
    }

    /**
     * Returns the combination whose special attack comes next.
     *
     * @return The combination, whose first two blows landed, or {@code null} for none.
     */
    public Combo getReady()
    {
        Combo ready = null;
        for (final Combo combo : COMBOS)
        {
            if (getProgress(combo) == Combo.LENGTH - 1)
            {
                ready = combo;
            }
        }
        return ready;
    }

    /**
     * Returns the time left to start the next attack of the sequence.
     *
     * @return The time, in seconds, from {@value Tuning#COMBO_WINDOW} at a blow that lands to {@code 0} without a
     *         sequence; it does not go down during an attack.
     */
    public double getTimeLeft()
    {
        return time;
    }

    /**
     * Tells whether an attack that starts now is a counterattack, unless it is a special one.
     *
     * @return {@code true} for a moment after a blow blocked or parried; the guard holds the soldier during the first
     *         {@value Tuning#GUARD_STUN} s of a block, and an attack asked for at their end is kept.
     */
    public boolean isCounterReady()
    {
        return opening > Tuning.EPSILON;
    }

    /**
     * Returns the part left of the moment for a counterattack.
     *
     * @return The part, from {@code 1} at the blow stopped to {@code 0}.
     */
    public double getCounterShare()
    {
        return opening / window;
    }
}
