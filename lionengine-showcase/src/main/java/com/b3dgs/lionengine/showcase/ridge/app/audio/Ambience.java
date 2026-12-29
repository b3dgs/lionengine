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
package com.b3dgs.lionengine.showcase.ridge.app.audio;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Flying;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The loops that follow a match: the tone of a charge, which climbs with the power, the wheels of a cart that drives, a
 * carrot that bores, and the wind, as loud as it is strong.
 */
final class Ambience
{
    /** Gain of the charge. */
    static final double CHARGE_GAIN = 0.4;
    /** Pitch of the charge without power. */
    static final double CHARGE_PITCH = 0.7;
    /** Pitch the charge gains at full power. */
    static final double CHARGE_CLIMB = 1.0;
    /** Gain of the wheels. */
    static final double ROLL_GAIN = 0.5;
    /** Gain of a carrot that bores. */
    static final double BORE_GAIN = 0.75;
    /** Gain of the strongest wind. */
    static final double WIND_GAIN = 0.55;
    /** Pitch of the lightest wind. */
    private static final double WIND_PITCH = 0.85;
    /** Pitch the wind gains at its strongest. */
    private static final double WIND_CLIMB = 0.3;

    /** The charge. */
    private final Loop charge;
    /** The wheels. */
    private final Loop roll;
    /** The carrot. */
    private final Loop bore;
    /** The wind. */
    private final Loop wind;

    /**
     * Loads the loops.
     *
     * @param cache The cache of the sounds.
     */
    Ambience(ShortSoundCache cache)
    {
        super();

        charge = new Loop(cache, "charge");
        roll = new Loop(cache, "roll");
        bore = new Loop(cache, "bore");
        wind = new Loop(cache, "wind");
    }

    /**
     * Follows a match for a step.
     *
     * @param audio The audio system.
     * @param match The match.
     * @param heard {@code false} to hear its wind only.
     * @param stepSeconds The step, in seconds.
     */
    void update(Audio audio, Match match, boolean heard, double stepSeconds)
    {
        final double strength = (double) Math.abs(match.getWind()) / Tuning.WIND_MOST;
        wind.ask(WIND_GAIN * strength, WIND_PITCH + WIND_CLIMB * strength);
        if (heard)
        {
            askCharge(match);
            askRoll(match);
            askBore(match);
        }
        charge.update(audio, stepSeconds);
        roll.update(audio, stepSeconds);
        bore.update(audio, stepSeconds);
        wind.update(audio, stepSeconds);
    }

    /**
     * Hears a charge.
     *
     * @param match The match.
     */
    private void askCharge(Match match)
    {
        if (match.isCharging())
        {
            final Cart cart = match.getCart(match.getPlayer());
            charge.place(cart.getX(1.0), cart.getY(1.0));
            charge.ask(CHARGE_GAIN, CHARGE_PITCH + CHARGE_CLIMB * match.getPower());
        }
    }

    /**
     * Hears the wheels of a cart that drives.
     *
     * @param match The match.
     */
    private void askRoll(Match match)
    {
        final Cart cart = match.getCart(match.getPlayer());
        if (cart.isRolling())
        {
            roll.place(cart.getX(1.0), cart.getY(1.0));
            roll.ask(ROLL_GAIN, Audio.NORMAL_PITCH);
        }
    }

    /**
     * Hears a carrot that bores.
     *
     * @param match The match.
     */
    private void askBore(Match match)
    {
        for (int i = 0; i < match.getFlyingCount(); i++)
        {
            final Flying flying = match.getFlying(i);
            if (flying.isBoring())
            {
                bore.place(flying.getX(1.0), flying.getY(1.0));
                bore.ask(BORE_GAIN, Audio.NORMAL_PITCH);
            }
        }
    }

    /**
     * Holds the loops or lets them go on.
     *
     * @param audio The audio system.
     * @param paused {@code true} to hold them.
     */
    void setPaused(Audio audio, boolean paused)
    {
        charge.setPaused(audio, paused);
        roll.setPaused(audio, paused);
        bore.setPaused(audio, paused);
        wind.setPaused(audio, paused);
    }

    /**
     * Stops the loops at once.
     *
     * @param audio The audio system.
     */
    void stop(Audio audio)
    {
        charge.stop(audio);
        roll.stop(audio);
        bore.stop(audio);
        wind.stop(audio);
    }

    /**
     * Releases the loops.
     */
    void release()
    {
        charge.release();
        roll.release();
        bore.release();
        wind.release();
    }
}
