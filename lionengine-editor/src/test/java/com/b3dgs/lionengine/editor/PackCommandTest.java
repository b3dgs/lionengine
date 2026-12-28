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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.graphics.AtlasLoader;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test the command {@code pack}, and the check of the packing and atlas files (REQ-ATLAS-006, ADR-0568).
 */
final class PackCommandTest
{
    /** The command. */
    private static final String PACK = "pack";
    /** The check command. */
    private static final String VALIDATE = "validate";
    /** Path of the packing file. */
    private static final String PACKING = "stage.json";
    /** A valid packing file. */
    private static final String VALID = """
        {"format": "lionengine.packing", "version": 1, "atlas": "atlas/stage.json", "images": ["images/tiles.png"],
         "sheets": ["sheets/hero.json"], "sheetFolders": ["sheets"]}""";

    /** The folder of the resources. */
    @TempDir
    private Path source;
    /** The folder written. */
    @TempDir
    private Path output;

    /**
     * Writes an image of 32 by 16 pixels: two cells with one visible pixel each, or one color everywhere.
     *
     * @param path The path below the resources.
     * @param cells {@code true} for the cells.
     * @throws IOException If the file cannot be written.
     */
    private void image(String path, boolean cells) throws IOException
    {
        final PixelBuffer pixels = new PixelBuffer(32, 16);
        if (cells)
        {
            pixels.setPixel(3, 5, 0xFF0000FF);
            pixels.setPixel(20, 9, 0xFF00FF00);
        }
        else
        {
            final int[] argb = new int[32 * 16];
            Arrays.fill(argb, 0xFF804020);
            pixels.setPixels(argb);
        }
        Files.createDirectories(source.resolve(path).getParent());
        try (OutputStream stream = Files.newOutputStream(source.resolve(path)))
        {
            new PngEncoder().encode(pixels, stream);
        }
    }

    /**
     * Writes a text file.
     *
     * @param path The path below the resources.
     * @param text The text.
     * @throws IOException If the file cannot be written.
     */
    private void text(String path, String text) throws IOException
    {
        Files.createDirectories(source.resolve(path).getParent());
        Files.writeString(source.resolve(path), text);
    }

    /**
     * Writes a sheet file.
     *
     * @param name The name of the file and of its image.
     * @param cell The size of a cell.
     * @throws IOException If the file cannot be written.
     */
    private void sheet(String name, int cell) throws IOException
    {
        text("sheets/" + name + ".json",
             "{\"format\": \"lionengine.sheet\", \"version\": 1, \"image\": \"images/hero.png\", \"cellWidth\": " + cell
                                         + ", \"cellHeight\": " + cell + "}");
    }

    /**
     * Runs the command.
     *
     * @param packings The packing files, below the resources.
     * @return The result.
     */
    private Launch pack(String... packings)
    {
        final String[] args = new String[packings.length + 3];
        args[0] = PACK;
        args[1] = source.toString();
        args[2] = output.toString();
        for (int i = 0; i < packings.length; i++)
        {
            args[i + 3] = source.resolve(packings[i]).toString();
        }
        return Launch.engine(args);
    }

    /**
     * Writes the resources: a tileset, a sheet and a data file of another format beside it.
     *
     * @throws IOException If a file cannot be written.
     */
    @BeforeEach
    void prepare() throws IOException
    {
        image("images/tiles.png", false);
        image("images/hero.png", true);
        sheet("hero", 16);
        text("sheets/notes.json", "{\"text\": 1}");
        text(PACKING, VALID);
    }

