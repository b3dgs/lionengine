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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.graphics.skeleton.SkeletonPlayer;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Soldier;

/**
 * Chooses the animation of a soldier and its time from the rules: the rules lead, the animation follows.
 *
 * <p>
 * An attack is one animation for three moves: the weapon goes back during the windup and starts to swing at its very
 * end, so that it is on the opponent at the first step of the strike, when the rules land the blow.
 * </p>
 */
final class Posture
{
    /** Time an attack holds the weapon back until, in its animation. */
    static final double BACK = 0.2;
    /** Time of the contact in the animation of an attack. */
    static final double CONTACT = 0.25;
    /** Time of the end of the strike in the animation of an attack. */
    static final double THROUGH = 0.3;

    /** Time the weapon is drawn back from in the animation of an attack, once a guard stopped it. */
    private static final double BEHIND = 0.42;
    /** Time the weapon takes to swing at the end of a windup, in seconds. */
    private static final double SWING = 0.075;
    /** Largest share of a windup spent in the swing. */
    private static final double SWING_SHARE = 0.4;
    /** Time the pose of a soldier hit or off balance starts at: the shock is already there. */
    private static final double SHOCK = 0.03;
    /** Time the feet leave the ground at, in the animation of a hop. */
    private static final double LEAVE = 0.05;
    /** Time of the top of a hop, in its animation. */
    private static final double TOP = 0.22;
    /** Time the feet meet the ground again, in the animation of a hop. */
    private static final double TOUCH = 0.4;
    /** Height of the top of a hop, in meters. */
    private static final double HOP = 0.6;
    /** Time a landing bends the knees, in seconds. */
    private static final double LANDING = 0.14;
    /** Time of the animation of a plain fall when the body meets the ground, then of each cut. */
    private static final double[] GROUND =
    {
        0.48, 1.2, 1.06, 1.15
    };

    /** Blend to a pose that answers a blow or a key, in seconds. */
    private static final double FAST = 0.04;
    /** Blend from a blow to the special blow that follows it, in seconds. */
    private static final double CHAIN = 0.08;
    /** Blend to another pose, in seconds. */
    private static final double SOFT = 0.1;

    /**
     * Mixes two values.
     *
     * @param first The value at {@code 0}.
     * @param last The value at {@code 1}.
     * @param weight The weight.
     * @return The value between them.
     */
    static double mix(double first, double last, double weight)
    {
        return first + (last - first) * weight;
    }

    /** Files. */
    private final Art art;
    /** Player of the soldier. */
    private SkeletonPlayer player;
    /** Name of the animation. */
    private String name;
    /** Time in it. */
    private double time;
    /** Blend to it. */
    private double blend;
    /** {@code true} for an animation whose time goes round. */
    private boolean round;
    /** {@code true} if the last ground covered was behind. */
    private boolean backward;
    /** {@code true} while the strike of the soldier is stopped by a guard. */
    private boolean stopped;
    /** {@code true} while the soldier is shaken by a clash. */
    private boolean clash;
    /** What the last blow cut, {@code null} for nothing. */
    private Cut cut;
    /** Time left to a landing. */
    private double landingTime;
    /** Time since the body fell on the ground. */
    private double lying;

    /**
     * Creates a posture.
     *
     * @param art The files.
     */
    Posture(Art art)
    {
        this.art = art;
    }

    /**
     * Starts with a fresh soldier.
     *
     * @param newPlayer Its player.
     */
    void reset(SkeletonPlayer newPlayer)
    {
        player = newPlayer;
        player.setSpeed(0.0);
        player.stop();
        name = null;
        backward = false;
        stopped = false;
        clash = false;
        cut = null;
        landingTime = 0.0;
        lying = 0.0;
    }

    /**
     * Notes that the strike of the soldier met another one.
     */
    void clash()
    {
        clash = true;
    }

