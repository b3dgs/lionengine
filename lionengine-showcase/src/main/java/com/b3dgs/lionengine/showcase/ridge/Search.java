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

/**
 * The search of a shot by the computer: for each crop it may choose, every angle, the powers scanned then halved
 * between the two that surround a target. A shot whose blast reaches a cart of its own crew is never kept. The work is
 * done in parts, to spread it over many steps.
 *
 * <p>
 * The crops are searched in the order they are preferred, and the search ends with the first one that has a good shot:
 * the pumpkin on a target with much health, the grapes on two targets next to each other or on one with little health,
 * the apple on any, the carrot on a target no arc reaches.
 * </p>
 */
final class Search
{
    /** Angles searched for each crop. */
    private static final int ANGLES = (int) Math.round((Tuning.ANGLE_MOST - 2.0 * Tuning.SEARCH_ANGLE)
                                                       / Tuning.SEARCH_TURN)
                                      + 1;
    /** The step between two powers scanned. */
    private static final double POWER_STEP = (1.0 - Tuning.POWER_LEAST) / (Tuning.SEARCH_POWERS - 1);

    /** The field. */
    private final Field field;
    /** The crops. */
    private final CropTable crops;
    /** The arcs. */
    private final Ballistics ballistics;
    /** The best shot of each crop, in the order they are preferred. */
    private final Solution[] solutions =
    {
        new Solution(Crop.PUMPKIN), new Solution(Crop.GRAPES), new Solution(Crop.APPLE), new Solution(Crop.CARROT)
    };
    /** Tells the crops searched. */
    private final boolean[] used = new boolean[solutions.length];
    /** Tells the targets of the crop being searched. */
    private final boolean[] targets = new boolean[Tuning.CARTS];
    /** The cart that shoots. */
    private Cart cart;
    /** The step of the match, in seconds. */
    private double step;
    /** The units of work done: one is an angle of a crop. */
    private int done;

    /**
     * Creates the search.
     *
     * @param field The field.
     * @param crops The crops.
     */
    Search(Field field, CropTable crops)
    {
        super();

        this.field = field;
        this.crops = crops;
        ballistics = new Ballistics(field, crops);
    }

    /**
     * Starts a search from where a cart is.
     *
     * @param newCart The cart that shoots.
     * @param pouch The crops of its crew.
     * @param full {@code false} to search the apple only.
     * @param stepSeconds The step of the match, in seconds.
     */
    void start(Cart newCart, Pouch pouch, boolean full, double stepSeconds)
    {
        cart = newCart;
        step = stepSeconds;
        done = 0;
        ballistics.refresh();
        for (int i = 0; i < solutions.length; i++)
        {
            final Crop crop = solutions[i].getCrop();
            solutions[i].clear();
            used[i] = crop == Crop.APPLE || full && pouch.has(crop);
        }
    }

    /**
     * Searches up to a part of the whole work.
     *
     * @param part The part, {@code 1} or more to end the search.
     */
    void advance(double part)
    {
        final int units = solutions.length * ANGLES;
        final int wanted = (int) Math.ceil(Math.min(1.0, part) * units);
        while (done < wanted)
        {
            final int index = done / ANGLES;
            if (done % ANGLES == 0)
            {
                used[index] &= getGood(index) == null && prepare(solutions[index].getCrop());
            }
            if (used[index])
            {
                sweep(solutions[index], Tuning.SEARCH_ANGLE + done % ANGLES * Tuning.SEARCH_TURN);
            }
            done++;
        }
    }

    /**
     * Returns the shot chosen.
     *
     * @param most The largest miss of a shot of the apple when no crop has a good one, in meters.
     * @return The shot, {@code null} without any.
     */
    Solution choose(double most)
    {
        final Solution good = getGood(solutions.length);
        Solution chosen = good;
        if (good == null)
        {
            for (final Solution solution : solutions)
            {
                if (solution.getCrop() == Crop.APPLE && solution.getMiss() <= most)
                {
                    chosen = solution;
                }
            }
        }
        return chosen;
    }

    /**
     * Returns the good shot of the first crop that has one.
     *
     * @param count The number of crops looked at.
     * @return The shot, {@code null} without any.
     */
    private Solution getGood(int count)
    {
        Solution good = null;
        for (int i = 0; i < count && good == null; i++)
        {
            if (solutions[i].getMiss() <= Tuning.SHOT_GOOD)
            {
                good = solutions[i];
            }
        }
        return good;
    }

    /**
     * Marks the targets of a crop.
     *
     * @param crop The crop.
     * @return {@code true} with a target.
     */
    private boolean prepare(Crop crop)
    {
        boolean any = false;
        for (final Cart other : field.getCarts().getAll())
        {
            final boolean enemy = other.isAlive() && other.getHealth() > 0 && other.getCrew() != cart.getCrew();
            final boolean target = enemy && isTarget(crop, other);
            targets[other.getIndex()] = target;
            any |= target;
        }
        return any;
    }

