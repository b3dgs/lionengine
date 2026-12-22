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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the command {@code apply} over fake standard output and error and a temporary folder: a journal applied to
 * two files, a group skipped and one refused with the other files still written, a key in no folder or in two, the
 * resource roots, a journal that is broken, a file that cannot be written (REQ-EDIT-010, REQ-EDIT-001, ADR-0337
 * decision 1, edit-documents.md, "Command apply").
 */
final class ApplyCommandTest
{
    /** The apply command. */
    private static final String APPLY = "apply";
    /** The key of the English strings. */
    private static final String ENGLISH = "strings/en.json";
    /** The key of the French strings. */
    private static final String FRENCH = "strings/fr.json";
    /** The pointer of the text changed. */
    private static final String PLAY = "/strings/menu.play";
    /** The format of the strings files. */
    private static final String FORMAT = "lionengine.strings";
    /** A strings file. */
    private static final String STRINGS = """
        {"format": "lionengine.strings", "version": 1, "language": "%s", "strings": {"menu.play": "%s"}}
        """;

    /**
     * Writes a file.
     *
     * @param folder The folder.
     * @param name The file name, with its sub-folders.
     * @param text The content.
     * @return The file.
     * @throws IOException If the file cannot be written.
     */
    private static Path write(Path folder, String name, String text) throws IOException
    {
        final Path file = folder.resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
        return file;
    }

    /**
     * Opens a strings file as an edit document.
     *
     * @param folder The folder serving the key.
     * @param key The key of the file.
     * @return The document.
     * @throws IOException If the file cannot be read.
     */
    private static EditDocument open(Path folder, String key) throws IOException
    {
        final EditorRegistry registry = registry();
        return EditDocument.open(Files.readAllBytes(folder.resolve(key)),
                                 new ResourceKey(key),
                                 registry.getEditFormat(FORMAT),
                                 new Resources(new FileProvider(folder.toFile())));
    }

