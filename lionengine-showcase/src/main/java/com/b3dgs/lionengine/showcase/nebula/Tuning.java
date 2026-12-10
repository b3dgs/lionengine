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
package com.b3dgs.lionengine.showcase.nebula;

/**
 * Every number that shapes the game, in one place to tune it.
 *
 * <p>
 * The world is the screen: {@value #WIDTH} by {@value #HEIGHT} meters, 32 pixels a meter, {@code x} to the right,
 * {@code y} up, the bottom-left corner at {@code (0, 0)}. Speeds are meters per second, durations seconds, angles
 * degrees. The collision is not swept, so the speeds keep the fastest pair from crossing unseen: a bolt and a pebble
 * close {@code (24 + 6) / 60 = 0.5} m per step, for boxes of {@code 0.8} and {@code 0.7} m.
 * </p>
 */
final class Tuning
{
    /** Width of the world, in meters. */
    static final double WIDTH = 20.0;
    /** Height of the world, in meters. */
    static final double HEIGHT = 11.25;
    /** Width of the box of the moth. */
    static final double MOTH_WIDTH = 0.9;
    /** Height of the box of the moth. */
    static final double MOTH_HEIGHT = 0.45;
    /** Speed of the moth at full tilt of the keys or the stick. */
    static final double MOTH_SPEED = 9.0;
    /** Fastest the moth catches up with a drag of the pointer, in moth speeds. */
    static final double DRAG_LIMIT = 2.5;
    /** Distance the moth keeps from the edges of the world. */
    static final double MARGIN = 0.7;
    /** Horizontal position of the moth at the start. */
    static final double START_X = 3.0;
    /** Time between two shots while the fire is held. */
    static final double RELOAD = 0.2;
    /** Speed of a bolt. */
    static final double BOLT_SPEED = 24.0;
    /** Width of the box of a bolt. */
    static final double BOLT_WIDTH = 0.8;
    /** Height of the box of a bolt. */
    static final double BOLT_HEIGHT = 0.2;
    /** Life of a bolt: it crosses the world and is removed. */
    static final double BOLT_LIFE = 0.9;
    /** Vertical gap of the two bolts of the second power. */
    static final double BOLT_GAP = 0.28;
    /** Vertical speed of the side bolts of the third power. */
    static final double BOLT_SPREAD = 3.6;
    /** Highest power of the moth. */
    static final int MAX_POWER = 3;
    /** Shields by default. */
    static final int DEFAULT_SHIELDS = 3;
    /** Most shields the menu offers. */
    static final int MAX_SHIELDS = 5;
    /** Time without damage after a hit. */
    static final double SAFE_TIME = 2.0;
    /** Pause before a flight. */
    static final double READY_TIME = 1.5;
    /** Time of a flight: the waves stop, and the nebula is crossed once the sky is empty. */
    static final double FLIGHT_TIME = 75.0;
    /** Time after the end of a flight before a key goes back to the menu. */
    static final double END_TIME = 1.2;
    /** Time between two waves at the start of a flight. */
    static final double WAVE_GAP_START = 1.6;
    /** Time between two waves at the end of a flight. */
    static final double WAVE_GAP_END = 0.7;
    /** Horizontal position where the foes appear, right of the world. */
    static final double SPAWN_X = 21.2;
    /** Horizontal position under which a foe is gone, left of the world. */
    static final double GONE_X = -2.0;
    /** Side of the box of a rock. */
    static final double ROCK_SIZE = 1.5;
    /** Side of the box of a pebble, a drone or a wasp. */
    static final double SMALL_SIZE = 0.7;
    /** Slowest drift of a rock. */
    static final double ROCK_SPEED = 2.4;
    /** Slowest drift of a pebble. */
    static final double PEBBLE_SPEED = 4.0;
    /** Fastest spin of a rock or a pebble, in degrees per second. */
    static final double SPIN = 120.0;
    /** Speed of a drone. */
    static final double DRONE_SPEED = 4.6;
    /** Height of the weave of a drone, on each side of its line. */
    static final double WEAVE = 1.3;
    /** Pulse of the weave of a drone, in radians per second. */
    static final double WEAVE_PULSE = 3.4;
    /** Speed of a wasp flying in and out. */
    static final double WASP_SPEED = 5.5;
    /** Horizontal position where a wasp stops and hovers. */
    static final double WASP_HOVER_X = 16.5;
    /** Time a wasp stays before it flies on. */
    static final double WASP_STAY = 7.0;
    /** Time between two orbs of a wasp. */
    static final double WASP_RELOAD = 1.7;
    /** Speed of an orb. */
    static final double ORB_SPEED = 6.5;
    /** Side of the box of an orb. */
    static final double ORB_SIZE = 0.3;
    /** Life of an orb. */
    static final double ORB_LIFE = 4.5;
    /** Side of the box of a spark. */
    static final double SPARK_SIZE = 0.8;
    /** Drift of a spark, to the left. */
    static final double SPARK_SPEED = 2.2;
    /** Life of a spark. */
    static final double SPARK_LIFE = 9.0;
    /** Foes destroyed for a spark. */
    static final int SPARK_EVERY = 8;
    /** Chance, in percent, that a foe shot down drops a weapon pickup. */
    static final int DROP_CHANCE = 12;
    /** Side of the box of a weapon pickup. */
    static final double PICKUP_SIZE = 0.9;
    /** Drift of a weapon pickup, to the left. */
    static final double PICKUP_SPEED = 2.4;
    /** Life of a weapon pickup. */
    static final double PICKUP_LIFE = 10.0;
    /** Points of a pickup of the weapon already held. */
    static final int PICKUP_POINTS = 100;
    /** Points of a spark taken at full power. */
    static final int SPARK_POINTS = 200;
    /** Points of each shield left when the nebula is crossed. */
    static final int SHIELD_POINTS = 500;
    /** Time a foe shows white after a hit. */
    static final double FLASH_TIME = 0.08;
    /** Amplitude of the shake of a hit, in meters. */
    static final double SHAKE_AMPLITUDE = 0.3;
    /** Frequency of the shake of a hit, in hertz. */
    static final double SHAKE_FREQUENCY = 24.0;
    /** Duration of the shake and of the flash of a hit. */
    static final double SHAKE_TIME = 0.35;
    /** Opacity of the flash of a hit at its start. */
    static final double FLASH_ALPHA = 0.5;
    /** Time scale of the slow motion of a hit. */
    static final double HURT_SLOW = 0.35;
    /** Real time of the slow motion of a hit. */
    static final double HURT_SLOW_TIME = 0.45;
    /** Time scale of the slow motion of the last hit. */
    static final double OVER_SLOW = 0.25;
    /** Real time of the slow motion, of the flash and of the zoom of the last hit. */
    static final double OVER_SLOW_TIME = 1.4;
    /** Zoom of the camera on the last hit. */
    static final double OVER_ZOOM = 1.5;

    /**
     * Private constructor.
     */
    private Tuning()
    {
        throw new UnsupportedOperationException();
    }
}
