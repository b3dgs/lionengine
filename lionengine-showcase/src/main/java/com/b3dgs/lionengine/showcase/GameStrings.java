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
package com.b3dgs.lionengine.showcase;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StringTableLoader;

/**
 * The texts of a showcase game in the language of the player, read from its strings files (ADR-0200, ADR-0204).
 *
 * <p>
 * A game ships one strings file per {@link Language} under {@code strings/<tag>.json} in its folder; the texts shared
 * by every game (the display and gamepad options, the language option) are in {@code strings/common-<tag>.json} of the
 * folder {@value PackagedResources#COMMON}, served after the folder of the game. A key is read from the game file of
 * the language, then from the common file of the language, then from the English files: a text not translated yet
 * shows in English. Every file is read when the game starts, so changing the language reads nothing. The fonts have no
 * small letters: every text is written in capitals, with the characters of {@link GameText#CHARACTERS}.
 * </p>
 *
 * <p>
 * The language is kept in the settings file of the game (member {@value #MEMBER_LANGUAGE}, by its name); a first run
 * takes the language of the system ({@link Language#fromSystem()}), or English when the game does not offer it.
 * Reading a text allocates nothing; runtime thread
 * only.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameStrings implements SettingsContent
{
    /** Folder of the strings files, in the folder of the game. */
    public static final String FOLDER = "strings/";
    /** Extension of a strings file. */
    public static final String EXTENSION = ".json";
    /** Start of the name of a common strings file. */
    public static final String COMMON = "common-";
    /** Member of the settings file giving the language. */
    static final String MEMBER_LANGUAGE = "language";

    /**
     * Returns the key of the strings file of a game in a language.
     *
     * @param language The language.
     * @return The key, such as {@code strings/fr.json}.
     */
    public static ResourceKey gameKey(Language language)
    {
        return new ResourceKey(FOLDER + language.getTag() + EXTENSION);
    }

    /**
     * Returns the key of the common strings file in a language.
     *
     * @param language The language.
     * @return The key, such as {@code strings/common-fr.json}.
     */
    public static ResourceKey commonKey(Language language)
    {
        return new ResourceKey(FOLDER + COMMON + language.getTag() + EXTENSION);
    }

    /**
     * Returns the key of the text of a choice.
     *
     * @param choice The choice.
     * @return The key, such as {@code difficulty.hard}.
     */
    private static String choiceKey(Enum<?> choice)
    {
        return choice.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT) + '.'
               + choice.name().toLowerCase(Locale.ROOT);
    }

    /** The languages the game offers, English first. */
    private final List<Language> languages;
    /** The tables of the languages, by ordinal, each with its fallbacks, {@code null} for one not offered. */
    private final StringTable[] tables = new StringTable[Language.values().length];
    /** The keys of the choices, built once per choice. */
    private final Map<Enum<?>, String> choiceKeys = new HashMap<>();
    /** The current language. */
    private Language language;
    /** The table of the current language. */
    private StringTable table;
    /** Count of the changes of language, so that a text built from the strings knows when to build again. */
    private int revision;

    /**
     * Reads the strings files of a game and of the showcase, in the languages of every game, and takes the language of
     * the system.
     *
     * @param resources The resources of the game, serving the folder of the game then the common folder.
     * @throws ResourceException If a strings file is missing or cannot be read.
     * @throws DefinitionException If a strings file is invalid.
     */
    public GameStrings(Resources resources)
    {
        this(resources, Language.EVERY_GAME);
    }

    /**
     * Reads the strings files of a game and of the showcase, in the languages the game offers, and takes the language
     * of the system when it is one of them.
     *
     * @param resources The resources of the game, serving the folder of the game then the common folder.
     * @param languages The languages the game offers, English among them, in the order of the menu.
     * @throws ResourceException If a strings file is missing or cannot be read.
     * @throws DefinitionException If a strings file is invalid.
     */
    public GameStrings(Resources resources, List<Language> languages)
    {
        this.languages = List.copyOf(languages);
        final StringTableLoader loader = new StringTableLoader(resources);
        final StringTable commonEnglish = loader.load(commonKey(Language.ENGLISH));
        final StringTable own = loader.load(gameKey(Language.ENGLISH));
        final StringTable english = own.withFallback(commonEnglish);
        for (final Language other : languages)
        {
            if (other == Language.ENGLISH)
            {
                tables[other.ordinal()] = english;
            }
            else
            {
                final StringTable common = loader.load(commonKey(other)).withFallback(english);
                tables[other.ordinal()] = loader.load(gameKey(other)).withFallback(common);
            }
        }
        setOffered(Language.fromSystem());
    }

    /**
     * Changes the language to one the game may not offer, English then.
     *
     * @param wanted The language wanted.
     */
    private void setOffered(Language wanted)
    {
        setLanguage(languages.contains(wanted) ? wanted : Language.ENGLISH);
    }

    /**
     * Returns the languages the game offers.
     *
     * @return The languages, in the order of the menu.
     */
    public List<Language> getLanguages()
    {
        return languages;
    }

    /**
     * Returns the current language.
     *
     * @return The language.
     */
    public Language getLanguage()
    {
        return language;
    }

    /**
     * Changes the language; the texts read next are in that language.
     *
     * @param language The language.
     */
    public void setLanguage(Language language)
    {
        this.language = language;
        table = tables[language.ordinal()];
        revision++;
    }

    /**
     * Changes the language to the next or the previous one, for an option of a menu.
     *
     * @param step {@code 1} for the next language, {@code -1} for the previous one.
     */
    public void cycle(int step)
    {
        setLanguage(languages.get(Math.floorMod(languages.indexOf(language) + step, languages.size())));
    }

    /**
     * Returns the count of the changes of language: a text built from the strings is built again when it changes.
     *
     * @return The count.
     */
    public int getRevision()
    {
        return revision;
    }

    /**
     * Returns the table of the current language, with its fallbacks.
     *
     * @return The table.
     */
    public StringTable getTable()
    {
        return table;
    }

    /**
     * Returns a text in the current language.
     *
     * @param key The key of the text.
     * @return The text, its placeholders unchanged.
     * @throws IllegalArgumentException If no strings file has the key.
     */
    public String get(String key)
    {
        return table.get(key);
    }

    /**
     * Returns the text of a choice of an option in the current language: the key is the simple name of its enum type
     * and its name, both in small letters, joined by a dot, such as {@code difficulty.hard}, built once per choice.
     *
     * @param choice The choice.
     * @return The text.
     * @throws IllegalArgumentException If no strings file has the key.
     */
    public String getChoice(Enum<?> choice)
    {
        return table.get(choiceKeys.computeIfAbsent(choice, GameStrings::choiceKey));
    }

    /**
     * Appends a text in the current language to a builder, its placeholders replaced.
     *
     * @param target The builder.
     * @param key The key of the text.
     * @param arguments The arguments of {@code {0}} to {@code {9}}.
     * @return The builder.
     * @throws IllegalArgumentException If no strings file has the key, or an argument is missing.
     */
    public StringBuilder append(StringBuilder target, String key, CharSequence... arguments)
    {
        return table.append(target, key, arguments);
    }

    /**
     * Appends the form of a plural entry for a count in the current language to a builder, its placeholders replaced.
     *
     * @param target The builder.
     * @param key The key of the plural entry.
     * @param count The count, written for {@code {n}}.
     * @param arguments The arguments of {@code {0}} to {@code {9}}.
     * @return The builder.
     * @throws IllegalArgumentException If no strings file has the key, or an argument is missing.
     */
    public StringBuilder appendPlural(StringBuilder target, String key, long count, CharSequence... arguments)
    {
        return table.appendPlural(target, key, count, arguments);
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_LANGUAGE).value(language.name());
    }

    @Override
    public void read(SettingsReader reader)
    {
        setOffered(reader.getEnum(MEMBER_LANGUAGE, Language.class, language));
    }
}
