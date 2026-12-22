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
package com.b3dgs.lionengine.showcase.coast;

/**
 * Every number that shapes the run, in one place to tune it (ADR-0455).
 *
 * <p>
 * The road is measured along its axis: {@code z} is the distance from its first meter, {@code x} the distance from
 * the axis, positive to the right, and the height of the road goes up. Distances are meters, speeds meters per second,
 * durations seconds. A segment is {@value #SEGMENT} m of road with one bend and one slope.
 * </p>
 *
 * @since 11.0.0
 */
public final class Tuning
{
    /** Length of a segment of the road, in meters. */
    public static final double SEGMENT = 4.0;
    /** Half the width of the asphalt: three lanes. */
    static final double ROAD_HALF = 5.4;
    /** Width of a lane. */
    static final double LANE = 3.6;
    /** Distance from the axis from where the roadster is off the road: the middle of the kerb. */
    public static final double OFF_ROAD = 5.9;
    /** Farthest the roadster goes from the axis. */
    static final double LIMIT = 10.5;
    /** Half the width of the roadster. */
    static final double CAR_HALF = 0.9;
    /** Top speed of the roadster, 281 km/h. */
    public static final double MAX_SPEED = 78.0;
    /** Top speed during a turbo, 346 km/h. */
    public static final double TURBO_SPEED = 96.0;
    /** Acceleration from a standstill, fading to nothing at the top speed. */
    static final double ACCELERATION = 20.0;
    /** How much more a turbo accelerates. */
    static final double TURBO_BOOST = 2.5;
    /** Margin of the speed the acceleration aims at, so that the top speed is reached and not only approached. */
    static final double SPEED_MARGIN = 1.04;
    /** Deceleration of the brakes. */
    static final double BRAKING = 36.0;
    /** Deceleration with no pedal held. */
    static final double COASTING = 6.0;
    /** Deceleration added to the coasting once the clock is at zero, so that the run ends within a few seconds. */
    static final double TIME_UP_DRAG = 8.0;
    /** Deceleration above the top speed, once a turbo ends. */
    static final double OVERSPEED_DRAG = 14.0;
    /** Top speed off the road. */
    static final double OFF_ROAD_SPEED = 26.0;
    /** Deceleration off the road above its top speed. */
    static final double OFF_ROAD_DRAG = 34.0;
    /** Speed of the roadster across the road at full lock and full speed. */
    static final double STEER_SPEED = 11.5;
    /** Speed from which the steering has its full effect. */
    static final double STEER_FULL = 24.0;
    /** How fast the steering follows the keys, per second. */
    static final double STEER_RATE = 9.0;
    /** Speed a bend of 1 m per segment squared pushes the roadster outward at the top speed. */
    static final double CENTRIFUGAL = 92.0;
    /** Turbo charges at the start. */
    public static final int START_CHARGES = 3;
    /** Most turbo charges held. */
    public static final int MAX_CHARGES = 5;
    /** Duration of a turbo. */
    static final double TURBO_TIME = 3.2;
    /** Duration of a count of the start. */
    static final double COUNT_TIME = 0.85;
    /** Counts of the start. */
    public static final int COUNTS = 3;
    /** Seconds on the clock from which each second ticks. */
    static final int WARN_SECONDS = 5;
    /** Time after the end of a run before a key leaves it. */
    static final double END_TIME = 2.5;
    /** Length of a vehicle in a contact, bumper to bumper. */
    static final double CONTACT_LENGTH = 4.2;
    /** Width of a contact between the roadster and a vehicle, axis to axis. */
    static final double CONTACT_WIDTH = 1.9;
    /** Part of the speed of a vehicle the roadster keeps after running into it. */
    static final double BUMP_KEEP = 0.7;
    /** Part of its speed the roadster keeps after scraping the side of a vehicle. */
    static final double SCRAPE_KEEP = 0.96;
    /** Part of its speed the roadster keeps after hitting a roadside object. */
    static final double CRASH_KEEP = 0.12;
    /** Time without engine after hitting a roadside object. */
    static final double STUN_TIME = 0.7;
    /** Distance the roadster is pushed back toward the road after hitting a roadside object. */
    static final double CRASH_PUSH = 1.6;
    /** Largest distance, axis to axis, of a close pass. */
    static final double CLOSE_WIDTH = 2.9;
    /** Smallest speed difference of a close pass. */
    static final double CLOSE_SPEED = 14.0;
    /** Points of a close pass, times its chain. */
    static final int CLOSE_POINTS = 250;
    /** Longest chain of close passes. */
    static final int MAX_CHAIN = 5;
    /** Time a chain of close passes lasts without a new one. */
    static final double CHAIN_TIME = 4.0;
    /** Points of a vehicle overtaken. */
    static final int PASS_POINTS = 50;
    /** Speed of the traffic in the slow lane, the right one. */
    static final double TRAFFIC_SLOW = 28.0;
    /** Speed the traffic gains per lane toward the left. */
    static final double TRAFFIC_STEP = 6.0;
    /** Distance from the start line to the first vehicle. */
    static final double TRAFFIC_START = 260.0;
    /** Meters per second for one kilometer per hour. */
    public static final double KMH = 3.6;

    /**
     * Private constructor.
     */
    private Tuning()
    {
        throw new UnsupportedOperationException();
    }
}
