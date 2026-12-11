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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.tilemap.AutoTileRulesLoader;

/**
 * Reads an auto-tiling rules file ({@value AutoTileRulesLoader#FORMAT}) with the {@link AutoTileRulesLoader} of the
 * engine, for the tile count of its tileset that the game gives ({@link EditorRegistry#getTileCount}): its tiles are
 * checked against it.
 *
 * <p>
 * A file for which the game gives no tile count cannot be checked: it is an error, located at the root of the file.
 * </p>
 */
final class RulesReader implements FormatReader
{
    /** The error of a file without tile count. */
    static final String ERROR_NO_TILE_COUNT = "No tile count given by the game for the tileset of the rules file ";

    /** The registry, which gives the tile counts. */
    private final EditorRegistry registry;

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
        final int tileCount = registry.getTileCount(file.key());
        if (tileCount < 1)
        {
            throw new DefinitionException(ERROR_NO_TILE_COUNT + file.key().path(), file.root(), null, null);
        }
        new AutoTileRulesLoader(file.resources()).load(file.key(), tileCount);
    }
}
