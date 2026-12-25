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
package com.b3dgs.lionengine.showcase.fell.app.audio;

/**
 * The effects of the game: the files each plays, one after the other when there are several, and how its loudness and
 * its pitch follow the strength of what is heard (ADR-0504).
 *
 * <p>
 * The files are balanced between them, a gain of {@code 1} being as loud as recorded; the gains here put the quiet
 * things of a duel, its steps and the air of its blades, behind its blows. A stronger blow is louder and lower. An
 * effect whose pitch does not fall is tuned with the music, and always plays at its own pitch.
 * </p>
 */
enum Cue
{
    /** The blade of a one-hand weapon in the air. */
    SWING_LIGHT(0.4, 0.8, 1.05, 0.1, Cue.LOW, "swing-light"),
    /** A two-hand weapon in the air. */
    SWING_HEAVY(0.5, 0.85, 1.05, 0.12, Cue.LOW, "swing-heavy"),
    /** A blow on a body without armor. */
    FLESH(0.7, 1.0, 1.06, 0.14, Cue.HIGH, "flesh-1", "flesh-2", "flesh-3"),
    /** A blow on leather. */
    LEATHER(0.7, 1.0, 1.06, 0.14, Cue.HIGH, "leather"),
    /** A blow on plate. */
    PLATE(0.7, 1.0, 1.06, 0.14, Cue.HIGH, "plate-1", "plate-2"),
    /** A weapon stopped by a weapon. */
    CLANG(0.6, 1.0, 1.06, 0.14, Cue.HIGH, "clang-1", "clang-2", "clang-3"),
    /** A sword stopped by a shield. */
    SHIELD(0.6, 1.0, 1.06, 0.14, Cue.HIGH, "shield-1", "shield-2", "shield-3"),
    /** An axe stopped by a shield. */
    CHOP(0.65, 1.0, 1.06, 0.14, Cue.HIGH, "chop"),
    /** A strike parried. */
    PARRY(1.0, 1.0, 1.0, 0.0, Cue.HIGH, "parry"),
    /** Two strikes that meet. */
    CLASH(0.85, 1.0, 1.03, 0.08, Cue.HIGH, "clash"),
    /** A shield that splinters. */
    SHIELD_BREAK(1.0, 1.0, 1.0, 0.0, Cue.HIGH, "shield-break"),
    /** The breath of a soldier whose guard broke. */
    GASP(0.95, 0.95, 1.0, 0.0, Cue.HIGH, Cue.BREATH),
    /** The short breath of a soldier too tired for the attack asked for. */
    TIRED(0.4, 0.4, 1.25, 0.0, Cue.LOW, Cue.BREATH),
    /** A hop. */
    JUMP(0.8, 0.8, 1.02, 0.04, Cue.LOW, "jump"),
    /** The end of a hop. */
    LAND(0.4, 1.0, 1.04, 0.1, Cue.LOW, "land"),
    /** A step. */
    STEP(0.25, 0.5, 1.03, 0.06, Cue.LOWEST, "step-1", "step-2"),
    /** A limb or a head cut off. */
    SEVER(0.9, 1.0, 1.03, 0.08, Cue.HIGH, "sever"),
    /** Blood. */
    SPURT(0.6, 0.85, 1.03, 0.08, Cue.HIGH, "spurt"),
    /** A body meets the ground. */
    BODY(0.8, 1.0, 1.03, 0.08, Cue.HIGH, "body-fall"),
    /** A cut head meets the ground. */
    HEAD(0.0, 1.0, 1.1, 0.2, Cue.LOW, "head-bounce"),
    /** The first two blows of a combination landed. */
    COMBO_READY(0.8, 0.8, 1.0, 0.0, Cue.LOW, "combo-ready"),
    /** A special attack starts. */
    SPECIAL_START(0.75, 0.95, 1.02, 0.04, Cue.HIGH, "special-start"),
    /** The sweep of a special attack lands. */
    SCYTHE(0.85, 1.0, 1.03, 0.08, Cue.HIGH, "scythe"),
    /** The special attack that breaks the guards lands. */
    SPLITTER(0.85, 1.0, 1.03, 0.08, Cue.HIGH, "splitter"),
    /** The thrust of a special attack lands. */
    LUNGE(0.85, 1.0, 1.03, 0.08, Cue.HIGH, "lunge"),
    /** The special attack that takes the breath lands. */
    CRUSHER(0.85, 1.0, 1.03, 0.08, Cue.HIGH, "crusher"),
    /** A counterattack starts. */
    COUNTER_START(0.9, 0.9, 1.0, 0.0, Cue.HIGH, "counter-start"),
    /** A counterattack lands. */
    COUNTER_HIT(0.9, 1.0, 1.0, 0.0, Cue.HIGH, "counter-hit"),
    /** A crow. */
    CROW(0.0, 0.7, 1.03, 0.06, Cue.LOWEST, "crow"),
    /** A clap of thunder near by. */
    THUNDER_NEAR(0.6, 0.95, 1.02, 0.05, Cue.HIGH, "thunder-1"),
    /** A clap of thunder over the hills. */
    THUNDER_MIDDLE(0.7, 1.0, 1.02, 0.05, Cue.HIGH, "thunder-2"),
    /** A far rumble of thunder. */
    THUNDER_FAR(0.6, 1.0, 1.02, 0.05, Cue.HIGH, "thunder-3"),
    /** An army that cheers far behind the duel. */
    CHEER(0.35, 0.8, 1.03, 0.05, Cue.LOWEST, "cheer-1", "cheer-2"),
    /** The horn of a charge far behind the duel. */
    FAR_HORN(0.4, 0.8, 1.0, 0.0, Cue.LOWEST, "far-horn"),
    /** A round opens. */
    HORN(0.9, 0.9, 1.0, 0.0, Cue.MATCH, "horn"),
    /** The fight starts. */
    FIGHT(1.0, 1.0, 1.0, 0.0, Cue.MATCH, "fight"),
    /** A round ends. */
    BELL(0.9, 0.9, 1.0, 0.0, Cue.MATCH, "bell"),
    /** The match is won. */
    VICTORY(1.0, 1.0, 1.0, 0.0, Cue.MATCH, "victory"),
    /** The last seconds begin. */
    WARNING(0.9, 0.9, 1.0, 0.0, Cue.MATCH, "warning"),
    /** One of the last seconds. */
    DRUM(0.45, 1.0, 1.0, 0.0, Cue.MATCH, "drum"),
    /** A move in a menu. */
    MENU(0.8, 0.8, 1.0, 0.0, Cue.MATCH, "menu"),
    /** A choice in a menu. */
    SELECT(0.9, 0.9, 1.0, 0.0, Cue.MATCH, "select");

