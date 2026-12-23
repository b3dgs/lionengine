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

import java.util.function.Function;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.AutoTileRulesLoader;

/**
 * Reads an auto-tiling rules file ({@value AutoTileRulesLoader#FORMAT}) with the {@link AutoTileRulesLoader} of the
 * engine, for the tile count of its tileset: its tiles are checked against it. The count is the one the game gives
 * ({@link EditorRegistry#getTileCount}, for the rules its code gives to a tileset), else that of the tilesets of the
 * folder of its resources that name the file ({@link RulesTilesets}, ADR-0469).
 *
 * <p>
 * A file without tile count cannot be checked: it is an error, located at the root of the file. The error names the
 * files of the folder that cannot be read, with their reason: one of them may be the tileset (ADR-0480). A document of
 * a workspace reads the tilesets as edited ({@link #read(DataFile, Function)}, ADR-0491).
 * </p>
 */
final class RulesReader implements FormatReader
{
    /** The error of a file without tile count. */
    static final String ERROR_NO_TILE_COUNT = "No tileset of the project names the rules file, and the game "
                                             + "gives no tile count for it: ";
    /** The part of the error before the files that cannot be read. */
    static final String ERROR_UNREAD = "; files not read: ";

    /** The registry, which gives the tile counts. */
    private final EditorRegistry registry;
    /** The tilesets that name the rules. */
    private final RulesTilesets tilesets = new RulesTilesets();

    /**
     * Creates the reader.
     *
     * @param registry The registry, which gives the tile counts once filled.
     */
    RulesReader(EditorRegistry registry)
    {
        super();

        this.registry = registry;
    }

    @Override
    public void read(DataFile file)
    {
        read(file, key -> null);
    }

    /**
     * Checks a rules file, the tilesets of its folder read as edited.
     *
     * @param file The rules file.
     * @param edited Gives the bytes of a file of the folder as edited, {@code null} for a file not edited.
     * @throws DefinitionException If the file is refused or has no tile count.
     */
    void read(DataFile file, Function<ResourceKey, byte[]> edited)
    {
        int tileCount = registry.getTileCount(file.key());
        if (tileCount < 1 && file.folder() != null)
        {
            tileCount = tilesets.findTileCount(file.folder(), file.key().path(), edited);
        }
        if (tileCount < 1)
        {
            throw new DefinitionException(describeMissing(file, edited), file.root(), null, null);
        }
        new AutoTileRulesLoader(file.resources()).load(file.key(), tileCount);
    }

    /**
     * Describes the error of a rules file without tile count.
     *
     * @param file The rules file.
     * @param edited Gives the bytes of a file of the folder as edited, {@code null} for a file not edited.
     * @return The message, with the files that cannot be read.
     */
    private String describeMissing(DataFile file, Function<ResourceKey, byte[]> edited)
    {
        final String unread = file.folder() == null ? "" : tilesets.describeUnread(file.folder(), edited);
        return ERROR_NO_TILE_COUNT + file.key().path() + (unread.isEmpty() ? "" : ERROR_UNREAD + unread);
    }
}
