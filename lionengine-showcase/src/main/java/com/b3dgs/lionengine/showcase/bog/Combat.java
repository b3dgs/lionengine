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
package com.b3dgs.lionengine.showcase.bog;

import java.util.Arrays;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The combat of a step (ADR-0272, "Combat"; ADR-0286), slot {@value #SLOT}: the attacks that run, the shots that fly
 * and hit, the bodies that lie.
 *
 * <p>
 * An attack lasts the attack time of its unit; at {@value #LAND} of it a blow lands if the target is still within the
 * range plus {@value #REACH} m, or a shot leaves; the next attack starts once it is over (the minds start it). A shot
 * flies to its target at the speed of its kind, following it while it lives, and always hits it; at a target gone it
 * falls where the target was. A blow or a shot takes {@code max(1, damage - armor)} health. A unit hurt while it rests
 * answers its attacker (a worker too, unless it works), and a unit that fights a building it chose itself turns to a
 * unit that hurts it. A side whose unit or building is hurt is told {@code YOUR BASE IS UNDER ATTACK}, at most once
 * every {@value #ALARM} s. A body lies {@value Body#TIME} s.
 * </p>
 */
final class Combat implements GameSystem
{
    /** Slot of the system: after the collision, before the economy. */
    static final int SLOT = 4500;
    /** Part of the attack time at which a blow lands or a shot leaves. */
    static final double LAND = 0.4;
    /** How far beyond its range a blow still lands, in meters. */
    static final double REACH = 0.3;
    /** Least time between two alarms of a side, in seconds. */
    static final double ALARM = 10.0;
    /** Tolerance of the times, against the sum of the steps. */
    private static final double EPSILON = 1E-9;
    /** The middle of a footprint. */
    private static final double HALF = 0.5;

    /**
     * Returns the damage of a blow or a shot (ADR-0272, "Units and buildings").
     *
     * @param damage The damage of the attacker.
     * @param armor The armor of the target.
     * @return {@code max(1, damage - armor)}.
     */
    static int damage(int damage, int armor)
    {
        return Math.max(1, damage - armor);
    }

    /**
     * Returns the distance from a point to a footprint: {@code 0} inside it.
     *
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @param building The building.
     * @return The distance, in meters.
     */
    static double distance(double x, double y, Building building)
    {
        final int across = building.getKind().getSize();
        final double dx = Math.max(0.0, Math.max(building.getCellX() - x, x - (building.getCellX() + across)));
        final double dy = Math.max(0.0, Math.max(building.getCellY() - y, y - (building.getCellY() + across)));
        return Math.hypot(dx, dy);
    }

    /** The state of the match. */
    private final Realm realm;
    /** The objects. */
    private final Board board;
    /** The deaths and the falls. */
    private final Graves graves;
    /** The minds, for the answers. */
    private final Minds minds;
    /** Time of the last alarm of each side, in seconds. */
    private final double[] alarms = new double[Side.COUNT];
    /** Time of the match, in seconds. */
    private double time;

    /**
     * Creates the combat of a match.
     *
     * @param realm The state of the match.
     * @param minds The minds.
     */
    Combat(Realm realm, Minds minds)
    {
        this.realm = realm;
        this.minds = minds;
        board = realm.getBoard();
        graves = realm.getGraves();
        Arrays.fill(alarms, Double.NEGATIVE_INFINITY);
    }

    /**
     * Returns the combat of a match.
     *
     * @param realm The state of the match.
     * @param minds The minds.
     * @return The combat.
     */
    static Combat create(Realm realm, Minds minds)
    {
        return new Combat(realm, minds);
    }

    /**
     * Tells whether an object can be hurt: a unit alive and not inside a mine, or a building standing.
     *
     * @param board The objects.
     * @param id The object.
     * @return {@code true} if it can be hurt.
     */
    static boolean isTarget(Board board, long id)
    {
        final boolean target;
        if (board.isUnit(id))
        {
            final Unit unit = board.getUnit(id);
            target = !unit.isDead() && !unit.getChore().isHidden();
        }
        else
        {
            target = board.isBuilding(id) && board.getBuilding(id).isStanding();
        }
        return target;
    }

    /**
     * Returns the side of a target.
     *
     * @param board The objects.
     * @param id The target, a unit or a building.
     * @return Its side.
     */
    static int getSide(Board board, long id)
    {
        return board.isUnit(id) ? board.getUnit(id).getSide() : board.getBuilding(id).getSide();
    }

    /**
     * Returns the distance from a point to a target: to its feet for a unit, to its footprint for a building.
     *
     * @param board The objects.
     * @param x The horizontal coordinate of the point, in meters.
     * @param y The vertical coordinate of the point, in meters.
     * @param id The target.
     * @return The distance, in meters.
     */
    static double distance(Board board, double x, double y, long id)
    {
        final double distance;
        if (board.isUnit(id))
        {
            final Transformable position = board.getPosition(id);
            distance = Math.hypot(position.getX() - x, position.getY() - y);
        }
        else
        {
            distance = distance(x, y, board.getBuilding(id));
        }
        return distance;
    }

    @Override
    public void update(double stepSeconds)
    {
        time += stepSeconds;
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Unit unit = board.getUnit(id);
            if (!unit.isDead() && unit.getFight().isStriking())
            {
                attack(id, unit, stepSeconds);
            }
        }
        final Query shots = board.getShots();
        for (int i = 0; i < shots.getCount(); i++)
        {
            fly(shots.getId(i), stepSeconds);
        }
        final Query bodies = board.getBodies();
        for (int i = 0; i < bodies.getCount(); i++)
        {
            if (board.getBody(bodies.getId(i)).age(stepSeconds) >= Body.DURATION)
            {
                board.remove(bodies.getId(i));
            }
        }
    }

    /**
     * Advances the attack of a unit: its blow lands or its shot leaves at {@value #LAND} of its time; it ends at its
     * time.
     *
     * @param id The unit.
     * @param unit Its trait.
     * @param stepSeconds The step, in seconds.
     */
    private void attack(long id, Unit unit, double stepSeconds)
    {
        final Fight fight = unit.getFight();
        final double length = unit.getKind().getAttackTime();
        final double elapsed = fight.advanceAttack(stepSeconds);
        if (!fight.hasStruck() && elapsed >= length * LAND - EPSILON)
        {
            fight.land();
            release(id, unit);
        }
        if (elapsed >= length - EPSILON)
        {
            fight.rest();
        }
    }

    /**
     * Lands the blow or launches the shot of a unit.
     *
     * @param id The unit.
     * @param unit Its trait.
     */
    private void release(long id, Unit unit)
    {
        final Kind kind = unit.getKind();
        final long target = unit.getFight().getTarget();
        final boolean valid = isTarget(board, target);
        final Transformable position = board.getPosition(id);
        final boolean goblin = kind.getFaction() == Faction.GOBLINS;
        if (kind.isDistant())
        {
            realm.getEvents().add(goblin ? Events.SLING : Events.BOW, unit.getSide(), position.getX(), position.getY());
            if (valid)
            {
                final Shot shot = board.addShot(position.getX(), position.getY());
                shot.launch(kind, unit.getSide(), id, target, kind.getDamage());
                aim(shot, target, position.getX(), position.getY());
            }
        }
        else
        {
            realm.getEvents()
                 .add(goblin ? Events.CLEAVER : Events.SWORD, unit.getSide(), position.getX(), position.getY());
            if (valid && distance(board, position.getX(), position.getY(), target) <= kind.getRange() + REACH)
            {
                hurt(target, kind.getDamage(), id, unit.getSide());
            }
        }
    }

    /**
     * Aims a shot at its target: the feet of a unit, the point of a footprint nearest to the shot.
     *
     * @param shot The shot.
     * @param target The target, which can be hurt.
     * @param x The horizontal coordinate of the shot, in meters.
     * @param y The vertical coordinate of the shot, in meters.
     */
    private void aim(Shot shot, long target, double x, double y)
    {
        if (board.isUnit(target))
        {
            final Transformable position = board.getPosition(target);
            shot.aim(position.getX(), position.getY());
        }
        else
        {
            final Building building = board.getBuilding(target);
            final int across = building.getKind().getSize();
            shot.aim(Math.clamp(x, building.getCellX(), building.getCellX() + (double) across),
                     Math.clamp(y, building.getCellY(), building.getCellY() + (double) across));
        }
    }

    /**
     * Flies a shot one step: it follows its target while it can be hurt and hits it when it reaches it; at a target
     * gone, it falls where it flies.
     *
     * @param id The shot.
     * @param stepSeconds The step, in seconds.
     */
    private void fly(long id, double stepSeconds)
    {
        final Shot shot = board.getShot(id);
        final Transformable position = board.getPosition(id);
        final long target = shot.getTarget();
        final boolean alive = isTarget(board, target);
        if (alive)
        {
            aim(shot, target, position.getX(), position.getY());
        }
        final double dx = shot.getAimX() - position.getX();
        final double dy = shot.getAimY() - position.getY();
        final double distance = Math.hypot(dx, dy);
        final double step = shot.getSpeed() * stepSeconds;
        if (distance <= step)
        {
            position.setPosition(shot.getAimX(), shot.getAimY());
            if (alive)
            {
                hurt(target, shot.getDamage(), shot.getShooter(), shot.getSide());
            }
            if (!shot.isArrow())
            {
                realm.getEvents().add(Events.PEBBLE, shot.getSide(), shot.getAimX(), shot.getAimY());
            }
            board.remove(id);
        }
        else
        {
            position.setPosition(position.getX() + dx / distance * step, position.getY() + dy / distance * step);
        }
    }

    /**
     * Hurts a target by a blow or a shot.
     *
     * @param target The target, which can be hurt.
     * @param damage The damage of the attacker.
     * @param attacker The unit that hurt it, perhaps gone.
     * @param side The side of the attacker.
     */
    void hurt(long target, int damage, long attacker, int side)
    {
        if (board.isUnit(target))
        {
            final Unit unit = board.getUnit(target);
            final Transformable position = board.getPosition(target);
            final boolean goblin = unit.getKind().getFaction() == Faction.GOBLINS;
            realm.getEvents()
                 .add(goblin ? Events.HIT_FLESH : Events.HIT_BONE, unit.getSide(), position.getX(), position.getY());
            alarm(unit.getSide(), position.getX(), position.getY());
            if (unit.getKind().isWorker())
            {
                assault(unit.getSide(), position.getX(), position.getY(), attacker);
            }
            if (unit.hurt(damage(damage, unit.getKind().getArmor())) <= 0)
            {
                graves.kill(target, side);
            }
            else
            {
                answer(target, unit, attacker);
            }
        }
        else
        {
            final Building building = board.getBuilding(target);
            final double half = building.getKind().getSize() * HALF;
            final double x = building.getCellX() + half;
            final double y = building.getCellY() + half;
            realm.getEvents().add(Events.HIT_BUILDING, building.getSide(), x, y);
            alarm(building.getSide(), x, y);
            assault(building.getSide(), x, y, attacker);
            if (building.hurt(damage(damage, building.getKind().getArmor())) <= 0)
            {
                graves.fall(target);
            }
        }
    }

    /**
     * Tells a side that an enemy it sees hurt one of its buildings or workers (ADR-0287): its computer player hears it.
     *
     * @param side The side hurt.
     * @param x The horizontal coordinate of the blow, in meters.
     * @param y The vertical coordinate of the blow, in meters.
     * @param attacker The unit that hurt it, perhaps gone.
     */
    private void assault(int side, double x, double y, long attacker)
    {
        if (board.isUnit(attacker) && !board.getUnit(attacker).isDead())
        {
            final Transformable position = board.getPosition(attacker);
            if (realm.getSight().sees(side, position.getX(), position.getY()))
            {
                realm.getEvents().add(Events.ASSAULT, side, x, y);
            }
        }
    }

    /**
     * Makes a unit hurt answer its attacker: when it rests, or when it fights a building it chose itself.
     *
     * @param id The unit hurt.
     * @param unit Its trait.
     * @param attacker The unit that hurt it, perhaps gone.
     */
    private void answer(long id, Unit unit, long attacker)
    {
        final Fight fight = unit.getFight();
        if (board.isUnit(attacker) && !board.getUnit(attacker).isDead() && !minds.isRequested(id))
        {
            fight.hurtBy(attacker);
            final Mind mind = minds.getMind(id);
            final boolean resting = mind == Mind.IDLE;
            final boolean walls = mind == Mind.ATTACK && !fight.isOrdered() && board.isBuilding(fight.getTarget());
            if (resting || walls)
            {
                final Transformable position = board.getPosition(id);
                fight.engage(attacker, position.getX(), position.getY());
                minds.request(id, Mind.ATTACK);
            }
        }
    }

    /**
     * Tells a side that it is attacked, unless it was told less than {@value #ALARM} s before.
     *
     * @param side The side.
     * @param x The horizontal coordinate of the attack, in meters.
     * @param y The vertical coordinate of the attack, in meters.
     */
    private void alarm(int side, double x, double y)
    {
        if (time - alarms[side - 1] >= ALARM)
        {
            alarms[side - 1] = time;
            realm.getEvents().add(Events.UNDER_ATTACK, side, x, y);
        }
    }
}
