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
package com.b3dgs.lionengine.showcase.fell.app.save;

import java.util.Locale;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.ArmorSlot;
import com.b3dgs.lionengine.showcase.fell.Difficulty;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.MatchSettings;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Weapon;

/**
 * The options of the game chosen in its menu: who plays, the difficulty, the rounds, the weather, the loadout of each
 * soldier, the gore, the volumes, the rumble, what each player plays with, and the keys and the buttons of both.
 * The display options and the language belong to the showcase. Kept in the settings file of the game between two runs
 * (REQ-SAVE-006, ADR-0193, ADR-0504).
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

    /** Member of the settings file: who plays. */
    private static final String MEMBER_MODE = "mode";
    /** Member of the settings file: the difficulty. */
    private static final String MEMBER_DIFFICULTY = "difficulty";
    /** Member of the settings file: the rounds to win. */
    private static final String MEMBER_ROUNDS = "rounds";
    /** Member of the settings file: the weather. */
    private static final String MEMBER_WEATHER = "weather";
    /** Member of the settings file: the gore. */
    private static final String MEMBER_GORE = "gore";
    /** Member of the settings file: the music volume. */
    private static final String MEMBER_MUSIC = "music";
    /** Member of the settings file: the effects volume. */
    private static final String MEMBER_EFFECTS = "effects";
    /** Member of the settings file: the rumble. */
    private static final String MEMBER_RUMBLE = "rumble";
    /** Members of the settings file: the loadout of each side. */
    private static final String[] MEMBER_LOADOUTS =
    {
        "crimson", "azure"
    };
    /** Members of the settings file: what each player plays with. */
    private static final String[] MEMBER_DEVICES =
    {
        "crimson_device", "azure_device"
    };
    /** Member of the settings file: the keys of both players, by slot. */
    private static final String MEMBER_KEYS = "keys";
    /** Members of the settings file: the buttons of each player on a gamepad, by slot. */
    private static final String[] MEMBER_BUTTONS =
    {
        "crimson_buttons", "azure_buttons"
    };
    /** Member of a loadout: the weapon. */
    private static final String MEMBER_WEAPON = "weapon";
    /** Member of a loadout: the shield. */
    private static final String MEMBER_SHIELD = "shield";

    /** The two sides. */
    private static final Side[] SIDES = Side.values();
    /** The pieces of an armor. */
    private static final ArmorSlot[] SLOTS = ArmorSlot.values();
    /** Labels of the small numbers, from {@code 0} to the largest volume, so that the menu allocates nothing. */
    private static final String[] LABELS = new String[MAX_VOLUME + 1];

    static
    {
        for (int value = 0; value < LABELS.length; value++)
        {
            LABELS[value] = Integer.toString(value);
        }
    }

    /**
     * Returns the label of a volume or of a number of rounds.
     *
     * @param value The value, from {@code 0} to {@value #MAX_VOLUME}.
     * @return The label.
     */
    public static String getLabel(int value)
    {
        return LABELS[value];
    }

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
     * Returns the member of a loadout that holds the grade of a piece of armor.
     *
     * @param slot The piece.
     * @return The name of the member.
     */
    private static String getMember(ArmorSlot slot)
    {
        return slot.name().toLowerCase(Locale.ROOT);
    }

    /** The keys of both players. */
    private final KeySlots keys;
    /** The buttons of each player on a gamepad. */
    private final KeySlots[] buttons;
    /** The loadout of each side. */
    private final Loadout[] loadouts =
    {
        Loadout.DEFAULT, Loadout.DEFAULT.withWeapon(Weapon.AXE)
    };
    /** What each player plays with; a gamepad is chosen by one player at most. */
    private final Device[] devices =
    {
        Device.AUTO, Device.AUTO
    };
    /** Who plays. */
    private Mode mode = Mode.VS_CPU;
    /** How well the computer fights. */
    private Difficulty difficulty = Difficulty.NORMAL;
    /** Rounds to win. */
    private int rounds = Tuning.DEFAULT_ROUNDS;
    /** The weather of a match. */
    private Weather weather = Weather.RANDOM;
    /** What a blow shows. */
    private Gore gore = Gore.FULL;
    /** Music volume. */
    private int music = DEFAULT_MUSIC;
    /** Effects volume. */
    private int effects = DEFAULT_EFFECTS;
    /** {@code true} if the devices rumble. */
    private boolean rumble = true;

    /**
     * Creates the default settings: a player against the normal computer, two rounds to win in a
     * random weather, a shield and leather for both soldiers, a sword for the crimson one and an axe for the azure one,
     * the full gore.
     *
     * @param keys The keys of both players, with their defaults, kept: the menu changes them.
     * @param leftButtons The buttons of the crimson player on a gamepad, kept as the keys.
     * @param rightButtons The buttons of the azure player on a gamepad, kept as the keys.
     */
    public Settings(KeySlots keys, KeySlots leftButtons, KeySlots rightButtons)
    {
        super();

        this.keys = keys;
        buttons = new KeySlots[]
        {
            leftButtons, rightButtons
        };
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_MODE)
              .value(mode.name())
              .name(MEMBER_DIFFICULTY)
              .value(difficulty.name())
              .name(MEMBER_ROUNDS)
              .value(rounds)
              .name(MEMBER_WEATHER)
              .value(weather.name())
              .name(MEMBER_GORE)
              .value(gore.name())
              .name(MEMBER_MUSIC)
              .value(music)
              .name(MEMBER_EFFECTS)
              .value(effects)
              .name(MEMBER_RUMBLE)
              .value(rumble);
        for (final Side side : SIDES)
        {
            writer.name(MEMBER_LOADOUTS[side.ordinal()]).beginObject();
            write(writer, getLoadout(side));
            writer.endObject();
            writer.name(MEMBER_DEVICES[side.ordinal()]).value(getDevice(side).name());
            getButtons(side).write(writer, MEMBER_BUTTONS[side.ordinal()]);
        }
        keys.write(writer, MEMBER_KEYS);
    }

    /**
     * Writes a loadout.
     *
     * @param writer The writer, inside the object of the loadout.
     * @param loadout The loadout.
     */
    private static void write(JsonWriter writer, Loadout loadout)
    {
        writer.name(MEMBER_WEAPON).value(loadout.weapon().name()).name(MEMBER_SHIELD).value(loadout.shield());
        for (final ArmorSlot slot : SLOTS)
        {
            writer.name(getMember(slot)).value(loadout.getArmor(slot).name());
        }
    }

    @Override
    public void read(SettingsReader reader)
    {
        mode = reader.getEnum(MEMBER_MODE, Mode.class, mode);
        difficulty = reader.getEnum(MEMBER_DIFFICULTY, Difficulty.class, difficulty);
        rounds = reader.getInt(MEMBER_ROUNDS, rounds, 1, Tuning.MAX_ROUNDS);
        weather = reader.getEnum(MEMBER_WEATHER, Weather.class, weather);
        gore = reader.getEnum(MEMBER_GORE, Gore.class, gore);
        music = reader.getInt(MEMBER_MUSIC, music, 0, MAX_VOLUME);
        effects = reader.getInt(MEMBER_EFFECTS, effects, 0, MAX_VOLUME);
        rumble = reader.getBoolean(MEMBER_RUMBLE, rumble);
        for (final Side side : SIDES)
        {
            setLoadout(side, read(reader.getObject(MEMBER_LOADOUTS[side.ordinal()]), getLoadout(side)));
            final int rank = side.ordinal();
            devices[rank] = reader.getEnum(MEMBER_DEVICES[rank], Device.class, devices[rank]);
            getButtons(side).readButtons(reader, MEMBER_BUTTONS[rank]);
        }
        if (isTaken(Side.RIGHT, getDevice(Side.RIGHT)))
        {
            devices[Side.RIGHT.ordinal()] = Device.AUTO;
        }
        keys.read(reader, MEMBER_KEYS);
    }

    /**
     * Reads a loadout; a shield the hands cannot hold is left.
     *
     * @param reader The reader of the loadout.
     * @param current The loadout kept where the file offers nothing.
     * @return The loadout.
     */
    private static Loadout read(SettingsReader reader, Loadout current)
    {
        final Weapon weapon = reader.getEnum(MEMBER_WEAPON, Weapon.class, current.weapon());
        final boolean shield = reader.getBoolean(MEMBER_SHIELD, current.shield());
        Loadout loadout = current.withShield(false).withWeapon(weapon).withShield(shield && !weapon.isTwoHanded());
        for (final ArmorSlot slot : SLOTS)
        {
            loadout = loadout.withArmor(slot,
                                        reader.getEnum(getMember(slot), ArmorGrade.class, current.getArmor(slot)));
        }
        return loadout;
    }

    /**
     * Returns what a match is played with.
     *
     * @param seed The seed of the match.
     * @return The settings of the match.
     */
    public MatchSettings createMatch(long seed)
    {
        return new MatchSettings(getLoadout(Side.LEFT),
                                 getLoadout(Side.RIGHT),
                                 mode.isPlayer(Side.LEFT) ? null : difficulty,
                                 mode.isPlayer(Side.RIGHT) ? null : difficulty,
                                 rounds,
                                 seed);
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
     * Changes the difficulty.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleDifficulty(int step)
    {
        difficulty = cycle(difficulty, step);
    }

    /**
     * Changes the rounds to win, from {@code 1} to {@value Tuning#MAX_ROUNDS}, wrapping around.
     *
     * @param step {@code 1} for one more, {@code -1} for one less.
     */
    public void cycleRounds(int step)
    {
        rounds = Math.floorMod(rounds - 1 + step, Tuning.MAX_ROUNDS) + 1;
    }

    /**
     * Changes the weather.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleWeather(int step)
    {
        weather = cycle(weather, step);
    }

    /**
     * Changes the gore.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleGore(int step)
    {
        gore = cycle(gore, step);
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
     * Changes what a player plays with; the gamepad the other player chose is passed over.
     *
     * @param side The side of the player.
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleDevice(Side side, int step)
    {
        Device device = cycle(getDevice(side), step);
        if (isTaken(side, device))
        {
            device = cycle(device, step);
        }
        devices[side.ordinal()] = device;
    }

    /**
     * Tells whether a device is a gamepad the other player chose.
     *
     * @param side The side of the player.
     * @param device The device.
     * @return {@code true} if the player cannot have it.
     */
    private boolean isTaken(Side side, Device device)
    {
        return device.isPad() && device == getDevice(side.getOther());
    }

    /**
     * Returns what a player plays with.
     *
     * @param side The side of the player.
     * @return The device.
     */
    public Device getDevice(Side side)
    {
        return devices[side.ordinal()];
    }

    /**
     * Changes the weapon of a soldier; a two-hand weapon leaves the shield.
     *
     * @param side The side.
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleWeapon(Side side, int step)
    {
        final Loadout loadout = getLoadout(side);
        setLoadout(side, loadout.withWeapon(cycle(loadout.weapon(), step)));
    }

    /**
     * Gives a shield to a soldier or takes it back; nothing with a two-hand weapon.
     *
     * @param side The side.
     */
    public void toggleShield(Side side)
    {
        final Loadout loadout = getLoadout(side);
        setLoadout(side, loadout.withShield(!loadout.shield() && !loadout.weapon().isTwoHanded()));
    }

    /**
     * Changes the grade of a piece of armor of a soldier.
     *
     * @param side The side.
     * @param slot The piece.
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleArmor(Side side, ArmorSlot slot, int step)
    {
        final Loadout loadout = getLoadout(side);
        setLoadout(side, loadout.withArmor(slot, cycle(loadout.getArmor(slot), step)));
    }

    /**
     * Sets the loadout of a soldier.
     *
     * @param side The side.
     * @param loadout The loadout.
     */
    public void setLoadout(Side side, Loadout loadout)
    {
        loadouts[side.ordinal()] = loadout;
    }

    /**
     * Returns the loadout of a soldier.
     *
     * @param side The side.
     * @return The loadout.
     */
    public Loadout getLoadout(Side side)
    {
        return loadouts[side.ordinal()];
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
     * Returns how well the computer fights.
     *
     * @return The difficulty.
     */
    public Difficulty getDifficulty()
    {
        return difficulty;
    }

    /**
     * Returns the rounds to win.
     *
     * @return The rounds, from {@code 1} to {@value Tuning#MAX_ROUNDS}.
     */
    public int getRounds()
    {
        return rounds;
    }

    /**
     * Returns the weather of a match.
     *
     * @return The weather.
     */
    public Weather getWeather()
    {
        return weather;
    }

    /**
     * Returns what a blow shows.
     *
     * @return The gore.
     */
    public Gore getGore()
    {
        return gore;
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

    /**
     * Returns the buttons of a player on a gamepad.
     *
     * @param side The side of the player.
     * @return The buttons, by slot.
     */
    public KeySlots getButtons(Side side)
    {
        return buttons[side.ordinal()];
    }

    /**
     * Returns the keys of both players.
     *
     * @return The keys, by slot.
     */
    public KeySlots getKeys()
    {
        return keys;
    }
}
