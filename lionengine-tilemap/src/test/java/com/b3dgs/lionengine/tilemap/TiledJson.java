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
package com.b3dgs.lionengine.tilemap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.Deflater;
import java.util.zip.GZIPOutputStream;

/**
 * Builds Tiled JSON maps and tilesets for the tests, as Tiled 1.11 writes them (ADR-0088). Test code only: it uses
 * {@code java.util.Base64}, which main code avoids.
 */
final class TiledJson
{
    /** Map of 3 by 2 tiles of 16 pixels, with placeholders for its layers and tilesets. */
    static final String MAP = """
        {
          "compressionlevel": -1,
          "type": "map",
          "version": "1.10",
          "tiledversion": "1.11.0",
          "orientation": "orthogonal",
          "renderorder": "right-down",
          "infinite": false,
          "width": 3,
          "height": 2,
          "tilewidth": 16,
          "tileheight": 16,
          "nextlayerid": 2,
          "nextobjectid": 1,
          "properties": [{"name": "music", "type": "string", "value": "level1"}],
          "layers": [LAYERS],
          "tilesets": [TILESETS]
        }
        """;
    /** Tile layer of 3 by 2 tiles, with a placeholder for its data fields. */
    static final String LAYER = """
        {"id": 1, "name": "ground", "type": "tilelayer", "x": 0, "y": 0, "width": 3, "height": 2,
         "opacity": 1, "visible": true, DATA}""";
    /** Data of the layer: top row 1, 2, 0, bottom row 0, 3, 6. */
    static final String DATA = "\"data\": [1, 2, 0, 0, 3, 6]";
    /** Global tile ids of {@link #DATA}, from the top row. */
    static final long[] GIDS =
    {
        1L, 2L, 0L, 0L, 3L, 6L
    };
    /** Tileset embedded in the map: 3 columns of 16 pixel tiles, 6 tiles, image next to the map. */
    static final String EMBEDDED = """
        {"firstgid": 1, "name": "ground", "image": "tiles.png", "imagewidth": 48, "imageheight": 32,
         "tilewidth": 16, "tileheight": 16, "columns": 3, "tilecount": 6, "margin": 0, "spacing": 0,
         "tiles": [{"id": 0, "properties": [{"name": "collision", "type": "string", "value": "solid"}]}]}""";

    /**
     * Private constructor.
     */
    private TiledJson()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns a map of 3 by 2 tiles.
     *
     * @param layers The layers, comma separated.
     * @param tilesets The tilesets, comma separated.
     * @return The JSON text.
     */
    static String map(String layers, String tilesets)
    {
        return MAP.replace("LAYERS", layers).replace("TILESETS", tilesets);
    }

    /**
     * Returns the default map with other layer data fields.
     *
     * @param data The data fields of the tile layer.
     * @return The JSON text.
     */
    static String withData(String data)
    {
        return map(LAYER.replace("DATA", data), EMBEDDED);
    }

    /**
     * Returns the default map: one tile layer of {@link #DATA} and the embedded tileset.
     *
     * @return The JSON text.
     */
    static String map()
    {
        return withData(DATA);
    }

    /**
     * Returns the default map with a field replaced.
     *
     * @param from The exact text to replace.
     * @param to The replacement.
     * @return The JSON text.
     */
    static String mapWith(String from, String to)
    {
        final String map = map();
        if (!map.contains(from))
        {
            throw new IllegalArgumentException(from);
        }
        return map.replace(from, to);
    }

    /**
     * Encodes global tile ids as unsigned 32-bit little-endian values.
     *
     * @param gids The ids.
     * @return The bytes.
     */
    static byte[] bytes(long... gids)
    {
        final byte[] bytes = new byte[gids.length * 4];
        for (int i = 0; i < gids.length; i++)
        {
            for (int b = 0; b < 4; b++)
            {
                bytes[i * 4 + b] = (byte) (gids[i] >> 8 * b);
            }
        }
        return bytes;
    }

    /**
     * Compresses bytes with zlib.
     *
     * @param bytes The bytes.
     * @return The zlib stream.
     */
    static byte[] zlib(byte[] bytes)
    {
        final Deflater deflater = new Deflater();
        deflater.setInput(bytes);
        deflater.finish();
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[256];
        while (!deflater.finished())
        {
            output.write(buffer, 0, deflater.deflate(buffer));
        }
        deflater.end();
        return output.toByteArray();
    }

    /**
     * Compresses bytes with gzip.
     *
     * @param bytes The bytes.
     * @return The gzip stream.
     */
    static byte[] gzip(byte[] bytes)
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(output))
        {
            gzip.write(bytes);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return output.toByteArray();
    }

    /**
     * Returns the base64 data fields of bytes.
     *
     * @param bytes The bytes, compressed or not.
     * @param compression The compression field value, {@code null} for none.
     * @return The data fields.
     */
    static String base64(byte[] bytes, String compression)
    {
        final StringBuilder fields = new StringBuilder("\"encoding\": \"base64\", ");
        if (compression != null)
        {
            fields.append("\"compression\": \"").append(compression).append("\", ");
        }
        return fields.append("\"data\": \"").append(Base64.getEncoder().encodeToString(bytes)).append('"').toString();
    }

    /**
     * Returns UTF-8 bytes.
     *
     * @param text The text.
     * @return The bytes.
     */
    static byte[] utf8(String text)
    {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
