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
package com.b3dgs.lionengine.examples.traits;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.ProjectileEnd;
import com.b3dgs.lionengine.traits.ProjectileSystem;

/**
 * Projectiles of the standard {@code Projectile} trait and system (REQ-STD-025, ADR-0428), headless.
 *
 * <p>
 * Three shots leave the left of a range at once. The first, {@code aimed} under a gravity of {@value #GRAVITY} m/s²,
 * is aimed at a target box of {@value #TARGET_SIZE} m at ({@value #TARGET_X}, {@value #TARGET_Y}) with a speed of
 * {@value #AIMED_SPEED} m/s: the system gives it the lower of the two arcs at that speed through the target, and it
 * ends on it ({@code HIT_OBJECT}). The second is fired straight right, under the target, at {@value #FAST_SPEED} m/s:
 * it ends on a wall of solid shapes at {@value #WALL_X} m ({@code HIT_TILE}). The third is fired up and right with a
 * life of {@value #SHORT_LIFE} s: it ends in the air ({@code EXPIRED}). Each shot has the id of its effect; the system
 * reports the end of each with its reason, its position and its effect id, in ascending ID, then removes the shot; the
 * game creates the effect (ADR-0428 decision 1), here a point that lives {@value #EFFECT_LIFE} s at the end.
 * </p>
 *
 * <p>
 * The wiring: the system is added at its slot between the collision and the lifetime, and as a collision listener and
 * a tile contact listener of the collision, from which it learns the hits and the contacts of each step. The shots are
 * swept and not triggers, so the collision reports their contacts with the wall.
 * </p>
 *
 * @since 11.0.0
 */
public final class ProjectileExample
{
    /** The step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** The steps of {@link #run(Log)}: a second and a half. */
    public static final int STEPS = 90;
    /** The gravity of the aimed shot, in meters per second squared. */
    public static final double GRAVITY = -9.81;
    /** The speed of the aimed shot, in meters per second. */
    public static final double AIMED_SPEED = 15.0;
    /** The speed of the other shots, in meters per second. */
    public static final double FAST_SPEED = 30.0;
    /** The center X of the target, in meters. */
    public static final double TARGET_X = 12.0;
    /** The center Y of the target, in meters. */
    public static final double TARGET_Y = 4.0;
    /** The side of the target, in meters. */
    public static final double TARGET_SIZE = 1.0;
    /** The left side of the wall, in meters. */
    public static final double WALL_X = 20.0;
    /** The life of the short shot, in seconds. */
    public static final double SHORT_LIFE = 0.3;
    /** The life of an effect, in seconds. */
    public static final double EFFECT_LIFE = 0.5;
    /** The effect of the aimed shot. */
    public static final String SPARK = "examples:spark";
    /** The effect of the straight shot. */
    public static final String DUST = "examples:dust";
    /** The effect of the short shot. */
    public static final String PUFF = "examples:puff";

    /** The height of the aimed shot, in meters. */
    public static final double AIMED_Y = 1.0;
    /** The height of the straight shot, in meters. */
    public static final double STRAIGHT_Y = 2.0;
    /** The height of the short shot, in meters. */
    public static final double BRIEF_Y = 6.0;

    /** The thickness of the wall, in meters. */
    private static final double WALL_WIDTH = 1.0;
    /** The height of the wall, in meters. */
    private static final double WALL_HEIGHT = 10.0;
    /** The wall. */
    private static final Box WALL = new Box(WALL_X + WALL_WIDTH / 2.0, WALL_HEIGHT / 2.0, WALL_WIDTH, WALL_HEIGHT);

    /** The world. */
    private final ProjectileWorld range = new ProjectileWorld();
    /** The projectiles. */
    private final ProjectileSystem projectiles;
    /** The ends reported, in order. */
    private final List<End> ends = new ArrayList<>();
    /** The aimed shot. */
    private final long aimed;
    /** The straight shot. */
    private final long straight;
    /** The short shot. */
    private final long brief;
    /** The target. */
    private final long target;
    /** The effects created. */
    private int effects;

