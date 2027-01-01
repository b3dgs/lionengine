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
 * done in parts of as many shots, whatever the crops and the targets, so that no step takes much longer than another.
 *
 * <p>
 * The crops are searched in the order they are preferred, and the search ends with the first one that has a good shot:
 * the pumpkin on a target with much health, the grapes on two targets next to each other or on one with little health,
 * the apple on any, the chestnut on any, the carrot on a target no arc reaches. Two of them have a rule of their own:
 * the chestnut also takes the place of a good shot of the apple when its bounces end clearly nearer to a target, and
 * the clod, when nothing would hurt a target much, walls in one with much health that stands in a hollow or at a wall.
 * </p>
 */
final class Search
{
    /** Angles searched for each crop. */
    private static final int ANGLES = (int) Math.round((Tuning.ANGLE_MOST - 2.0 * Tuning.SEARCH_ANGLE)
                                                       / Tuning.SEARCH_TURN)
                                      + 1;
    /** The units of work of a crop: one is a power of an angle. */
    private static final int UNITS = ANGLES * Tuning.SEARCH_POWERS;
    /** The step between two powers scanned. */
    private static final double POWER_STEP = (1.0 - Tuning.POWER_LEAST) / (Tuning.SEARCH_POWERS - 1);

    /** The field. */
    private final Field field;
    /** The crops. */
    private final CropTable crops;
    /** The arcs. */
    private final Ballistics ballistics;
    /** What reads the ground around the targets. */
    private final Scout scout;
    /** The best shot of the apple. */
    private final Solution apple = new Solution(Crop.APPLE);
    /** The best shot of the chestnut. */
    private final Solution chestnut = new Solution(Crop.CHESTNUT);
    /** The best shot of the clod. */
    private final Solution clod = new Solution(Crop.CLOD);
    /** The best shot of each crop, in the order they are preferred. */
    private final Solution[] solutions =
    {
        new Solution(Crop.PUMPKIN),
        new Solution(Crop.GRAPES),
        apple,
        chestnut,
        new Solution(Crop.CARROT),
        clod
    };
    /** Tells the crops searched. */
    private final boolean[] used = new boolean[solutions.length];
    /** Tells the targets of the crop being searched. */
    private final boolean[] targets = new boolean[Tuning.CARTS];
    /** The cart that shoots. */
    private Cart cart;
    /** The step of the match, in seconds. */
    private double step;
    /** The units of work done, those of the crops not searched included. */
    private int done;
    /** The shots followed since the start. */
    private int shots;
    /** Where the shot of the power scanned before ends, horizontal place, in meters. */
    private double before;

    /**
     * Creates the search.
     *
     * @param field The field.
     * @param crops The crops.
     * @param scout What reads the ground around the targets.
     */
    Search(Field field, CropTable crops, Scout scout)
    {
        super();

        this.field = field;
        this.crops = crops;
        this.scout = scout;
        ballistics = new Ballistics(field, crops);
    }

    /**
     * Starts a search from where a cart is.
     *
     * @param newCart The cart that shoots.
     * @param pouch The crops of its crew.
     * @param full {@code false} to search the apple only.
     * @param wall {@code true} if a clod may wall a target in.
     * @param stepSeconds The step of the match, in seconds.
     */
    void start(Cart newCart, Pouch pouch, boolean full, boolean wall, double stepSeconds)
    {
        cart = newCart;
        step = stepSeconds;
        done = 0;
        shots = 0;
        ballistics.refresh();
        for (int i = 0; i < solutions.length; i++)
        {
            final Crop crop = solutions[i].getCrop();
            solutions[i].clear();
            final boolean allowed = full && (crop != Crop.CLOD || wall);
            used[i] = crop == Crop.APPLE || allowed && pouch.has(crop);
        }
    }

