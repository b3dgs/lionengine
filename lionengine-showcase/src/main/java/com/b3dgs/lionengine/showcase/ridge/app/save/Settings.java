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
package com.b3dgs.lionengine.showcase.ridge.app.save;

import java.util.Locale;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;
import com.b3dgs.lionengine.showcase.ridge.Setup;
import com.b3dgs.lionengine.showcase.ridge.Skill;

/**
 * The options of the game chosen in its menu, and the matches won against the computer. The display options and the
 * language belong to the showcase. Kept in the settings file of the game between two runs; a value the file does not
 * hold, or holds wrong, gives its default.
 *
 * @since 11.0.0
 */
public final class Settings implements SettingsContent
{
    /** Largest volume. */
    public static final int MAX_VOLUME = 10;

    /** Music volume by default. */
    private static final int DEFAULT_MUSIC = 6;
    /** Effects volume by default. */
    private static final int DEFAULT_EFFECTS = 8;
    /** Most matches counted. */
    private static final int MOST_WINS = 9999;
    /** Member of the settings file: who plays. */
    private static final String MEMBER_MODE = "mode";
    /** Member of the settings file: how well the computer plays. */
    private static final String MEMBER_SKILL = "skill";
    /** Member of the settings file: the landscape. */
    private static final String MEMBER_LAND = "land";
    /** Member of the settings file: the music volume. */
    private static final String MEMBER_MUSIC = "music";
    /** Member of the settings file: the effects volume. */
    private static final String MEMBER_EFFECTS = "effects";
    /** Member of the settings file: the rumble. */
    private static final String MEMBER_RUMBLE = "rumble";
    /** Start of the members of the settings file that count the matches won, the skill following. */
    private static final String MEMBER_WINS = "wins_";
    /** The skills. */
    private static final Skill[] SKILLS = Skill.values();

    /**
     * Returns the value after or before one, wrapping around.
     *
     * @param <E> The type of the values.
     * @param current The current value.
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     * @return The new value.
     */
    private static <E extends Enum<E>> E cycle(E current, int step)
    {
        final E[] values = current.getDeclaringClass().getEnumConstants();
        return values[Math.floorMod(current.ordinal() + step, values.length)];
    }

    /**
     * Returns the member that counts the matches won against a skill.
     *
     * @param skill The skill.
     * @return The name of the member.
     */
    private static String getMember(Skill skill)
    {
        return MEMBER_WINS + skill.name().toLowerCase(Locale.ROOT);
    }

    /** Matches won against the computer, by skill. */
    private final int[] wins = new int[SKILLS.length];
    /** Who plays. */
    private Mode mode = Mode.ONE_PLAYER;
    /** How well the computer plays. */
    private Skill skill = Skill.NORMAL;
    /** The landscape. */
    private Land land = Land.RANDOM;
    /** Music volume. */
    private int music = DEFAULT_MUSIC;
    /** Effects volume. */
    private int effects = DEFAULT_EFFECTS;
    /** {@code true} if the devices rumble. */
    private boolean rumble = true;

    /**
     * Creates the default settings: a person against the normal computer, on a landscape drawn at each match.
     */
    public Settings()
    {
        super();
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_MODE)
              .value(mode.name())
              .name(MEMBER_SKILL)
              .value(skill.name())
              .name(MEMBER_LAND)
              .value(land.name())
              .name(MEMBER_MUSIC)
              .value(music)
              .name(MEMBER_EFFECTS)
              .value(effects)
              .name(MEMBER_RUMBLE)
              .value(rumble);
        for (final Skill won : SKILLS)
        {
            writer.name(getMember(won)).value(getWins(won));
        }
    }

    @Override
    public void read(SettingsReader reader)
    {
        mode = reader.getEnum(MEMBER_MODE, Mode.class, mode);
        skill = reader.getEnum(MEMBER_SKILL, Skill.class, skill);
        land = reader.getEnum(MEMBER_LAND, Land.class, land);
        music = reader.getInt(MEMBER_MUSIC, music, 0, MAX_VOLUME);
        effects = reader.getInt(MEMBER_EFFECTS, effects, 0, MAX_VOLUME);
        rumble = reader.getBoolean(MEMBER_RUMBLE, rumble);
        for (final Skill won : SKILLS)
        {
            wins[won.ordinal()] = reader.getInt(getMember(won), getWins(won), 0, MOST_WINS);
        }
    }

    /**
     * Changes who plays.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleMode(int step)
    {
        mode = cycle(mode, step);
    }

    /**
     * Changes how well the computer plays.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleSkill(int step)
    {
        skill = cycle(skill, step);
    }

    /**
     * Changes the landscape.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleLand(int step)
    {
        land = cycle(land, step);
    }

    /**
     * Changes the music volume, wrapping around.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter.
     */
    public void changeMusic(int step)
    {
        music = Math.floorMod(music + step, MAX_VOLUME + 1);
    }

    /**
     * Changes the effects volume, wrapping around.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter.
     */
    public void changeEffects(int step)
    {
        effects = Math.floorMod(effects + step, MAX_VOLUME + 1);
    }

    /**
     * Turns the rumble on or off.
     */
    public void toggleRumble()
    {
        rumble = !rumble;
    }

    /**
     * Counts a match won against the computer of the skill chosen.
     */
    public void addWin()
    {
        wins[skill.ordinal()] = Math.min(MOST_WINS, wins[skill.ordinal()] + 1);
    }

    /**
     * Returns the matches won against a skill.
     *
     * @param against The skill of the computer.
     * @return The matches won.
     */
    public int getWins(Skill against)
    {
        return wins[against.ordinal()];
    }

    /**
     * Returns who plays.
     *
     * @return The mode.
     */
    public Mode getMode()
    {
        return mode;
    }

    /**
     * Returns what a match starts from, with the land and the computer the player chose.
     *
     * @param who Who plays.
     * @param seed The seed of the match, which draws the land when it is left to chance.
     * @return The setup.
     */
    public Setup getSetup(Mode who, long seed)
    {
        return new Setup(land.getLandscape(seed), who.getFirst(), who.getSecond(), skill);
    }

    /**
     * Returns how well the computer plays.
     *
     * @return The skill.
     */
    public Skill getSkill()
    {
        return skill;
    }

    /**
     * Returns the landscape.
     *
     * @return The landscape asked for.
     */
    public Land getLand()
    {
        return land;
    }

    /**
     * Returns the music volume.
     *
     * @return The volume, from {@code 0} to {@value #MAX_VOLUME}.
     */
    public int getMusic()
    {
        return music;
    }

    /**
     * Returns the effects volume.
     *
     * @return The volume, from {@code 0} to {@value #MAX_VOLUME}.
     */
    public int getEffects()
    {
        return effects;
    }

    /**
     * Tells whether the devices rumble.
     *
     * @return {@code true} if the rumble is on.
     */
    public boolean isRumble()
    {
        return rumble;
    }
}
