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
 * The maps of the game, loaded once with the assets (ADR-0272, "Map and layers", "Threads and resources"): the two maps
 * drawn by the asset script, Mire Crossing and Twin Barrows, each layer over its own tileset (ADR-0296), and the set
 * of layers the random maps are written in, created empty over the same tilesets, and the two layers of the fog
 * ({@link Veil}). Each layer reads the rules of its file ({@code levels/<layer>.autotile}) and is auto-tiled at load,
 * the ground by the terrains of its rules, its mud and its peat, which changes nothing on a drawn map (REQ-MAP-016,
 * REQ-MAP-018, ADR-0275, ADR-0283, ADR-0314, ADR-0318). A second set of layers holds the map of the rules of a
 * network match that the host serves beside the map of its own view (ADR-0288).
 *
 * <p>
 * The tile maps ask their sheet group, which serves only the thread that loaded it (ADR-0018, ADR-0055): they are
 * all created here, on the thread that owns the cache, and closed with the assets.
 * </p>
 */
final class Maps
{
    /** Mire Crossing. */
    static final ResourceKey CROSSING_KEY = new ResourceKey("levels/crossing.tmj");
    /** Twin Barrows. */
    static final ResourceKey BARROWS_KEY = new ResourceKey("levels/barrows.tmj");
    /**
     * The rules files of the layers, by layer: the terrains of the dirt for the ground (ADR-0318); the editor extension
     * of the game gives their tile counts (ADR-0342).
     */
    static final String[] RULES =
    {
        "levels/ground.autotile", "levels/water.autotile", "levels/mountains.autotile", "levels/forest.autotile"
    };
    /** Logged when no random map passed its checks. */
    private static final String NO_MARSH = "No random map passed its checks; Mire Crossing instead";

    /** The layers of Mire Crossing. */
    private final TiledLayers crossingLayers;
    /** The layers of Twin Barrows. */
    private final TiledLayers barrowsLayers;
    /** Mire Crossing. */
    private final Level crossing;
    /** Twin Barrows. */
    private final Level barrows;
    /** The layers the random maps are written in. */
    private final List<TileMap> marsh;
    /** The layers of the map the host of a network match serves. */
    private final List<TileMap> served;
    /** The two layers of the fog. */
    private final Veil veil;

    /**
     * Loads the maps.
     *
     * @param resources The resources of the game.
     * @param group The sheet group the tilesets join.
     */
    Maps(Resources resources, SheetGroup group)
    {
        final TiledMapLoader loader = new TiledMapLoader(resources);
        crossingLayers = loader.loadLayers(group, CROSSING_KEY);
        barrowsLayers = loader.loadLayers(group, BARROWS_KEY);
        final AutoTileRulesLoader rulesLoader = new AutoTileRulesLoader(resources);
        final Tileset[] tilesets = new Tileset[RULES.length];
        final AutoTileRules[] rules = new AutoTileRules[RULES.length];
        for (int layer = 0; layer < RULES.length; layer++)
        {
            tilesets[layer] = crossingLayers.getMap(Level.NAMES.get(layer)).getTileset();
            rules[layer] = rulesLoader.load(new ResourceKey(RULES[layer]), tilesets[layer].getTileCount());
        }
        marsh = layers(group, tilesets, rules);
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
        veil = Veil.create(resources, group);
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
     * Returns the two layers of the fog, reused by every match.
     *
     * @return The fog.
     */
    Veil getVeil()
    {
        return veil;
    }

    /**
     * Returns Mire Crossing.
     *
     * @return The level.
     */
    Level getCrossing()
    {
        return crossing;
    }

    /**
     * Returns Twin Barrows.
     *
     * @return The level.
     */
    Level getBarrows()
    {
        return barrows;
    }

    /**
     * Copies a drawn map into the layers of the matches, so that a match never changes the map loaded.
     *
     * @param level The map, Mire Crossing or Twin Barrows.
     * @return Its copy for a match.
     */
    Level play(Level level)
    {
        return level.copyTo(marsh);
    }

    /**
     * Makes a random map, written over the previous one.
     *
     * @param seed The seed.
     * @return The level; {@code null} if no map passed its checks.
     */
    Level createMarsh(long seed)
    {
        return Marsh.create(marsh, seed);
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
    Level play(MapChoice map, long seed, Log log)
    {
        final Level level = map == MapChoice.RANDOM ? createMarsh(seed) : open(marsh, map, seed);
        if (level == null)
        {
            log.log(LogLevel.WARNING, NO_MARSH);
        }
        return level == null ? crossing.copyTo(marsh) : level;
    }

    /**
     * Opens the map of a network match chosen in the lobby, in the layers of the matches: the view of a player.
     *
     * @param map The map chosen.
     * @param seed The seed of the match, that draws a random map.
     * @return The level; Mire Crossing when no random map passed its checks.
     */
    Level play(MapChoice map, long seed)
    {
        return open(marsh, map, seed);
    }

    /**
     * Opens the map of a network match chosen in the lobby, in the layers the host serves: the rules.
     *
     * @param map The map chosen.
     * @param seed The seed of the match, that draws a random map.
     * @return The level; Mire Crossing when no random map passed its checks.
     */
    Level serve(MapChoice map, long seed)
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
        final Level random = Marsh.create(layers, seed);
        return random == null ? crossing.copyTo(layers) : random;
    }

    /**
     * Closes the maps.
     */
    void close()
    {
        crossingLayers.close();
        barrowsLayers.close();
        for (final TileMap map : marsh)
        {
            map.close();
        }
        for (final TileMap map : served)
        {
            map.close();
        }
        veil.close();
    }
}
