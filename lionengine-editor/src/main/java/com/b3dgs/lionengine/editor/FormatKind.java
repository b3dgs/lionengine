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
package com.b3dgs.lionengine.editor;

/**
 * The kind of the files of a format (desktop-editor.md, "Kinds of files", ADR-0630): what the project panel of the
 * desktop editor shows a file as, by its icon, and what its filter shows and hides.
 *
 * @since 11.0.0
 */
public enum FormatKind
{
    /** The levels, and the files that place things in them. */
    LEVEL("Levels"),
    /** The tilesets, with their auto-tiling rules, their blocks and their themes. */
    TILES("Tiles"),
    /** The sprite sheets and the skeletons. */
    SPRITE("Sprites"),
    /** The definitions of objects: actors, items, monsters. */
    OBJECT("Objects"),
    /** The particles and the effects. */
    EFFECT("Effects"),
    /** The backgrounds, the water and the ambiences. */
    SCENERY("Scenery"),
    /** The pages and the panels of the interface. */
    INTERFACE("Interface"),
    /** The texts shown to the player. */
    TEXT("Texts"),
    /** The musics and the sounds. */
    SOUND("Sounds"),
    /** The bindings of the controls. */
    CONTROL("Controls"),
    /** The playtests. */
    TEST("Playtests"),
    /** The other data of a game: the kind of a format nobody described. */
    DATA("Game data"),
    /** The files a tool writes or reads, such as a provenance record: hidden by default. */
    TECHNICAL("Technical files");

    /** The name shown. */
    private final String label;

    /**
     * Creates a kind.
     *
     * @param label The name shown.
     */
    FormatKind(String label)
    {
        this.label = label;
    }

    /**
     * Returns the name shown.
     *
     * @return The name, in the plural.
     */
    public String getLabel()
    {
        return label;
    }
}
