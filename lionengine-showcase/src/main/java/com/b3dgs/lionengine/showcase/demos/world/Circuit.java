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
package com.b3dgs.lionengine.showcase.demos.world;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Turn;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A road in the shape of an eight on a large map, and four cars that go around it.
 *
 * @since 11.0.0
 */
final class Circuit
{
    /** Number of cars. */
    static final int CARS = 4;
    /** Size of a tile, in pixels: one meter. */
    static final int TILE = 16;

    /** Width of the map, in tiles. */
    private static final int WIDTH = 96;
    /** Height of the map, in tiles. */
    private static final int HEIGHT = 72;
    /** Half of the width of the road, in meters. */
    private static final double ROAD = 1.8;
    /** Half of the width of the eight, in meters. */
    private static final double RADIUS_X = 27.0;
    /** Half of the height of the eight, in meters. */
    private static final double RADIUS_Y = 17.0;
    /** Places of the road drawn. */
    private static final int STEPS = 2000;
    /** Width of a car, in pixels. */
    private static final int CAR_WIDTH = 22;
    /** Height of a car, in pixels. */
    private static final int CAR_HEIGHT = 12;
    /** Speed of each car, in meters per second. */
    private static final double[] SPEEDS =
    {
        10.0, 8.5, 9.2, 7.6
    };
    /** Side of the road of each car, in meters. */
    private static final double[] SIDES =
    {
        -0.8, 0.8, -0.8, 0.8
    };
    /** Tiles of the land, the most frequent ones repeated: grass, flowers, trees and houses. */
    private static final int[] LAND =
    {
        0, 0, 0, 0, 1, 1, 1, 1, 1, 2, 2, 6, 6, 7
    };
    /** Tile of the road. */
    private static final int ROAD_TILE = 3;
    /** Tile of the sand. */
    private static final int SAND = 4;
    /** Tile of the water. */
    private static final int WATER = 5;
    /** Number of lakes. */
    private static final int LAKES = 9;
    /** Smallest radius of a lake, in meters. */
    private static final double LAKE = 2.5;
    /** Half of a turn, in degrees. */
    private static final double HALF_TURN = 180.0;
    /** Seed of the land. */
    private static final long SEED = 21L;

    /** The land. */
    private final TileMap map;
    /** The images of the cars. */
    private final SpriteSheet images;
    /** Angle of each car on the eight, in radians. */
    private final double[] turns = new double[CARS];
    /** Place of each car, in meters. */
    private final double[] x = new double[CARS];
    /** Place of each car, in meters, up. */
    private final double[] y = new double[CARS];
    /** Direction of each car, in degrees. */
    private final double[] headings = new double[CARS];
    /** Place of each car at the step before, in meters. */
    private final double[] lastX = new double[CARS];
    /** Place of each car at the step before, in meters, up. */
    private final double[] lastY = new double[CARS];
    /** Direction of each car at the step before, in degrees. */
    private final double[] lastHeadings = new double[CARS];

    /**
     * Creates the circuit.
     *
     * @param kit What the demo uses.
     */
    Circuit(DemoKit kit)
    {
        super();

        final SpriteSheet tiles = kit.loadSheet("circuit-tiles", TILE, TILE);
        map = new TileMap(kit.getSheets(), tiles.getId(), WIDTH, HEIGHT);
        kit.own(map::close);
        images = kit.loadSheet("circuit-cars", CAR_WIDTH, CAR_HEIGHT);
        draw(new RandomSource(SEED));
        for (int i = 0; i < CARS; i++)
        {
            turns[i] = i * Math.TAU / CARS;
        }
        update(0.0, 1.0);
        update(0.0, 1.0);
    }

    /**
     * Draws the land, the lakes and the road.
     *
     * @param random The random places.
     */
    private void draw(RandomSource random)
    {
        for (int cell = 0; cell < WIDTH * HEIGHT; cell++)
        {
            map.set(cell % WIDTH, cell / WIDTH, LAND[random.nextInt(LAND.length)]);
        }
        for (int i = 0; i < LAKES; i++)
        {
            final double centerX = random.nextDouble() * WIDTH;
            final double centerY = random.nextDouble() * HEIGHT;
            final double radius = LAKE * (1.0 + random.nextDouble());
            fill(centerX, centerY, radius + 1.0, SAND);
            fill(centerX, centerY, radius, WATER);
        }
        for (int i = 0; i < STEPS; i++)
        {
            final double turn = i * Math.TAU / STEPS;
            fill(getRoadX(turn), getRoadY(turn), ROAD, ROAD_TILE);
        }
    }

