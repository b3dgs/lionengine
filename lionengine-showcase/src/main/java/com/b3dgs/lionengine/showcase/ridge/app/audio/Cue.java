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
package com.b3dgs.lionengine.showcase.ridge.app.audio;

/**
 * The effects of the game: the file of each, and how its loudness and its pitch follow the strength of what is heard.
 *
 * <p>
 * A file may serve two effects at two pitches. A stronger blast is louder and lower; what belongs to the match rather
 * than to a place of the ridge is heard in the middle.
 * </p>
 */
enum Cue
{
    /** A crop leaves a barrel, stronger with the power. */
    FIRE("fire", 0.55, 0.85, 1.12, 0.17, Cue.HIGH),
    /** A cart throws itself with a bean. */
    LEAP("leap", 0.85, 0.85, 1.0, 0.0, Cue.HIGH),
    /** A blast, stronger with its radius. */
    BLAST("blast", 0.5, 1.0, 1.4, 0.5, Cue.HIGH),
    /** The blast of a pumpkin. */
    BLAST_BIG("blast-big", 1.0, 1.0, 1.0, 0.0, Cue.MATCH),
    /** Grapes burst into their berries. */
    SPLIT("berries", 0.8, 0.8, 1.0, 0.0, Cue.HIGH),
    /** A chestnut bounces, stronger with its speed. */
    BOUNCE("bounce", 0.3, 0.9, 1.1, 0.15, Cue.LOW),
    /** A clod raises the ground. */
    HEAP("heap", 0.9, 0.9, 1.0, 0.0, Cue.HIGH),
    /** Something falls in the water. */
    SPLASH(Cue.SPLASH_FILE, 0.8, 0.8, 1.0, 0.0, Cue.HIGH),
    /** A gunner is hurt, stronger with the damage. */
    HURT("hurt", 0.55, 0.9, 1.12, 0.2, Cue.LOW),
    /** A cart bursts. */
    LOST("lost", 1.0, 1.0, 1.0, 0.0, Cue.MATCH),
    /** A cart sinks. */
    SUNK("sunk", 0.95, 0.95, 1.0, 0.0, Cue.MATCH),
    /** A crate lands. */
    CRATE(Cue.CRATE_FILE, 0.8, 0.8, 1.0, 0.0, Cue.LOW),
    /** A blast destroys a crate. */
    CRATE_LOST(Cue.CRATE_FILE, 0.9, 0.9, 1.45, 0.0, Cue.LOW),
    /** A cart takes a crate. */
    PICKUP("pickup", 0.8, 0.8, 1.0, 0.0, Cue.HIGH),
    /** A turn starts. */
    TURN(Cue.TURN_FILE, 0.6, 0.6, 1.0, 0.0, Cue.CENTER),
    /** A crate starts to fall. */
    SUPPLY(Cue.TURN_FILE, 0.5, 0.5, 1.33, 0.0, Cue.CENTER),
    /** The water rises. */
    TIDE(Cue.SPLASH_FILE, 0.5, 0.5, 0.6, 0.0, Cue.CENTER),
    /** One of the last seconds, higher as they go. */
    TICK("tick", 0.5, 0.9, 1.0, -0.3, Cue.CENTER),
    /** The end of a match someone won. */
    WIN("win", 1.0, 1.0, 1.0, 0.0, Cue.CENTER),
    /** The end of a match nobody won, or won by the computer. */
    DRAW("draw", 1.0, 1.0, 1.0, 0.0, Cue.CENTER),
    /** A move in the menu, or a choice at full strength. */
    MENU("menu", 0.55, 0.9, 0.95, -0.2, Cue.CENTER);

    /** Name of the file of a splash. */
    private static final String SPLASH_FILE = "splash";
    /** Name of the file of a crate. */
    private static final String CRATE_FILE = "crate";
    /** Name of the file of the bell of a turn. */
    private static final String TURN_FILE = "turn";
    /** Priority of the small sounds. */
    private static final int LOW = 30;
    /** Priority of the shots and of the blasts. */
    private static final int HIGH = 60;
    /** Priority of what decides the match. */
    private static final int MATCH = 90;
    /** Priority of what is heard in the middle. */
    private static final int CENTER = 95;

    /** Name of its file. */
    private final String file;
    /** Gain without strength. */
    private final double quiet;
    /** Gain of full strength. */
    private final double loud;
    /** Pitch without strength. */
    private final double pitch;
    /** Pitch lost at full strength. */
    private final double fall;
    /** Priority of its voices. */
    private final int priority;

    /**
     * Creates an effect.
     *
     * @param file The name of its file.
     * @param quiet The gain without strength.
     * @param loud The gain of full strength.
     * @param pitch The pitch without strength.
     * @param fall The pitch lost at full strength.
     * @param priority The priority of its voices.
     */
    Cue(String file, double quiet, double loud, double pitch, double fall, int priority)
    {
        this.file = file;
        this.quiet = quiet;
        this.loud = loud;
        this.pitch = pitch;
        this.fall = fall;
        this.priority = priority;
    }

    /**
     * Returns the name of its file.
     *
     * @return The name, without folder nor extension.
     */
    String getFile()
    {
        return file;
    }

    /**
     * Returns the gain of a strength.
     *
     * @param strength The strength, from {@code 0} to {@code 1}.
     * @return The gain, from {@code 0} to {@code 1}.
     */
    double getGain(double strength)
    {
        return quiet + (loud - quiet) * strength;
    }

    /**
     * Returns the pitch of a strength.
     *
     * @param strength The strength, from {@code 0} to {@code 1}.
     * @return The pitch.
     */
    double getPitch(double strength)
    {
        return pitch - fall * strength;
    }

    /**
     * Returns the priority of its voices.
     *
     * @return The priority.
     */
    int getPriority()
    {
        return priority;
    }

    /**
     * Tells whether the effect belongs to the match, not to a place of the ridge.
     *
     * @return {@code true} if it is heard in the middle.
     */
    boolean isCentered()
    {
        return priority == CENTER;
    }
}
