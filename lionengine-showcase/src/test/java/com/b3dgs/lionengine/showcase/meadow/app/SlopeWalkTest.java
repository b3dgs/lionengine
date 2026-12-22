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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Kind;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.Monster;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Walks over every hill and ramp of the level at 30, 60 and 120 steps per second (REQ-STD-018, ADR-0263, ADR-0311):
 * the fox runs over each stretch and back, a hedgehog and a beetle walk over it and back, each grounded at every
 * step, the middle of the bottom of its box on the highest floor under it, never stopped and never turning back on a
 * descent. The stretches hold the ramp of one tile over four rising and descending, the hill of a 45-degree rise and a
 * descent of one tile over two, the ramp of one tile over two rising onto a plateau, and the 45-degree descent from a
 * plateau.
 */
final class SlopeWalkTest
{
    /** Stretches of the level: the left and right ends of each walk, in meters, on flat ground. */
    private static final double[][] STRETCHES =
    {
        {
            3.5, 17.5
        },
        {
            25.0, 33.5
        },
        {
            39.6, 45.0
        },
        {
            117.0, 125.0
        }
    };
    /** Place of the fox while a monster walks, far from every stretch, in meters. */
    private static final double AWAY = 60.5;
    /** Greatest distance of a walker from the floor under it, in meters. */
    private static final double ON_SURFACE = 1.0E-9;
    /** Margin of the columns under a box, so that a side on a tile edge does not count the next column. */
    private static final double EDGE = 1.0E-9;
    /** Longest walk of one way, in seconds. */
    private static final double LONGEST = 10.0;

    /** The assets. */
    private final Assets assets = LevelTest.load();
    /** The slopes found under a point. */
    private final Slope[] slopes =
    {
        new Slope(), new Slope(), new Slope(), new Slope()
    };
    /** The stage. */
    private Stage stage;
    /** The time of a step, in seconds. */
    private double step;

