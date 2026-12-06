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
package com.b3dgs.lionengine.examples.resources;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Runs {@link ArchiveExample} (REQ-DOC-001, REQ-RES-002).
 */
final class ArchiveExampleTest
{
    /** Folder of each test, holding the archive and the mod folder. */
    @TempDir
    File directory;

    /**
     * Writes an archive entry holding a text.
     *
     * @param output The archive.
     * @param name The entry name.
     * @param text The text.
     * @throws IOException If the entry cannot be written.
     */
    private static void entry(ZipOutputStream output, String name, String text) throws IOException
    {
        output.putNextEntry(new ZipEntry(name));
        output.write(text.getBytes(StandardCharsets.UTF_8));
        output.closeEntry();
    }

    /**
     * Writes the data archive.
     *
     * @return The archive.
     * @throws IOException If the archive cannot be written.
     */
    private File writeArchive() throws IOException
    {
        final File archive = new File(directory, "data.zip");
        try (ZipOutputStream output = new ZipOutputStream(new FileOutputStream(archive)))
        {
            entry(output, "data/text/greeting.txt", "Hello from the archive");
            entry(output, "data/text/credits.txt", "Made with LionEngine");
        }
        return archive;
    }

    /**
     * Writes the mod folder.
     *
     * @return The mod folder.
     * @throws IOException If the mod file cannot be written.
     */
    private File writeMods() throws IOException
    {
        final File mods = new File(directory, "mods");
        final File text = new File(mods, "text");
        assertTrue(text.mkdirs());
        Files.writeString(new File(text, "greeting.txt").toPath(), "Hello from the mods", StandardCharsets.UTF_8);
        return mods;
    }

    /**
     * The greeting comes from the mod folder, the credits from the archive.
     *
     * @throws IOException If the data cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        assertEquals(new ArchiveExample.Result("Hello from the mods", "Made with LionEngine"),
                     ArchiveExample.run(writeArchive(), writeMods()));
    }

    /**
     * The example runs on an archive and a mod folder, and prints its usage without them.
     *
     * @throws IOException If the data cannot be written.
     */
    @Test
    void testMain() throws IOException
    {
        final String archive = writeArchive().getPath();
        final String mods = writeMods().getPath();

        assertDoesNotThrow(() -> ArchiveExample.main(new String[]
        {
            archive, mods
        }));
        assertDoesNotThrow(() -> ArchiveExample.main(new String[0]));
    }
}
