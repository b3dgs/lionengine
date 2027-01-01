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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.RandomSource;

/**
 * The computer: it plays the turns of its crews through the commands of a person. It thinks, drives if it chose to,
 * turns its barrel, charges and releases; the spread of its skill is drawn from the random source of the world, so the
 * same match gives the same shots.
 *
 * <p>
 * It drives to a supply crate it can reach, or away from the tide to a higher ground, before it searches a shot. With
 * no shot that hurts, it may wall a target in with a clod, once in a match for each crew. With no fair shot, it leaps
 * out of a pit, else it drives to a higher ground and takes the best shot from there.
 * </p>
 */
final class Gunner
{
    /** Draws summed for a normal one: their sum has a variance of {@code 1}. */
    private static final int DRAWS = 12;

    /** The field. */
    private final Field field;
    /** The search of a shot. */
    private final Search search;
    /** The leap out of a pit. */
    private final Escape escape;
    /** Where it drives. */
    private final Scout scout;
    /** What it asks. */
    private final Command command = new Command();
    /** What it does. */
    private Plan plan = Plan.THINK;
    /** Tells the crews that threw a clod to wall a target in. */
    private final boolean[] walled = new boolean[Tuning.CREWS];
    /** The skill. */
    private Skill skill = Skill.NORMAL;
    /** The cart that plays. */
    private Cart cart;
    /** The crops of its crew. */
    private Pouch pouch;
    /** Time since the start of what it does, in seconds. */
    private double time;
    /** Tells whether the search is started. */
    private boolean searching;
    /** Tells whether the cart drove in the turn. */
    private boolean driven;
    /** Where the cart drives, {@link Scout#NOWHERE} if it does not. */
    private double goal;
    /** Where the cart was at the last step of its drive, in meters. */
    private double before;
    /** The crop it shoots. */
    private Crop crop;
    /** The angle it shoots at, in degrees. */
    private double angle;
    /** The power it shoots at. */
    private double power;

    /**
     * Creates the computer.
     *
     * @param field The field of the match.
     * @param crops The crops.
     */
    Gunner(Field field, CropTable crops)
    {
        super();

        this.field = field;
        scout = new Scout(field);
        search = new Search(field, crops, scout);
        escape = new Escape(field, search.getBallistics());
    }

    /**
     * Starts a turn.
     *
     * @param newSkill How well it plays.
     * @param newCart The cart that plays.
     * @param newPouch The crops of its crew.
     */
    void start(Skill newSkill, Cart newCart, Pouch newPouch)
    {
        skill = newSkill;
        cart = newCart;
        pouch = newPouch;
        driven = false;
        goal = Scout.NOWHERE;
        command.clear();
        enter(Plan.THINK);
    }

    /**
     * Plays a step.
     *
     * @param stepSeconds The step, in seconds.
     * @param charged The power charged so far.
     * @return What it asks.
     */
    Command play(double stepSeconds, double charged)
    {
        command.clear();
        time += stepSeconds;
        switch (plan)
        {
            case DRIVE -> drive();
            case CALM -> calm();
            case TURN -> turn(stepSeconds);
            case CHARGE -> charge(stepSeconds, charged);
            default -> think(stepSeconds);
        }
        return command;
    }

    /**
     * Goes on to something else.
     *
     * @param next What it does.
     */
    private void enter(Plan next)
    {
        plan = next;
        time = 0.0;
        searching = false;
    }

    /**
     * Thinks: chooses a drive, or searches a shot from the next step on.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void think(double stepSeconds)
    {
        if (!searching)
        {
            searching = true;
            goal = driven ? Scout.NOWHERE : chooseGoal();
            search.start(cart, pouch, skill.isFull(), !walled[cart.getCrew()], stepSeconds);
        }
        else if (Double.isNaN(goal))
        {
            search.advance(Tuning.SEARCH_SHOTS);
            if (time >= Tuning.THINK_TIME && search.isOver())
            {
                decide(stepSeconds);
            }
        }
        else if (time >= Tuning.THINK_TIME)
        {
            startDrive();
        }
    }

    /**
     * Chooses where to drive before any shot: away from the tide, or to a supply crate.
     *
     * @return The horizontal place, in meters, {@link Scout#NOWHERE} to stay.
     */
    private double chooseGoal()
    {
        final double water = field.getSite().water().getLevel();
        final double chosen;
        if (water > Tuning.WATER_REST && cart.getFeet() < water + Tuning.FLOOD_HEIGHT)
        {
            chosen = scout.findHigher(cart);
        }
        else if (skill.isFull())
        {
            chosen = scout.findCrate(cart);
        }
        else
        {
            chosen = Scout.NOWHERE;
        }
        return chosen;
    }

