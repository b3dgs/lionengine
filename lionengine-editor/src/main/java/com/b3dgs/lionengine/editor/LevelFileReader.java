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

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Reads a level file ({@value LevelReader#FORMAT}) with the {@link LevelReader} of the engine (level-format.md, "The
 * editor: formats, checks and game data", ADR-0384): with the tileset files of its tile layers, read without their
 * images by a {@link TilesetLoader} over the resources of the file, so that a tile outside its tileset is refused at
 * its row; with the schema of the level properties the game gives ({@link LevelData#getProperties()}); and
 * with the check of the values of its objects over the trait factories of the registry and the object kinds of the game
 * ({@link com.b3dgs.lionengine.composition.level.LevelObjects#check(com.b3dgs.lionengine.resources.Resources,
 * com.b3dgs.lionengine.ecs.TraitFactoryRegistry, com.b3dgs.lionengine.Registry)}), which creates nothing and calls no
 * factory of the game; then the links of its exits, as {@code LevelLoader.load} checks them ({@link ExitLinks},
 * ADR-0436): a target level that cannot be read, or that lacks the entry of an exit, is an error at its line.
 *
 * <p>
 * A tileset file or an object file the level names that is missing or cannot be read is an error of the level, located
 * at the value that names it ({@link KeyErrors}). The game data are read at each file, so a game extension given after
 * the {@link EngineExtension} supplies them.
 * </p>
 */
final class LevelFileReader implements FormatReader
{
    /** The registry, which gives the game data of the levels. */
    private final EditorRegistry registry;

    /**
     * Creates the reader.
     *
     * @param registry The registry, which gives the game data of the levels once filled.
     */
    LevelFileReader(EditorRegistry registry)
    {
        super();

        this.registry = registry;
    }

    @Override
    public void read(DataFile file)
    {
        try
        {
            final Level level = LevelReader.read(file.root(),
                                                 registry.getLevels().getProperties(),
                                                 registry.getLevelCheck(file.resources()),
                                                 new TilesetLoader(file.resources()));
            new ExitLinks(file.resources(), file.key(), registry.getLevels().getProperties()).check(file.root(), level);
        }
        catch (final ResourceException exception)
        {
            throw KeyErrors.of(file.root(), exception);
        }
    }
}