    /**
     * Creates the range: the target, the three shots fired, the systems.
     */
    public ProjectileExample()
    {
        target = range.target(TARGET_X, TARGET_Y, TARGET_SIZE);
        aimed = range.shot(0.0, AIMED_Y, AIMED_SPEED, SPARK);
        straight = range.shot(0.0, STRAIGHT_Y, FAST_SPEED, DUST);
        brief = range.shot(0.0, BRIEF_Y, FAST_SPEED, PUFF);
        range.gravities.add(aimed).setAcceleration(GRAVITY);
        range.lifetimes.add(brief).setDuration(SHORT_LIFE);
        final CollisionSystem collision = new CollisionSystem(range.world,
                                                              range.transformables,
                                                              range.collidables,
                                                              range.movables,
                                                              range.jumpables,
                                                              ProjectileExample::queryWall);
        projectiles = new ProjectileSystem(range.world,
                                           range.transformables,
                                           range.movables,
                                           range.gravities,
                                           range.lifetimes,
                                           range.projectiles);
        collision.addListener(projectiles);
        collision.addTileContactListener(projectiles);
        projectiles.addListener(this::onEnd);
        range.world.addSystem(collision, CollisionSystem.SLOT);
        range.world.addSystem(projectiles, ProjectileSystem.SLOT);
        range.world.flush();

        range.projectiles.get(aimed).setAimed(true);
        projectiles.aim(aimed, TARGET_X, TARGET_Y);
        projectiles.fire(straight, 1.0, 0.0);
        projectiles.fire(brief, 1.0, 1.0);
    }

    /**
     * Runs the example: {@link #STEPS} steps, then logs the ends.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the ends.
     * @return The example after the steps.
     */
    public static ProjectileExample run(Log log)
    {
        final ProjectileExample example = new ProjectileExample();
        for (int i = 0; i < STEPS; i++)
        {
            example.step();
        }
        final List<End> ends = example.getEnds();
        for (int i = 0; i < ends.size(); i++)
        {
            final End end = ends.get(i);
            log.log(LogLevel.INFO, "Shot ended: " + end.end() + " with " + end.effect() + " at x", end.x());
        }
        log.log(LogLevel.INFO, "Effects created:", example.getEffects());
        return example;
    }

    /**
     * Plays one step.
     */
    public void step()
    {
        range.world.update(STEP_SECONDS);
    }

    /**
     * Returns the ends reported.
     *
     * @return The ends, in order; unmodifiable.
     */
    public List<End> getEnds()
    {
        return List.copyOf(ends);
    }

    /**
     * Returns the effects the game created.
     *
     * @return The number of effects.
     */
    public int getEffects()
    {
        return effects;
    }

    /**
     * Returns the aimed shot.
     *
     * @return The ID.
     */
    public long getAimed()
    {
        return aimed;
    }

    /**
     * Returns the straight shot.
     *
     * @return The ID.
     */
    public long getStraight()
    {
        return straight;
    }

    /**
     * Returns the short shot.
     *
     * @return The ID.
     */
    public long getBrief()
    {
        return brief;
    }

    /**
     * Returns the target.
     *
     * @return The ID.
     */
    public long getTarget()
    {
        return target;
    }

    /**
     * Tells whether an object is alive.
     *
     * @param id The ID.
     * @return {@code true} if alive.
     */
    public boolean isAlive(long id)
    {
        return range.world.isAlive(id);
    }

    /**
     * Records an end and creates its effect, as a game does.
     *
     * @param id The projectile.
     * @param end Why it ended.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param other The object hit.
     * @param effect The id of the effect.
     */
    private void onEnd(long id, ProjectileEnd end, double x, double y, long other, String effect)
    {
        ends.add(new End(id, end, x, y, other, effect));
        if (effect != null)
        {
            range.effect(x, y, EFFECT_LIFE);
            effects++;
        }
    }

    /**
     * The solid shapes of the example: the wall alone.
     *
     * @param area The queried area.
     * @param results The boxes receiving the shapes overlapping the area.
     * @return The number of shapes overlapping the area, {@code 0} or {@code 1}.
     */
    private static int queryWall(Box area, Box[] results)
    {
        int count = 0;
        if (WALL.overlaps(area))
        {
            if (results.length > 0)
            {
                results[0].set(WALL);
            }
            count = 1;
        }
        return count;
    }

    /**
     * An end reported.
     *
     * @param id The projectile.
     * @param end Why it ended.
     * @param x The horizontal position at its end, in meters.
     * @param y The vertical position at its end, in meters.
     * @param other The object hit, {@link ProjectileSystem#NO_OBJECT} for none.
     * @param effect The id of its effect.
     * @since 11.0.0
     */
    public record End(long id, ProjectileEnd end, double x, double y, long other, String effect)
    {
        // Data only
    }
}