    /**
     * Notes that a guard stopped the strike of the soldier: the weapon stays on the guard, then comes back.
     */
    void stop()
    {
        stopped = true;
    }

    /**
     * Notes that the soldier landed.
     */
    void land()
    {
        landingTime = LANDING;
    }

    /**
     * Notes what the last blow cut.
     *
     * @param newCut The cut, {@code null} for nothing.
     */
    void cut(Cut newCut)
    {
        cut = newCut;
    }

    /**
     * Takes the pose of the soldier.
     *
     * @param soldier The soldier.
     * @param step The step, in seconds.
     */
    void update(Soldier soldier, double step)
    {
        landingTime -= step;
        clash &= soldier.getMove() == Move.STAGGER;
        stopped &= soldier.getMove() == Move.STRIKE || soldier.getMove() == Move.RECOVER;
        final double way = (soldier.getX() - soldier.getPreviousX()) * soldier.getFacing();
        backward = way < 0.0 || backward && way <= 0.0;
        final String before = name;
        final double past = time;
        choose(soldier, step);
        if (!name.equals(before) || isBroken(past))
        {
            player.play(name, before == null ? 0.0 : blend);
        }
        player.setTime(time);
    }

    /**
     * Tells whether the time chosen does not follow the last one: another attack of the same zone, or a weapon drawn
     * back from a guard.
     *
     * @param past The last time.
     * @return {@code true} if a blend must hide it.
     */
    private boolean isBroken(double past)
    {
        final boolean drawn = stopped && time > THROUGH && past < THROUGH;
        return drawn || !round && time < past;
    }

    /**
     * Chooses the animation.
     *
     * @param soldier The soldier.
     * @param step The step, in seconds.
     */
    private void choose(Soldier soldier, double step)
    {
        final Stance stance = Stance.of(soldier.getLoadout());
        final double progress = soldier.getProgress();
        switch (soldier.getMove())
        {
            case WALK -> walk(stance.getWalk(backward), soldier.getStride());
            case JUMP -> set(stance.getHop(), getHop(soldier), FAST, false);
            case WINDUP, STRIKE, RECOVER -> strike(stance, soldier);
            case GUARD -> stretch(stance.getGuard(soldier.getZone(), soldier.hasShield()), 0.0, progress);
            case PARRIED, STAGGER -> stretch(getShock(soldier, stance), SHOCK, progress);
            case EXHAUSTED -> set(stance.getExhausted(), soldier.getMoveTime(), SOFT, true);
            case VICTORY -> set(stance.getVictory(), soldier.getMoveTime(), SOFT, true);
            case FALL -> fall(progress, step);
            default -> rest(stance, soldier.getMoveTime());
        }
    }

    /**
     * Strikes: a special blow has its own animation, at the times of the others.
     *
     * @param stance The grip.
     * @param soldier The soldier.
     */
    private void strike(Stance stance, Soldier soldier)
    {
        final Combo special = soldier.getTechnique().getSpecial();
        final boolean axe = soldier.getLoadout().weapon().isAxe();
        final String attack = special == null ? stance.getAttack(soldier.getZone(), axe) : stance.getSpecial(special);
        set(attack, getAttack(soldier, art.getDuration(attack)), special == null ? FAST : CHAIN, false);
    }

    /**
     * Returns the animation of a soldier that is shaken.
     *
     * @param soldier The soldier.
     * @param stance The grip.
     * @return The name.
     */
    private String getShock(Soldier soldier, Stance stance)
    {
        final boolean thrown = clash || soldier.getMove() == Move.PARRIED;
        return thrown ? stance.getParried() : stance.getStagger(soldier.getZone());
    }

    /**
     * Sets the animation.
     *
     * @param newName The name.
     * @param newTime The time in it.
     * @param newBlend The blend to it.
     * @param newRound {@code true} if its time goes round.
     */
    private void set(String newName, double newTime, double newBlend, boolean newRound)
    {
        name = newName;
        time = newTime;
        blend = newBlend;
        round = newRound;
    }

