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

/**
 * Every number that shapes the play, in one place to tune it; those of the pictures are in the classes that draw them.
 *
 * <p>
 * The world is the level: one tile is one meter, {@code x} to the right, {@code y} up, the bottom-left corner of tile
 * {@code (tx, ty)} at {@code (tx, ty)}. Speeds are meters per second, accelerations meters per second squared,
 * durations seconds. With the jump speed and the gravity below, a jump rises {@code 17² / (2 * 42)}, about 3.4 m, and
 * crosses about 6 m at full speed: the level never asks more than 3 m up or 4 tiles across.
 * </p>
 *
 * @since 11.0.0
 */
public final class Tuning
{
    /** Width of the box of the fox. */
    public static final double HERO_WIDTH = 0.7;
    /** Height of the box of the fox. */
    public static final double HERO_HEIGHT = 0.9;
    /** Top running speed. */
    public static final double RUN_SPEED = 7.5;
    /** Acceleration on the ground. */
    public static final double GROUND_ACCELERATION = 45.0;
    /** Acceleration in the air. */
    public static final double AIR_ACCELERATION = 28.0;
    /** Slowing down on the ground without a key. */
    static final double FRICTION = 55.0;
    /** Vertical speed of a jump: a short press is cut to {@link #JUMP_CUT} of it. */
    public static final double JUMP_SPEED = 17.0;
    /** Part of the vertical speed kept when the jump key is released while rising. */
    static final double JUMP_CUT = 0.4;
    /** Gravity, pulling down. */
    public static final double GRAVITY = -42.0;
    /** Fastest fall: 0.3 m per step at 60 steps per second, under half of the smallest box. */
    static final double TERMINAL_SPEED = 18.0;
    /**
     * Gravity of the fox along the track of a loop (ADR-0312): an eighth of {@link #GRAVITY}, so that the running speed
     * goes round a loop of the level, about 6.8 m/s at least, and a slower fox falls off its wall or slides back.
     */
    static final double LOOP_GRAVITY = GRAVITY / 8.0;
    /** Speed under which the fox falls off the wall or the ceiling of a loop. */
    static final double LOOP_GRIP = 3.0;
    /** Vertical speed of the bounce on a stomped monster. */
    static final double STOMP_BOUNCE = 12.0;
    /** Vertical speed of the bounce on a stomped monster while the jump key is held. */
    static final double STOMP_HIGH_BOUNCE = 16.0;
    /** Horizontal speed of the knock back of a hit. */
    static final double KNOCK_SPEED = 6.0;
    /** Vertical speed of the knock back of a hit. */
    static final double KNOCK_LIFT = 7.0;
    /** Time without control after a hit. */
    static final double KNOCK_TIME = 0.3;
    /** Time without damage after a hit: the fox blinks. */
    public static final double SAFE_TIME = 1.6;
    /** Margin of a stomp: the bottom of the fox may be this far under the top of the monster at the previous step. */
    static final double STOMP_MARGIN = 0.25;
    /** Vertical speed of the fox leaving the level when it loses a life. */
    static final double DEATH_LIFT = 13.0;
    /**
     * Height of the surface of the water at rest of the shipped {@code water.json}, in meters from the bottom of the
     * level: the line 440 of 480. The game derives it from the file; this is the default of the stage before it does,
     * and the value a test checks the file against.
     */
    public static final double WATER_HEIGHT = 1.25;
    /** Height under which the fox fell into a pit. */
    static final double PIT_DEPTH = -1.5;
    /** Height under which a monster or a crate fell out of the level: it is removed. */
    static final double LOST_DEPTH = -3.0;

    /** Width of the box of a bee. */
    static final double BEE_WIDTH = 0.7;
    /** Width of the box of every other monster. */
    static final double MONSTER_WIDTH = 0.8;
    /** Height of the box of a walker. */
    static final double WALKER_HEIGHT = 0.7;
    /** Height of the box of a flyer. */
    static final double FLYER_HEIGHT = 0.6;
    /** Distance under the feet where a walker looks for ground. */
    static final double WALKER_LOOK = 0.1;
    /** Distance ahead of its body where a walker looks for ground under its feet, one tile. */
    static final double WALKER_LEDGE = 1.0;
    /** Speed of a hedgehog. */
    static final double HEDGEHOG_SPEED = 2.0;
    /** Speed of a beetle. */
    static final double BEETLE_SPEED = 3.2;
    /** Speed of a bee. */
    static final double BEE_SPEED = 2.5;
    /** Distance of a bee from its spawn, on each side. */
    public static final double BEE_RANGE = 3.0;
    /** Bob of a bee, up and down. */
    static final double BEE_BOB = 0.35;
    /** Frequency of the bob of a bee, in radians per second. */
    static final double BEE_PULSE = 5.0;
    /** Speed of a bat. */
    static final double BAT_SPEED = 3.0;
    /** Distance of a bat from its spawn, up and down. */
    public static final double BAT_RANGE = 2.5;
    /** Time a stomped walker stays flat before it is removed. */
    public static final double SQUASH_TIME = 0.5;
    /** Speed of a defeated flyer, thrown up before it falls. */
    static final double FALL_LIFT = 4.0;
    /** Time a defeated flyer falls before it is removed. */
    static final double FALL_TIME = 1.5;
    /** Speed of a moving plank, going left and right. */
    static final double PLANK_SPEED = 2.0;
    /** Width of a moving plank. */
    static final double PLANK_WIDTH = 2.0;
    /** Thickness of a moving plank. */
    static final double PLANK_THICKNESS = 0.25;
    /** Speed of a lift, going up and down. */
    static final double LIFT_SPEED = 1.5;
    /** Thickness of a lift. */
    static final double LIFT_THICKNESS = 0.5;
    /** Side of a crate. */
    static final double CRATE_SIZE = 1.0;

    /** Health by default: the hits the fox takes before it loses a life. */
    public static final int DEFAULT_HEALTH = 3;
    /** Largest health. */
    public static final int MAX_HEALTH = 5;
    /** Lives by default. */
    public static final int DEFAULT_LIVES = 3;
    /** Largest number of lives. */
    public static final int MAX_LIVES = 9;
    /** Coins for an extra life. */
    public static final int COINS_PER_LIFE = 40;

    /** Points of a coin. */
    public static final int COIN_POINTS = 10;
    /** Points of the first monster stomped before landing, doubled for each next one. */
    public static final int STOMP_POINTS = 100;
    /** Most points of a stomp. */
    static final int MAX_STOMP_POINTS = 800;
    /** Points of a heart. */
    static final int HEART_POINTS = 200;
    /** Points of reaching the den. */
    public static final int GOAL_POINTS = 1000;
    /** Points per health left at the den. */
    public static final int HEALTH_POINTS = 100;

    /** Time of the "ready" pause at the start of a life. */
    public static final double READY_TIME = 1.5;
    /** Time from the loss of a life to the next start. */
    public static final double DEATH_TIME = 2.2;
    /** Time the fox walks into its den. */
    public static final double GOAL_TIME = 1.2;
    /** Time of the bump of a block. */
    static final double BUMP_TIME = 0.18;
    /** Time a coin out of a block rises, drawn. */
    static final double POP_TIME = 0.5;
    /** Time of a hit mark. */
    static final double MARK_TIME = 0.3;
    /** Time of the splash where something enters the water, drawn. */
    static final double SPLASH_TIME = 0.4;
    /** Time of the points shown over a stomp. */
    static final double POINTS_TIME = 0.8;

    /**
     * Private constructor.
     */
    private Tuning()
    {
        throw new UnsupportedOperationException();
    }
}
