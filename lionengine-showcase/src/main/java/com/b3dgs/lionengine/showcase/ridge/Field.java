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
 * The field of a match: its world, its ground, its carts and what flies over them, stepped together. Made for one match
 * and left with it.
 */
final class Field
{
    /** What the rules act on. */
    private final Site site;
    /** The carts. */
    private final Carts carts;
    /** The blasts. */
    private final Blasts blasts;
    /** The things that fly. */
    private final FlyingPool pool;
    /** The shots. */
    private final Shots shots;

    /**
     * Creates the field: writes the ground from the seed and puts the carts on it.
     *
     * @param data The data of the game.
     * @param landscape The landscape.
     * @param seed The seed.
     * @param events What happens in a step.
     */
    Field(RidgeData data, Landscape landscape, long seed, Events events)
    {
        super();

        final Ground ground = data.getGround(landscape);
        final CropTable crops = data.getCrops();
        site = Site.create(ground, seed, events);
        carts = new Carts(site);
        blasts = new Blasts(site, carts);
        pool = new FlyingPool(site.space());
        shots = new Shots(site, carts, crops, pool, new Impacts(site, carts, crops, pool, blasts));
        ground.write(landscape, getRandom());
        final double[] places = new double[Tuning.CARTS];
        CartPlaces.find(ground, getRandom(), places);
        carts.enter(places);
        addSystems(crops);
    }

    /**
     * Adds the systems of the game to the world, between those of the engine.
     *
     * @param crops The crops.
     */
    private void addSystems(CropTable crops)
    {
        final Space space = site.space();
        space.getWorld().addSystem(carts::steer, Pipeline.STEER_SLOT);
        space.getWorld().addSystem(new WindSystem(site.wind(), pool, crops));
        space.getWorld().addSystem(stepSeconds -> track(), Pipeline.TRACK_SLOT);
        space.getWorld().addSystem(stepSeconds -> carts.settle(), Pipeline.GROUND_SLOT);
        space.getWorld().addSystem(shots::update, Pipeline.SHOT_SLOT);
        space.getPipeline().addProjectileListener((id, end, x, y, other, effect) -> shots.end(id, end, other));
        space.getPipeline().addContactListener(new Bounces(pool, site.events()));
    }

    /**
     * Keeps the moves of the step, before the collision stops them.
     */
    private void track()
    {
        carts.track();
        shots.track();
    }

    /**
     * Plays a step of the world.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        site.water().update(stepSeconds);
        site.space().getWorld().update(stepSeconds);
        pool.compact();
    }

    /**
     * Tells whether something of a shot still moves: a thing that flies or a cart that threw itself.
     *
     * @return {@code true} while the flight is not over.
     */
    boolean isFlying()
    {
        return pool.getCount() > 0 || carts.isLeaping();
    }

    /**
     * Returns the random source of the world, the only one of a match.
     *
     * @return The random source.
     */
    RandomSource getRandom()
    {
        return site.space().getWorld().getRandomSource();
    }

    /**
     * Returns what the rules act on.
     *
     * @return The world, the ground, the water, the wind and the events.
     */
    Site getSite()
    {
        return site;
    }

    /**
     * Returns the carts.
     *
     * @return The carts.
     */
    Carts getCarts()
    {
        return carts;
    }

    /**
     * Returns the blasts.
     *
     * @return The blasts.
     */
    Blasts getBlasts()
    {
        return blasts;
    }

    /**
     * Returns the things that fly.
     *
     * @return The pool.
     */
    FlyingPool getPool()
    {
        return pool;
    }

    /**
     * Returns the shots.
     *
     * @return The shots.
     */
    Shots getShots()
    {
        return shots;
    }
}