    /**
     * Stretches an animation over a move.
     *
     * @param newName The name.
     * @param start The time it starts at.
     * @param progress The progress of the move.
     */
    private void stretch(String newName, double start, double progress)
    {
        set(newName, mix(start, art.getDuration(newName), progress), FAST, false);
    }

    /**
     * Walks: a foot is on the ground at the same place as in the rules.
     *
     * @param newName The name.
     * @param stride The part of the stride done, which goes down backward.
     */
    private void walk(String newName, double stride)
    {
        set(newName, (backward ? 1.0 - stride : stride) * art.getDuration(newName), SOFT, true);
    }

    /**
     * Stands, or ends a landing.
     *
     * @param stance The grip.
     * @param seconds The time spent standing.
     */
    private void rest(Stance stance, double seconds)
    {
        if (landingTime > 0.0)
        {
            final double end = art.getDuration(stance.getHop());
            set(stance.getHop(), mix(end, TOUCH, landingTime / LANDING), FAST, false);
        }
        else
        {
            set(stance.getStand(), seconds, SOFT, true);
        }
    }

    /**
     * Falls, then lies: the body meets the ground when the rules say so.
     *
     * @param progress The progress of the fall.
     * @param step The step, in seconds.
     */
    private void fall(double progress, double step)
    {
        final double ground = GROUND[cut == null ? 0 : cut.ordinal() + 1];
        lying = progress < 1.0 ? 0.0 : lying + step;
        set(cut == null ? "fall" : cut.getFall(), ground * progress + lying, FAST, false);
    }

    /**
     * Returns the time in the animation of a hop, from its height.
     *
     * @param soldier The soldier.
     * @return The time.
     */
    private static double getHop(Soldier soldier)
    {
        final double height = Math.min(1.0, soldier.getHeight() / HOP);
        final boolean rising = soldier.getHeight() >= soldier.getPreviousHeight();
        return mix(rising ? LEAVE : TOUCH, TOP, height);
    }

    /**
     * Returns the time in the animation of an attack.
     *
     * @param soldier The soldier.
     * @param end The duration of the animation.
     * @return The time.
     */
    private double getAttack(Soldier soldier, double end)
    {
        final double progress = soldier.getProgress();
        final double windup = soldier.getLoadout().getWindup(soldier.getZone()) * soldier.getTechnique().getTempo();
        return switch (soldier.getMove())
        {
            case WINDUP -> getWindup(progress, windup);
            case STRIKE -> stopped ? CONTACT : mix(CONTACT, THROUGH, progress);
            default -> mix(stopped ? BEHIND : THROUGH, end, progress);
        };
    }

    /**
     * Returns the time in the animation of an attack during its windup.
     *
     * @param progress The progress of the windup.
     * @param duration Its duration, in seconds.
     * @return The time.
     */
    private static double getWindup(double progress, double duration)
    {
        final double start = 1.0 - Math.min(SWING_SHARE, SWING / duration);
        return progress < start ? BACK * progress / start : mix(BACK, CONTACT, (progress - start) / (1.0 - start));
    }

    /**
     * Tells whether a guard stopped the strike of the soldier.
     *
     * @return {@code true} until the soldier has its weapon back.
     */
    boolean isStopped()
    {
        return stopped;
    }

    /**
     * Returns the animation played.
     *
     * @return The name, {@code null} before the first step.
     */
    String getName()
    {
        return name;
    }

    /**
     * Returns the time in the animation.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }

    /**
     * Tells whether the weapon swings, for its trail.
     *
     * @param soldier The soldier.
     * @return {@code true} from the start of the swing to the end of the strike.
     */
    boolean isSwinging(Soldier soldier)
    {
        return switch (soldier.getMove())
        {
            case WINDUP -> time > BACK;
            case STRIKE -> true;
            default -> false;
        };
    }
}
