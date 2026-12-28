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

/**
 * Every number that shapes the rules, in one place to tune it, but those of the crops, which are in their catalog
 * ({@link CropTable}).
 *
 * <p>
 * The world is {@value #WIDTH} by {@value #HEIGHT} meters, {@code x} to the right, {@code y} up, the bottom-left corner
 * at {@code (0, 0)}, in square tiles of {@value #TILE} m. Speeds are meters per second, accelerations meters per second
 * squared, durations seconds, angles degrees counter-clockwise from the right.
 * </p>
 *
 * @since 11.0.0
 */
public final class Tuning
{
    /** Side of a tile, in meters. */
    public static final double TILE = 0.25;
    /** Width of the map, in tiles. */
    public static final int COLUMNS = 160;
    /** Height of the map, in tiles. */
    public static final int ROWS = 90;
    /** Width of the world, in meters. */
    public static final double WIDTH = 40.0;
    /** Height of the world, in meters. */
    public static final double HEIGHT = 22.5;
    /** Gravity, Y up. */
    static final double GRAVITY = -9.81;

    /** Level of the water at the start of a match, in meters. */
    public static final double WATER_REST = 2.0;
    /** Highest level of the water, in meters. */
    static final double WATER_MOST = 12.0;
    /** Rise of the water after each turn of the tide, in meters. */
    static final double TIDE_RISE = 0.5;
    /** Speed of the rise of the water. */
    static final double TIDE_SPEED = 0.6;
    /** First turn of the tide: eight turns for each crew are played before it. */
    static final int TIDE_TURN = 17;

    /** Number of crews. */
    public static final int CREWS = 2;
    /** Carts of a crew. */
    public static final int CREW_CARTS = 3;
    /** Carts of a match. */
    public static final int CARTS = CREWS * CREW_CARTS;
    /** Health of a cart at the start. */
    public static final int HEALTH = 100;
    /** Width of the box of a cart, in meters. */
    public static final double CART_WIDTH = 1.0;
    /** Height of the box of a cart, in meters. */
    public static final double CART_HEIGHT = 0.75;
    /** Height of the pivot of the barrel over the center of the box of its cart, in meters. */
    public static final double PIVOT = 0.2;
    /** Length of the barrel from its pivot to its muzzle, in meters. */
    public static final double BARREL = 0.8;
    /** Highest angle of a barrel, to the left; the lowest is {@code 0}, to the right. */
    public static final double ANGLE_MOST = 180.0;
    /** Angle of a barrel at the start, over the side of the middle of the map. */
    static final double ANGLE_START = 45.0;
    /** Angle of a barrel straight up. */
    static final double ANGLE_UP = 90.0;
    /** Speed of a barrel turned by the keys, in degrees per second. */
    static final double TURN_SPEED = 60.0;
    /** Speed of a cart that drives. */
    static final double DRIVE_SPEED = 1.6;
    /** Fuel of a turn: the distance a cart drives, in meters. */
    public static final double FUEL = 5.0;
    /** Highest step a cart climbs or goes down on its wheels, in tiles. */
    static final int STEP_TILES = 2;
    /** Speed of a cart that leaves the place of another one it fell into. */
    static final double SPREAD_SPEED = 0.8;
    /** Loss of speed of a cart that slides on the ground. */
    static final double FRICTION = 18.0;
    /** Fastest landing without damage. */
    static final double LANDING_SPEED = 9.0;
    /** Damage of a landing for each meter per second above {@link #LANDING_SPEED}. */
    static final double LANDING_DAMAGE = 4.0;
    /** Depth of the wheels of a cart under the water that loses it, in meters. */
    static final double SINK_DEPTH = 0.25;
    /** Radius of the ground dug by a cart that bursts, in meters. */
    static final double WRECK_RADIUS = 1.25;
    /** Damage of a cart that bursts, at its center. */
    static final double WRECK_DAMAGE = 20.0;
    /** Push of a cart that bursts, at its center, in meters per second. */
    static final double WRECK_PUSH = 5.0;
    /** Least distance between two carts at the start, in meters. */
    static final double CART_GAP = 4.0;
    /** Least height of the ground of a cart over the water at the start, in meters. */
    static final double DRY_HEIGHT = 0.5;

    /** Speed at the muzzle of a shot at full power, before the factor of its crop. */
    public static final double MUZZLE_SPEED = 20.0;
    /** Least power of a shot, the full one being {@code 1}. */
    public static final double POWER_LEAST = 0.1;
    /** Time the power takes from the least to the full one. */
    static final double CHARGE_TIME = 1.8;
    /** Highest level of the wind on each side. */
    public static final int WIND_MOST = 10;
    /** Acceleration of a shot for each level of the wind. */
    static final double WIND_FORCE = 0.25;
    /** Life of a shot. */
    static final double SHOT_LIFE = 12.0;
    /** Radius of a shot, in meters. */
    static final double SHOT_RADIUS = 0.1;
    /** Radius of the body of a chestnut, in meters. */
    static final double BOUNCER_RADIUS = 0.2;
    /** Damping of the spin of a chestnut, per second. */
    static final double BOUNCER_DAMPING = 1.5;
    /** Spin of a chestnut for each meter per second it is thrown to the right, in degrees per second. */
    static final double BOUNCER_SPIN = -60.0;
    /** Least change of the speed of a chestnut at a hit on the ground told as a bounce. */
    static final double BOUNCE_LEAST = 0.6;
    /** Reach of a blast, in radii of the ground it digs. */
    static final double BLAST_REACH = 1.5;
    /** Part of the push of a blast added upward. */
    static final double BLAST_LIFT = 0.5;
    /** Time during which a berry flies through the carts, so that the six do not burst where they were thrown. */
    static final double BERRY_ARM = 0.3;
    /** Sideways speed of the first and of the last berry. */
    static final double BERRY_SPREAD = 3.0;
    /** Largest random change of the sideways speed of a berry. */
    static final double BERRY_JITTER = 0.4;
    /** Slowest upward speed of a berry. */
    static final double BERRY_LIFT_LEAST = 5.0;
    /** Fastest upward speed of a berry. */
    static final double BERRY_LIFT_MOST = 6.5;
    /** Distance a carrot may bore in the air before it is taken for out of the ground, in meters. */
    static final double BORE_GRACE = 0.75;

    /** Time of the phase {@link Phase#READY}. */
    public static final double READY_TIME = 1.2;
    /** Time to aim and shoot. */
    public static final double TURN_TIME = 25.0;
    /** Last seconds of a turn, each told by a tick. */
    static final int TICKS = 5;
    /** Longest flight of the shots of a turn. */
    static final double FLIGHT_TIME = 15.0;
    /** Time every cart stays at rest before the ground is settled. */
    static final double REST_TIME = 0.6;
    /** Longest wait for the carts to rest. */
    static final double SETTLE_TIME = 4.0;

    /**
     * Private constructor.
     */
    private Tuning()
    {
        throw new UnsupportedOperationException();
    }
}
