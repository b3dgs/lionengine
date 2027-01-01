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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.hollow.Battle;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Where the soldier swings when played by touch, without a finger over the monsters (ADR-0640).
 *
 * <p>
 * The finger that aims lands anywhere beside the controls. Kept in place, the soldier swings at the monster under it,
 * else at the nearest one within {@value #RANGE} m, else the way it last walked. Slid {@value #WAY} pixels away, the
 * soldier swings the way of the finger from where it landed.
 * </p>
 */
final class TouchAim
{
    /** Distance within which a monster is chosen, in meters. */
    static final double RANGE = 7.0;
    /** Way of the finger from which it gives the direction, in pixels. */
    static final double WAY = 12.0;

    /** Distance of the finger to a monster under it, in meters. */
    private static final double UNDER = 0.8;
    /** Distance of the place aimed at along a direction, in meters. */
    private static final double FAR = 4.0;

    /** Where the finger landed, in pixels. */
    private double landedX;
    /** Where the finger landed, in pixels, Y down. */
    private double landedY;
    /** Last horizontal direction of the walk. */
    private double walkX = 1.0;
    /** Last vertical direction of the walk, positive up. */
    private double walkY;
    /** Horizontal coordinate of the place aimed at, in meters. */
    private double x;
    /** Vertical coordinate of the place aimed at, in meters, on the ground. */
    private double y;

    /**
     * Creates the aim, to the right.
     */
    TouchAim()
    {
        super();
    }

    /**
     * Keeps the way the soldier walks.
     *
     * @param moveX The horizontal move asked, positive to the right.
     * @param moveY The vertical move asked, positive up.
     */
    void walk(double moveX, double moveY)
    {
        if (Double.compare(moveX, 0.0) != 0 || Double.compare(moveY, 0.0) != 0)
        {
            walkX = moveX;
            walkY = moveY;
        }
    }

    /**
     * Finds the place aimed at.
     *
     * @param realm The fighters.
     * @param controls The controls, whose pointer is the finger.
     * @param worldX The horizontal coordinate of the finger, in meters.
     * @param worldY The vertical coordinate of the finger, in meters.
     */
    void update(Realm realm, Controls controls, double worldX, double worldY)
    {
        if (controls.wasPointerPressed())
        {
            landedX = controls.getPointerX();
            landedY = controls.getPointerY();
        }
        final double wayX = controls.getPointerX() - landedX;
        final double wayY = landedY - controls.getPointerY();
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        if (Math.hypot(wayX, wayY) >= WAY)
        {
            toward(soldier, wayX, wayY);
        }
        else if (!find(realm, worldX, worldY - Battle.CHEST, UNDER)
                 && !find(realm, soldier.getX(), soldier.getY(), RANGE))
        {
            toward(soldier, walkX, walkY);
        }
    }

    /**
     * Aims along a direction from the soldier.
     *
     * @param soldier The position of the soldier.
     * @param wayX The horizontal way, not null with the other.
     * @param wayY The vertical way, positive up.
     */
    private void toward(Transformable soldier, double wayX, double wayY)
    {
        final double length = Math.hypot(wayX, wayY);
        x = soldier.getX() + wayX / length * FAR;
        y = soldier.getY() + wayY / length * FAR;
    }

    /**
     * Aims at the living monster nearest to a place.
     *
     * @param realm The fighters.
     * @param fromX The horizontal coordinate of the place, in meters.
     * @param fromY The vertical coordinate of the place, in meters.
     * @param range The farthest it may be, in meters.
     * @return {@code true} if there is one.
     */
    private boolean find(Realm realm, double fromX, double fromY, double range)
    {
        final Query query = realm.getMonsterQuery();
        double nearest = range;
        boolean found = false;
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Transformable monster = realm.getPosition(id);
            final double distance = Math.hypot(monster.getX() - fromX, monster.getY() - fromY);
            if (distance <= nearest && !realm.getFighter(id).isDead())
            {
                nearest = distance;
                x = monster.getX();
                y = monster.getY();
                found = true;
            }
        }
        return found;
    }

    /**
     * Returns the horizontal coordinate of the place aimed at.
     *
     * @return The coordinate, in meters.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the vertical coordinate of the place aimed at.
     *
     * @return The coordinate, in meters, on the ground.
     */
    double getY()
    {
        return y;
    }
}
