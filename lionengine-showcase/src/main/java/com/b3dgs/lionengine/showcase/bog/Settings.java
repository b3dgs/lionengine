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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;

/**
 * Game options chosen in the menu (ADR-0272, "Menus, options and settings"): the faction of the player, the map, the
 * fog (ADR-0286), the name of the player in network play (ADR-0288), the volumes and the keys of a match. The display
 * options belong to {@link com.b3dgs.lionengine.showcase.DisplayOptions}. Kept in the settings file of the game,
 * folder {@code bog}, between two runs (REQ-SAVE-006, ADR-0193): the options by their name, then the keys.
 */
final class Settings implements SettingsContent
{
    /** Key slot of the scroll up. */
    static final int UP = 0;
    /** Key slot of the scroll down. */
    static final int DOWN = 1;
    /** Key slot of the scroll to the left. */
    static final int LEFT = 2;
    /** Key slot of the scroll to the right. */
    static final int RIGHT = 3;
    /** Key slot of the pause. */
    static final int PAUSE = 4;
    /** Number of key slots. */
    static final int KEY_COUNT = 5;
    /** Largest volume. */
    static final int MAX_VOLUME = 10;
    /** The name of the player in network play by default. */
    static final String DEFAULT_NAME = "PLAYER";
    /** Member of the settings file: the faction of the player. */
    private static final String MEMBER_FACTION = "faction";
    /** Member of the settings file: the level of the computer player (ADR-0287). */
    private static final String MEMBER_COMPUTER = "computer";
    /** Member of the settings file: the map. */
    private static final String MEMBER_MAP = "map";
    /** Member of the settings file: the fog. */
    private static final String MEMBER_FOG = "fog";
    /**
     * Member of the settings file: the name of the player in network play, an object of its length and its characters
     * by rank ({@code length}, {@code c0}, {@code c1}...), their code points: the shared reader reads no text member
     * (ADR-0288).
     */
    private static final String MEMBER_NAME = "name";
    /** Member of the name: its length. */
    private static final String NAME_LENGTH = "length";
    /** Prefix of a member of the name: a character. */
    private static final String NAME_CHARACTER = "c";
    /** The highest code point of a character of the name. */
    private static final int HIGHEST = 0xFFFF;
    /** Member of the settings file: the music volume. */
    private static final String MEMBER_MUSIC = "music";
    /** Member of the settings file: the effects volume. */
    private static final String MEMBER_EFFECTS = "effects";
    /** Member of the settings file: the keys, by slot. */
    private static final String MEMBER_KEYS = "keys";
    /** Music volume by default. */
    private static final int DEFAULT_MUSIC = 6;
    /** Effects volume by default. */
    private static final int DEFAULT_EFFECTS = 8;
    /** Labels of the volumes, from {@code 0} to the largest, so that the menu allocates nothing. */
    private static final String[] LABELS = new String[MAX_VOLUME + 1];

    static
    {
        for (int value = 0; value < LABELS.length; value++)
        {
            LABELS[value] = Integer.toString(value);
        }
    }

    /**
     * Returns the label of a volume.
     *
     * @param value The volume, from {@code 0} to {@value #MAX_VOLUME}.
     * @return Its label.
     */
    static String label(int value)
    {
        return LABELS[value];
    }

    /** Keys of a match, by slot. */
    private final KeySlots keys = new KeySlots(Key.UP, Key.DOWN, Key.LEFT, Key.RIGHT, Key.P);
    /** The faction of the player. */
    private Faction faction = Faction.GOBLINS;
    /** The level of the computer player. */
    private Skill computer = Skill.NORMAL;
    /** The map. */
    private MapChoice map = MapChoice.CROSSING;
    /** The fog of a match. */
    private Fog fog = Fog.FULL;
    /** The name of the player in network play. */
    private String name = DEFAULT_NAME;
    /** Music volume. */
    private int music = DEFAULT_MUSIC;
    /** Effects volume. */
    private int effects = DEFAULT_EFFECTS;

