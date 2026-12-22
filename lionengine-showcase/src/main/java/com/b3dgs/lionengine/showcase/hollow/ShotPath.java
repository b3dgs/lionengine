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

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayCaster;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What an arrow meets on its way during one step, found by the ray casts of the engine (ADR-0210): the arrow is a
 * point swept along its displacement, so it misses nothing however far it flies in a step.
 *
 * <p>
 * Three kinds of shapes are tested, and the one met first along the way is kept, on a tie a wall, then a barrel, then
 * a monster: the walls ({@link Field#queryWalls(Box, Box[])}: the cells outside the map, the tall tiles and the
 * trunks) by a {@link RayCaster}; the standing barrels, circles of {@value #BARREL_REACH} m around their foot; the
 * living monsters, circles of {@value Tuning#SHOT_RADIUS} m around their feet, {@value #HEAVY_MARGIN} m more for a
 * heavy one, the first of the query on a tie. Allocates nothing once the buffer of the caster fits.
 * </p>
 *
 * @since 11.0.0
 */
public final class ShotPath
{
    /** Distance under which an arrow strikes a barrel, in meters. */
    public static final double BARREL_REACH = 0.35;
    /** What the width of a heavy monster adds to the distance under which an arrow strikes it, in meters. */
    static final double HEAVY_MARGIN = 0.2;

    /** The caster of the rays against the walls. */
    private final RayCaster caster = new RayCaster();
    /** The contact found first so far. */
    private final RayHit hit = new RayHit();
    /** The contact of the shape tested. */
    private final RayHit test = new RayHit();
    /** The box of the wall met. */
    private final Box wallBox = new Box();
    /** The circle of the monster tested. */
    private final Circle body = new Circle();
    /** The objects. */
    private final Realm realm;
    /** The ground. */
    private final Field field;
    /** The walls of the ground, as a shape query. */
    private final ShapeQuery walls;
    /** The barrel met, as a prop. */
    private int barrelMet;
    /** The monster met. */
    private long monsterMet;

    /**
     * Creates the path finder of the arrows of a hunt.
     *
     * @param realm The objects of the hunt and their ground.
     */
    ShotPath(Realm realm)
    {
        this.realm = realm;
        field = realm.getField();
        walls = field::queryWalls;
    }

    /**
     * Finds what an arrow meets first on its way.
     *
     * @param x The horizontal coordinate it leaves from, in meters.
     * @param y The vertical coordinate it leaves from, in meters.
     * @param dx The horizontal part of its way, in meters.
     * @param dy The vertical part of its way, in meters.
     * @return The kind of the first thing met.
     */
    Met trace(double x, double y, double dx, double dy)
    {
        hit.set(1.0, x + dx, y + dy, 0.0, 0.0);
        Met met = Met.NOTHING;
        if (caster.cast(walls, x, y, dx, dy, hit, wallBox))
        {
            met = Met.WALL;
        }
        final int nearest = field.castBarrel(x, y, dx, dy, BARREL_REACH, test);
        if (nearest >= 0 && test.getFraction() < hit.getFraction())
        {
            hit.set(test);
            barrelMet = nearest;
            met = Met.BARREL;
        }
        if (pierce(x, y, dx, dy))
        {
            met = Met.MONSTER;
        }
        return met;
    }

    /**
     * Finds the living monster an arrow meets before the contact found so far.
     *
     * @param x The horizontal coordinate it leaves from, in meters.
     * @param y The vertical coordinate it leaves from, in meters.
     * @param dx The horizontal part of its way, in meters.
     * @param dy The vertical part of its way, in meters.
     * @return {@code true} if a monster is met first.
     */
    private boolean pierce(double x, double y, double dx, double dy)
    {
        final Query query = realm.getMonsterQuery();
        boolean struck = false;
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            if (!realm.getFighter(id).isDead())
            {
                final Transformable place = realm.getPosition(id);
                final double margin = realm.getMonster(id).getKind().isHeavy() ? HEAVY_MARGIN : 0.0;
                body.set(place.getX(), place.getY(), Tuning.SHOT_RADIUS + margin);
                if (Ray.circle(x, y, dx, dy, body, test) && test.getFraction() < hit.getFraction())
                {
                    hit.set(test);
                    monsterMet = id;
                    struck = true;
                }
            }
        }
        return struck;
    }

    /**
     * Returns the part of the way flown before the contact of the last trace.
     *
     * @return The fraction, {@code 1} when nothing was met.
     */
    double getFraction()
    {
        return hit.getFraction();
    }

    /**
     * Returns the barrel met by the last trace.
     *
     * @return The barrel, as a prop; meaningful after {@link Met#BARREL} only.
     */
    int getBarrel()
    {
        return barrelMet;
    }

    /**
     * Returns the monster met by the last trace.
     *
     * @return The monster; meaningful after {@link Met#MONSTER} only.
     */
    long getMonster()
    {
        return monsterMet;
    }

    /**
     * What an arrow meets first on its way.
     */
    enum Met
    {
        /** Nothing: the arrow flies its whole way. */
        NOTHING,
        /** A wall. */
        WALL,
        /** A barrel: {@link ShotPath#getBarrel()}. */
        BARREL,
        /** A monster: {@link ShotPath#getMonster()}. */
        MONSTER
    }
}