    /**
     * Fills a disc.
     *
     * @param centerX The middle, in meters.
     * @param centerY The middle, in meters, up.
     * @param radius The radius, in meters.
     * @param tile The tile.
     */
    private void fill(double centerX, double centerY, double radius, int tile)
    {
        final int reach = (int) Math.ceil(radius);
        for (int ty = Math.max(0, (int) centerY - reach); ty < Math.min(HEIGHT, (int) centerY + reach + 1); ty++)
        {
            for (int tx = Math.max(0, (int) centerX - reach); tx < Math.min(WIDTH, (int) centerX + reach + 1); tx++)
            {
                if (Math.hypot(tx + 1.0 / 2.0 - centerX, ty + 1.0 / 2.0 - centerY) < radius)
                {
                    map.set(tx, ty, tile);
                }
            }
        }
    }

    /**
     * Returns the middle of the road.
     *
     * @param turn The place on the eight, in radians.
     * @return The place, in meters.
     */
    private static double getRoadX(double turn)
    {
        return WIDTH / 2.0 + RADIUS_X * Turn.sin(turn);
    }

    /**
     * Returns the middle of the road.
     *
     * @param turn The place on the eight, in radians.
     * @return The place, in meters, up.
     */
    private static double getRoadY(double turn)
    {
        return HEIGHT / 2.0 + RADIUS_Y * Turn.sin(2.0 * turn);
    }

    /**
     * Moves the cars.
     *
     * @param seconds The time of the step, in seconds.
     * @param throttle The speed of the first car, {@code 1} being its own.
     */
    void update(double seconds, double throttle)
    {
        for (int i = 0; i < CARS; i++)
        {
            lastX[i] = x[i];
            lastY[i] = y[i];
            lastHeadings[i] = headings[i];
            final double alongX = RADIUS_X * Turn.cos(turns[i]);
            final double alongY = 2.0 * RADIUS_Y * Turn.cos(2.0 * turns[i]);
            final double length = Math.hypot(alongX, alongY);
            final double speed = i == 0 ? SPEEDS[i] * throttle : SPEEDS[i];
            turns[i] = (turns[i] + speed * seconds / length) % Math.TAU;
            x[i] = getRoadX(turns[i]) - alongY / length * SIDES[i];
            y[i] = getRoadY(turns[i]) + alongX / length * SIDES[i];
            headings[i] = Math.toDegrees(Math.atan2(alongY, alongX));
        }
    }

    /**
     * Returns the shorter turn between two directions.
     *
     * @param from The first direction, in degrees.
     * @param to The other direction, in degrees.
     * @return The turn, in degrees, from {@code -180} included to {@code 180} excluded.
     */
    static double getTurn(double from, double to)
    {
        return Angles.normalize(to - from + HALF_TURN) - HALF_TURN;
    }

    /**
     * Returns the land.
     *
     * @return The map.
     */
    TileMap getMap()
    {
        return map;
    }

    /**
     * Returns the place of a car.
     *
     * @param car The index of the car.
     * @return The place, in meters.
     */
    double getX(int car)
    {
        return x[car];
    }

    /**
     * Returns the place of a car.
     *
     * @param car The index of the car.
     * @return The place, in meters, up.
     */
    double getY(int car)
    {
        return y[car];
    }

    /**
     * Returns the direction of a car.
     *
     * @param car The index of the car.
     * @return The direction, in degrees, {@code 0} to the right, {@code 90} up.
     */
    double getHeading(int car)
    {
        return headings[car];
    }

    /**
     * Draws the cars.
     *
     * @param commands The commands of the frame.
     * @param left The left edge of the view, in pixels of the map.
     * @param top The top edge of the view, in pixels of the map, up.
     * @param alpha The part of the step to draw.
     */
    void renderCars(CommandBuffer commands, double left, double top, double alpha)
    {
        for (int i = 0; i < CARS; i++)
        {
            final double placeX = (lastX[i] + (x[i] - lastX[i]) * alpha) * TILE - left;
            final double placeY = top - (lastY[i] + (y[i] - lastY[i]) * alpha) * TILE;
            final double heading = lastHeadings[i] + getTurn(lastHeadings[i], headings[i]) * alpha;
            images.draw(commands, i)
                  .pivot((float) (CAR_WIDTH / 2.0), (float) (CAR_HEIGHT / 2.0))
                  .position((float) placeX, (float) placeY)
                  .rotation((float) heading)
                  .layer(1);
        }
    }
}
