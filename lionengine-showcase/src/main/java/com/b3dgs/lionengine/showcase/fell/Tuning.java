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
package com.b3dgs.lionengine.showcase.fell;

/**
 * The numbers that shape a duel and belong to no weapon, zone, armor or difficulty, in one place to tune it.
 *
 * <p>
 * The fight is on one line: {@code x} is the place along the ground, in meters, {@code 0} in the middle of the arena
 * and positive to the right; heights are above the ground, in meters. Durations are seconds, speeds meters per second.
 * The health and the endurance go from {@code 0} to {@value #HEALTH} and {@value #ENDURANCE}. The numbers were set from
 * the duels of two {@link Cpu}s, over many seeds.
 * </p>
 *
 * @since 11.0.0
 */
public final class Tuning
{
    /** Half the width of the arena, in meters: it goes from {@code -6.5} to {@code 6.5}. */
    public static final double ARENA_HALF = 6.5;
    /** Half the width of a soldier, in meters: the place of a soldier stays that far from the end of the arena. */
    public static final double BODY_HALF = 0.525;
    /** Distance between the places of two soldiers in contact, in meters: they never get closer. */
    public static final double BODY = 2.0 * BODY_HALF;
    /** Distance from the middle a soldier walks in from, at the start of a round. */
    public static final double ENTER = 5.0;
    /** Distance from the middle a soldier starts the fight at. */
    public static final double START = 1.8;

    /** Health of a fresh soldier. */
    public static final double HEALTH = 100.0;
    /** Endurance of a rested soldier. */
    public static final double ENDURANCE = 100.0;
    /** Damage a new shield absorbs before it splinters. */
    public static final double SHIELD = 65.0;
    /** How many times the damage of an axe counts on a shield. */
    static final double AXE_ON_SHIELD = 2.0;
    /** Weight of a shield. */
    static final double SHIELD_WEIGHT = 1.5;

    /** Largest number of rounds a match can ask for to be won. */
    public static final int MAX_ROUNDS = 3;
    /** Rounds that win a match by default. */
    public static final int DEFAULT_ROUNDS = 2;
    /** Duration of a round, in seconds. */
    public static final double ROUND_TIME = 90.0;
    /** Last seconds of a round that are told one by one. */
    public static final int WARNING_SECONDS = 10;
    /** Duration of the introduction of a round, in seconds. */
    public static final double INTRO_TIME = 2.0;
    /** Duration of the end of a round before the next one, in seconds. */
    public static final double ROUND_END_TIME = 3.0;

    /** Speed of a walk forward, without weight. */
    static final double FORWARD_SPEED = 3.2;
    /** Speed of a walk backward, without weight. */
    static final double BACKWARD_SPEED = 2.4;
    /** Pace of a soldier in its windup, a share of its walk. */
    static final double WINDUP_PACE = 0.5;
    /** Pace of a soldier behind its guard. */
    static final double GUARD_PACE = 0.4;
    /** Pace of an exhausted soldier. */
    static final double EXHAUSTED_PACE = 0.4;
    /** Smallest walk that is one. */
    static final double WALK_MIN = 0.1;
    /** Ground covered by the two steps of a stride, in meters. */
    static final double STRIDE = 1.5;

    /** Vertical speed at the start of a hop, without weight. */
    static final double JUMP_SPEED = 4.6;
    /** Gravity: with {@link #JUMP_SPEED} a hop without weight goes up to 0.62 m and lasts 0.54 s. */
    static final double GRAVITY = 17.0;
    /** Height of the feet a down attack passes under. */
    static final double LOW_CLEARANCE = 0.2;
    /** Vertical speed of a landing of full strength. */
    static final double LANDING_SPEED = 6.0;

    /** Speed lost for each unit of weight: the walk is divided by one plus this share of the weight. */
    static final double WEIGHT_ON_SPEED = 0.035;
    /** Speed of a hop lost for each unit of weight, in the same way. */
    static final double WEIGHT_ON_JUMP = 0.012;
    /** Endurance added to the cost of an attack for each unit of weight, a share of it. */
    static final double WEIGHT_ON_COST = 0.04;
    /** Return of the endurance lost for each unit of weight, in the way of the speed. */
    static final double WEIGHT_ON_REST = 0.06;

    /** Endurance that comes back in a second, without weight. */
    static final double REST_RATE = 32.0;
    /** Time without an effort before the endurance comes back, in seconds. */
    static final double REST_DELAY = 0.45;
    /** Smallest endurance a guard is raised with. */
    static final double GUARD_MIN = 3.0;
    /** Endurance a parry costs. */
    static final double PARRY_COST = 2.0;

