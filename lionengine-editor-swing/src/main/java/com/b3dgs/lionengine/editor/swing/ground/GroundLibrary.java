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
package com.b3dgs.lionengine.editor.swing.ground;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.swing.GroundSurface;
import com.b3dgs.lionengine.editor.swing.GroundSurfaces;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The grounds of each tileset, learnt once from the levels of the project for the tools of every tab. A level of the
 * game is a model; a level that is not, such as one drawn with the tools, teaches only the tilesets no model uses.
 *
 * <p>
 * One library is shared by the tools of a window. Its methods may be called by any thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class GroundLibrary
{
    /** Format of a map. */
    private static final String LEVEL = "lionengine.level";

    /** The grounds learnt, by key of the tileset. */
    private final Map<ResourceKey, GroundSet> sets = new ConcurrentHashMap<>();

    /** Where an actor stands. */
    private final GroundSurfaces surfaces;
    /** The levels to learn from. */
    private final Predicate<ResourceKey> models;

    /**
     * Creates a library for a game where an actor stands on the tiles alone, and where every level is a model.
     *
     * @since 11.0.0
     */
    public GroundLibrary()
    {
        this((tileset, tile, marks) -> GroundSurface.of(tileset, tile), level -> true);
    }

    /**
     * Creates a library.
     *
     * @param surfaces Where an actor stands in the cells of the game.
     * @param models Tells which levels are models, by key.
     * @throws NullPointerException If an argument is {@code null}.
     * @since 11.0.0
     */
    public GroundLibrary(GroundSurfaces surfaces, Predicate<ResourceKey> models)
    {
        super();
        this.surfaces = Objects.requireNonNull(surfaces);
        this.models = Objects.requireNonNull(models);
    }

    /**
     * Get the grounds already learnt.
     * 
     * @param tileset The key of the tileset.
     * @return The grounds, {@code null} if they are not learnt yet.
     */
    GroundSet get(ResourceKey tileset)
    {
        return sets.get(tileset);
    }

    /**
     * Learn the grounds of a tileset now, if they are not yet, and wait for the end: the tools do it beside the window.
     * A game calls it in the tests of its data. It takes a few seconds for the largest tileset.
     * 
     * @param workspace The project, whose maps are the models.
     * @param tileset The key of the tileset.
     * @return What each ground of the brush can draw, as its palette tells it; empty for a tileset without a ground.
     * @throws IOException If the picture of the tiles cannot be read.
     * @throws DefinitionException If the tileset is not valid.
     * @throws ResourceException If the tileset cannot be read.
     * @since 11.0.0
     */
    public List<String> learn(Workspace workspace, ResourceKey tileset) throws IOException
    {
        final GroundSet set = learn(getSources(workspace), tileset);
        return set == null ? List.of() : set.examples().stream().map(GroundSet.Example::describe).toList();
    }

    /**
     * Learn the grounds of a tileset, if they are not yet. It takes a few seconds for the largest one.
     * 
     * @param files The maps of the project.
     * @param tileset The key of the tileset.
     * @return The grounds.
     * @throws IOException If the picture of the tiles cannot be read.
     * @throws DefinitionException If the tileset is not valid.
     * @throws ResourceException If the tileset cannot be read.
     */
    synchronized GroundSet learn(List<Source> files, ResourceKey tileset) throws IOException
    {
        GroundSet set = sets.get(tileset);
        if (set == null && !files.isEmpty())
        {
            final GroundTiles tiles = GroundTiles.read(files.get(0).resources(), tileset, surfaces);
            final List<GroundMap> worlds = new ArrayList<>();
            final List<GroundMap> drawn = new ArrayList<>();
            for (final Source file : files)
            {
                read(file, tileset, tiles, models.test(file.key()) ? worlds : drawn);
            }
            set = GroundSet.learn(tiles, worlds.isEmpty() ? drawn : worlds);
            sets.put(tileset, set);
        }
        return set;
    }

    /**
     * Read the grounds of a map that use a tileset.
     * 
     * @param file The map.
     * @param tileset The key of the tileset.
     * @param tiles The tiles.
     * @param maps The maps, added to. A map that is not valid is left out: the editor reports it.
     */
    private static void read(Source file, ResourceKey tileset, GroundTiles tiles, List<GroundMap> maps)
    {
        try
        {
            for (final LevelLayer layer : new LevelLoader(file.resources()).load(file.key()).layers())
            {
                if (layer instanceof final TileLayer ground && ground.tileset().equals(tileset))
                {
                    maps.add(new GroundMap(ground, tiles.getNone()));
                }
            }
        }
        catch (final DefinitionException | ResourceException exception)
        {
            System.getLogger(GroundLibrary.class.getName())
                  .log(System.Logger.Level.WARNING, file.key().path(), exception);
        }
    }

    /**
     * Get the maps of a project.
     * 
     * @param workspace The project.
     * @return Its maps.
     */
    static List<Source> getSources(Workspace workspace)
    {
        final List<Source> sources = new ArrayList<>();
        for (final ProjectFile file : workspace.getFiles())
        {
            if (LEVEL.equals(file.format()) && !file.hasProblem())
            {
                final File map = file.file();
                sources.add(new Source(workspace.getResources(map), workspace.getKey(map)));
            }
        }
        return sources;
    }

    /**
     * A map of the project.
     * 
     * @param resources The resources it is read with.
     * @param key Its key.
     */
    record Source(Resources resources, ResourceKey key)
    {
        // Data only.
    }
}
