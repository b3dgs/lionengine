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

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;

/**
 * Game options chosen in the menu: who plays, the side, the jellies, the maze, the difficulty, the lives, the volumes
 * and the keys of the two players. The display options belong to
 * {@link com.b3dgs.lionengine.showcase.DisplayOptions}. Kept in the settings file of the game between two runs
 * (REQ-SAVE-006, ADR-0193): the options by their name, the difficulty by the name of its constant, then the keys.
 *
 * <p>
 * Keys: four per player, in the order of {@link Direction#MOVES} (up, left, down, right), player 1 first: slot
 * {@code player * 4 + move}. By default player 1 uses the arrows and player 2 {@code W}, {@code A}, {@code S},
 * {@code D}; alone, player 1 uses both.
 * </p>
 */
final class Settings implements SettingsContent
{
    /** The maze choice of a random maze, after the crafted ones. */
    static final int RANDOM_MAZE = MazeLayouts.COUNT;
    /** Keys per player. */
    static final int MOVES = Direction.MOVES.length;
    /** Number of key slots. */
    static final int KEY_COUNT = Round.MAX_PLAYERS * MOVES;
    /** Largest volume. */
    static final int MAX_VOLUME = 10;

    /** Labels of the numbers, so that the menu allocates nothing. */
    private static final String[] NUMBERS =
    {
        "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10"
    };
    /** Key of the text of the normal side. */
    private static final String PUFFER = "side.puffer";
    /** Key of the text of the reverse side. */
    private static final String JELLY = "side.jelly";
    /** Member of the settings file: the number of players. */
    private static final String MEMBER_PLAYERS = "players";
    /** Member of the settings file: whether the players are the jellies. */
    private static final String MEMBER_REVERSE = "reverse";
    /** Member of the settings file: the number of jellies. */
    private static final String MEMBER_HUNTERS = "hunters";
    /** Member of the settings file: the maze. */
    private static final String MEMBER_MAZE = "maze";
    /** Member of the settings file: the difficulty. */
    private static final String MEMBER_DIFFICULTY = "difficulty";
    /** Member of the settings file: the lives. */
    private static final String MEMBER_LIVES = "lives";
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

    /**
     * Returns the value after or before a value, wrapping around a range.
     *
     * @param value The value.
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     * @param min The smallest value.
     * @param max The largest value.
     * @return The new value.
     */
    static int cycle(int value, int step, int min, int max)
    {
        return min + Math.floorMod(value - min + step, max - min + 1);
    }

    /**
     * Returns the label of a number.
     *
     * @param value The number, in {@code [0, 10]}.
     * @return The label.
     */
    static String number(int value)
    {
        return NUMBERS[value];
    }

    /** Keys of the players, by slot. */
    private final KeySlots keys = new KeySlots(Key.UP, Key.LEFT, Key.DOWN, Key.RIGHT, Key.W, Key.A, Key.S, Key.D);
    /** Number of players. */
    private int players = 1;
    /** {@code true} in the reverse mode: the players are jellies. */
    private boolean reverse;
    /** Number of jellies. */
    private int hunters = Tuning.DEFAULT_HUNTERS;
    /** Maze: a crafted layout, or {@link #RANDOM_MAZE}. */
    private int maze;
    /** Skill of the computer. */
    private Difficulty difficulty = Difficulty.NORMAL;
    /** Lives at the start. */
    private int lives = Tuning.DEFAULT_LIVES;
    /** Music volume, from {@code 0} to {@value #MAX_VOLUME}. */
    private int music = DEFAULT_MUSIC;
    /** Effects volume, from {@code 0} to {@value #MAX_VOLUME}. */
    private int effects = DEFAULT_EFFECTS;

