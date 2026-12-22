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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.PropKind;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.traits.CollisionRole;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the props of the level, a moving plank, a lift and a crate, with the solid, platform and pushable objects of
 * the engine (ADR-0210): the fox rides the plank and the lift, pushes the crate and stands on it, and a crate that falls
 * into a pit is removed.
 */
final class PropTest
{
    /** Step of the game, in seconds. */
    private static final double STEP = LevelTest.STEP;
    /** Steps of a second. */
    private static final int SECOND = 60;
    /** Tolerance on a position, in meters. */
    private static final double EPSILON = 1.0e-3;

    /** The assets. */
    private final Assets assets = LevelTest.load();
    /** The stage. */
    private Stage stage;

    /**
     * Creates the test.
     */
    PropTest()
    {
        super();
    }

    /**
     * Starts a game, after the ready pause, with the monsters removed so that nothing disturbs the fox.
     */
    @BeforeEach
    void start()
    {
        stage = new Stage(assets.getLevel());
        stage.start(Tuning.DEFAULT_LIVES, Tuning.MAX_HEALTH);
        steps((int) (Tuning.READY_TIME * SECOND) + 1, 0, false);
        final Query monsters = stage.getActors().getMonsterQuery();
        for (int i = 0; i < monsters.getCount(); i++)
        {
            stage.getActors().getWorld().remove(monsters.getId(i));
        }
        stage.getActors().getWorld().flush();
    }

    /**
     * Releases the assets.
     */
    @AfterEach
    void release()
    {
        assets.release();
    }

    /**
     * Plays steps.
     *
     * @param count The steps.
     * @param move The direction asked.
     * @param jump {@code true} to hold the jump key.
     */
    private void steps(int count, int move, boolean jump)
    {
        for (int i = 0; i < count; i++)
        {
            stage.update(move, jump, STEP);
        }
    }

