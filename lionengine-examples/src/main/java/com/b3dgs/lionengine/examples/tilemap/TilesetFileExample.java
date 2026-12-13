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
package com.b3dgs.lionengine.examples.tilemap;

import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.Tileset;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetLoader;
import com.b3dgs.lionengine.tilemap.TilesetWriter;

/**
 * Loads a tileset file of the engine, creates two maps over its sheet, and writes the tileset of a map back to a file
 * (REQ-MAP-020, REQ-DEF-001, ADR-0028, ADR-0388).
 *
 * <p>
 * The file {@link #TILESET} ({@code "format": "lionengine.tileset"}) names the image of the tiles by its resource key
 * and gives its grid with the members of a sheet file, its columns and rows required; then the tiles that are not
 * empty and still, each with its collision, the heights of a slope tile and its animation. A tile not listed is empty
 * and still. An optional member {@code autoTileRules} would name the {@code lionengine.autotile} rules file of the
 * tiles:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.tileset", "version": 1,
 *   "image": "tutorial/platformer/images/tiles.png",
 *   "cellWidth": 32, "cellHeight": 32, "columns": 8, "rows": 4,
 *   "tiles": [{"tile": 0, "collision": "solid"}, ...,
 *             {"tile": 12, "collision": "one-way"}, ...,
 *             {"tile": 16, "animation": {"frames": [16, 17], "frameDuration": 0.5, "loop": "ping-pong"}},
 *             {"tile": 24, "collision": "slope", "slopeLeft": 0.0, "slopeRight": 1.0}, ...]
 * }
 * </pre>
 *
 * <p>
 * A {@link TilesetLoader} reads it, with every value checked at its file, line and path, and puts its sheet into the
 * scene's {@link SheetGroup} under the key of the file, the id a {@link TileMap} is created over; a second load of
 * the same file uses the sheet already there, so the maps of several levels share it. Each map has its own
 * {@link Tileset}: {@link TilesetDefinition#apply(Tileset)} gives it the properties of the file. A
 * {@link TilesetWriter} writes the tileset of a map ({@link TilesetDefinition#of(Tileset)}) in the one layout of the
 * JSON writer of the engine, only what differs from the defaults: here, the same bytes as the file. Headless; nothing
 * is drawn.
 * </p>
 *
 * @since 11.0.0
 */
public final class TilesetFileExample
{
    /** Resource root of the example, on the class path: the resources of the examples. */
    public static final String ROOT = "com/b3dgs/lionengine/examples";
    /** Key of the tileset file. */
    public static final ResourceKey TILESET = new ResourceKey("tilemap/tileset/meadow.json");
    /** A tile of a plank, a one-way platform. */
    public static final int PLANK = 12;
    /** A tile of a flower, animated. */
    public static final int FLOWER = 16;
    /** A tile of a hill, a slope rising from the bottom of its left edge to the top of its right edge. */
    public static final int HILL = 24;

    /** Width of the maps, in tiles. */
    private static final int WIDTH = 10;
    /** Height of the maps, in tiles. */
    private static final int HEIGHT = 4;
    /** A tile of grass over the ground, solid. */
    private static final int GRASS = 1;
    /** Column of the hill. */
    private static final int HILL_COLUMN = 4;
    /** Column of the plank. */
    private static final int PLANK_COLUMN = 7;
    /** Row of the plank. */
    private static final int PLANK_ROW = 2;

    /**
     * Private constructor.
     */
    private TilesetFileExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the example: loads the tileset file for the ground of a level, loads it again for its details, creates both
     * maps over its sheet, writes the tileset of the ground, then closes the maps and releases the scene's handle.
     *
     * @param resources The resources, holding the tileset file and its image.
     * @param cache The image cache of the game, over the same resources.
     * @return What the maps have and the bytes written.
     */
    public static Result run(Resources resources, ImageCache cache)
    {
        final SheetGroup scene = new SheetGroup(cache);
        final TilesetLoader loader = new TilesetLoader(resources);
        final TilesetDefinition definition = loader.load(scene, TILESET);

        final TileMap ground = new TileMap(scene, TILESET, WIDTH, HEIGHT);
        definition.apply(ground.getTileset());
        final TileMap details = new TileMap(scene, TILESET, WIDTH, HEIGHT);
        loader.load(scene, TILESET).apply(details.getTileset());
        for (int tx = 0; tx < WIDTH; tx++)
        {
            ground.set(tx, 0, GRASS);
        }
        ground.set(HILL_COLUMN, 1, HILL);
        ground.set(PLANK_COLUMN, PLANK_ROW, PLANK);
        details.set(1, 1, FLOWER);

        final Tileset tileset = ground.getTileset();
        final byte[] written = new TilesetWriter().write(TilesetDefinition.of(tileset));

        final Result result = new Result(definition.getTileCount(),
                                         scene.size(),
                                         tileset.getCollision(ground.get(PLANK_COLUMN, PLANK_ROW)),
                                         tileset.getSlopeLeft(HILL),
                                         tileset.getSlopeRight(HILL),
                                         details.getTileset().getAnimation(details.get(1, 1)).getFrameCount(),
                                         new String(written, StandardCharsets.UTF_8));
        ground.close();
        details.close();
        scene.release();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param tiles The number of tiles of the tileset: 32.
     * @param sheets The number of sheets of the scene after the second load: one, shared by the maps.
     * @param plank The collision of the plank placed in the ground: {@link TileCollision#ONE_WAY}.
     * @param hillLeft The height of the hill at the left edge of its tile: {@code 0}.
     * @param hillRight The height of the hill at the right edge of its tile: {@code 1}.
     * @param flowerFrames The number of frames of the flower of the details: two.
     * @param written The text of the tileset of the ground written as a file: the text of {@link #TILESET}.
     * @since 11.0.0
     */
    public record Result(int tiles,
                         int sheets,
                         TileCollision plank,
                         double hillLeft,
                         double hillRight,
                         int flowerFrames,
                         String written)
    {
        // Value type of the example.
    }
}