    /**
     * Creates the default settings: one player as the puffer, four jellies, the first maze, normal, three lives.
     */
    Settings()
    {
        super();
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_PLAYERS)
              .value(players)
              .name(MEMBER_REVERSE)
              .value(reverse)
              .name(MEMBER_HUNTERS)
              .value(hunters)
              .name(MEMBER_MAZE)
              .value(maze)
              .name(MEMBER_DIFFICULTY)
              .value(difficulty.name())
              .name(MEMBER_LIVES)
              .value(lives)
              .name(MEMBER_MUSIC)
              .value(music)
              .name(MEMBER_EFFECTS)
              .value(effects);
        keys.write(writer, MEMBER_KEYS);
    }

    @Override
    public void read(SettingsReader reader)
    {
        players = reader.getInt(MEMBER_PLAYERS, players, 1, Round.MAX_PLAYERS);
        reverse = reader.getBoolean(MEMBER_REVERSE, reverse);
        hunters = reader.getInt(MEMBER_HUNTERS, hunters, Tuning.MIN_HUNTERS, Tuning.MAX_HUNTERS);
        maze = reader.getInt(MEMBER_MAZE, maze, 0, RANDOM_MAZE);
        difficulty = reader.getEnum(MEMBER_DIFFICULTY, Difficulty.class, difficulty);
        lives = reader.getInt(MEMBER_LIVES, lives, 1, Tuning.MAX_LIVES);
        music = reader.getInt(MEMBER_MUSIC, music, 0, MAX_VOLUME);
        effects = reader.getInt(MEMBER_EFFECTS, effects, 0, MAX_VOLUME);
        keys.read(reader, MEMBER_KEYS);
    }

    /**
     * Changes the number of players.
     *
     * @param step {@code 1} for more, {@code -1} for fewer, wrapping around.
     */
    void cyclePlayers(int step)
    {
        players = cycle(players, step, 1, Round.MAX_PLAYERS);
    }

    /**
     * Switches between the puffer and the jellies.
     */
    void switchSide()
    {
        reverse = !reverse;
    }

    /**
     * Changes the number of jellies.
     *
     * @param step {@code 1} for more, {@code -1} for fewer, wrapping around.
     */
    void cycleHunters(int step)
    {
        hunters = cycle(hunters, step, Tuning.MIN_HUNTERS, Tuning.MAX_HUNTERS);
    }

    /**
     * Changes the maze.
     *
     * @param step {@code 1} for the next maze, {@code -1} for the previous one, wrapping around.
     */
    void cycleMaze(int step)
    {
        maze = cycle(maze, step, 0, RANDOM_MAZE);
    }

    /**
     * Changes the difficulty.
     *
     * @param step {@code 1} for the next difficulty, {@code -1} for the previous one, wrapping around.
     */
    void cycleDifficulty(int step)
    {
        final Difficulty[] values = Difficulty.values();
        difficulty = values[Math.floorMod(difficulty.ordinal() + step, values.length)];
    }

    /**
     * Changes the lives.
     *
     * @param step {@code 1} for more, {@code -1} for fewer, wrapping around.
     */
    void cycleLives(int step)
    {
        lives = cycle(lives, step, 1, Tuning.MAX_LIVES);
    }

    /**
     * Changes the music volume.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter, wrapping around.
     */
    void cycleMusic(int step)
    {
        music = cycle(music, step, 0, MAX_VOLUME);
    }

    /**
     * Changes the effects volume.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter, wrapping around.
     */
    void cycleEffects(int step)
    {
        effects = cycle(effects, step, 0, MAX_VOLUME);
    }

    /**
     * Returns the keys of the players.
     *
     * @return The keys, by slot.
     */
    KeySlots getKeys()
    {
        return keys;
    }

    /**
     * Returns the number of players.
     *
     * @return {@code 1} or {@code 2}.
     */
    int getPlayers()
    {
        return players;
    }

    /**
     * Tells whether the players are the jellies.
     *
     * @return {@code true} in the reverse mode.
     */
    boolean isReverse()
    {
        return reverse;
    }

    /**
     * Returns the key of the text of the side of the players.
     *
     * @return The key, {@code side.puffer} or {@code side.jelly}.
     */
    String getSideKey()
    {
        return reverse ? JELLY : PUFFER;
    }

    /**
     * Returns the number of jellies.
     *
     * @return The number, in the reverse mode at least the number of players.
     */
    int getHunters()
    {
        return hunters;
    }

    /**
     * Returns the maze.
     *
     * @return A crafted layout, or {@link #RANDOM_MAZE}.
     */
    int getMaze()
    {
        return maze;
    }

    /**
     * Returns the key of the text of the maze.
     *
     * @return The key, such as {@code maze.coral} or {@code maze.random}.
     */
    String getMazeKey()
    {
        return maze == RANDOM_MAZE ? MazeLayouts.RANDOM_KEY : MazeLayouts.getKey(maze);
    }

    /**
     * Returns the difficulty.
     *
     * @return The difficulty.
     */
    Difficulty getDifficulty()
    {
        return difficulty;
    }

    /**
     * Returns the lives at the start.
     *
     * @return The lives.
     */
    int getLives()
    {
        return lives;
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
