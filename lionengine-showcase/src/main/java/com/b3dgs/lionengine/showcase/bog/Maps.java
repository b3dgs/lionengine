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
package com.b3dgs.lionengine.showcase.bog;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.AutoTileRules;
import com.b3dgs.lionengine.tilemap.AutoTileRulesLoader;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The maps of the game, loaded once with the assets (real-time-strategy.md, "Maps" and "Lifecycle and threads"): the
 * two maps drawn by the asset script, Mire Crossing and Twin Barrows, each layer over its own tileset (ADR-0296), and
 * the set of layers the random maps are written in, created empty over the same tilesets. Each layer reads the rules of
 * its file ({@code levels/<layer>.autotile}) and is auto-tiled at load, the ground by the terrains of its rules, its
 * mud and its peat, which changes nothing on a drawn map (REQ-MAP-016, REQ-MAP-018, ADR-0275, ADR-0283, ADR-0314,
 * ADR-0318). A second set of layers holds the map of the rules of a network match that the host serves beside the map
 * of its own view (ADR-0288).
 *
 * <p>
 * The tile maps ask their sheet group, which serves only the thread that loaded it (ADR-0018, ADR-0055): they are
 * all created here, on the thread that owns the cache, and closed with the assets.
 * </p>
 *
 * @since 11.0.0
 */
public final class Maps
{
    /** Mire Crossing. */
    public static final ResourceKey CROSSING_KEY = new ResourceKey("levels/crossing.tmj");
    /** Twin Barrows. */
    static final ResourceKey BARROWS_KEY = new ResourceKey("levels/barrows.tmj");
    /**
     * The rules files of the layers, by layer: the terrains of the dirt for the ground (ADR-0318); the editor extension
     * of the game gives their tile counts (ADR-0342).
     */
    public static final List<String> RULES = List.of("levels/ground.autotile",
                                                     "levels/water.autotile",
                                                     "levels/mountains.autotile",
                                                     "levels/forest.autotile");
    /** Logged when no random map passed its checks. */
    private static final String NO_RANDOM = "No random map passed its checks; Mire Crossing instead";

    /** The layers of Mire Crossing. */
    private final TiledLayers crossingLayers;
    /** The layers of Twin Barrows. */
    private final TiledLayers barrowsLayers;
    /** Mire Crossing. */
    private final Level crossing;
    /** Twin Barrows. */
    private final Level barrows;
    /** The layers of the matches, the random maps written in them too. */
    private final List<TileMap> played;
    /** The layers of the map the host of a network match serves. */
    private final List<TileMap> served;

    /**
     * Loads the maps.
     *
     * @param resources The resources of the game.
     * @param group The sheet group the tilesets join.
     */
    public Maps(Resources resources, SheetGroup group)
    {
        final TiledMapLoader loader = new TiledMapLoader(resources);
        crossingLayers = loader.loadLayers(group, CROSSING_KEY);
        barrowsLayers = loader.loadLayers(group, BARROWS_KEY);
        final AutoTileRulesLoader rulesLoader = new AutoTileRulesLoader(resources);
        final Tileset[] tilesets = new Tileset[RULES.size()];
        final AutoTileRules[] rules = new AutoTileRules[RULES.size()];
        for (int layer = 0; layer < RULES.size(); layer++)
        {
            tilesets[layer] = crossingLayers.layers().getMap(Level.NAMES.get(layer)).getTileset();
            rules[layer] = rulesLoader.load(new ResourceKey(RULES.get(layer)), tilesets[layer].getTileCount());
        }
        played = layers(group, tilesets, rules);
        served = layers(group, tilesets, rules);
        crossing = Level.of(crossingLayers);
        barrows = Level.of(barrowsLayers);
        for (int layer = Level.GROUND_LAYER; layer <= Level.FOREST_LAYER; layer++)
        {
            crossing.getMap(layer).getTileset().setAutoTileRules(rules[layer]);
            barrows.getMap(layer).getTileset().setAutoTileRules(rules[layer]);
        }
        crossing.autoTile();
        barrows.autoTile();
    }

