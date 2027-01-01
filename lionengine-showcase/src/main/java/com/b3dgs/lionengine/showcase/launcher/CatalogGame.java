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

import java.util.Locale;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The games of the showcase, in the order the launcher shows them (ADR-0634).
 *
 * <p>
 * To add a game: a constant here, its picture {@code covers/<identifier>.png} of 640 by 360 pixels and its description
 * {@code game.<constant>} in the six strings files of the launcher. The compiler then asks for the line that starts it
 * in each {@code switch} over this catalog, on the desktop and in the web page.
 * </p>
 *
 * @since 11.0.0
 */
public enum CatalogGame
{
    /** Fox Hop. */
    FOX_HOP("Fox Hop", "meadow"),
    /** Crimson Fell. */
    CRIMSON_FELL("Crimson Fell", "fell"),
    /** Windfall Ridge. */
    WINDFALL_RIDGE("Windfall Ridge", "ridge"),
    /** Grim Hollow. */
    GRIM_HOLLOW("Grim Hollow", "hollow"),
    /** Copper Coast. */
    COPPER_COAST("Copper Coast", "coast"),
    /** Star Moth. */
    STAR_MOTH("Star Moth", "nebula"),
    /** Bog and Bone. */
    BOG_AND_BONE("Bog and Bone", "bog"),
    /** Pearl Puff. */
    PEARL_PUFF("Pearl Puff", "reef"),
    /** Neon Rally. */
    NEON_RALLY("Neon Rally", "rally"),
    /** Moonlit Colonnade, a demo, on the desktop only. */
    MOONLIT_COLONNADE("Moonlit Colonnade", "colonnade");

    /** Folder of the pictures, in the files of the launcher. */
    private static final String COVERS = "covers/";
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

    /**
     * Creates a game.
     *
     * @param title The title.
     * @param folder The folder of its files, the name of its package.
     */
    CatalogGame(String title, String folder)
    {
        this.title = title;
        this.folder = folder;
        identifier = title.toLowerCase(Locale.ROOT).replace(' ', '-');
        label = title.toUpperCase(Locale.ROOT);
        descriptionKey = DESCRIPTION + name().toLowerCase(Locale.ROOT);
        cover = new ResourceKey(COVERS + identifier + EXTENSION);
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
}
