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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the data file given to a format reader: its resources read the folder of the file, its arguments are
 * checked.
 */
final class DataFileTest
{
    /**
     * Test a data file opened from a file: its key and resources read the same bytes.
     *
     * @param folder The folder of the file.
     * @throws IOException If the file cannot be written.
     */
    @Test
    void testOpen(@TempDir Path folder) throws IOException
    {
        final File file = folder.resolve("hero.json").toFile();
        Files.writeString(file.toPath(), "{}");
        final JsonValue root = new JsonReader().read("{}", "hero.json");

        final DataFile data = DataFiles.open(file, file.getPath(), root);

        assertEquals(new ResourceKey("hero.json"), data.key());
        assertEquals("{}", new String(data.resources().readBytes(data.key(), 2), StandardCharsets.UTF_8));
        assertEquals(file.getPath(), data.source());
    }

    /**
     * Test the arguments refused.
     */
    @Test
    void testNullRefused()
    {
        final JsonValue root = new JsonReader().read("{}", "hero.json");
        final Resources resources = new Resources();
        final ResourceKey key = new ResourceKey("hero.json");

        assertThrows(IllegalArgumentException.class, () -> new DataFile(null, root, resources, key));
        assertThrows(IllegalArgumentException.class, () -> new DataFile("a", null, resources, key));
        assertThrows(IllegalArgumentException.class, () -> new DataFile("a", root, null, key));
        assertThrows(IllegalArgumentException.class, () -> new DataFile("a", root, resources, null));
    }
}
