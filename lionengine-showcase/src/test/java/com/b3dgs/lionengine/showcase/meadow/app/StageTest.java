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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.HeroSystem;
import com.b3dgs.lionengine.showcase.meadow.Kind;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tiles;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the rules of a stage on the real level: the ready pause, the stomp and its chain, the hit and its knock
 * back, the lives, the pits, the game over, the coins and the extra life, the bonus blocks and the bricks, the hearts,
 * the den, the jump cut short, and the moves of the monsters (ADR-0133); the fox and a hedgehog walking up and down
 * the hill of slope tiles (REQ-STD-018, ADR-0268).
 */
final class StageTest
{
    /** Step of the game, in seconds. */
    private static final double STEP = LevelTest.STEP;
    /** Steps of a second. */
    private static final int SECOND = 60;
    /** Bottom of the fox standing on the ground of the start, in meters. */
    private static final double GROUND = 2.0;
    /** Width of the hill, in tiles. */
    private static final int HILL_WIDTH = 5;
    /** Greatest distance of a walker of the hill from its surface, in meters. */
    private static final double ON_SURFACE = 1.0E-9;

    /**
     * Returns the height of the ground under a point of the stretch of the hill: the flat ground, then the 45-degree
     * rise of the first column of the hill, its flat top of two columns, and its descent of one meter over two columns.
     *
     * @param x The horizontal coordinate of the point, in meters.
     * @return The height of the ground, in meters.
     */
    private static double surface(double x)
    {
        final double into = x - LevelTest.HILL;
        final double height;
        if (into < 0.0 || into >= HILL_WIDTH)
        {
            height = GROUND;
        }
        else if (into < 1.0)
        {
            height = GROUND + into;
        }
        else if (into < 3.0)
        {
            height = GROUND + 1.0;
        }
        else
        {
            height = GROUND + 1.0 - (into - 3.0) / 2.0;
        }
        return height;
    }

    /** The assets. */
    private final Assets assets = LevelTest.load();
    /** The stage. */
    private Stage stage;

    /**
     * Creates the test.
     */
    StageTest()
    {
        super();
    }

    /**
     * Starts a game of three lives and three health, after the ready pause.
     */
    @BeforeEach
    void start()
    {
        stage = new Stage(assets.getLevel());
        stage.start(Tuning.DEFAULT_LIVES, Tuning.DEFAULT_HEALTH);
        assertEquals(StageState.READY, stage.getState());
        steps((int) (Tuning.READY_TIME * SECOND) + 1, 0, false);
        assertEquals(StageState.PLAYING, stage.getState());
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
     * @return The events of all the steps.
     */
    private int steps(int count, int move, boolean jump)
    {
        int events = 0;
        for (int i = 0; i < count; i++)
        {
            stage.update(move, jump, STEP);
            events |= stage.getEvents();
        }
        return events;
    }

    /**
     * Plays steps until an event or a number of steps.
     *
     * @param event The event.
     * @param move The direction asked.
     * @return The events of all the steps.
     */
    private int until(int event, int move)
    {
        int events = 0;
        for (int i = 0; i < SECOND * 5 && (events & event) == 0; i++)
        {
            stage.update(move, false, STEP);
            events |= stage.getEvents();
        }
        return events;
    }

    /**
     * Returns the position of the fox.
     *
     * @return The position.
     */
    private Transformable fox()
    {
        return stage.getActors().getTransformables().get(stage.getActors().getHero());
    }

    /**
     * Returns the velocity of the fox.
     *
     * @return The velocity.
     */
    private Movable foxVelocity()
    {
        return stage.getActors().getMovables().get(stage.getActors().getHero());
    }

    /**
     * Puts the fox somewhere, still.
     *
     * @param x The horizontal center, in meters.
     * @param bottom The bottom, in meters.
     */
    private void place(double x, double bottom)
    {
        final double y = bottom + Tuning.HERO_HEIGHT / 2.0;
        fox().setPosition(x, y);
        fox().setPreviousPosition(x, y);
        foxVelocity().setVelocity(0.0, 0.0);
    }

    /**
     * Removes every monster but one.
     *
     * @param kept The monster kept, {@code -1} for none.
     */
    private void alone(long kept)
    {
        final Query query = stage.getActors().getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            if (query.getId(i) != kept)
            {
                stage.getActors().getWorld().remove(query.getId(i));
            }
        }
        stage.getActors().getWorld().flush();
    }