    /**
     * Creates the default options.
     */
    Settings()
    {
        super();
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_FACTION)
              .value(faction.name())
              .name(MEMBER_COMPUTER)
              .value(computer.name())
              .name(MEMBER_MAP)
              .value(map.name())
              .name(MEMBER_FOG)
              .value(fog.name())
              .name(MEMBER_NAME)
              .beginObject()
              .name(NAME_LENGTH)
              .value(name.length());
        for (int i = 0; i < name.length(); i++)
        {
            writer.name(NAME_CHARACTER + i).value(name.charAt(i));
        }
        writer.endObject()
              .name(MEMBER_MUSIC)
              .value(music)
              .name(MEMBER_EFFECTS)
              .value(effects);
        keys.write(writer, MEMBER_KEYS);
    }

    @Override
    public void read(SettingsReader reader)
    {
        faction = reader.getEnum(MEMBER_FACTION, Faction.class, faction);
        computer = reader.getEnum(MEMBER_COMPUTER, Skill.class, computer);
        map = reader.getEnum(MEMBER_MAP, MapChoice.class, map);
        fog = reader.getEnum(MEMBER_FOG, Fog.class, fog);
        name = readName(reader.getObject(MEMBER_NAME), name);
        music = reader.getInt(MEMBER_MUSIC, music, 0, MAX_VOLUME);
        effects = reader.getInt(MEMBER_EFFECTS, effects, 0, MAX_VOLUME);
        keys.read(reader, MEMBER_KEYS);
    }

    /**
     * Reads the name of the player, kept when the member is missing or holds a character the font has not.
     *
     * @param reader The reader of the member of the name.
     * @param kept The name kept otherwise.
     * @return The name.
     */
    private static String readName(SettingsReader reader, String kept)
    {
        final int length = reader.getInt(NAME_LENGTH, 0, 0, Session.NAME_LENGTH);
        final StringBuilder read = new StringBuilder(length);
        for (int i = 0; i < length; i++)
        {
            final int character = reader.getInt(NAME_CHARACTER + i, 0, 0, HIGHEST);
            if (GameText.CHARACTERS.indexOf(character) >= 0)
            {
                read.append((char) character);
            }
        }
        final String text = read.toString().trim();
        return text.isEmpty() || text.length() != length ? kept : text;
    }

    /**
     * Sets the name of the player in network play.
     *
     * @param typed The name, its characters of the font, trimmed; an empty name keeps the previous one.
     */
    void setName(String typed)
    {
        if (!typed.isEmpty())
        {
            name = typed;
        }
    }

    /**
     * Returns the name of the player in network play.
     *
     * @return The name, {@value #DEFAULT_NAME} by default.
     */
    String getName()
    {
        return name;
    }

    /**
     * Switches the faction of the player.
     */
    void toggleFaction()
    {
        faction = faction.getOther();
    }

    /**
     * Changes the level of the computer player, cyclically.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    void changeComputer(int step)
    {
        computer = computer.next(step);
    }

    /**
     * Changes the map, cyclically.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    void changeMap(int step)
    {
        map = map.next(step);
    }

    /**
     * Changes the fog, cyclically.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    void changeFog(int step)
    {
        fog = fog.next(step);
    }

    /**
     * Changes the music volume, cyclically.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    void changeMusic(int step)
    {
        music = Math.floorMod(music + step, MAX_VOLUME + 1);
    }

    /**
     * Changes the effects volume, cyclically.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    void changeEffects(int step)
    {
        effects = Math.floorMod(effects + step, MAX_VOLUME + 1);
    }

    /**
     * Returns the keys of a match.
     *
     * @return The keys, by slot.
     */
    KeySlots getKeys()
    {
        return keys;
    }

    /**
     * Returns the faction of the player.
     *
     * @return The faction.
     */
    Faction getFaction()
    {
        return faction;
    }

    /**
     * Returns the level of the computer player.
     *
     * @return The level.
     */
    Skill getComputer()
    {
        return computer;
    }

    /**
     * Returns the map.
     *
     * @return The map.
     */
    MapChoice getMap()
    {
        return map;
    }

    /**
     * Returns the fog of a match.
     *
     * @return The fog, {@link Fog#FULL} by default.
     */
    Fog getFog()
    {
        return fog;
    }

    /**
     * Returns the music volume.
     *
     * @return The volume, from {@code 0} to {@value #MAX_VOLUME}.
     */
    int getMusic()
    {
        return music;
    }

    /**
     * Returns the effects volume.
     *
     * @return The volume, from {@code 0} to {@value #MAX_VOLUME}.
     */
    int getEffects()
    {
        return effects;
    }
}