    /**
     * Decides what to do with the shots found.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void decide(double stepSeconds)
    {
        final Solution shot = search.choose(driven ? Double.MAX_VALUE : Tuning.SHOT_FAIR);
        if (shot != null)
        {
            aim(shot);
        }
        else if (skill.isFull() && pouch.has(Crop.BEAN) && scout.isPit(cart) && escape.find(cart, stepSeconds))
        {
            aim(Crop.BEAN, escape.getAngle(), escape.getPower());
        }
        else
        {
            goal = driven ? Scout.NOWHERE : scout.findHigher(cart);
            driven = true;
            if (Double.isNaN(goal))
            {
                shootAnyway();
            }
            else
            {
                startDrive();
            }
        }
    }

    /**
     * Shoots with nothing better to do: the best arc found, or one over the side of the middle of the map.
     */
    private void shootAnyway()
    {
        final Solution best = search.choose(Double.MAX_VALUE);
        if (best == null)
        {
            final boolean right = cart.getX() < Tuning.WIDTH / 2.0;
            aim(Crop.APPLE, right ? Tuning.ANGLE_START : Tuning.ANGLE_MOST - Tuning.ANGLE_START, 1.0);
        }
        else
        {
            aim(best);
        }
    }

    /**
     * Aims a shot found, spread by the skill.
     *
     * @param shot The shot.
     */
    private void aim(Solution shot)
    {
        walled[cart.getCrew()] |= shot.getCrop() == Crop.CLOD;
        aim(shot.getCrop(),
            shot.getAngle() + draw() * skill.getAngleSpread(),
            shot.getPower() * (1.0 + draw() * skill.getPowerSpread()));
    }

    /**
     * Aims a shot.
     *
     * @param newCrop The crop.
     * @param newAngle The angle, in degrees.
     * @param newPower The power.
     */
    private void aim(Crop newCrop, double newAngle, double newPower)
    {
        crop = newCrop;
        angle = Math.clamp(newAngle, 0.0, Tuning.ANGLE_MOST);
        power = Math.clamp(newPower, Tuning.POWER_LEAST, 1.0);
        enter(Plan.TURN);
    }

    /**
     * Draws a number around {@code 0} from the random source of the world.
     *
     * @return The number, nearly normal, its standard deviation {@code 1}.
     */
    private double draw()
    {
        final RandomSource random = field.getRandom();
        double sum = 0.0;
        for (int i = 0; i < DRAWS; i++)
        {
            sum += random.nextDouble();
        }
        return sum - DRAWS / 2.0;
    }

    /**
     * Starts to drive to the goal.
     */
    private void startDrive()
    {
        driven = true;
        before = cart.getX();
        enter(Plan.DRIVE);
    }

    /**
     * Drives to the goal, until it is there, stopped, or without fuel.
     */
    private void drive()
    {
        final double x = cart.getX();
        if (Math.abs(x - before) > 0.0)
        {
            time = 0.0;
        }
        before = x;
        if (Math.abs(goal - x) < Tuning.GOAL_NEAR || time > Tuning.STUCK_TIME || cart.getFuel() <= 0.0)
        {
            enter(Plan.CALM);
        }
        else
        {
            command.setDrive(goal < x ? -1 : 1);
        }
    }

    /**
     * Waits for the cart to rest after its drive, then thinks again.
     */
    private void calm()
    {
        if (cart.isResting() || time > Tuning.CALM_TIME)
        {
            enter(Plan.THINK);
        }
    }

    /**
     * Chooses the crop and turns the barrel at its speed.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void turn(double stepSeconds)
    {
        command.setCrop(crop);
        final double left = angle - cart.getAngle();
        if (Math.abs(left) > Tuning.TURN_SPEED * stepSeconds)
        {
            command.setTurn(left < 0.0 ? -1 : 1);
        }
        else
        {
            command.setAngle(angle);
            enter(Plan.CHARGE);
        }
    }

    /**
     * Holds the charge up to the step nearest to the power, then releases it.
     *
     * @param stepSeconds The step, in seconds.
     * @param charged The power charged so far.
     */
    private void charge(double stepSeconds, double charged)
    {
        final double rise = (1.0 - Tuning.POWER_LEAST) / Tuning.CHARGE_TIME * stepSeconds;
        command.setCharge(charged + rise / 2.0 < power);
    }
}