    /**
     * Checks that a walker of the hill is on the ground at its point: grounded, the bottom of its box on the surface
     * under the middle of its bottom.
     *
     * @param walker The walker.
     */
    private void assertOnHill(long walker)
    {
        final Transformable position = stage.getActors().getTransformables().get(walker);
        final double x = position.getX();
        final double bottom = position.getY() - position.getHeight() / 2.0;
        assertTrue(stage.getActors().getJumpables().get(walker).isGrounded(), () -> "In the air at " + x);
        assertEquals(surface(x), bottom, ON_SURFACE, () -> "Off the surface at " + x);
    }

    /**
     * Returns the monster of a kind nearest to a column.
     *
     * @param kind The kind.
     * @param x The column.
     * @return The monster.
     */
    private long monster(Kind kind, double x)
    {
        final Actors actors = stage.getActors();
        final Query query = actors.getMonsterQuery();
        long found = -1L;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final double distance = Math.abs(actors.getMonsters().get(id).getOriginX() - x);
            if (actors.getMonsters().get(id).getKind() == kind && distance < best)
            {
                best = distance;
                found = id;
            }
        }
        return found;
    }

    /**
     * The fox falling onto a hedgehog stomps it: it bounces, scores 100, the next stomp before landing 200, and the
     * hedgehog lies flat, then is removed.
     */
    @Test
    void testStomp()
    {
        final long hedgehog = monster(Kind.HEDGEHOG, 24.5);
        final Transformable target = stage.getActors().getTransformables().get(hedgehog);
        place(target.getX(), GROUND + 2.0);

        final int events = until(Stage.EVENT_STOMP, 0);

        assertNotEquals(0, events & Stage.EVENT_STOMP);
        assertEquals(Tuning.STOMP_POINTS, stage.getScore());
        assertTrue(stage.getActors().getMonsters().get(hedgehog).isDefeated());
        assertTrue(foxVelocity().getVelocityY() > 0.0);
        assertEquals(1, stage.getActors().getHeroes().get(stage.getActors().getHero()).getChain());
        final int count = stage.getActors().getMonsterQuery().getCount();
        steps((int) (Tuning.SQUASH_TIME * SECOND) + 2, 0, false);
        assertEquals(count - 1, stage.getActors().getMonsterQuery().getCount());
    }

    /**
     * A bonus block already used bumps without showing its acorn, gives no coin and no pop-up.
     */
    @Test
    void testUsedBlock()
    {
        place(16.5, GROUND);
        steps(SECOND / 2, 0, true);
        assertEquals(Tiles.USED, assets.getMap().get(16, 5));
        steps(SECOND, 0, false);
        final int coins = stage.getCoins();
        stage.getEffects().clear();

        place(16.5, GROUND);
        int events = 0;
        for (int i = 0; i < SECOND / 2; i++)
        {
            stage.update(0, true, STEP);
            events |= stage.getEvents();
            if (stage.getBumpTile() >= 0)
            {
                assertEquals(Tiles.USED, stage.getBumpCell());
            }
        }
        assertNotEquals(0, events & Stage.EVENT_BUMP);
        assertEquals(coins, stage.getCoins());
        assertFalse(stage.getEffects().isActive(0));
        steps(SECOND, 0, false);
        assertEquals(Tiles.USED, assets.getMap().get(16, 5));
    }

    /**
     * A walking monster turns back before the edge of its ground, never walking into a pit or the water: once landed,
     * it is on the ground at every step, a ramp down to lower ground included (ADR-0311), and above the water.
     */
    @Test
    void testWalkerLedge()
    {
        final Actors actors = stage.getActors();
        final Query query = actors.getMonsterQuery();
        final List<Long> walkers = new ArrayList<>();
        for (int i = 0; i < query.getCount(); i++)
        {
            if (actors.getMonsters().get(query.getId(i)).getKind().isWalker())
            {
                walkers.add(query.getId(i));
            }
        }
        assertFalse(walkers.isEmpty());
        for (int step = 0; step < SECOND * 40; step++)
        {
            place(1.5, GROUND);
            stage.update(0, false, STEP);
            for (int i = 0; i < walkers.size(); i++)
            {
                final long id = walkers.get(i);
                if (step > 0 && actors.getTransformables().has(id) && !actors.getMonsters().get(id).isDefeated())
                {
                    final int index = i;
                    final Transformable position = actors.getTransformables().get(id);
                    assertTrue(actors.getJumpables().get(id).isGrounded(),
                               () -> "Walker " + index + " fell at " + position.getX());
                    assertTrue(position.getY() - position.getHeight() / 2.0 > Tuning.WATER_HEIGHT,
                               () -> "Walker " + index + " in the water at " + position.getX());
                }
            }
        }
    }

    /**
     * Stomping a bee makes it fall out of the screen, through the tiles.
     */
    @Test
    void testStompFlyer()
    {
        final long bee = monster(Kind.BEE, 86.5);
        final Transformable target = stage.getActors().getTransformables().get(bee);
        place(target.getX(), target.getY() + 1.0);
        foxVelocity().setVelocity(0.0, -2.0);

        assertNotEquals(0, until(Stage.EVENT_STOMP, 0) & Stage.EVENT_STOMP);
        steps(SECOND / 2, 0, false);

        assertTrue(stage.getActors().getCollidables().get(bee).isTrigger());
        assertTrue(target.getY() < target.getPreviousY());
    }

    /**
     * Running into a hedgehog hurts the fox: one health less, knocked back away from it, safe for a while, so that the
     * next contacts do not hurt.
     */
    @Test
    void testHurt()
    {
        final long hedgehog = monster(Kind.HEDGEHOG, 24.5);
        place(stage.getActors().getTransformables().get(hedgehog).getX() - 2.0, GROUND);

        final int events = until(Stage.EVENT_HURT, 1);

        assertNotEquals(0, events & Stage.EVENT_HURT);
        assertEquals(Tuning.DEFAULT_HEALTH - 1, stage.getHealth());
        assertTrue(foxVelocity().getVelocityX() < 0.0);
        assertTrue(stage.getActors().getHeroes().get(stage.getActors().getHero()).getSafe() > 0.0);
        assertEquals(0, steps(SECOND, 1, false) & Stage.EVENT_HURT);
        assertEquals(Tuning.DEFAULT_HEALTH - 1, stage.getHealth());
    }

    /**
     * Without health the fox loses a life: it is thrown, then the level starts again from the beginning with full
     * health and new objects; with no life left, the game is over.
     */
    @Test
    void testLives()
    {
        stage.start(2, 1);
        steps((int) (Tuning.READY_TIME * SECOND) + 1, 0, false);
        final Actors first = stage.getActors();
        place(monsterX(Kind.HEDGEHOG, 24.5) - 2.0, GROUND);

        assertNotEquals(0, until(Stage.EVENT_DIE, 1) & Stage.EVENT_DIE);
        assertEquals(StageState.DYING, stage.getState());
        assertEquals(1, stage.getLives());
        assertTrue(foxVelocity().getVelocityY() > 0.0);

        steps((int) (Tuning.DEATH_TIME * SECOND) + 2, 0, false);
        assertEquals(StageState.READY, stage.getState());
        assertEquals(1, stage.getHealth());
        assertNotSame(first, stage.getActors());
        steps((int) (Tuning.READY_TIME * SECOND) + 1, 0, false);

        place(36.5, GROUND + 1.0);
        assertNotEquals(0, until(Stage.EVENT_DIE, 0) & Stage.EVENT_DIE);
        assertEquals(0, stage.getLives());
        assertNotEquals(0, steps((int) (Tuning.DEATH_TIME * SECOND) + 2, 0, false) & Stage.EVENT_OVER);
        assertEquals(StageState.OVER, stage.getState());
    }

    /**
     * Returns the horizontal position of a monster.
     *
     * @param kind The kind.
     * @param x The column of its spawn.
     * @return The position, in meters.
     */
    private double monsterX(Kind kind, double x)
    {
        return stage.getActors().getTransformables().get(monster(kind, x)).getX();
    }

    /**
     * A coin touched is taken: 10 points; every 40 coins give an extra life.
     */
    @Test
    void testCoins()
    {
        place(10.5, 4.0);
        assertNotEquals(0, steps(1, 0, false) & Stage.EVENT_COIN);
        assertEquals(1, stage.getCoins());
        assertEquals(Tuning.COIN_POINTS, stage.getScore());
        assertFalse(stage.hasCoin(10, 4));

        final Level level = stage.getLevel();
        int events = 0;
        for (int y = 0; y < level.getHeight() && stage.getCoins() < Tuning.COINS_PER_LIFE; y++)
        {
            for (int x = 0; x < level.getWidth() && stage.getCoins() < Tuning.COINS_PER_LIFE; x++)
            {
                if (stage.hasCoin(x, y))
                {
                    place(x + 0.5, y);
                    events |= steps(1, 0, false);
                }
            }
        }
        assertNotEquals(0, events & Stage.EVENT_LIFE);
        assertEquals(Tuning.DEFAULT_LIVES + 1, stage.getLives());
    }

    /**
     * A bonus block hit from below bumps, gives a coin rising out of it and is used; a brick only bumps.
     */
    @Test
    void testBlocks()
    {
        place(16.5, GROUND);
        final int events = steps(SECOND / 2, 0, true);

        assertNotEquals(0, events & Stage.EVENT_BUMP);
        assertEquals(1, stage.getCoins());
        assertEquals(Tiles.USED, assets.getMap().get(16, 5));
        assertTrue(stage.getEffects().isActive(0));

        steps(SECOND, 0, false);
        place(15.5, GROUND);
        assertNotEquals(0, steps(SECOND / 2, 0, true) & Stage.EVENT_BUMP);
        assertTrue(stage.getBumpTile() >= 0 || assets.getMap().get(15, 5) == Tiles.BRICK);
        steps(SECOND / 2, 0, false);
        assertEquals(Tiles.BRICK, assets.getMap().get(15, 5));
        assertEquals(1, stage.getCoins());
    }

    /**
     * A heart block gives a heart on top of it, which gives back a health.
     */
    @Test
    void testHeart()
    {
        place(monsterX(Kind.HEDGEHOG, 24.5) - 2.0, GROUND);
        until(Stage.EVENT_HURT, 1);
        steps((int) (Tuning.SAFE_TIME * SECOND), 0, false);
        place(128.5, GROUND);
        steps(SECOND / 2, 0, true);
        assertEquals(2, stage.getActors().getItemQuery().getCount());
        final int health = stage.getHealth();

        place(128.5, 6.0);
        final int events = steps(2, 0, false);

        assertNotEquals(0, events & Stage.EVENT_HEART);
        assertEquals(health + 1, stage.getHealth());
        steps(1, 0, false);
        assertEquals(1, stage.getActors().getItemQuery().getCount());
    }

    /**
     * Reaching the den clears the level: 1000 points and 100 per health left.
     */
    @Test
    void testGoal()
    {
        place(204.0, GROUND);
        final int events = until(Stage.EVENT_CLEAR, 1);

        assertNotEquals(0, events & Stage.EVENT_CLEAR);
        assertEquals(StageState.CLEARED, stage.getState());
        assertEquals(Tuning.GOAL_POINTS + Tuning.DEFAULT_HEALTH * Tuning.HEALTH_POINTS, stage.getScore());
        steps((int) (Tuning.GOAL_TIME * SECOND) + 1, 0, false);
        assertEquals(StageState.CLEARED, stage.getState());
    }

    /**
     * A short press of the jump key gives a lower jump than a long one, which rises about 3.4 meters.
     */
    @Test
    void testJumpHeight()
    {
        steps(2, 0, false);
        assertNotEquals(0, steps(1, 0, true) & Stage.EVENT_JUMP);
        steps(4, 0, true);
        final double low = peak(false);
        steps(SECOND, 0, false);

        steps(1, 0, true);
        final double high = peak(true);

        assertTrue(low < high - 1.5, () -> low + " " + high);
        assertEquals(Tuning.JUMP_SPEED * Tuning.JUMP_SPEED / -(2.0 * Tuning.GRAVITY), high - GROUND, 0.2);
    }

    /**
     * Returns the highest bottom of the fox until it lands.
     *
     * @param jump {@code true} to hold the jump key.
     * @return The highest bottom, in meters.
     */
    private double peak(boolean jump)
    {
        double peak = 0.0;
        boolean grounded = false;
        while (!grounded)
        {
            stage.update(0, jump, STEP);
            peak = Math.max(peak, fox().getY() - Tuning.HERO_HEIGHT / 2.0);
            grounded = stage.getActors().getJumpables().get(stage.getActors().getHero()).isGrounded();
        }
        return peak;
    }

    /**
     * The fox speeds up and slows down at the rates of the tuning; it stays inside the level on the left.
     */
    @Test
    void testRun()
    {
        assertEquals(Tuning.GROUND_ACCELERATION * STEP, HeroSystem.run(1, 0.0, true, STEP), 1e-9);
        assertEquals(Tuning.RUN_SPEED, HeroSystem.run(1, Tuning.RUN_SPEED, true, STEP));
        assertEquals(-Tuning.AIR_ACCELERATION * STEP, HeroSystem.run(-1, 0.0, false, STEP), 1e-9);
        assertEquals(0.0, HeroSystem.run(0, 0.5, true, STEP));
        assertEquals(2.0, HeroSystem.run(0, 2.0, false, STEP));

        steps(SECOND * 2, -1, false);

        assertTrue(fox().getX() >= Tuning.HERO_WIDTH / 2.0 - 0.2);
        assertEquals(1, stage.getActors().getHeroes().get(stage.getActors().getHero()).getFacing() * -1);
    }

    /**
     * The fox runs up the hill, over its top and down it, then back, at 60 steps per second: grounded at every step,
     * the middle of its bottom on the surface, never stopped.
     */
    @Test
    void testFoxOverHill()
    {
        alone(-1L);
        place(LevelTest.HILL - 1.5, GROUND);
        final long fox = stage.getActors().getHero();
        final double right = LevelTest.HILL + HILL_WIDTH + 1.5;
        int count = 0;
        while (fox().getX() < right && count < SECOND * 5)
        {
            steps(1, 1, false);
            assertOnHill(fox);
            count++;
        }
        assertTrue(fox().getX() >= right);

        while (fox().getX() > LevelTest.HILL - 1.5 && count < SECOND * 10)
        {
            steps(1, -1, false);
            assertOnHill(fox);
            count++;
        }
        assertTrue(fox().getX() <= LevelTest.HILL - 1.5);
        assertEquals(StageState.PLAYING, stage.getState());
    }

    /**
     * The hedgehog of the start walks over the hill through the standard collision, up, over its top and down,
     * grounded at every step, without turning back on the descent.
     */
    @Test
    void testHedgehogOverHill()
    {
        final long hedgehog = monster(Kind.HEDGEHOG, 24.5);
        alone(hedgehog);
        place(LevelTest.HILL + 13.5, GROUND);
        stage.getActors().getMonsters().get(hedgehog).turn();
        final Transformable position = stage.getActors().getTransformables().get(hedgehog);
        final double beyond = LevelTest.HILL + HILL_WIDTH + 1.0;
        for (int i = 0; i < SECOND * 6 && position.getX() < beyond; i++)
        {
            steps(1, 0, false);
            assertOnHill(hedgehog);
            assertEquals(1, stage.getActors().getMonsters().get(hedgehog).getDirection());
        }

        assertTrue(position.getX() >= beyond);
    }

    /**
     * A walker turns back at the edge of its ground, a bee flies around its spawn and a bat
     * up and down.
     */
    @Test
    void testMonsters()
    {
        final long hedgehog = monster(Kind.HEDGEHOG, 63.5);
        final long beetle = monster(Kind.BEETLE, 106.5);
        final long bee = monster(Kind.BEE, 86.5);
        final long bat = monster(Kind.BAT, 142.5);
        place(1.0, GROUND);
        double lowBat = Double.POSITIVE_INFINITY;
        double highBat = Double.NEGATIVE_INFINITY;
        double leftBee = Double.POSITIVE_INFINITY;
        for (int i = 0; i < SECOND * 8; i++)
        {
            steps(1, 0, false);
            final Transformable position = stage.getActors().getTransformables().get(bat);
            lowBat = Math.min(lowBat, position.getY());
            highBat = Math.max(highBat, position.getY());
            leftBee = Math.min(leftBee, stage.getActors().getTransformables().get(bee).getX());
        }
        final Transformable hedgehogPosition = stage.getActors().getTransformables().get(hedgehog);

        assertTrue(hedgehogPosition.getX() > 56.0 && hedgehogPosition.getX() < 66.0);
        assertTrue(hedgehogPosition.getY() > GROUND);
        assertTrue(stage.getActors().getWorld().isAlive(beetle));
        assertTrue(stage.getActors().getTransformables().get(beetle).getY() > 4.0);
        assertEquals(2.0 * Tuning.BAT_RANGE, highBat - lowBat, 0.2);
        assertEquals(86.5 - Tuning.BEE_RANGE, leftBee, 0.2);
    }
}