    /**
     * Creates a set of empty layers, each of the tileset of its layer in the maps (ADR-0296), with the collisions,
     * animations and rules of its tiles.
     *
     * @param group The sheet group the tilesets joined.
     * @param tilesets The tilesets of the maps, by layer.
     * @param rules The auto-tiling rules, by layer, the terrains of the dirt for the ground.
     * @return The layers, by layer.
     */
    private static List<TileMap> layers(SheetGroup group, Tileset[] tilesets, AutoTileRules[] rules)
    {
        final List<TileMap> layers = new ArrayList<>();
        for (int layer = 0; layer < Level.NAMES.size(); layer++)
        {
            final Tileset tileset = tilesets[layer];
            final TileMap map = new TileMap(group, tileset.getId(), Level.SIZE, Level.SIZE);
            for (int tile = 0; tile < tileset.getTileCount(); tile++)
            {
                map.getTileset().setCollision(tile, tileset.getCollision(tile));
                map.getTileset().setAnimation(tile, tileset.getAnimation(tile));
            }
            map.getTileset().setAutoTileRules(rules[layer]);
            layers.add(map);
        }
        return layers;
    }

    /**
     * Returns Mire Crossing.
     *
     * @return The level.
     */
    public Level getCrossing()
    {
        return crossing;
    }

    /**
     * Returns Twin Barrows.
     *
     * @return The level.
     */
    public Level getBarrows()
    {
        return barrows;
    }

    /**
     * Copies a drawn map into the layers of the matches, so that a match never changes the map loaded.
     *
     * @param level The map, Mire Crossing or Twin Barrows.
     * @return Its copy for a match.
     */
    public Level play(Level level)
    {
        return level.copyTo(played);
    }

    /**
     * Makes a random map, written over the previous one.
     *
     * @param seed The seed.
     * @return The level; {@code null} if no map passed its checks.
     */
    Level createRandom(long seed)
    {
        return RandomMap.create(played, seed);
    }

    /**
     * Opens the map of a match against the computer or of a demo, in the layers of the matches; a random map is made
     * from the seed, Mire Crossing when none passed its checks, which the log says.
     *
     * @param map The map chosen.
     * @param seed The seed of the match, that draws a random map.
     * @param log The log.
     * @return The level.
     */
    public Level play(MapChoice map, long seed, Log log)
    {
        final Level level = map == MapChoice.RANDOM ? createRandom(seed) : open(played, map, seed);
        if (level == null)
        {
            log.log(LogLevel.WARNING, NO_RANDOM);
        }
        return level == null ? crossing.copyTo(played) : level;
    }

    /**
     * Opens the map of a network match chosen in the lobby, in the layers of the matches: the view of a player.
     *
     * @param map The map chosen.
     * @param seed The seed of the match, that draws a random map.
     * @return The level; Mire Crossing when no random map passed its checks.
     */
    public Level play(MapChoice map, long seed)
    {
        return open(played, map, seed);
    }

    /**
     * Opens the map of a network match chosen in the lobby, in the layers the host serves: the rules.
     *
     * @param map The map chosen.
     * @param seed The seed of the match, that draws a random map.
     * @return The level; Mire Crossing when no random map passed its checks.
     */
    public Level serve(MapChoice map, long seed)
    {
        return open(served, map, seed);
    }

    /**
     * Opens a map in a set of layers.
     *
     * @param layers The layers written.
     * @param map The map chosen.
     * @param seed The seed of a random map.
     * @return The level.
     */
    private Level open(List<TileMap> layers, MapChoice map, long seed)
    {
        return switch (map)
        {
            case BARROWS -> barrows.copyTo(layers);
            case RANDOM -> random(layers, seed);
            default -> crossing.copyTo(layers);
        };
    }

    /**
     * Opens a random map in a set of layers, Mire Crossing when no map drawn from the seed passed its checks.
     *
     * @param layers The layers written.
     * @param seed The seed of the map.
     * @return The level.
     */
    private Level random(List<TileMap> layers, long seed)
    {
        final Level random = RandomMap.create(layers, seed);
        return random == null ? crossing.copyTo(layers) : random;
    }

    /**
     * Closes the maps.
     */
    public void close()
    {
        crossingLayers.layers().close();
        barrowsLayers.layers().close();
        for (final TileMap map : played)
        {
            map.close();
        }
        for (final TileMap map : served)
        {
            map.close();
        }
    }
}
