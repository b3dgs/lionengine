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

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The pixels a layer shows, headless (ADR-0296): each cell drawn as the pixels of its tile in the image of its
 * tileset, every frame of an animated tile, with its orientation, hashed so that a test keeps the expected image
 * small. Two layers that show the same pixels give the same hash, whatever the tile numbers and the tilesets.
 */
final class LayerPixels
{
    /** Bytes of the hash kept. */
    private static final int KEPT = 8;

    /**
     * Hashes the pixels a layer shows.
     *
     * @param map The layer.
     * @return The first {@value #KEPT} bytes of the SHA-256 of its pixels, in hexadecimal.
     */
    static String hash(TileMap map)
    {
        final MessageDigest digest = digest();
        final Tileset tileset = map.getTileset();
        final SpriteSheet sheet = tileset.getSheet();
        final ByteBuffer pixels = ByteBuffer.allocate(Integer.BYTES * sheet.getCellWidth() * sheet.getCellHeight());
        final ByteBuffer head = ByteBuffer.allocate(Integer.BYTES * 2);
        for (int y = 0; y < map.getHeight(); y++)
        {
            for (int x = 0; x < map.getWidth(); x++)
            {
                head.clear();
                if (map.isEmpty(x, y))
                {
                    head.putInt(-1).putInt(0);
                    digest.update(head.array());
                }
                else
                {
                    final int tile = map.get(x, y);
                    final Animation animation = tileset.getAnimation(tile);
                    final int frames = animation == null ? 1 : animation.getFrameCount();
                    head.putInt(map.getOrientation(x, y)).putInt(frames);
                    digest.update(head.array());
                    for (int frame = 0; frame < frames; frame++)
                    {
                        put(pixels, sheet, animation == null ? tile : animation.getFrame(frame));
                        digest.update(pixels.array());
                    }
                }
            }
        }
        return HexFormat.of().formatHex(digest.digest(), 0, KEPT);
    }

    /**
     * Writes the pixels of a tile, row by row from the top.
     *
     * @param pixels The bytes written, of the size of a tile.
     * @param sheet The sheet of the tileset.
     * @param tile The tile.
     */
    private static void put(ByteBuffer pixels, SpriteSheet sheet, int tile)
    {
        pixels.clear();
        final Image image = sheet.getImage();
        final int left = sheet.getCellX(tile) - image.getTextureX();
        final int top = sheet.getCellY(tile) - image.getTextureY();
        for (int py = 0; py < sheet.getCellHeight(); py++)
        {
            for (int px = 0; px < sheet.getCellWidth(); px++)
            {
                pixels.putInt(image.getPixel(left + px, top + py));
            }
        }
    }

    /**
     * Returns a SHA-256 digest.
     *
     * @return The digest.
     */
    private static MessageDigest digest()
    {
        try
        {
            return MessageDigest.getInstance("SHA-256");
        }
        catch (final NoSuchAlgorithmException exception)
        {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Not instantiable.
     */
    private LayerPixels()
    {
        throw new UnsupportedOperationException();
    }
}
