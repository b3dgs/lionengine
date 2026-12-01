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
package com.b3dgs.lionengine.showcase.meadow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the level: its file, its design rules, its tiles, and that it can be played from the start to the den
 * (REQ-DOC-001, ADR-0133).
 */
final class LevelTest
{
    /** Step of the game, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** Widest pit of the design, in tiles. */
    private static final int WIDEST_PIT = 4;
    /** Highest step up of the design, in tiles. */
    private static final int HIGHEST_STEP = 3;
    /** Steps of a full jump press of the bot. */
    private static final int PRESS = 30;
    /** Longest play of the bot, in steps: two minutes. */
    private static final int LONGEST = 7200;

    /**
     * Loads the assets of the game, as the game does.
     *
     * @return The assets.
     */
    static Assets load()
    {
        return new Assets(Assets.createResources(), new RecordingBackend().getTextureStore());
    }

    /** The assets. */
    private final Assets assets = load();

    /**
     * Creates the test.
     */
    LevelTest()
    {
        super();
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
     * The level is 212 by 15 tiles, with its start, its den, coins, bonus blocks, planks and monsters of every kind.
     */
    @Test
    void testFile()
    {
        final Level level = assets.getLevel();
        assertEquals(212, level.getWidth());
        assertEquals(15, level.getHeight());
        assertEquals(3, level.getStart() % level.getWidth());
        assertEquals(2, level.getStart() / level.getWidth());
        assertEquals(206, level.getGoal() % level.getWidth());
        final int[] kinds = new int[Kind.values().length];
        for (final int spawn : level.getSpawns())
        {
            kinds[Kind.of(level.get(spawn % level.getWidth(), spawn / level.getWidth())).ordinal()]++;
        }
        for (final int count : kinds)
        {
            assertTrue(count > 0);
        }
        assertTrue(count(level, Level.COIN) >= 40);
        assertTrue(count(level, Level.COIN_BLOCK) + count(level, Level.HEART_BLOCK) >= 8);
        assertTrue(count(level, Level.PLANK) > 0);
    }

    /**
     * Counts a character in a level.
     *
     * @param level The level.
     * @param symbol The character.
     * @return The count.
     */
    private static int count(Level level, char symbol)
    {
        int count = 0;
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                count += level.get(x, y) == symbol ? 1 : 0;
            }
        }
        return count;
    }

    /**
     * The design rules: no pit wider than {@value #WIDEST_PIT} tiles, no step up of the ground higher than
     * {@value #HIGHEST_STEP} tiles, and every walker standing on solid ground.
     */
    @Test
    void testDesign()
    {
        final Level level = assets.getLevel();
        int pit = 0;
        for (int x = 0; x < level.getWidth(); x++)
        {
            pit = hasGroundUnder(level, x, level.getHeight()) ? 0 : pit + 1;
            final int column = x;
            assertTrue(pit <= WIDEST_PIT, () -> "Pit too wide at " + column);
            if (x > 0 && level.isSolid(x - 1, 0))
            {
                assertTrue(top(level, x) - top(level, x - 1) <= HIGHEST_STEP, "Step too high at " + x);
            }
        }
        for (final int spawn : level.getSpawns())
        {
            final int x = spawn % level.getWidth();
            final int y = spawn / level.getWidth();
            if (Kind.of(level.get(x, y)).isWalker())
            {
                assertTrue(level.isSolid(x, y - 1), "Walker in the air at " + x);
            }
        }
    }

    /**
     * Returns the top of the ground of a column.
     *
     * @param level The level.
     * @param x The column.
     * @return The row above the last solid tile of the column from the bottom.
     */
    private static int top(Level level, int x)
    {
        int y = 0;
        while (level.isSolid(x, y))
        {
            y++;
        }
        return y;
    }

    /**
     * The tiles of the map join their neighbors: grass on top of the ground, dirt under it, planks with their ends; the
     * decorations block nothing.
     */
    @Test
    void testTiles()
    {
        final Level level = assets.getLevel();
        final TileMap map = assets.getMap();
        Tiles.fill(map, level);

        assertEquals(Tiles.GROUND, map.get(5, 1));
        assertEquals(Tiles.GROUND + 4, map.get(5, 0));
        assertEquals(Tiles.GROUND + 2, map.get(35, 1));
        assertEquals(Tiles.GROUND + 1, map.get(38, 1));
        assertEquals(Tiles.PLANK_LEFT, map.get(44, 5));
        assertEquals(Tiles.PLANK, map.get(45, 5));
        assertEquals(Tiles.PLANK_RIGHT, map.get(47, 5));
        assertEquals(Tiles.BONUS, map.get(16, 5));
        assertEquals(Tiles.BRICK, map.get(15, 5));
        assertEquals(Tiles.STONE, map.get(66, 2));
        assertTrue(map.isEmpty(36, 1));
        assertSame(com.b3dgs.lionengine.tilemap.TileCollision.EMPTY,
                   map.getTileset().getCollision(map.get(6, 2)));
        assertSame(com.b3dgs.lionengine.tilemap.TileCollision.ONE_WAY,
                   map.getTileset().getCollision(Tiles.PLANK));
    }

    /**
     * A level without a start, with two dens or rows of different widths is refused; outside the level nothing is
     * solid.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new Level("..G", "###"));
        assertThrows(IllegalArgumentException.class, () -> new Level("@GG", "###"));
        assertThrows(IllegalArgumentException.class, () -> new Level("@.G", "####"));
        final Level level = new Level("@hG", "###");
        assertEquals(1, level.getSpawns().length);
        assertEquals(Level.EMPTY, level.get(-1, 0));
        assertEquals(Level.EMPTY, level.get(0, 2));
        assertTrue(!level.isSolid(3, 0));
        assertNull(Kind.of('#'));
    }

    /**
     * The level can be played from the start to the den: a simple player holding right, jumping at the pits and the
     * walls and braking in the air over a landing place, reaches the den in time, the monsters removed.
     */
    @Test
    void testFeasible()
    {
        final Stage stage = new Stage(assets.getLevel(), assets.getMap());
        stage.start(1, Tuning.MAX_HEALTH);
        final Actors actors = stage.getActors();
        final Query monsters = actors.getMonsterQuery();
        for (int i = 0; i < monsters.getCount(); i++)
        {
            actors.getWorld().remove(monsters.getId(i));
        }
        actors.getWorld().flush();
        int hold = 0;
        boolean jump = false;
        int steps = 0;
        while (stage.getState() != StageState.CLEARED && stage.getState() != StageState.OVER && steps < LONGEST)
        {
            final Transformable fox = actors.getTransformables().get(actors.getHero());
            final boolean grounded = actors.getJumpables().get(actors.getHero()).isGrounded();
            if (hold == 0 && !jump && grounded && shouldJump(stage.getLevel(), fox))
            {
                hold = PRESS;
            }
            jump = hold > 0;
            hold = Math.max(0, hold - 1);
            final double fall = actors.getMovables().get(actors.getHero()).getVelocityY();
            stage.update(!grounded && fall < 0.0 && shouldBrake(stage.getLevel(), fox) ? -1 : 1, jump, STEP);
            steps++;
        }
        final double x = actors.getTransformables().get(actors.getHero()).getX();
        assertEquals(StageState.CLEARED, stage.getState(), () -> "Stopped at " + x);
    }

    /**
     * Tells whether the bot jumps: a pit ahead, or a wall ahead.
     *
     * @param level The level.
     * @param fox The fox.
     * @return {@code true} to jump.
     */
    private static boolean shouldJump(Level level, Transformable fox)
    {
        final int feet = (int) Math.floor(fox.getY() - fox.getHeight() / 2.0 - 0.01);
        final int ahead = (int) Math.floor(fox.getX() + 0.9);
        final int wall = (int) Math.floor(fox.getX() + 0.6);
        return !hasGroundUnder(level, ahead, feet) || level.isSolid(wall, feet + 1);
    }

    /**
     * Tells whether the bot brakes in the air: ground below it, a pit after it.
     *
     * @param level The level.
     * @param fox The fox.
     * @return {@code true} to brake.
     */
    private static boolean shouldBrake(Level level, Transformable fox)
    {
        final int x = (int) Math.floor(fox.getX());
        final int feet = (int) Math.floor(fox.getY() - fox.getHeight() / 2.0);
        return hasGroundUnder(level, x, feet) && !hasGroundUnder(level, x + 1, feet);
    }

    /**
     * Tells whether a column has ground under a row.
     *
     * @param level The level.
     * @param x The column.
     * @param row The row.
     * @return {@code true} if a solid tile or a plank is at or under the row.
     */
    private static boolean hasGroundUnder(Level level, int x, int row)
    {
        for (int y = Math.min(row, level.getHeight() - 1); y >= 0; y--)
        {
            if (isGround(level, x, y))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Tells whether a tile holds the fox.
     *
     * @param level The level.
     * @param x The column.
     * @param y The row.
     * @return {@code true} for a solid tile or a plank.
     */
    private static boolean isGround(Level level, int x, int y)
    {
        return level.isSolid(x, y) || level.get(x, y) == Level.PLANK;
    }
}
