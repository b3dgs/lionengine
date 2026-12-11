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
package com.b3dgs.lionengine.showcase.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;

/**
 * The journal of the in-game editor of Fox Hop applied to the files of the game by the command {@code apply} of its
 * editor launcher, on a copy of its resources (REQ-EDIT-004, REQ-EDIT-007, in-game-editor.md, batch 6): the files the
 * journal changed are the documents of the editor, byte for byte, and the others stay as they were.
 *
 * <p>
 * The in-game editor and this command read the same journal format and open the same documents with the same edit
 * formats; the journal here is built with the engine's {@link Journal} over documents opened from the files, as the
 * game test {@code LiveEditTest} checks the editor of the game saves it.
 * </p>
 */
final class FoxHopApplyTest
{
    /** The resources of Fox Hop, from the folder of this module. */
    private static final File GAME = new File("../lionengine-showcase/src/main/resources"
                                              + "/com/b3dgs/lionengine/showcase/meadow");
    /** The file of the dust of a run. */
    private static final String DUST = "particles/dust.json";
    /** The file of the light crates. */
    private static final String CRATE = "levels/light-crate.json";
    /** The file of the landing puff, not changed. */
    private static final String LANDING = "particles/landing.json";

    /**
     * Copies a folder.
     *
     * @param from The folder to copy.
     * @param to The new folder.
     * @throws IOException If a file cannot be copied.
     */
    private static void copy(Path from, Path to) throws IOException
    {
        try (Stream<Path> walk = Files.walk(from))
        {
            for (final Path path : walk.toList())
            {
                final Path target = to.resolve(from.relativize(path).toString());
                if (Files.isDirectory(path))
                {
                    Files.createDirectories(target);
                }
                else
                {
                    Files.copy(path, target);
                }
            }
        }
    }

    /**
     * Opens a document of the game as the editor of the game does, from the files of a folder.
     *
     * @param folder The resource root.
     * @param file The key of the file.
     * @param registry The registry of the editor launcher of the game.
     * @return The document.
     * @throws IOException If the file cannot be read.
     */
    private static EditDocument open(Path folder, String file, EditorRegistry registry) throws IOException
    {
        final byte[] bytes = Files.readAllBytes(folder.resolve(file));
        final String format = file.startsWith("particles/") ? "lionengine.particles" : "lionengine.object";
        return EditDocument.open(bytes,
                                 new ResourceKey(file),
                                 registry.getEditFormat(format),
                                 new Resources(new FileProvider(folder.toFile())));
    }

    /**
     * Applies a journal on a copy of the resources, with the editor launcher of the game, and checks the files.
     *
     * @param temp The folder of the test.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testApply(@TempDir Path temp) throws IOException
    {
        final Path resources = temp.resolve("resources");
        copy(GAME.toPath(), resources);
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new FoxHopEditor().register(registry);
        final EditDocument dust = open(resources, DUST, registry);
        final EditDocument crate = open(resources, CRATE, registry);
        final Journal journal = new Journal();
        journal.apply(dust, new OperationGroup(List.of(Operation.replace("/drag", 8.0)), "drag"));
        journal.apply(crate,
                      new OperationGroup(List.of(Operation.replace("/traits/lionengine:rigid-body/halfWidth", 0.6)),
                                         "crate"));
        final Path file = temp.resolve("edit/journal.json");
        Files.createDirectories(file.getParent());
        Files.write(file, journal.toBytes());
        final byte[] landing = Files.readAllBytes(resources.resolve(LANDING));
        final byte[] before = Files.readAllBytes(resources.resolve(DUST));

        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final int code;
        try (PrintStream stream = new PrintStream(out, true, StandardCharsets.UTF_8))
        {
            code = EditorLauncher.launch(new String[]
            {
                "apply", file.toString(), resources.toString()
            }, stream, stream, new EngineExtension(), new FoxHopEditor());
        }

        assertEquals(0, code, out.toString(StandardCharsets.UTF_8));
        assertTrue(out.toString(StandardCharsets.UTF_8).contains("Applied 2 of 2 groups to 2 files."));
        assertArrayEquals(dust.toBytes(), Files.readAllBytes(resources.resolve(DUST)));
        assertArrayEquals(crate.toBytes(), Files.readAllBytes(resources.resolve(CRATE)));
        assertArrayEquals(landing, Files.readAllBytes(resources.resolve(LANDING)));
        assertTrue(new String(Files.readAllBytes(resources.resolve(DUST)), StandardCharsets.UTF_8).contains("8.0"));
        assertFalse(Arrays.equals(before, Files.readAllBytes(resources.resolve(DUST))));
    }
}
