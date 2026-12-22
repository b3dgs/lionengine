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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The body of the soldier: it walks, runs and swings as ordered, as far as its endurance allows.
 *
 * <p>
 * Endurance, from {@code 0} to {@value Tuning#MAX_ENDURANCE}: a second of running costs {@value Tuning#RUN_COST}, a
 * swing the effort of the weapon worn. It comes back at {@value Tuning#REGAIN} a second once the soldier neither ran
 * nor swung for {@value Tuning#REGAIN_DELAY} s. A soldier that spends its last endurance is exhausted: it can neither
 * run nor swing until it regained {@value Tuning#RECOVERED}, so it has to walk and keep its distance in the meantime.
 * A swing lasts the time of the weapon worn ({@value Tuning#SWING_TIME} s for the bare hands and the rusty sword, less
 * for a better sword, more for an axe), slows the soldier and lands a third into it, toward the place aimed at when
 * it started; the rules then deal the blow or let the arrow fly ({@link #takeBlow()}). After a swing the soldier rests
 * {@value Tuning#SWING_REST} s and the reload of its weapon: nothing for a blade, a moment for a bow, long for a
 * crossbow. A bow or a crossbow without ammunition does not swing: the order is refused, and asked again
 * {@value Tuning#DRY_WAIT} s later (ADR-0188).
 * </p>
 *
 * <p>
 * A soldier that wears a shield raises it toward the place aimed at while asked ({@link Orders#isGuard()}), once a
 * swing is over: it does not swing nor run then, and walks at {@value Tuning#GUARD_SLOW} of its speed. A blow from
 * the front of the raised shield (within 90 degrees of the side it is raised toward) is weakened, and blocked if the
 * shield was raised at most {@value Tuning#PARRY_WINDOW} s before it lands: a parry ({@link #block(double, double)}).
 * </p>
 *
 * @since 11.0.0
 */
public final class Soldier
{
    /** Shortest move or aim that counts, in meters. */
    private static final double NEAR = 0.01;

    /** Endurance left. */
    private double endurance = Tuning.MAX_ENDURANCE;
    /** {@code true} while exhausted. */
    private boolean exhausted;
    /** Time left before the endurance comes back, in seconds. */
    private double rest;
    /** Time left of the swing, in seconds; not positive when not swinging. */
    private double swing;
    /** Time left before the next swing, in seconds. */
    private double wait;
    /** Duration of the swing started, in seconds. */
    private double span = Tuning.SWING_TIME;
    /** Rest the weapon asks after the swing started, in seconds. */
    private double reload;
    /** Rest given after the last swing of a weapon that reloads, in seconds; {@code 0} for the others. */
    private double loading;
    /** {@code true} once the blow of the swing landed. */
    private boolean landed;
    /** {@code true} if the blow landed in this step, until the rules take it. */
    private boolean blow;
    /** Horizontal part of the aim of the swing, of length one. */
    private double aimX;
    /** Vertical part of the aim of the swing, of length one. */
    private double aimY = -1.0;
    /** {@code true} while running. */
    private boolean running;
    /** {@code true} while the shield is raised. */
    private boolean raised;
    /** Time since the shield was raised, in seconds. */
    private double guardTime;
    /** Horizontal part of the side the shield is raised toward, of length one. */
    private double guardX;
    /** Vertical part of the side the shield is raised toward, of length one. */
    private double guardY = -1.0;
    /** Events of the step. */
    private int events;

    /**
     * Creates a rested soldier.
     */
    public Soldier()
    {
        super();
    }

    /**
     * Rests the soldier for a new hunt.
     */
    public void reset()
    {
        endurance = Tuning.MAX_ENDURANCE;
        exhausted = false;
        rest = 0.0;
        swing = 0.0;
        wait = 0.0;
        span = Tuning.SWING_TIME;
        reload = 0.0;
        loading = 0.0;
        landed = false;
        blow = false;
        aimX = 0.0;
        aimY = -1.0;
        running = false;
        raised = false;
        guardTime = 0.0;
        guardX = 0.0;
        guardY = -1.0;
    }

    /**
     * Moves the soldier by one step as ordered.
     *
     * @param realm The objects.
     * @param arm The weapon worn, and whether a shield is worn.
     * @param orders What the player asks.
     * @param seconds The step, in seconds.
     * @return The events: {@link Events#SWING}, {@link Events#TIRED}, {@link Events#REFUSE} for a bow or a crossbow
     *         without ammunition.
     */
    public int update(Realm realm, Arm arm, Orders orders, double seconds)
    {
        final long id = realm.getSoldier();
        final Fighter fighter = realm.getFighter(id);
        final Movable motion = realm.getMotion(id);
        final double before = endurance;
        events = 0;
        running = false;
        fighter.tick(seconds);
        wait = Math.max(0.0, wait - seconds);
        if (fighter.isDead() || fighter.isStunned())
        {
            swing = 0.0;
            raised = false;
            motion.setVelocity(fighter.getKnockX(), fighter.getKnockY());
        }
        else
        {
            final Transformable position = realm.getPosition(id);
            guard(position, fighter, arm, orders, seconds);
            swing(position, fighter, arm, orders, seconds);
            walk(fighter, motion, orders, seconds);
        }
        breathe(endurance < before, seconds);
        return events;
    }

    /**
     * Stands the soldier still, outside a hunt.
     *
     * @param realm The objects.
     * @param seconds The step, in seconds.
     */
    public void stand(Realm realm, double seconds)
    {
        final long id = realm.getSoldier();
        final Fighter fighter = realm.getFighter(id);
        fighter.tick(seconds);
        realm.getMotion(id).setVelocity(0.0, 0.0);
        swing = 0.0;
        running = false;
        raised = false;
        if (!fighter.isDead())
        {
            fighter.show(Pose.IDLE);
        }
    }

    /**
     * Raises the shield toward the place aimed at, or lowers it: it is raised while asked, once a swing is over, if a
     * shield is worn.
     *
     * @param position The position of the soldier.
     * @param fighter Its fighter.
     * @param arm The weapon worn, and whether a shield is worn.
     * @param orders What the player asks.
     * @param seconds The step, in seconds.
     */
    private void guard(Transformable position, Fighter fighter, Arm arm, Orders orders, double seconds)
    {
        if (orders.isGuard() && arm.hasShield() && swing <= 0.0)
        {
            guardTime = raised ? guardTime + seconds : 0.0;
            raised = true;
            final double dx = orders.getAimX() - position.getX();
            final double dy = orders.getAimY() - position.getY();
            final double length = Math.hypot(dx, dy);
            if (length > NEAR)
            {
                guardX = dx / length;
                guardY = dy / length;
            }
            fighter.face(Facing.of(guardX, guardY));
        }
        else
        {
            raised = false;
        }
    }

    /**
     * Carries the swing on, or starts one if ordered and the shield is lowered.
     *
     * @param position The position of the soldier.
     * @param fighter Its fighter.
     * @param arm The weapon worn.
     * @param orders What the player asks.
     * @param seconds The step, in seconds.
     */
    private void swing(Transformable position, Fighter fighter, Arm arm, Orders orders, double seconds)
    {
        if (swing > 0.0)
        {
            swing -= seconds;
            if (!landed && span - swing >= span * Tuning.SWING_HIT / Tuning.SWING_TIME)
            {
                landed = true;
                blow = true;
            }
            if (swing <= 0.0)
            {
                wait = Tuning.SWING_REST + reload;
                loading = reload > 0.0 ? wait : 0.0;
            }
        }
        else if (orders.isSwing() && wait <= 0.0 && !exhausted && !raised)
        {
            start(position, fighter, arm, orders);
        }
    }

    /**
     * Starts a swing toward the place aimed at, or refuses it when the weapon has nothing to shoot.
     *
     * @param position The position of the soldier.
     * @param fighter Its fighter.
     * @param arm The weapon worn.
     * @param orders What the player asks.
     */
    private void start(Transformable position, Fighter fighter, Arm arm, Orders orders)
    {
        if (arm.isReady())
        {
            final double dx = orders.getAimX() - position.getX();
            final double dy = orders.getAimY() - position.getY();
            final double length = Math.hypot(dx, dy);
            if (length > NEAR)
            {
                aimX = dx / length;
                aimY = dy / length;
            }
            span = arm.getSwing();
            reload = arm.getReload();
            swing = span;
            landed = false;
            spend(arm.getEffort());
            fighter.restart(Pose.ATTACK);
            fighter.face(Facing.of(aimX, aimY));
            if (!arm.isRanged())
            {
                events |= Events.SWING;
            }
        }
        else
        {
            wait = Tuning.DRY_WAIT;
            loading = 0.0;
            events |= Events.REFUSE;
        }
    }

    /**
     * Walks or runs the soldier where ordered.
     *
     * @param fighter Its fighter.
     * @param motion Its velocity.
     * @param orders What the player asks.
     * @param seconds The step, in seconds.
     */
    private void walk(Fighter fighter, Movable motion, Orders orders, double seconds)
    {
        final double length = Math.hypot(orders.getMoveX(), orders.getMoveY());
        final boolean moving = length > NEAR;
        final boolean swinging = swing > 0.0;
        final boolean free = !swinging && !raised;
        running = runs(moving, orders, free);
        if (moving)
        {
            final double scale = speed(swinging) / Math.max(1.0, length);
            motion.setVelocity(orders.getMoveX() * scale, orders.getMoveY() * scale);
        }
        else
        {
            motion.setVelocity(0.0, 0.0);
        }
        if (running)
        {
            spend(Tuning.RUN_COST * seconds);
        }
        if (!swinging)
        {
            fighter.show(moving ? Pose.WALK : Pose.IDLE);
        }
        if (moving && free)
        {
            fighter.face(Facing.of(orders.getMoveX(), orders.getMoveY()));
        }
    }

    /**
     * Tells whether the soldier runs.
     *
     * @param moving {@code true} if a move is asked.
     * @param orders What the player asks.
     * @param free {@code true} if the soldier neither swings nor raises its shield.
     * @return {@code true} if it runs.
     */
    private boolean runs(boolean moving, Orders orders, boolean free)
    {
        return moving && orders.isRun() && !exhausted && free;
    }

    /**
     * Returns the speed of the soldier.
     *
     * @param swinging {@code true} during a swing, which slows it.
     * @return The speed, in meters per second, slowed too while the shield is raised.
     */
    private double speed(boolean swinging)
    {
        double speed = running ? Tuning.RUN_SPEED : Tuning.WALK_SPEED;
        if (swinging)
        {
            speed *= Tuning.SWING_SLOW;
        }
        if (raised)
        {
            speed *= Tuning.GUARD_SLOW;
        }
        return speed;
    }

    /**
     * Spends endurance; the last of it exhausts the soldier.
     *
     * @param cost The endurance spent.
     */
    private void spend(double cost)
    {
        endurance = Math.max(0.0, endurance - cost);
        if (endurance <= 0.0 && !exhausted)
        {
            exhausted = true;
            running = false;
            events |= Events.TIRED;
        }
    }

    /**
     * Gives endurance back after a rest.
     *
     * @param spent {@code true} if endurance was spent in this step.
     * @param seconds The step, in seconds.
     */
    private void breathe(boolean spent, double seconds)
    {
        if (spent)
        {
            rest = Tuning.REGAIN_DELAY;
        }
        else
        {
            rest -= seconds;
            if (rest <= 0.0)
            {
                refresh(Tuning.REGAIN * seconds);
            }
        }
    }

    /**
     * Gives endurance back at once.
     *
     * @param amount The endurance given, kept under {@value Tuning#MAX_ENDURANCE}.
     */
    public void refresh(double amount)
    {
        endurance = Math.min(Tuning.MAX_ENDURANCE, endurance + amount);
        if (endurance >= Tuning.RECOVERED)
        {
            exhausted = false;
        }
    }

    /**
     * Takes the blow that landed in this step.
     *
     * @return {@code true} if the blow of a swing landed, which is then forgotten.
     */
    public boolean takeBlow()
    {
        final boolean struck = blow;
        blow = false;
        return struck;
    }

    /**
     * Tells what the shield does to a blow coming from a side.
     *
     * @param fromX The horizontal part of the way from the soldier to who strikes, of any length.
     * @param fromY The vertical part of the way from the soldier to who strikes, of any length.
     * @return {@link Block#OPEN} if the shield is lowered or the blow comes from behind it, {@link Block#PARRIED} if it
     *         comes from its front at most {@value Tuning#PARRY_WINDOW} s after the raise, {@link Block#GUARDED}
     *         otherwise; a blow from the place of the soldier comes from the front.
     */
    public Block block(double fromX, double fromY)
    {
        Block result = Block.OPEN;
        final double length = Math.hypot(fromX, fromY);
        final boolean front = length <= NEAR || (fromX * guardX + fromY * guardY) / length >= Tuning.GUARD_ARC;
        if (raised && front)
        {
            result = guardTime <= Tuning.PARRY_WINDOW ? Block.PARRIED : Block.GUARDED;
        }
        return result;
    }

    /**
     * Tells whether the shield is raised.
     *
     * @return {@code true} while raised.
     */
    public boolean isGuarding()
    {
        return raised;
    }

    /**
     * Returns the horizontal part of the side the shield is raised toward.
     *
     * @return The part, the side being of length one.
     */
    public double getGuardX()
    {
        return guardX;
    }

    /**
     * Returns the vertical part of the side the shield is raised toward.
     *
     * @return The part, the side being of length one.
     */
    public double getGuardY()
    {
        return guardY;
    }

    /**
     * Returns the endurance left.
     *
     * @return The endurance, from {@code 0} to {@value Tuning#MAX_ENDURANCE}.
     */
    public double getEndurance()
    {
        return endurance;
    }

    /**
     * Tells whether the soldier is exhausted.
     *
     * @return {@code true} while it can neither run nor swing.
     */
    public boolean isExhausted()
    {
        return exhausted;
    }

    /**
     * Tells whether the soldier is running.
     *
     * @return {@code true} while it runs.
     */
    public boolean isRunning()
    {
        return running;
    }

    /**
     * Tells whether the soldier is swinging.
     *
     * @return {@code true} during a swing.
     */
    public boolean isSwinging()
    {
        return swing > 0.0;
    }

    /**
     * Returns how far the swing is.
     *
     * @return The part of the swing done, from {@code 0} at its start to {@code 1}; {@code 0} when not swinging.
     */
    public double getSwingPart()
    {
        return swing > 0.0 ? Math.clamp((span - swing) / span, 0.0, 1.0) : 0.0;
    }

    /**
     * Returns how far the reload of the weapon is.
     *
     * @return The part of the reload done, from {@code 0} right after a shot to {@code 1} once the weapon can shoot
     *         again; {@code 1} for a weapon that does not reload.
     */
    public double getLoading()
    {
        return loading > 0.0 && wait > 0.0 ? 1.0 - wait / loading : 1.0;
    }

    /**
     * Returns the horizontal part of the aim of the last swing.
     *
     * @return The part, the aim being of length one.
     */
    public double getAimX()
    {
        return aimX;
    }

    /**
     * Returns the vertical part of the aim of the last swing.
     *
     * @return The part, the aim being of length one.
     */
    public double getAimY()
    {
        return aimY;
    }

    /**
     * What the shield does to a blow.
     *
     * @since 11.0.0
     */
    public enum Block
    {
        /** Nothing: the shield is lowered, or the blow comes from behind it. */
        OPEN,
        /** The blow comes from the front of the raised shield: weakened. */
        GUARDED,
        /** The blow comes from the front of a shield raised right before it lands: blocked. */
        PARRIED
    }
}