    /** Endurance a shield spends for each point of damage it stops. */
    static final double SHIELD_COST = 0.6;
    /** Endurance a two-hand weapon spends for each point of damage it stops. */
    static final double TWO_HAND_COST = 0.75;
    /** Endurance a one-hand weapon without a shield spends for each point of damage it stops. */
    static final double ONE_HAND_COST = 0.95;
    /** Share of the damage that passes the guard of a two-hand weapon. */
    static final double TWO_HAND_LEAK = 0.2;
    /** Share of the damage that passes the guard of a one-hand weapon without a shield. */
    static final double ONE_HAND_LEAK = 0.3;

    /** Time a guard takes to be in place for a view: it stops an attack from its first step. */
    static final double GUARD_RAISE = 0.08;
    /** Time after a guard is raised within which it parries, with a shield, in seconds. */
    static final double SHIELD_PARRY = 0.15;
    /** Time after a guard is raised within which it parries, with a weapon alone, in seconds. */
    static final double WEAPON_PARRY = 0.08;
    /** Time between two guards that can parry: a guard raised again sooner only blocks. */
    static final double PARRY_PAUSE = 0.5;
    /** Time a soldier is held in its guard by a blow it blocks, in seconds. */
    static final double GUARD_STUN = 0.2;
    /** Time a parried soldier is off balance, in seconds. */
    static final double PARRIED_TIME = 0.65;
    /** Time a soldier whose guard broke is exhausted, in seconds. */
    static final double EXHAUSTED_TIME = 1.2;

    /** Damage of a blow on a soldier parried or exhausted, a factor. */
    static final double OPEN_DAMAGE = 1.25;
    /** Shortest stagger, in seconds. */
    static final double STAGGER_TIME = 0.24;
    /** Time added to a stagger for each point of damage. */
    static final double STAGGER_DAMAGE = 0.005;
    /** Shortest push back of a hit, in meters. */
    static final double PUSH = 0.3;
    /** Distance added to the push back for each point of damage. */
    static final double PUSH_DAMAGE = 0.015;
    /** Push back of a block, a share of that of a hit. */
    static final double BLOCK_PUSH = 0.5;
    /** Deceleration of a soldier pushed back. */
    static final double PUSH_DRAG = 16.0;
    /** End of a windup within which a strike of the same zone clashes with it, in seconds. */
    static final double CLASH_WINDOW = 0.08;
    /** Time two soldiers are shaken by a clash, in seconds. */
    static final double CLASH_TIME = 0.3;
    /** Push back of a clash, in meters. */
    static final double CLASH_PUSH = 0.55;
    /** Damage of a blow of full strength, on a zone without armor. */
    static final double FULL_DAMAGE = 50.0;

    /** Time after the end of an attack that landed within which the next one goes on with a combination, in seconds. */
    public static final double COMBO_WINDOW = 0.7;
    /** Time the sweep of {@link Combo#SCYTHE} adds to a stagger, in seconds. */
    static final double SCYTHE_DAZE = 0.45;
    /** Distance the thrust of {@link Combo#LUNGE} carries the soldier forward, in meters. */
    static final double LUNGE_ADVANCE = 0.8;
    /** Endurance the blow of {@link Combo#CRUSHER} takes from the opponent. */
    static final double CRUSHER_DRAIN = 25.0;

    /** Time after a blow blocked within which an attack that starts is a counterattack, in seconds. */
    static final double COUNTER_WINDOW = 0.45;
    /** Time after a blow parried within which an attack that starts is a counterattack, in seconds. */
    static final double PARRY_WINDOW = 0.65;
    /** Factor of the windup of a counterattack. */
    static final double COUNTER_TEMPO = 0.75;
    /** Factor of the damage of a counterattack. */
    static final double COUNTER_POWER = 1.2;
    /** Endurance a counterattack that lands gives back. */
    public static final double COUNTER_GAIN = 15.0;

    /** Time a fall takes, in seconds. */
    static final double FALL_TIME = 0.7;
    /** Time the pose of a victory takes, in seconds. */
    static final double VICTORY_TIME = 0.8;
    /** Time an attack or a hop asked for too early is kept, in seconds. */
    static final double BUFFER_TIME = 0.15;
    /** Rounding of a sum of steps, in seconds: a time that is over by less is over. */
    static final double EPSILON = 1.0e-6;

    /**
     * Private constructor.
     */
    private Tuning()
    {
        super();
    }
}