    /** Priority of the sounds that go unnoticed. */
    private static final int LOWEST = 10;
    /** Priority of the sounds of a motion. */
    private static final int LOW = 30;
    /** Priority of the blows. */
    private static final int HIGH = 60;
    /** Priority of the sounds of the match and of the menus. */
    private static final int MATCH = 90;

    /** File of a breath. */
    private static final String BREATH = "exhausted";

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
    /** Names of its files. */
    private final String[] files;

    /**
     * Creates an effect.
     *
     * @param quiet The gain without strength.
     * @param loud The gain of full strength.
     * @param pitch The pitch without strength.
     * @param fall The pitch lost at full strength.
     * @param priority The priority of its voices.
     * @param files The names of its files.
     */
    Cue(double quiet, double loud, double pitch, double fall, int priority, String... files)
    {
        this.quiet = quiet;
        this.loud = loud;
        this.pitch = pitch;
        this.fall = fall;
        this.priority = priority;
        this.files = files;
    }

    /**
     * Returns the gain of a strength.
     *
     * @param strength The strength, in {@code [0, 1]}.
     * @return The gain, in {@code [0, 1]}.
     */
    double getGain(double strength)
    {
        return quiet + (loud - quiet) * strength;
    }

    /**
     * Returns the pitch of a strength.
     *
     * @param strength The strength, in {@code [0, 1]}.
     * @return The pitch.
     */
    double getPitch(double strength)
    {
        return pitch - fall * strength;
    }

    /**
     * Tells whether the effect is tuned: its pitch is never varied.
     *
     * @return {@code true} if it always plays at the same pitch.
     */
    boolean isTuned()
    {
        return fall <= 0.0;
    }

    /**
     * Tells whether the effect belongs to the match or to a menu, not to a place of the arena.
     *
     * @return {@code true} if it is heard in the middle.
     */
    boolean isCentered()
    {
        return priority == MATCH;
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
     * Returns the number of its files.
     *
     * @return The number, at least {@code 1}.
     */
    int getCount()
    {
        return files.length;
    }

    /**
     * Returns the name of a file.
     *
     * @param index The rank, from {@code 0}.
     * @return The name, without folder nor extension.
     */
    String getFile(int index)
    {
        return files[index];
    }
}
