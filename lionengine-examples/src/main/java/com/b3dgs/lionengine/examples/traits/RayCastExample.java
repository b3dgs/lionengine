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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A ball pit watched by a guard: round objects and the ray cast of objects with the standard {@code Collidable} trait
 * and {@code Collision} system (REQ-STD-014, REQ-STD-015, ADR-0210).
 *
 * <p>
 * Seven balls, circle collidables of radius {@link #BALL_RADIUS}, lie in a pit at {@code y = 0.5}, side by side, each
 * touching the next one: circles that only touch are not a pair, so the step finds no pair. The guard's eye is at
 * {@code (0, 1.5)}, a glass pane stands at {@code x = 9}, the target, a ball too, at {@code (12, 1.5)}. A look is a ray
 * from the eye to the target, cast after a step: with the mask of the balls and the target it passes the glass (its
 * layer is not in the mask) over the pit and meets the target; a shot, with every layer, meets the glass. When a ball
 * jumps to {@code (6, 1.5)}, the next step finds it in the line of sight: the look meets it, at the fraction
 * {@code 5.5 / 12} of the ray. Headless; {@link #run(Log)} logs what the guard sees.
 * </p>
 *
 * @since 11.0.0
 */
public final class RayCastExample
{
    /** The step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** The radius of a ball, in meters. */
    public static final double BALL_RADIUS = 0.5;
    /** The number of balls in the pit. */
    public static final int BALLS = 7;
    /** The center X of the first ball, in meters. */
    public static final double FIRST_BALL_X = 2.0;
    /** The height of the balls in the pit, in meters. */
    public static final double PIT_Y = 0.5;
    /** The eye of the guard, X, in meters. */
    public static final double EYE_X = 0.0;
    /** The eye of the guard, Y, in meters. */
    public static final double EYE_Y = 1.5;
    /** The X of the glass pane, in meters. */
    public static final double GLASS_X = 9.0;
    /** The thickness of the glass pane, in meters. */
    public static final double GLASS_WIDTH = 0.1;
    /** The height of the glass pane, in meters. */
    public static final double GLASS_HEIGHT = 3.0;
    /** The X of the target, in meters. */
    public static final double TARGET_X = 12.0;
    /** The layer of the balls. */
    public static final int BALL_LAYER = 1;
    /** The layer of the target. */
    public static final int TARGET_LAYER = 2;
    /** The layer of the glass. */
    public static final int GLASS_LAYER = 4;
    /** The mask of a look: the balls and the target, not the glass. */
    public static final int LOOK_MASK = BALL_LAYER | TARGET_LAYER;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The collision system. */
    private final CollisionSystem collision = new CollisionSystem(world, transformables, collidables);
    /** The hit of the last cast. */
    private final RayHit hit = new RayHit();
    /** The balls of the pit. */
    private final long[] pitBalls = new long[BALLS];
    /** The glass pane. */
    private final long glass;
    /** The target. */
    private final long target;

    /**
     * Creates the pit, the glass and the target.
     */
    public RayCastExample()
    {
        for (int i = 0; i < BALLS; i++)
        {
            pitBalls[i] = ball(FIRST_BALL_X + i * BALL_RADIUS * 2.0, PIT_Y, BALL_LAYER);
        }
        glass = world.create();
        transformables.add(glass).setPosition(GLASS_X, EYE_Y);
        final Collidable pane = collidables.add(glass);
        pane.setSize(GLASS_WIDTH, GLASS_HEIGHT);
        pane.setLayer(GLASS_LAYER);
        target = ball(TARGET_X, EYE_Y, TARGET_LAYER);
        world.addSystem(collision, CollisionSystem.SLOT);
        world.flush();
    }

    /**
     * Runs the example: a step, a look and a shot, then a ball jumps into the line of sight, a step and a look.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the casts.
     * @return The example after the last cast.
     */
    public static RayCastExample run(Log log)
    {
        final RayCastExample pit = new RayCastExample();
        pit.step();
        log.log(LogLevel.INFO, "Pairs:", pit.getPairCount());
        log.log(LogLevel.INFO, "Look meets, before the jump:", pit.look(LOOK_MASK));
        log.log(LogLevel.INFO, "Shot meets:", pit.look(Collidable.ALL_LAYERS));
        pit.jump(BALLS / 2, TARGET_X / 2.0, EYE_Y);
        pit.step();
        log.log(LogLevel.INFO, "Look meets, after the jump:", pit.look(LOOK_MASK));
        log.log(LogLevel.INFO, "At fraction:", pit.getHit().getFraction());
        return pit;
    }

    /**
     * Plays one step: the collision finds the pairs and keeps the shapes the casts test.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Casts the ray from the eye to the target against the objects of the last step.
     *
     * @param mask The layers the ray meets.
     * @return The nearest object met, {@link CollisionSystem#NO_OBJECT} if none.
     */
    public long look(int mask)
    {
        return collision.castRay(EYE_X, EYE_Y, TARGET_X - EYE_X, 0.0, mask, hit);
    }

    /**
     * Moves a ball, met from the next step.
     *
     * @param index The ball, in [0, {@link #BALLS}).
     * @param x The new center X, in meters.
     * @param y The new center Y, in meters.
     */
    public void jump(int index, double x, double y)
    {
        transformables.get(pitBalls[index]).setPosition(x, y);
    }

    /**
     * Returns the hit of the last cast that met an object.
     *
     * @return The hit, reused.
     */
    public RayHit getHit()
    {
        return hit;
    }

    /**
     * Returns the number of overlapping pairs of the last step.
     *
     * @return The pairs.
     */
    public int getPairCount()
    {
        return collision.getPairCount();
    }

    /**
     * Returns a ball.
     *
     * @param index The ball, in [0, {@link #BALLS}).
     * @return The object ID.
     */
    public long getBall(int index)
    {
        return pitBalls[index];
    }

    /**
     * Returns the glass pane.
     *
     * @return The object ID.
     */
    public long getGlass()
    {
        return glass;
    }

    /**
     * Returns the target.
     *
     * @return The object ID.
     */
    public long getTarget()
    {
        return target;
    }

    /**
     * Creates a ball.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param layer The layer.
     * @return The object ID.
     */
    private long ball(double x, double y, int layer)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        final Collidable collidable = collidables.add(id);
        collidable.setRadius(BALL_RADIUS);
        collidable.setLayer(layer);
        return id;
    }
}