    /**
     * Creates the test.
     */
    SlopeWalkTest()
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
     * Starts a game, plays the ready pause and keeps one monster.
     *
     * @param rate The steps per second.
     * @param kept The kind of the monster kept, {@code null} for none.
     * @param near The column the monster kept is the nearest to.
     * @return The monster kept, {@code -1} for none.
     */
    private long start(int rate, Kind kept, double near)
    {
        step = 1.0 / rate;
        stage = new Stage(assets.getLevel());
        stage.start(Tuning.DEFAULT_LIVES, Tuning.DEFAULT_HEALTH);
        while (stage.getState() == StageState.READY)
        {
            stage.update(0, false, step);
        }
        final Actors actors = stage.getActors();
        final Query query = actors.getMonsterQuery();
        long found = -1L;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final double distance = Math.abs(actors.getMonsters().get(id).getOriginX() - near);
            if (actors.getMonsters().get(id).getKind() == kept && distance < best)
            {
                best = distance;
                found = id;
            }
        }
        for (int i = query.getCount() - 1; i >= 0; i--)
        {
            if (query.getId(i) != found)
            {
                actors.getWorld().remove(query.getId(i));
            }
        }
        actors.getWorld().flush();
        return found;
    }

    /**
     * Puts an object on the floor at a point, still.
     *
     * @param id The object.
     * @param x The horizontal center, in meters.
     */
    private void place(long id, double x)
    {
        final Transformable position = stage.getActors().getTransformables().get(id);
        final double y = floor(x, position.getWidth()) + position.getHeight() / 2.0;
        position.setPosition(x, y);
        position.setPreviousPosition(x, y);
        final Movable movable = stage.getActors().getMovables().get(id);
        movable.setVelocity(0.0, 0.0);
    }

    /**
     * Returns the highest floor under a box standing at a point: the surface of the slopes under the middle of its
     * bottom, and the top of the ground of the columns under the box.
     *
     * @param x The horizontal center of the box, in meters.
     * @param width The width of the box, in meters.
     * @return The height of the floor, in meters.
     */
    private double floor(double x, double width)
    {
        final Level level = stage.getLevel();
        final TileMap map = assets.getMap();
        double highest = 0.0;
        for (int column = (int) Math.floor(x - width / 2.0 + EDGE); column <= (int) Math.floor(x + width / 2.0 - EDGE);
             column++)
        {
            int top = 0;
            while (level.isSolid(column, top))
            {
                top++;
            }
            highest = Math.max(highest, top);
        }
        final int count = map.querySlopes(new Box(x, level.getHeight() / 2.0, EDGE, level.getHeight()), slopes);
        for (int i = 0; i < count; i++)
        {
            if (slopes[i].getMinX() <= x && x <= slopes[i].getMaxX())
            {
                highest = Math.max(highest, slopes[i].getSurfaceY(x));
            }
        }
        return highest;
    }

    /**
     * Checks that an object is on the floor at its point: grounded, the bottom of its box on the highest floor under
     * it.
     *
     * @param id The object.
     */
    private void assertOnFloor(long id)
    {
        final Transformable position = stage.getActors().getTransformables().get(id);
        final double x = position.getX();
        final double bottom = position.getY() - position.getHeight() / 2.0;
        assertTrue(stage.getActors().getJumpables().get(id).isGrounded(), () -> "In the air at " + x + ", " + step);
        assertEquals(floor(x, position.getWidth()), bottom, ON_SURFACE, () -> "Off the floor at " + x + ", " + step);
    }

    /**
     * Runs the fox one way to a point, checking it at every step.
     *
     * @param move The direction: {@code 1} right, {@code -1} left.
     * @param to The point to reach, in meters.
     */
    private void run(int move, double to)
    {
        final long fox = stage.getActors().getHero();
        final Transformable position = stage.getActors().getTransformables().get(fox);
        int steps = 0;
        while ((position.getX() - to) * move < 0.0 && steps * step < LONGEST)
        {
            stage.update(move, false, step);
            assertOnFloor(fox);
            steps++;
        }
        assertTrue((position.getX() - to) * move >= 0.0, () -> "Stopped at " + position.getX() + ", " + step);
    }

    /**
     * Lets a monster walk one way to a point, checking it at every step.
     *
     * @param id The monster, walking toward the point.
     * @param to The point to reach, in meters.
     */
    private void walk(long id, double to)
    {
        final Monster monster = stage.getActors().getMonsters().get(id);
        final Transformable position = stage.getActors().getTransformables().get(id);
        final int direction = monster.getDirection();
        int steps = 0;
        while ((position.getX() - to) * direction < 0.0 && steps * step < LONGEST)
        {
            stage.update(0, false, step);
            assertOnFloor(id);
            assertEquals(direction, monster.getDirection(), () -> "Turned at " + position.getX() + ", " + step);
            steps++;
        }
        assertTrue((position.getX() - to) * direction >= 0.0, () -> "Stopped at " + position.getX() + ", " + step);
    }

    /**
     * The fox runs over every stretch and back, grounded at every step on the highest floor under it.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testFox(int rate)
    {
        for (final double[] stretch : STRETCHES)
        {
            start(rate, null, 0.0);
            final long fox = stage.getActors().getHero();
            place(fox, stretch[0]);
            run(1, stretch[1]);
            run(-1, stretch[0]);
            assertEquals(StageState.PLAYING, stage.getState());
        }
    }

    /**
     * A hedgehog and a beetle walk over every stretch and back, grounded at every step on the highest floor under them,
     * without turning back on a descent.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testWalkers(int rate)
    {
        for (final Kind kind : new Kind[]
        {
            Kind.HEDGEHOG, Kind.BEETLE
        })
        {
            for (final double[] stretch : STRETCHES)
            {
                final long walker = start(rate, kind, stretch[0]);
                place(stage.getActors().getHero(), AWAY);
                place(walker, stretch[0]);
                final Monster monster = stage.getActors().getMonsters().get(walker);
                if (monster.getDirection() < 0)
                {
                    monster.turn();
                }
                stage.getActors().getMovables().get(walker).setVelocity(kind.getSpeed(), 0.0);
                walk(walker, stretch[1]);
                monster.turn();
                walk(walker, stretch[0]);
            }
        }
    }
}
