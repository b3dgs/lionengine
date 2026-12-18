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
package com.b3dgs.lionengine.examples.editor.level;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.PictureImporter;
import com.b3dgs.lionengine.editor.PictureReport;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * The picture of the ground of the meadow of {@link LevelToolsExample}: each cell drawn from the image of its tileset
 * in its orientation (the tile flipped horizontally, then vertically, then its axes swapped for the diagonal ones, as
 * the tile map draws it), the transparent pixels and the empty cells over the background color.
 */
final class MeadowPicture
{
    /** Path of the tileset of the meadow in the project folder. */
    static final String TILESET = "tilemap/tileset/meadow.json";
    /** The background color of the picture, {@code 0xRRGGBB}. */
    static final int BACKGROUND = 0x30_6090;
    /** The alpha of an opaque pixel. */
    private static final int OPAQUE = 0xFF00_0000;
    /** The shift of the alpha of a pixel. */
    private static final int ALPHA = 24;

    /**
     * Draws a tile layer of the tileset of the meadow into a picture of the project folder.
     *
     * @param folder The project folder.
     * @param ground The tile layer.
     * @param name The name of the picture.
     * @return The picture written.
     * @throws IOException If the tileset or its image cannot be read, or the picture cannot be written.
     */
    static File write(File folder, TileLayer ground, String name) throws IOException
    {
        final JsonObject root = new JsonReader().read(Files.readAllBytes(new File(folder, TILESET).toPath()), TILESET)
                                                .asObject();
        final PixelBuffer image;
        try (InputStream input = Files.newInputStream(new File(folder, root.get("image").asString()).toPath()))
        {
            image = new PngDecoder().decode(input);
        }
        final int width = root.get("cellWidth").asInt();
        final int height = root.get("cellHeight").asInt();
        final int columns = root.get("columns").asInt();
        final PixelBuffer picture = new PixelBuffer(ground.width() * width, ground.height() * height);
        final int cells = ground.width() * ground.height();
        for (int cell = 0; cell < cells; cell++)
        {
            drawCell(picture, image, ground, cell, columns, width, height);
        }
        final File file = new File(folder, name);
        try (OutputStream output = Files.newOutputStream(file.toPath()))
        {
            new PngEncoder().encode(picture, output);
        }
        return file;
    }

    /**
     * Draws a cell of a tile layer into a picture.
     *
     * @param picture The picture, written.
     * @param image The image of the tileset.
     * @param ground The tile layer.
     * @param cell The index of the cell, row by row from the bottom.
     * @param columns The number of columns of the tileset.
     * @param width The width of a tile, in pixels.
     * @param height The height of a tile, in pixels.
     */
    private static void drawCell(PixelBuffer picture,
                                 PixelBuffer image,
                                 TileLayer ground,
                                 int cell,
                                 int columns,
                                 int width,
                                 int height)
    {
        final int tx = cell % ground.width();
        final int ty = cell / ground.width();
        final int tile = ground.getTile(tx, ty);
        final int left = tile % columns * width;
        final int top = tile / columns * height;
        final int orientation = ground.getOrientation(tx, ty);
        for (int i = 0; i < width * height; i++)
        {
            final int x = i % width;
            final int y = i / width;
            int sx = (orientation & TileOrientation.FLIP_HORIZONTAL) == 0 ? x : width - 1 - x;
            int sy = (orientation & TileOrientation.FLIP_VERTICAL) == 0 ? y : height - 1 - y;
            if (TileOrientation.isDiagonal(orientation))
            {
                final int swap = sx;
                sx = sy;
                sy = swap;
            }
            final int pixel = tile == TileMap.EMPTY ? 0 : image.getPixel(left + sx, top + sy);
            picture.setPixel(tx * width + x,
                             (ground.height() - 1 - ty) * height + y,
                             pixel >>> ALPHA == 0 ? OPAQUE | BACKGROUND : pixel);
        }
    }

    /**
     * Imports a picture of the meadow into the project folder, over the tileset of the meadow and the background color.
     *
     * @param registry The registry of the editor.
     * @param folder The project folder, receiving the level.
     * @param picture The picture.
     * @return The report of the import.
     * @throws IOException If a file cannot be read or written, or the import is refused.
     */
    static PictureReport importPicture(EditorRegistry registry, File folder, File picture) throws IOException
    {
        final PictureImporter importer = new PictureImporter(registry);
        final PictureImporter.Options options = new PictureImporter.Options(TileMap.DEFAULT_TILE_SIZE, 0, BACKGROUND);
        return importer.importPicture(picture, new File(folder, TILESET), options, folder);
    }

    /**
     * Counts the cells of an imported level with the tile and orientation of a tile layer.
     *
     * @param level The level file imported.
     * @param ground The tile layer drawn.
     * @return The cells the same.
     * @throws IOException If the level cannot be read.
     */
    static int countSame(File level, TileLayer ground) throws IOException
    {
        final JsonObject root = new JsonReader().read(Files.readAllBytes(level.toPath()), level.getName()).asObject();
        final TileLayer found = (TileLayer) LevelReader.read(root, null, null).layers().get(0);
        int same = 0;
        final int width = Math.min(found.width(), ground.width());
        final int cells = width * Math.min(found.height(), ground.height());
        for (int cell = 0; cell < cells; cell++)
        {
            final int tx = cell % width;
            final int ty = cell / width;
            if (found.getTile(tx, ty) == ground.getTile(tx, ty)
                && found.getOrientation(tx, ty) == ground.getOrientation(tx, ty))
            {
                same++;
            }
        }
        return same;
    }

    /**
     * Private constructor.
     */
    private MeadowPicture()
    {
        throw new UnsupportedOperationException();
    }
}