    /**
     * The atlas is written with its page, is valid, gives a game its images, and a second run writes the same bytes.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testPack() throws IOException
    {
        final Launch launch = pack(PACKING);

        assertEquals(0, launch.code(), launch.err());
        assertTrue(launch.out().endsWith("into atlas/stage.json: 1 pages, 756 pixels for 1024 in the images.\n"),
                   launch.out());
        final File atlas = output.resolve("atlas/stage.json").toFile();
        final File page = output.resolve("atlas/stage-0.png").toFile();
        final byte[] first = Files.readAllBytes(page.toPath());
        assertEquals(0, pack(PACKING).code());
        assertArrayEquals(first, Files.readAllBytes(page.toPath()));

        Files.copy(source.resolve("sheets/hero.json"), output.resolve("hero.json"));
        final Resources resources = new Resources(new FileProvider(output.toFile()));
        final ImageCache cache = EditorImages.createCache(resources);
        final ImageAtlas loaded = new AtlasLoader(resources).load(cache, new ResourceKey("atlas/stage.json"));
        final SpriteSheet hero = new SheetLoader(resources).load(new SheetGroup(cache), new ResourceKey("hero.json"));
        assertTrue(loaded.isPacked(new ResourceKey("images/tiles.png")));
        assertEquals(1, hero.getCellWidth(1));
        assertEquals(4, hero.getCellOffsetX(1));
        assertEquals(9, hero.getCellOffsetY(1));
        assertTrue(atlas.isFile());
    }

    /**
     * A packing file is checked with its images; an atlas file, with its pages.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testValidate() throws IOException
    {
        final Launch valid = Launch.engine(VALIDATE, source.resolve(PACKING).toString());
        assertEquals(0, valid.code(), valid.out());

        text("broken.json", VALID.replace("images/tiles.png", "images/none.png"));
        final Launch missing = Launch.engine(VALIDATE, source.resolve("broken.json").toString());
        assertEquals(1, missing.code());
        assertTrue(missing.out().contains("images/none.png"), missing.out());

        text("images/bad.png", "text");
        text("broken.json", VALID.replace("images/tiles.png", "images/bad.png"));
        assertEquals(1, Launch.engine(VALIDATE, source.resolve("broken.json").toString()).code());

        text("flat.json", VALID.replace("atlas/stage.json", "stage.json"));
        assertEquals(0, pack("flat.json").code());
        final String atlas = output.resolve("stage.json").toString();
        assertEquals(0, Launch.engine(VALIDATE, atlas).code());
        Files.delete(output.resolve("stage-0.png"));
        assertEquals(1, Launch.engine(VALIDATE, atlas).code());
    }

    /**
     * An image too large for a page is reported and left out.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testTooLarge() throws IOException
    {
        text(PACKING, VALID.replace("\"version\": 1", "\"version\": 1, \"pageSize\": 20"));
        final Launch launch = pack(PACKING);

        assertEquals(0, launch.code());
        assertTrue(launch.out().contains("Too large for a page, not packed: images/tiles.png\n"), launch.out());
    }

    /**
     * A mistake of a source is an invalid file, and nothing is written.
     *
     * @param from The text of the packing file replaced.
     * @param to The mistake.
     * @param message A part of the message.
     * @throws IOException If a file cannot be written.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value =
    {
        "images/tiles.png|images/none.png|images/none.png",
        "images/tiles.png|/images/tiles.png|images",
        "[\"sheets\"]|[\"none\"]|No such folder of sheets: none",
        "[\"sheets\"]|[\"sheets\"], \"other\": 1|other",
        "sheets/hero.json|sheets/notes.json|notes.json",
        "sheets/hero.json|sheets/small.json|Sheets of different grids"
    })
    void testMistakes(String from, String to, String message) throws IOException
    {
        if (to.contains("small"))
        {
            sheet("small", 8);
        }
        text("broken.json", VALID.replace(from, to));
        final Launch launch = pack(PACKING, "broken.json");

        assertEquals(1, launch.code());
        assertTrue(launch.err().contains(message), launch.err());
        assertTrue(launch.err().endsWith("Packing refused, nothing written.\n"), launch.err());
        assertFalse(Files.exists(output.resolve("atlas")));
    }

    /**
     * An empty packing file and two atlases of one key are refused; a missing folder or file, and a folder that
     * cannot be written, are usage errors.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRefusals() throws IOException
    {
        text("empty.json", "{\"format\": \"lionengine.packing\", \"version\": 1, \"atlas\": \"a.json\"}");
        assertEquals(1, pack("empty.json").code());
        final Launch twice = pack(PACKING, PACKING);
        assertEquals(1, twice.code());
        assertTrue(twice.err().contains("File of two atlases: atlas/stage.json"), twice.err());
        assertEquals(2, pack("none.json").code());
        assertEquals(2, Launch.engine(PACK, source.resolve("none").toString(), output.toString(), PACKING).code());
        assertEquals(2, pack().code());
        Files.writeString(output.resolve("atlas"), "a file");
        assertEquals(2, pack(PACKING).code());
    }
}