    /**
     * Returns the first prop of a kind.
     *
     * @param kind The kind.
     * @return The object, {@code -1} if none.
     */
    private long prop(PropKind kind)
    {
        final Query query = stage.getActors().getPropQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            if (stage.getActors().getProps().get(query.getId(i)).getKind() == kind)
            {
                return query.getId(i);
            }
        }
        return -1L;
    }

    /**
     * Returns the position of an object.
     *
     * @param id The object.
     * @return The position.
     */
    private Transformable at(long id)
    {
        return stage.getActors().getTransformables().get(id);
    }

    /**
     * Puts the fox somewhere, still.
     *
     * @param x The horizontal center, in meters.
     * @param bottom The bottom, in meters.
     */
    private void place(double x, double bottom)
    {
        final Transformable fox = at(stage.getActors().getHero());
        final double y = bottom + Tuning.HERO_HEIGHT / 2.0;
        fox.setPosition(x, y);
        fox.setPreviousPosition(x, y);
        stage.getActors().getMovables().get(stage.getActors().getHero()).setVelocity(0.0, 0.0);
    }

    /**
     * Returns the bottom of the fox.
     *
     * @return The bottom, in meters.
     */
    private double foxBottom()
    {
        return at(stage.getActors().getHero()).getY() - Tuning.HERO_HEIGHT / 2.0;
    }

    /**
     * Tells whether the fox stands on something.
     *
     * @return {@code true} if grounded.
     */
    private boolean grounded()
    {
        return stage.getActors().getJumpables().get(stage.getActors().getHero()).isGrounded();
    }

    /**
     * The level has a plank, a lift and a crate, each with the role of its kind, in the layer of the props.
     */
    @Test
    void testPlaced()
    {
        final Actors actors = stage.getActors();
        assertEquals(3, actors.getPropQuery().getCount());
        assertEquals(CollisionRole.PLATFORM, actors.getCollidables().get(prop(PropKind.PLANK)).getRole());
        assertEquals(CollisionRole.SOLID, actors.getCollidables().get(prop(PropKind.LIFT)).getRole());
        assertEquals(CollisionRole.PUSHABLE, actors.getCollidables().get(prop(PropKind.CRATE)).getRole());
        assertEquals(Actors.PROP_LAYER, actors.getCollidables().get(prop(PropKind.CRATE)).getLayer());
        assertEquals(3, assets.getLevel().getPlacements().size());
        assertNull(PropKind.of("monster"));
        assertEquals(PropKind.LIFT, PropKind.of("lift"));
    }

    /**
     * A plank goes left and right over its pit and turns back at the ends of its course; the fox standing on it is
     * carried with it and stays on it.
     */
    @Test
    void testPlank()
    {
        final long plank = prop(PropKind.PLANK);
        final double left = at(plank).getX();
        final double top = at(plank).getY() + at(plank).getHeight() / 2.0;
        place(left, top);
        final double offset = at(stage.getActors().getHero()).getX() - left;
        double right = left;
        double back = Double.POSITIVE_INFINITY;
        for (int i = 0; i < SECOND * 12; i++)
        {
            steps(1, 0, false);
            assertTrue(grounded(), () -> "Fell off the plank");
            assertEquals(top, foxBottom(), EPSILON);
            assertEquals(offset, at(stage.getActors().getHero()).getX() - at(plank).getX(), EPSILON);
            right = Math.max(right, at(plank).getX());
            back = i > SECOND * 4 ? Math.min(back, at(plank).getX()) : back;
        }
        assertTrue(right > left + 4.0);
        assertTrue(back < right - 1.0);
    }

    /**
     * A lift goes up and down its shaft; the fox standing on it rises and falls with it, grounded at each step, and
     * stays under the top of its course.
     */
    @Test
    void testLift()
    {
        final long lift = prop(PropKind.LIFT);
        final double low = at(lift).getY() + at(lift).getHeight() / 2.0;
        place(at(lift).getX(), low);
        double high = low;
        boolean lowered = false;
        for (int i = 0; i < SECOND * 6; i++)
        {
            steps(1, 0, false);
            assertTrue(grounded(), () -> "Left the lift");
            final double top = at(lift).getY() + at(lift).getHeight() / 2.0;
            assertEquals(top, foxBottom(), EPSILON);
            lowered |= high > top + 0.5;
            high = Math.max(high, top);
        }
        assertTrue(high > low + 0.9);
        assertTrue(lowered);
    }

    /**
     * The fox running right pushes a crate along the ground, and stays behind it.
     */
    @Test
    void testPush()
    {
        final long crate = prop(PropKind.CRATE);
        final double start = at(crate).getX();
        place(start - 3.0, 2.0);
        steps(SECOND, 1, false);

        final double fox = at(stage.getActors().getHero()).getX();
        assertTrue(at(crate).getX() > start + 1.0);
        assertTrue(fox + Tuning.HERO_WIDTH / 2.0 <= at(crate).getX() - 0.5 + EPSILON);
        assertEquals(2.0 + 0.5, at(crate).getY(), EPSILON);
    }

    /**
     * Standing on a crate lifts the fox: a jump from its top goes higher than a jump from the ground.
     */
    @Test
    void testStandOnCrate()
    {
        final long crate = prop(PropKind.CRATE);
        final double ground = jumpHeight(-1L);
        final double lifted = jumpHeight(crate);
        assertTrue(lifted > ground + 0.9, () -> "From the crate: " + lifted + ", from the ground: " + ground);
    }

    /**
     * Returns the highest bottom of the fox after a jump from the ground, or from the top of a crate.
     *
     * @param crate The crate to stand on, {@code -1} for the ground.
     * @return The highest bottom of the fox, in meters.
     */
    private double jumpHeight(long crate)
    {
        final double x = at(prop(PropKind.CRATE)).getX() + 3.0;
        final double base = crate < 0L ? 2.0 : 3.0;
        if (crate >= 0L)
        {
            at(crate).setPosition(x, 2.5);
            at(crate).setPreviousPosition(x, 2.5);
        }
        place(x, base);
        steps(SECOND / 4, 0, false);
        assertTrue(grounded());
        assertEquals(base, foxBottom(), EPSILON);
        double top = base;
        for (int i = 0; i < SECOND; i++)
        {
            steps(1, 0, i < 2);
            top = Math.max(top, foxBottom());
        }
        return top;
    }

    /**
     * A crate pushed into a pit falls and is removed with the objects.
     */
    @Test
    void testCrateLost()
    {
        final long crate = prop(PropKind.CRATE);
        at(crate).setPosition(36.5, 2.0);
        at(crate).setPreviousPosition(36.5, 2.0);
        place(10.0, 2.0);
        steps(SECOND * 2, 0, false);

        assertFalse(stage.getActors().getWorld().isAlive(crate));
        assertEquals(2, stage.getActors().getPropQuery().getCount());
    }
}