    /**
     * Creates the registry of the engine formats.
     *
     * @return The registry.
     */
    private static EditorRegistry registry()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        return registry;
    }

    /**
     * Records a journal, each document getting its text replaced, and writes it.
     *
     * @param folder The folder of the documents, and of the journal.
     * @param keys The keys of the documents, in order of the groups.
     * @param texts The new texts, in the same order.
     * @return The journal file.
     * @throws IOException If a file cannot be read or written.
     */
    private static Path journal(Path folder, List<String> keys, List<String> texts) throws IOException
    {
        final Journal journal = new Journal();
        for (int i = 0; i < keys.size(); i++)
        {
            journal.apply(open(folder, keys.get(i)),
                          new OperationGroup(List.of(Operation.replace(PLAY, texts.get(i)))));
        }
        return write(folder.resolve("journals"), "journal.json", journal.toText());
    }

    /**
     * Runs the command line.
     *
     * @param args The arguments after {@code apply}.
     * @return The result.
     */
    private static Launch apply(String... args)
    {
        final String[] all = new String[args.length + 1];
        all[0] = APPLY;
        System.arraycopy(args, 0, all, 1, args.length);
        return Launch.engine(all);
    }

    /**
     * Test a journal applied to two files: both written whole in the layout of the writer, no temporary file left, exit
     * code 0.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testTwoFiles(@TempDir Path folder) throws IOException
    {
        write(folder, ENGLISH, STRINGS.formatted("en", "PLAY"));
        write(folder, FRENCH, STRINGS.formatted("fr", "JOUER"));
        final Path journal = journal(folder, List.of(ENGLISH, FRENCH), List.of("START", "COMMENCER"));
        final EditDocument english = open(folder, ENGLISH);
        english.apply(new OperationGroup(List.of(Operation.replace(PLAY, "START"))));
        final EditDocument french = open(folder, FRENCH);
        french.apply(new OperationGroup(List.of(Operation.replace(PLAY, "COMMENCER"))));

        final Launch launch = apply(journal.toString(), folder.toString());

        assertEquals("Applied 2 of 2 groups to 2 files.\n", launch.out());
        assertEquals("", launch.err());
        assertEquals(CommandLine.SUCCESS, launch.code());
        assertArrayEquals(english.toBytes(), Files.readAllBytes(folder.resolve(ENGLISH)));
        assertArrayEquals(french.toBytes(), Files.readAllBytes(folder.resolve(FRENCH)));
        try (Stream<Path> files = Files.list(folder.resolve("strings")))
        {
            assertEquals(2, files.count());
        }
    }

    /**
     * Test a group of a changed base whose test fails: skipped and reported, exit code 1, the other file still
     * written, the file of the skipped group left as it was.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testSkipped(@TempDir Path folder) throws IOException
    {
        write(folder, ENGLISH, STRINGS.formatted("en", "PLAY"));
        write(folder, FRENCH, STRINGS.formatted("fr", "JOUER"));
        final Path journal = journal(folder, List.of(ENGLISH, FRENCH), List.of("START", "COMMENCER"));
        write(folder, ENGLISH, STRINGS.formatted("en", "OTHER"));
        final byte[] changed = Files.readAllBytes(folder.resolve(ENGLISH));

        final Launch launch = apply(journal.toString(), folder.toString());

        assertEquals(journal
                     + ":group 0: skipped (document "
                     + ENGLISH
                     + ", the base differs and a test failed at "
                     + PLAY
                     + ")\n"
                     + "Applied 1 of 2 groups to 1 files.\n",
                     launch.out());
        assertEquals(CommandLine.INVALID, launch.code());
        assertArrayEquals(changed, Files.readAllBytes(folder.resolve(ENGLISH)));
        assertTrue(Files.readString(folder.resolve(FRENCH)).contains("COMMENCER"));
    }

    /**
     * Test a key in no folder: the group is refused with its reason, the others applied, exit code 1.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testKeyInNoFolder(@TempDir Path folder) throws IOException
    {
        write(folder, ENGLISH, STRINGS.formatted("en", "PLAY"));
        write(folder, FRENCH, STRINGS.formatted("fr", "JOUER"));
        final Path journal = journal(folder, List.of(ENGLISH, FRENCH), List.of("START", "COMMENCER"));
        Files.delete(folder.resolve(FRENCH));

        final Launch launch = apply(journal.toString(), folder.toString());

        assertEquals(journal
                     + ":group 1: refused (document "
                     + FRENCH
                     + ", no data file of this key under the folders)\n"
                     + "Applied 1 of 2 groups to 1 files.\n",
                     launch.out());
        assertEquals(CommandLine.INVALID, launch.code());
        assertTrue(Files.readString(folder.resolve(ENGLISH)).contains("START"));
    }

    /**
     * Test a key found in two folders: refused, neither file written, exit code 1; the same folder given twice finds
     * the file once.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testKeyInTwoFolders(@TempDir Path folder) throws IOException
    {
        final Path first = folder.resolve("first");
        final Path second = folder.resolve("second");
        final Path file = write(first, ENGLISH, STRINGS.formatted("en", "PLAY"));
        final Path other = write(second, ENGLISH, STRINGS.formatted("en", "PLAY"));
        final Path journal = journal(first, List.of(ENGLISH), List.of("START"));
        final byte[] before = Files.readAllBytes(file);

        final Launch twice = apply(journal.toString(), first.toString(), second.toString());

        assertEquals(journal
                     + ":group 0: refused (document "
                     + ENGLISH
                     + ", the key is found in 2 files: "
                     + file
                     + ", "
                     + other
                     + ")\n"
                     + "Applied 0 of 1 groups to 0 files.\n",
                     twice.out());
        assertEquals(CommandLine.INVALID, twice.code());
        assertArrayEquals(before, Files.readAllBytes(file));

        final Launch same = apply(journal.toString(), first.toString(), first.toString());

        assertEquals("Applied 1 of 1 groups to 1 files.\n", same.out());
        assertEquals(CommandLine.SUCCESS, same.code());
    }

    /**
     * Test the resource roots of the registry: the key of a file is its path below the folder that ends with a root.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testRoot(@TempDir Path folder) throws IOException
    {
        final Path root = folder.resolve("project/src/game");
        write(root, ENGLISH, STRINGS.formatted("en", "PLAY"));
        final Path journal = journal(root, List.of(ENGLISH), List.of("START"));
        final EditorExtension game = registry -> registry.addRoot("src/game");

        final Launch launch = Launch.run(new String[]
        {
            APPLY, journal.toString(), folder.resolve("project").toString()
        }, new EngineExtension(), game);
        final Launch without = apply(journal.toString(), folder.resolve("project").toString());

        assertEquals("Applied 1 of 1 groups to 1 files.\n", launch.out());
        assertEquals(CommandLine.SUCCESS, launch.code());
        assertTrue(Files.readString(root.resolve(ENGLISH)).contains("START"));
        assertEquals(CommandLine.INVALID, without.code());
        assertTrue(without.out().contains("no data file of this key under the folders"), without.out());
    }

    /**
     * Test a group refused by the check of the format, a file of an unregistered format and a file that is not valid:
     * each reported, nothing written, exit code 1.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testRefused(@TempDir Path folder) throws IOException
    {
        final Path english = write(folder, ENGLISH, STRINGS.formatted("en", "PLAY"));
        write(folder, "other/game.json", "{\"format\": \"game.unknown\", \"version\": 1}");
        write(folder, "other/broken.json", "{\"format\": \"lionengine.strings\", \"version\": 1}");
        final String hash = open(folder, ENGLISH).getHash();
        final String text = """
            {"format": "lionengine.journal", "version": 1, "groups": [
              {"document": "%s", "revision": 0, "base": "%s",
               "operations": [{"op": "replace", "path": "%s", "value": 5}]},
              {"document": "other/game.json", "revision": 0, "base": "%s",
               "operations": [{"op": "add", "path": "/a", "value": 1}]},
              {"document": "other/broken.json", "revision": 0, "base": "%s",
               "operations": [{"op": "add", "path": "/a", "value": 1}]}
            ]}
            """.formatted(ENGLISH, hash, PLAY, hash, hash);
        final Path journal = write(folder.resolve("journals"), "journal.json", text);
        final byte[] before = Files.readAllBytes(english);

        final Launch launch = apply(journal.toString(), folder.toString());

        final String[] lines = launch.out().split("\n");
        assertEquals(4, lines.length, launch.out());
        assertTrue(lines[0].startsWith(journal + ":group 0: refused (document " + ENGLISH + ", "), lines[0]);
        assertTrue(lines[1].contains(":group 1: refused (document other/game.json, "), lines[1]);
        assertTrue(lines[1].contains("no edit format for the format game.unknown"), lines[1]);
        assertTrue(lines[2].contains(":group 2: refused (document other/broken.json, "), lines[2]);
        assertEquals("Applied 0 of 3 groups to 0 files.", lines[3]);
        assertEquals(CommandLine.INVALID, launch.code());
        assertArrayEquals(before, Files.readAllBytes(english));
    }

    /**
     * Test a journal that is broken or missing, a folder that is missing: named on the standard error, nothing on the
     * standard output, nothing written, exit code 2.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testBrokenJournal(@TempDir Path folder) throws IOException
    {
        final Path file = write(folder, ENGLISH, STRINGS.formatted("en", "PLAY"));
        final byte[] before = Files.readAllBytes(file);
        final Path syntax = write(folder.resolve("syntax"), "journal.json", "{\"format\": }");
        final Path format = write(folder.resolve("format"), "journal.json", "{\"format\": \"other\"}");
        final Path good = journal(folder, List.of(ENGLISH), List.of("START"));

        final Launch broken = apply(syntax.toString(), folder.toString());
        final Launch wrong = apply(format.toString(), folder.toString());
        final Launch missing = apply(folder.resolve("none.json").toString(), folder.toString());
        final Launch noFolder = apply(good.toString(), folder.resolve("none").toString());

        assertTrue(broken.err().startsWith(syntax + ":1:12: "), broken.err());
        assertTrue(wrong.err().startsWith(format + ":"), wrong.err());
        assertTrue(missing.err().startsWith("Cannot read " + folder.resolve("none.json") + ": "), missing.err());
        assertEquals("No such folder: " + folder.resolve("none") + "\n", noFolder.err());
        for (final Launch launch : List.of(broken, wrong, missing, noFolder))
        {
            assertEquals("", launch.out());
            assertEquals(CommandLine.USAGE, launch.code());
        }
        assertArrayEquals(before, Files.readAllBytes(file));
    }

    /**
     * Test a file that cannot be written: reported on the standard error, the other file written, exit code 2.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testCannotWrite(@TempDir Path folder) throws IOException
    {
        final Path english = write(folder, ENGLISH, STRINGS.formatted("en", "PLAY"));
        final Path french = write(folder, FRENCH, STRINGS.formatted("fr", "JOUER"));
        final Path journal = journal(folder, List.of(ENGLISH, FRENCH), List.of("START", "COMMENCER"));
        final byte[] before = Files.readAllBytes(english);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final ByteArrayOutputStream err = new ByteArrayOutputStream();
        final ApplyCommand.FileSink sink = (file, bytes) ->
        {
            if (file.getName().equals("en.json"))
            {
                throw new IOException("Disk full");
            }
            DataFiles.replace(file, bytes);
        };

        final int code;
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8))
        {
            code = new ApplyCommand(registry(), outStream, errStream, sink).run(journal.toString(),
                                                                                List.of(folder.toString()));
        }

        assertEquals("Applied 2 of 2 groups to 1 files.\n", out.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"));
        assertEquals("Cannot write " + english + ": Disk full\n",
                     err.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"));
        assertEquals(CommandLine.USAGE, code);
        assertArrayEquals(before, Files.readAllBytes(english));
        assertTrue(Files.readString(french).contains("COMMENCER"));
    }

    /**
     * Test the replacement of a file: the content replaced whole, the temporary file gone, a missing file refused.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testReplace(@TempDir Path folder) throws IOException
    {
        final Path file = write(folder, "a.json", "old");
        final File missing = folder.resolve("missing/b.json").toFile();
        final byte[] bytes = "new".getBytes(StandardCharsets.UTF_8);

        DataFiles.replace(file.toFile(), bytes);

        assertEquals("new", Files.readString(file));
        try (Stream<Path> files = Files.list(folder))
        {
            assertEquals(1, files.count());
        }
        assertThrows(IOException.class, () -> DataFiles.replace(missing, bytes));
        assertFalse(missing.exists());
    }

    /**
     * Test the journal of a session replayed over a file named {@code *.autotile}, which a workspace lists and edits:
     * its groups are applied as those of a {@code *.json} file (ADR-0469).
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be accessed.
     */
    @Test
    void testRulesFile(@TempDir Path folder) throws IOException
    {
        final String rules = "tiles/ground.autotile";
        final String text = "{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": ["
                            + "{\"neighbors\": 0, \"care\": 0, \"tile\": 1}]}";
        final Path file = write(folder, rules, text);
        final EditorRegistry registry = registry();
        registry.addTileCount(new ResourceKey(rules), 2);
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        workspace.open(file.toFile());
        workspace.apply(file.toFile(), new OperationGroup(List.of(Operation.replace("/rules/0/tile", 0L))));
        final Path journal = Files.createDirectory(folder.resolve("journals")).resolve("journal.json");
        workspace.writeJournal(journal.toFile());

        final Launch launch = Launch.run(new String[]
        {
            APPLY, journal.toString(), folder.toString()
        }, new EngineExtension(), launched -> launched.addTileCount(new ResourceKey(rules), 2));

        assertEquals("Applied 1 of 1 groups to 1 files.\n", launch.out());
        assertEquals(CommandLine.SUCCESS, launch.code());
        assertArrayEquals(workspace.getDocument(file.toFile()).toBytes(), Files.readAllBytes(file));
    }
}
