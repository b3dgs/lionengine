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
package com.b3dgs.lionengine.showcase.launcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The games of the showcase, in the order the launcher shows them (ADR-0634).
 *
 * <p>
 * To add a game: a constant here with its kind and the colors of its title, its picture
 * {@code covers/<identifier>.png} of 640 by 360 pixels and its description {@code game.<constant>} in the six strings
 * files of the launcher. The colors are those of the menu of the game, one for each word; a game whose title is a
 * picture gives none, and a copy of that picture as {@code titles/<identifier>.png}. The compiler then asks
 * for the line that starts it in each {@code switch} over this catalog, on the desktop and in the web page.
 * </p>
 *
 * @since 11.0.0
 */
public enum CatalogGame
{
    /** Fox Hop. */
    FOX_HOP("Fox Hop", "meadow", GameKind.PLATFORM, 0xFFFF9A2E, 0xFF7CE04A),
    /** Crimson Fell. */
    CRIMSON_FELL("Crimson Fell", "fell", GameKind.FIGHTING, 0xFFE8415A, 0xFFE6D8B4),
    /** Windfall Ridge. */
    WINDFALL_RIDGE("Windfall Ridge", "ridge", GameKind.ARTILLERY, 0xFFFFD35A, 0xFFF0714A),
    /** Grim Hollow. */
    GRIM_HOLLOW("Grim Hollow", "hollow", GameKind.HACK_AND_SLASH),
    /** Copper Coast. */
    COPPER_COAST("Copper Coast", "coast", GameKind.RACING, 0xFFE8894A, 0xFF3FC8C0),
    /** Star Moth. */
    STAR_MOTH("Star Moth", "nebula", GameKind.SHOOTER, 0xFFFFC854, 0xFFFF54C4),
    /** Bog and Bone. */
    BOG_AND_BONE("Bog and Bone", "bog", GameKind.STRATEGY),
    /** Pearl Puff. */
    PEARL_PUFF("Pearl Puff", "reef", GameKind.MAZE, 0xFFFFD34D, 0xFFFF7AB8),
    /** Neon Rally. */
    NEON_RALLY("Neon Rally", "rally", GameKind.ARCADE, 0xFF2DE2E6, 0xFFFF3F9E),
    /** Moonlit Colonnade, a demo without a menu, on the desktop only: the colors of its moon and of its fireflies. */
    MOONLIT_COLONNADE("Moonlit Colonnade", "colonnade", GameKind.DEMO, 0xFFB9C8F2, 0xFFFFD98A);

    /** Folder of the pictures, in the files of the launcher. */
    private static final String COVERS = "covers/";
    /** Folder of the pictures of the titles, in the files of the launcher. */
    private static final String TITLES = "titles/";
    /** Separator of the words of a title. */
    private static final String SPACE = " ";
    /** Extension of a picture. */
    private static final String EXTENSION = ".png";
    /** Start of the key of a description. */
    private static final String DESCRIPTION = "game.";

    /**
     * Finds a game by its identifier.
     *
     * @param identifier The identifier, such as {@code fox-hop}.
     * @return The game, {@code null} if it is of none.
     */
    public static CatalogGame find(String identifier)
    {
        CatalogGame found = null;
        for (final CatalogGame game : values())
        {
            if (game.identifier.equals(identifier))
            {
                found = game;
            }
        }
        return found;
    }

    /** The title. */
    private final String title;
    /** The folder of the files of the game. */
    private final String folder;
    /** The identifier. */
    private final String identifier;
    /** The title as the launcher writes it. */
    private final String label;
    /** The key of the description. */
    private final String descriptionKey;
    /** The key of the picture. */
    private final ResourceKey cover;
    /** The kind. */
    private final GameKind kind;
    /** The words of the title, in capitals, each with its color; none for a title drawn as a picture. */
    private final List<TitleWord> words;

    /**
     * Creates a game.
     *
     * @param title The title.
     * @param folder The folder of its files, the name of its package.
     * @param kind The kind.
     * @param colors The color of each word of the title, packed {@code 0xAARRGGBB}, none for a title drawn as
     *            a picture.
     */
    CatalogGame(String title, String folder, GameKind kind, int... colors)
    {
        this.kind = kind;
        this.title = title;
        this.folder = folder;
        identifier = title.toLowerCase(Locale.ROOT).replace(' ', '-');
        label = title.toUpperCase(Locale.ROOT);
        descriptionKey = DESCRIPTION + name().toLowerCase(Locale.ROOT);
        cover = new ResourceKey(COVERS + identifier + EXTENSION);
        final String[] parts = label.split(SPACE);
        final List<TitleWord> list = new ArrayList<>();
        for (int i = 0; i < colors.length; i++)
        {
            list.add(new TitleWord(i < parts.length - 1 ? parts[i] + SPACE : parts[i], colors[i]));
        }
        words = List.copyOf(list);
    }

    /**
     * Returns the title, which every language keeps.
     *
     * @return The title.
     */
    public String getTitle()
    {
        return title;
    }

    /**
     * Returns the folder of the files of the game.
     *
     * @return The folder, the name of its package.
     */
    public String getFolder()
    {
        return folder;
    }

    /**
     * Returns the identifier, the name of the game in an address.
     *
     * @return The title in small letters, with dashes.
     */
    public String getIdentifier()
    {
        return identifier;
    }

    /**
     * Returns the title in capitals, as the fonts of the showcase write it.
     *
     * @return The title in capitals.
     */
    public String getLabel()
    {
        return label;
    }

    /**
     * Returns the key of the description in the strings files of the launcher.
     *
     * @return The key.
     */
    public String getDescriptionKey()
    {
        return descriptionKey;
    }

    /**
     * Returns the key of the picture in the files of the launcher.
     *
     * @return The key.
     */
    public ResourceKey getCover()
    {
        return cover;
    }

    /**
     * Returns the kind of the game.
     *
     * @return The kind.
     */
    public GameKind getKind()
    {
        return kind;
    }

    /**
     * Returns the words of the title, in the colors of the menu of the game.
     *
     * @return The words in order, a space after each but the last, empty for a title drawn as a picture.
     */
    public List<TitleWord> getTitleWords()
    {
        return words;
    }

    /**
     * Returns the key of the picture of the title, for a game without title words.
     *
     * @return The key, in the files of the launcher.
     */
    public ResourceKey getTitlePicture()
    {
        return new ResourceKey(TITLES + identifier + EXTENSION);
    }

    /**
     * A word of a title.
     *
     * @param text The word, in capitals.
     * @param color The color, packed {@code 0xAARRGGBB}.
     */
    public record TitleWord(String text, int color)
    {
        // Nothing beside the components.
    }
}
