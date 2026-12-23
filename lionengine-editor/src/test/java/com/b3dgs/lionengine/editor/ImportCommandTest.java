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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test of the command {@code import} (REQ-EDIT-010, ADR-0341, level-format.md, "Import of Tiled and LDtk"): each exit
 * code, the lines to review on the standard output, the refusals on the standard error with nothing written, and no
 * file written over.
 */
final class ImportCommandTest
{
    /** The command. */
    private static final String IMPORT = "import";
    /** The output folder, in the root of the test game. */
    private static final String OUT = "out";
    /** The level file of the test map. */
    private static final String LEVEL = "map.json";
    /** The tileset file of the test map. */
    private static final String TILES = "tiles-tiles.json";
    /** A coin of the test map, a point. */
    private static final String COIN = ImportFixture.object("coin", "", new int[]
    {
        16, 12, 0, 0
    });
    /** A spike of the test map, a shape whose property is left to review. */
    private static final String SPIKE = ImportFixture.object("spike", "", new int[]
    {
        0, 8, 8, 8
    }, "damage", "int", "2");

    /**
     * Runs the command with the engine extension and the test game.
     *
     * @param args The arguments after the command.
     * @return The result.
     */
    private static Launch run(String... args)
    {
        final String[] command = new String[args.length + 1];
        command[0] = IMPORT;
        System.arraycopy(args, 0, command, 1, args.length);
        return Launch.run(command, new EngineExtension(), ImportFixture::register);
    }

    /**
     * Returns the summary line of an import of the test map.
     *
     * @param root The root folder of the game.
     * @param written The number of files written.
     * @param review The number of lines to review.
     * @return The line, with its line feed.
     */
    private static String summary(Path root, int written, int review)
    {
        return "Imported " + root.resolve(ImportFixture.MAP) + " into " + root.resolve(OUT).resolve(LEVEL).toFile()
               + ": " + written + " files written, " + review + " lines to review.\n";
    }

    /**
     * Returns the refusal of an import on the standard error.
     *
     * @param message The reason.
     * @return The text of the standard error.
     */
    private static String refused(String message)
    {
        return message + "\n" + ImportCommand.NOTHING_WRITTEN + "\n";
    }

