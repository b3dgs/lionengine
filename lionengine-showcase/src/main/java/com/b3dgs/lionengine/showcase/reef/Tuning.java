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
package com.b3dgs.lionengine.showcase.reef;

/**
 * Every number that shapes the game, in one place to tune it.
 *
 * <p>
 * The world is the maze: one tile is one meter, {@code x} to the right, {@code y} up, the center of tile
 * {@code (tx, ty)} at {@code (tx + 0.5, ty + 0.5)}. Speeds are tiles per second, durations seconds.
 * </p>
 */
final class Tuning
{
    /** Speed of a puffer played by a player. */
    static final double EATER_SPEED = 7.0;
    /** Speed of a puffer played by the computer, in the reverse mode. */
    static final double AI_EATER_SPEED = 6.4;
    /** Speed of a jelly hunting. */
    static final double HUNTER_SPEED = 6.6;
    /** Speed of a scared jelly. */
    static final double SCARED_SPEED = 4.2;
    /** Speed of the eyes of an eaten jelly, going home. */
    static final double RETURN_SPEED = 13.0;
    /** Speed of a jelly leaving its house. */
    static final double HOUSE_SPEED = 4.0;
    /** Speed gained per level, as a fraction of the base speed. */
    static final double LEVEL_GAIN = 0.04;
    /** Largest speed gained by the levels. */
    static final double MAX_LEVEL_GAIN = 0.24;
    /** Duration of the "ready" pause at the start of a level. */
    static final double READY_TIME = 2.2;
    /** Duration of the "ready" pause after a catch. */
    static final double RESTART_TIME = 1.2;
    /** Duration of the catch, before the restart. */
    static final double CAUGHT_TIME = 1.6;
    /** Duration of the end of a level. */
    static final double CLEARED_TIME = 2.2;
    /** Duration of the power of a sea star, at the first level. */
    static final double POWER_TIME = 6.0;
    /** Power duration lost per level. */
    static final double POWER_LOSS = 0.5;
    /** Shortest power duration. */
    static final double MIN_POWER_TIME = 2.5;
    /** Last seconds of the power, when the scared jellies blink. */
    static final double BLINK_TIME = 1.6;
    /** Duration of a scatter phase, when the jellies go to their corners. */
    static final double SCATTER_TIME = 6.0;
    /** Duration of a chase phase. */
    static final double CHASE_TIME = 20.0;
    /** Delay between the releases of two jellies from their house. */
    static final double RELEASE_GAP = 2.0;
    /** Side of the contact box of a puffer or a jelly, in meters. */
    static final double CONTACT = 0.5;
    /** Points of a pearl. */
    static final int PEARL_POINTS = 10;
    /** Points of a sea star. */
    static final int STAR_POINTS = 50;
    /** Points of the first jelly eaten during one power; each next one doubles them. */
    static final int GULP_POINTS = 200;
    /** Points of a catch of the puffer by a player jelly, per level, in the reverse mode. */
    static final int CATCH_POINTS = 500;
    /** Tiles ahead of the puffer aimed at by the ambusher jelly. */
    static final int AMBUSH = 4;
    /** Tiles ahead of the puffer used by the flanker jelly. */
    static final int FLANK = 2;
    /** Distance under which the shy jelly goes back to its corner, in tiles. */
    static final int SHY_DISTANCE = 8;
    /** Distance to a jelly under which the computer puffer goes for a sea star, in tiles. */
    static final int STAR_ALERT = 8;
    /** Fewest jellies. */
    static final int MIN_HUNTERS = 1;
    /** Most jellies. */
    static final int MAX_HUNTERS = 6;
    /** Jellies by default. */
    static final int DEFAULT_HUNTERS = 4;
    /** Most lives. */
    static final int MAX_LIVES = 5;
    /** Lives by default. */
    static final int DEFAULT_LIVES = 3;
    /** Shake of the camera when the computer eats a player, in meters. */
    static final double SHAKE_AMPLITUDE = 0.35;
    /** Frequency of the shake, in hertz. */
    static final double SHAKE_FREQUENCY = 20.0;
    /** Duration of the shake and of the flash. */
    static final double SHAKE_TIME = 0.45;
    /** Opacity of the flash at its start. */
    static final double FLASH_ALPHA = 0.7;
    /** Duration of a score shown where it was won. */
    static final double POPUP_TIME = 1.0;

    /**
     * Private constructor.
     */
    private Tuning()
    {
        throw new UnsupportedOperationException();
    }
}
