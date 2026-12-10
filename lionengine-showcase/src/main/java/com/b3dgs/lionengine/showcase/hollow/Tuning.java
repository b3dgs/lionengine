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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * Every number that shapes the game, in one place to tune it.
 *
 * <p>
 * The world is the level: a tile is one meter and 32 pixels, {@code x} to the right, {@code y} up, the bottom-left
 * corner of the map at {@code (0, 0)}; the frame shows {@value #VIEW_WIDTH} meters across at zoom 1. Speeds are
 * meters per second, durations seconds. The collision with the tiles is not swept: the fastest walker, the soldier
 * thrown back at {@value #KNOCK_SPEED} m/s, moves {@code 0.12} m per step, under half of its box.
 * </p>
 */
final class Tuning
{
    /** Width of the world the frame shows at zoom 1, in meters. */
    static final double VIEW_WIDTH = 20.0;
    /** Factor of a zoom in, divisor of a zoom out, for each press or notch of the wheel (ADR-0352). */
    static final double ZOOM_STEP = 1.25;
    /** Lowest zoom, the widest view: one step out of zoom 1, 25 meters across. */
    static final double ZOOM_MIN = 1.0 / ZOOM_STEP;
    /** Highest zoom, the closest view: three steps in from zoom 1, about 2, 10.24 meters across. */
    static final double ZOOM_MAX = ZOOM_STEP * ZOOM_STEP * ZOOM_STEP;
    /** Time the camera takes to reach the zoom asked, in seconds. */
    static final double ZOOM_TIME = 0.15;
    /** Width of the box of a walker, at its feet. */
    static final double BODY_WIDTH = 0.5;
    /** Height of the box of a walker, at its feet. */
    static final double BODY_HEIGHT = 0.4;
    /** Speed of the soldier walking. */
    static final double WALK_SPEED = 3.0;
    /** Speed of the soldier running. */
    static final double RUN_SPEED = 5.2;
    /** Part of its speed the soldier keeps while it swings. */
    static final double SWING_SLOW = 0.35;
    /** Part of its speed the soldier keeps while its shield is raised. */
    static final double GUARD_SLOW = 0.5;
    /** Part of the damage of a blow from the front the raised shield lets through, after the armor. */
    static final double GUARD_KEEP = 0.5;
    /**
     * Cosine of the half-angle of the front a raised shield covers, around the side it is raised toward: 90 degrees
     * each side.
     */
    static final double GUARD_ARC = 0.0;
    /** Longest time between the raise of the shield and a blow from the front for a parry, which blocks it all. */
    static final double PARRY_WINDOW = 0.2;
    /** Health of the soldier. */
    static final int MAX_HEALTH = 100;
    /** Endurance of the soldier. */
    static final double MAX_ENDURANCE = 100.0;
    /** Endurance a second of running costs. */
    static final double RUN_COST = 24.0;
    /** Endurance regained per second of rest. */
    static final double REGAIN = 20.0;
    /** Rest before the endurance comes back, after a run or a swing. */
    static final double REGAIN_DELAY = 0.6;
    /** Endurance an exhausted soldier must regain before it runs or swings again. */
    static final double RECOVERED = 35.0;
    /** Duration of a swing of the soldier. */
    static final double SWING_TIME = 0.3;
    /** Time of a swing at which the blow lands. */
    static final double SWING_HIT = 0.1;
    /** Rest between two swings. */
    static final double SWING_REST = 0.1;
    /** Reach of a swing, from the soldier to the monster. */
    static final double REACH = 1.55;
    /** Cosine of the half-angle of a swing around its aim: about 65 degrees each side. */
    static final double ARC = 0.42;
    /** Damage of a blow of the bare hands. */
    static final int FIST_DAMAGE = 5;
    /** Endurance a blow of the bare hands costs. */
    static final int FIST_EFFORT = 8;
    /** Rest of the soldier after it found nothing to shoot, in seconds. */
    static final double DRY_WAIT = 0.5;
    /** Speed of an arrow, in meters per second. */
    static final double SHOT_SPEED = 16.0;
    /** Farthest an arrow flies, in meters. */
    static final double SHOT_RANGE = 11.0;
    /** Distance under which an arrow strikes a monster, in meters. */
    static final double SHOT_RADIUS = 0.45;
    /** Part of the speed of the throw of a blow an arrow gives. */
    static final double SHOT_PUSH = 0.5;
    /** Health of a barrel: a blow of the bare hands does not break it, any weapon does. */
    static final int BARREL_HEALTH = 10;
    /** Distance of a barrel from the place a swing aims at under which it is struck, in meters. */
    static final double BARREL_REACH = 0.85;
    /** Distance from a fire under which the soldier burns, in meters. */
    static final double FIRE_RADIUS = 0.7;
    /** Distance from a fire under which it is heard, in meters. */
    static final double FIRE_HEARD = 4.5;
    /** Distance across from the soldier under which the sound of a place is heard: half the view and a meter. */
    static final double HEARD_X = VIEW_WIDTH / 2.0 + 1.0;
    /** Distance up or down from the soldier under which the sound of a place is heard: half the view and a meter. */
    static final double HEARD_Y = VIEW_WIDTH * 9.0 / 16.0 / 2.0 + 1.0;
    /** Time between two crackles of a fire heard, in seconds. */
    static final double FIRE_PERIOD = 1.5;
    /** Health a burn takes, whatever the armor. */
    static final int BURN_DAMAGE = 6;
    /** Time between two burns of a soldier standing in a fire, in seconds. */
    static final double BURN_PERIOD = 0.5;
    /** Share of the loot, in percent, by default. */
    static final int DEFAULT_LOOT = 100;
    /** Step of the share of the loot in the menu, in percent. */
    static final int LOOT_STEP = 50;
    /** Largest share of the loot the menu offers, in percent. */
    static final int MAX_LOOT = 200;
    /** Armor that halves the damage of a blow. */
    static final double ARMOR_HALF = 12.0;
    /** Speed at which a struck walker is thrown back. */
    static final double KNOCK_SPEED = 7.0;
    /** Time a struck walker cannot act. */
    static final double STUN_TIME = 0.22;
    /** Time without damage of the soldier after a blow. */
    static final double SAFE_TIME = 0.7;
    /** Time a slain monster lies before it is removed. */
    static final double CORPSE_TIME = 4.0;
    /** Time between the death of a monster and what it drops reaching the ground. */
    static final double DROP_DELAY = 0.35;
    /** Distance at which a monster sees the soldier. */
    static final double SIGHT = 6.5;
    /** Distance at which a monster loses the soldier. */
    static final double LOSE = 10.0;
    /** Distance at which a monster starts a blow. */
    static final double STRIKE_RANGE = 1.0;
    /** Reach of the blow of a monster when it lands. */
    static final double STRIKE_REACH = 1.3;
    /** Time of a blow of a monster at which it lands. */
    static final double STRIKE_HIT = 0.28;
    /** Duration of a blow of a monster. */
    static final double STRIKE_TIME = 0.42;
    /** Rest of a monster after a blow. */
    static final double RECOVER_TIME = 0.75;
    /** Part of its speed a monster walks at when it wanders. */
    static final double WANDER_PACE = 0.5;
    /** Longest walk of a wandering monster. */
    static final double WANDER_TIME = 3.5;
    /** Shortest rest of a wandering monster. */
    static final double REST_MIN = 0.4;
    /** Longest rest of a wandering monster. */
    static final double REST_MAX = 2.2;
    /** Farthest a wandering monster walks, in tiles. */
    static final int WANDER_TILES = 5;
    /** Distance at which a heavy monster starts a blow. */
    static final double HEAVY_RANGE = 1.4;
    /** Reach of the blow of a heavy monster when it lands. */
    static final double HEAVY_REACH = 1.9;
    /** Time of a blow of a heavy monster at which it lands. */
    static final double HEAVY_HIT = 0.4;
    /** Duration of a blow of a heavy monster. */
    static final double HEAVY_TIME = 0.7;
    /** Rest of a heavy monster after a blow. */
    static final double HEAVY_RECOVER = 1.1;
    /** Width of the box of a heavy monster, at its feet. */
    static final double HEAVY_WIDTH = 0.8;
    /** Distance under which two monsters push each other apart, the more the closer (the separation radius). */
    static final double CROWD = 1.0;
    /** Weight of the separation of the monsters against the walk, of length {@code 1} at their speed. */
    static final double CROWD_WEIGHT = 1.5;
    /** Distance at which the soldier picks an item up. */
    static final double PICK_RADIUS = 0.75;
    /** Distance the soldier must walk away from an item it left before picking it up again. */
    static final double LEAVE_RADIUS = 1.4;
    /** Distance at which the soldier throws an item of its backpack. */
    static final double TOSS = 1.0;
    /** Most monsters alive at once. */
    static final int MAX_MONSTERS = 34;
    /** Time between two monsters coming out of the lairs. */
    static final double RESPAWN_TIME = 2.5;
    /** Closest to the soldier a lair may be to let a monster out. */
    static final double RESPAWN_DISTANCE = 9.0;
    /** One monster in this many coming out of a lair is the stronger of its family. */
    static final int ELITE_ODDS = 5;
    /** Pause before a hunt. */
    static final double READY_TIME = 1.2;
    /** Time after the end of a hunt before a press leaves it. */
    static final double OVER_TIME = 1.5;
    /** Amplitude of the shake of the camera when the soldier is struck, in meters. */
    static final double SHAKE_AMPLITUDE = 0.18;
    /** Frequency of the shake, in hertz. */
    static final double SHAKE_FREQUENCY = 28.0;
    /** Duration of the shake. */
    static final double SHAKE_TIME = 0.25;
    /** Opacity of the red flash when the soldier is struck. */
    static final double FLASH_ALPHA = 0.28;
    /** Columns of the backpack. */
    static final int BACKPACK_COLUMNS = 8;
    /** Rows of the backpack. */
    static final int BACKPACK_ROWS = 5;
    /** Cells of the belt. */
    static final int BELT_CELLS = 4;
    /** Monsters to slay, by default. */
    static final int DEFAULT_FOES = 30;
    /** Step of the monsters to slay in the menu. */
    static final int FOES_STEP = 10;
    /** Most monsters to slay the menu offers. */
    static final int MAX_FOES = 60;

    /**
     * Private constructor.
     */
    private Tuning()
    {
        throw new UnsupportedOperationException();
    }
}