    /**
     * Tells whether a crop is worth a shot at an enemy.
     *
     * @param crop The crop.
     * @param enemy The enemy.
     * @return {@code true} if it is a target.
     */
    private boolean isTarget(Crop crop, Cart enemy)
    {
        return switch (crop)
        {
            case PUMPKIN -> enemy.getHealth() > Tuning.PUMPKIN_HEALTH;
            case GRAPES -> enemy.getHealth() <= Tuning.GRAPES_HEALTH || hasFriend(enemy);
            default -> true;
        };
    }

    /**
     * Tells whether another cart of its crew is next to a cart.
     *
     * @param enemy The cart.
     * @return {@code true} if a cluster hurts both.
     */
    private boolean hasFriend(Cart enemy)
    {
        boolean near = false;
        for (final Cart other : field.getCarts().getAll())
        {
            if (other != enemy && other.isAlive() && other.getCrew() == enemy.getCrew())
            {
                final double dx = other.getX() - enemy.getX();
                final double dy = other.getY() - enemy.getY();
                near |= dx * dx + dy * dy <= Tuning.GRAPES_GAP * Tuning.GRAPES_GAP;
            }
        }
        return near;
    }

    /**
     * Searches the powers of an angle.
     *
     * @param solution The best shot of the crop.
     * @param angle The angle, in degrees.
     */
    private void sweep(Solution solution, double angle)
    {
        double before = shoot(solution, angle, Tuning.POWER_LEAST);
        for (int i = 1; i < Tuning.SEARCH_POWERS; i++)
        {
            final double power = Tuning.POWER_LEAST + i * POWER_STEP;
            final double after = shoot(solution, angle, power);
            for (int target = 0; target < targets.length; target++)
            {
                final double x = field.getCarts().getAll()[target].getX();
                if (targets[target] && before < x != after < x)
                {
                    halve(solution, angle, power, before < x, x);
                }
            }
            before = after;
        }
    }

    /**
     * Searches the power that reaches a target between two powers scanned.
     *
     * @param solution The best shot of the crop.
     * @param angle The angle, in degrees.
     * @param power The higher power.
     * @param left {@code true} if the lower power lands on the left of the target.
     * @param x The horizontal place of the target, in meters.
     */
    private void halve(Solution solution, double angle, double power, boolean left, double x)
    {
        double low = power - POWER_STEP;
        double high = power;
        for (int i = 0; i < Tuning.SEARCH_HALVINGS; i++)
        {
            final double middle = (low + high) / 2.0;
            if (shoot(solution, angle, middle) < x == left)
            {
                low = middle;
            }
            else
            {
                high = middle;
            }
        }
    }

    /**
     * Follows a shot and offers it.
     *
     * @param solution The best shot of the crop.
     * @param angle The angle, in degrees.
     * @param power The power.
     * @return Where it ends, horizontal place, in meters.
     */
    private double shoot(Solution solution, double angle, double power)
    {
        ballistics.follow(step, cart, solution.getCrop(), angle, power);
        final double x = ballistics.getBurstX();
        final double y = ballistics.getBurstY();
        final Landing landing = ballistics.getLanding();
        if ((landing == Landing.GROUND || landing == Landing.CART) && isSafe(crops.get(solution.getCrop()), x, y))
        {
            for (int target = 0; target < targets.length; target++)
            {
                if (targets[target])
                {
                    final Cart enemy = field.getCarts().getAll()[target];
                    final double miss = Blasts.getDistance(enemy, x, y);
                    final double cost = Math.max(0.0, miss - Tuning.SHOT_HIT)
                                        + Tuning.POWER_COST * power
                                        + Tuning.DISTANCE_COST * Math.abs(enemy.getX() - cart.getX())
                                        + Tuning.HEALTH_COST * enemy.getHealth();
                    solution.offer(angle, power, miss, cost);
                }
            }
        }
        return x;
    }

    /**
     * Tells whether a burst leaves the crew of the computer whole.
     *
     * @param data The numbers of the crop.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @return {@code true} if none of its carts is within its reach.
     */
    private boolean isSafe(CropData data, double x, double y)
    {
        final double reach = data.getKind() == CropKind.CLUSTER ? Tuning.GRAPES_REACH
                                                                : data.getRadius() * Tuning.BLAST_REACH;
        boolean safe = true;
        for (final Cart own : field.getCarts().getAll())
        {
            if (own.isAlive() && own.getCrew() == cart.getCrew())
            {
                safe &= Blasts.getDistance(own, x, y) >= reach;
            }
        }
        return safe;
    }

    /**
     * Returns the arcs, to follow others from the same place.
     *
     * @return The arcs, over the ground read at the start of the search.
     */
    Ballistics getBallistics()
    {
        return ballistics;
    }
}