    /**
     * Goes on with the search until it ends or has followed some shots. The last power scanned is finished with every
     * target it surrounds: a few shots more may be followed.
     *
     * @param most The shots to follow.
     */
    void advance(int most)
    {
        final int end = shots + most;
        while (!isOver() && shots < end)
        {
            final int index = done / UNITS;
            final int unit = done % UNITS;
            if (unit == 0)
            {
                used[index] &= isWanted(index) && prepare(solutions[index].getCrop());
            }
            if (used[index])
            {
                final int turn = unit / Tuning.SEARCH_POWERS;
                scan(solutions[index],
                     Tuning.SEARCH_ANGLE + turn * Tuning.SEARCH_TURN,
                     unit % Tuning.SEARCH_POWERS);
                done++;
            }
            else
            {
                done += UNITS;
            }
        }
    }

    /**
     * Tells whether the search is over.
     *
     * @return {@code true} once every crop worth it is searched.
     */
    boolean isOver()
    {
        return done >= solutions.length * UNITS;
    }

    /**
     * Returns the number of shots followed since the start, for the tests.
     *
     * @return The number of shots.
     */
    int getShots()
    {
        return shots;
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
        final Solution chosen;
        if (good == apple && chestnut.getMiss() + Tuning.CHESTNUT_GAIN <= apple.getMiss())
        {
            chosen = chestnut;
        }
        else if (good != null)
        {
            chosen = good;
        }
        else if (clod.getMiss() <= Tuning.CLOD_NEAR)
        {
            chosen = clod;
        }
        else
        {
            chosen = apple.getMiss() <= most ? apple : null;
        }
        return chosen;
    }

    /**
     * Tells whether a crop is worth its search after those before it.
     *
     * @param index The place of the crop.
     * @return {@code true} without a better shot before.
     */
    private boolean isWanted(int index)
    {
        final Solution good = getGood(index);
        return switch (solutions[index].getCrop())
        {
            case CHESTNUT -> good == null || good == apple && apple.getMiss() >= Tuning.CHESTNUT_GAIN;
            case CLOD -> good == null && getDamage() <= Tuning.CLOD_DAMAGE;
            default -> good == null;
        };
    }

    /**
     * Returns the most damage of the shots found.
     *
     * @return The damage to the target of the best one, {@code 0} without any.
     */
    private int getDamage()
    {
        int most = 0;
        for (final Solution solution : solutions)
        {
            final Burst burst = crops.get(solution.getCrop()).getBurst();
            if (burst.getPart(solution.getMiss()) > 0.0)
            {
                most = Math.max(most, burst.getDamage(solution.getMiss()));
            }
        }
        return most;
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
            if (solutions[i] != clod && solutions[i].getMiss() <= Tuning.SHOT_GOOD)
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
            case CLOD -> enemy.getHealth() > Tuning.CLOD_HEALTH && scout.isLow(enemy);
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
     * Scans a power of an angle, then the powers between it and the one before for each target they surround.
     *
     * @param solution The best shot of the crop.
     * @param angle The angle, in degrees.
     * @param rank The rank of the power, {@code 0} for the least one.
     */
    private void scan(Solution solution, double angle, int rank)
    {
        final double power = Tuning.POWER_LEAST + rank * POWER_STEP;
        final double after = shoot(solution, angle, power);
        for (int target = 0; rank > 0 && target < targets.length; target++)
        {
            final double x = field.getCarts().getAll()[target].getX();
            if (targets[target] && before < x != after < x)
            {
                halve(solution, angle, power, before < x, x);
            }
        }
        before = after;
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
        shots++;
        ballistics.follow(step, cart, solution.getCrop(), angle, power);
        final double x = ballistics.getBurstX();
        final double y = ballistics.getBurstY();
        if (ballistics.isBursting() && isSafe(crops.get(solution.getCrop()), x, y))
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
        final double reach = switch (data.getKind())
        {
            case CLUSTER -> Tuning.GRAPES_REACH;
            case EARTH -> data.getRadius();
            default -> data.getRadius() * Tuning.BLAST_REACH;
        };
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