    /**
     * An import with nothing to review exits {@code 0}, its summary on the standard output; the files written are
     * clean for {@code validate}.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testSuccess(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final File map = ImportFixture.objects(root, COIN);

        final Launch launch = run(map.getPath(), root.resolve(OUT).toString());

        assertEquals(CommandLine.SUCCESS, launch.code(), launch.err());
        assertEquals(summary(root, 2, 0), launch.out());
        assertEquals("", launch.err());
        assertEquals(List.of(LEVEL, TILES), ImportFixture.names(root.resolve(OUT)));
        final Launch validate = Launch.run(new String[]
        {
            "validate", root.resolve(OUT).toString()
        }, new EngineExtension(), ImportFixture::register);
        assertEquals(CommandLine.SUCCESS, validate.code(), validate.out());
        assertEquals("Checked 2 files: 2 validated, 0 with errors, 0 skipped.\n", validate.out());
    }

    /**
     * An import with lines to review exits {@code 1}, each line on the standard output before the summary, the files
     * written; the options are read wherever they are.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testReview(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final File map = ImportFixture.objects(root, SPIKE);

        final Launch launch = run(ImportCommand.TILE_SIZE, "0.5", map.getPath(), root.resolve(OUT).toString());

        assertEquals(CommandLine.INVALID, launch.code(), launch.err());
        assertEquals(map.getPath() + ": object 0 spike: damage = 2 (" + ImportObjects.SHAPE + ")\n" + summary(root, 2, 1),
                     launch.out());
        assertEquals("", launch.err());
        assertEquals(List.of(LEVEL, TILES), ImportFixture.names(root.resolve(OUT)));
    }

    /**
     * A file of the folder of other bytes is never written over: the import exits {@code 2} and writes nothing; one of
     * the same bytes is kept, and a second import of the same map writes nothing and succeeds.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testExistingFiles(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final File map = ImportFixture.objects(root, COIN);
        final String out = root.resolve(OUT).toString();
        assertEquals(CommandLine.SUCCESS, run(map.getPath(), out).code());
        final byte[] tiles = Files.readAllBytes(root.resolve(OUT).resolve(TILES));
        final File level = ImportFixture.write(root.resolve(OUT).resolve(LEVEL), "edited since");
        Files.delete(root.resolve(OUT).resolve(TILES));

        final Launch refused = run(map.getPath(), out);

        assertEquals(CommandLine.USAGE, refused.code());
        assertEquals("", refused.out());
        assertEquals(refused("File already exists with other bytes, not written over: " + level.getPath()),
                     refused.err());
        assertEquals("edited since", Files.readString(level.toPath(), StandardCharsets.UTF_8));
        assertEquals(List.of(LEVEL), ImportFixture.names(root.resolve(OUT)));

        Files.delete(level.toPath());
        assertEquals(CommandLine.SUCCESS, run(map.getPath(), out).code());
        final Launch again = run(map.getPath(), out);

        assertEquals(CommandLine.SUCCESS, again.code(), again.err());
        assertEquals(summary(root, 0, 0), again.out());
        assertArrayEquals(tiles, Files.readAllBytes(root.resolve(OUT).resolve(TILES)));
    }

    /**
     * A level the format cannot hold, a source the loader refuses (a polygon, with its place in the file named by its
     * key) and written files the readers would refuse (a sign without its required text) are refused: exit {@code 2},
     * the reason on the standard error, nothing written.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRefused(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final String out = root.resolve(OUT).toString();
        final String path = root.resolve(ImportFixture.MAP).toString();
        final String[][] maps =
        {
            {
                ImportFixture.GROUND + ", " + ImportFixture.GROUND, "Tile layer without a name, or two layers of one name"
            },
            {
                ImportFixture.GROUND.replace("ground", "objects") + ", " + ImportFixture.layer(COIN),
                "A tile layer has the name of the object layer: objects"
            },
            {
                ImportFixture.GROUND + ", " + ImportFixture.layer(ImportFixture.object("sign", "", new int[]
                {
                    0, 0, 0, 0
                })), "text"
            },
            {
                ImportFixture.GROUND + ", "
                                     + ImportFixture.layer(COIN.replace("\"width\"", "\"polygon\": [], \"width\"")),
                "olygon"
            }
        };
        for (final String[] map : maps)
        {
            ImportFixture.map(root, map[0]);

            final Launch launch = run(path, out);

            assertEquals(CommandLine.USAGE, launch.code(), map[1]);
            assertEquals("", launch.out());
            assertTrue(launch.err().contains(map[1]), launch.err());
            assertTrue(launch.err().endsWith(ImportCommand.NOTHING_WRITTEN + "\n"), launch.err());
            assertEquals(List.of(), ImportFixture.names(root.resolve(OUT)));
        }
    }

    /**
     * A folder outside the resource root of the source is refused, its tileset naming an image the folder does not
     * hold: nothing written.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testOtherRoot(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final File map = ImportFixture.objects(root, COIN);
        final Path other = Files.createDirectories(folder.resolve("other"));

        final Launch launch = run(map.getPath(), other.toString());

        assertEquals(CommandLine.USAGE, launch.code(), launch.out());
        assertTrue(launch.err().contains("images/tiles.png"), launch.err());
        assertTrue(launch.err().endsWith(ImportCommand.NOTHING_WRITTEN + "\n"), launch.err());
        assertEquals(List.of(), ImportFixture.names(other));
    }

    /**
     * The arguments refused: missing or extra ones, unknown or repeated options, an option without its value, with the
     * usage; a tile size that is not a positive number, a level for a Tiled map, an unknown LDtk level, a missing file
     * or folder, another kind of file, each refused with its reason, nothing written.
     *
     * @param folder The temporary folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testArguments(@TempDir Path folder) throws IOException
    {
        final Path root = ImportFixture.game(folder);
        final String map = ImportFixture.objects(root, COIN).getPath();
        final String out = root.resolve(OUT).toString();
        final String[][] usages =
        {
            {
                map, out, "extra"
            },
            {
                map, ImportCommand.LEVEL, "a", ImportCommand.LEVEL, "b", out
            },
            {
                map, "--force", "yes", out
            },
            {
                map, out, ImportCommand.TILE_SIZE
            },
            {
                map, ImportCommand.TILE_SIZE, "2", "--"
            }
        };
        for (final String[] usage : usages)
        {
            final Launch launch = run(usage);

            assertEquals(CommandLine.USAGE, launch.code(), String.join(" ", usage));
            assertTrue(launch.err().endsWith(CommandLine.HELP + "\n"), launch.err());
        }
        assertEquals(CommandLine.USAGE, run(map).code());
        assertEquals(refused("Not a tile size: big"), run(map, ImportCommand.TILE_SIZE, "big", out).err());
        assertEquals(refused("Tile size must be finite and positive: -1.0"),
                     run(map, ImportCommand.TILE_SIZE, "-1", out).err());
        assertEquals(refused("A Tiled map has no level to choose: " + map), run(map, ImportCommand.LEVEL, "A", out).err());
        assertEquals(refused("No such file or folder: " + root.resolve("none")),
                     run(map, root.resolve("none").toString()).err());
        final String crate = root.resolve(ImportFixture.CRATE).toString();
        assertTrue(run(crate, out).err().startsWith("Not a Tiled map (.tmj) or an LDtk project (.ldtk): "));
        ImportFixture.copy(ImportFixture.EXAMPLES, folder, ImportFixture.EXAMPLES_ROOT + "/tilemap/ldtk");
        final String cave = folder.resolve(ImportFixture.EXAMPLES_ROOT + "/tilemap/ldtk/cave.ldtk").toString();
        final Launch unknown = run(cave, ImportCommand.LEVEL, "Lake", out);
        assertEquals(CommandLine.USAGE, unknown.code());
        assertTrue(unknown.err().contains("Lake"), unknown.err());
        assertEquals(List.of(), ImportFixture.names(root.resolve(OUT)));
    }
}
