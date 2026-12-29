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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.graphics.effect.ParticleEffectLoader;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.scenery.ThemeDefinition;
import com.b3dgs.lionengine.scenery.ThemeLoader;

/**
 * Round trip of every data file of the module {@code lionengine-examples} of a registered format: opened as an edit
 * document with the edit format of the registry, saved, and checked (REQ-EDIT-003, REQ-EDIT-001, ADR-0330 decision 9,
 * edit-documents.md, "Saving and the round trip"), with the game data of the examples for their levels and tilesets
 * ({@link ExamplesGame}, ADR-0384). The repository files are only read.
 */
final class RoundTripTest
{
    /** The sources of the examples, from the folder of this module. */
    private static final File EXAMPLES = new File("../lionengine-examples/src");
    /** A file whose format is {@code lionengine.strings}, without schema. */
    private static final String STRINGS = "{\"format\": \"lionengine.strings\", \"version\": 1,"
                                          + " \"languages\": [\"en\"], \"strings\": {\"a\": {\"en\": \"A\"}}}";

    /** A particle effect with every member of its format. */
    private static final String EFFECT = """
        {
          "format": "lionengine.particle-effect",
          "version": 1,
          "comment": "An explosion",
          "parts": [
            {
              "particles": "sparks.json",
              "sheet": "sheets/sparks.json",
              "capacity": 32,
              "burst": 12,
              "delay": 0.25,
              "duration": 1.5,
              "endless": false,
              "offset": [0.5, -1],
              "layer": 2
            }
          ]
        }
        """;
    /** A skeleton with every member of its format. */
    private static final String SKELETON = """
        {
          "format": "lionengine.skeleton",
          "version": 1,
          "comment": "A robot",
          "sheet": "sheets/robot.json",
          "bones": [
            {"name": "body", "x": 1, "y": -40.5, "rotation": 5},
            {"name": "arm", "parent": "body", "x": 8}
          ],
          "slots": [
            {"name": "body", "bone": "body", "attachments": {"plain": {"frame": 2}}},
            {
              "name": "tool",
              "bone": "arm",
              "empty": true,
              "attachments": {"saw": {"sheet": "sheets/tools.json", "frame": 0, "pivotX": 3, "pivotY": -1.5}}
            }
          ],
          "animations": {
            "work": {
              "duration": 1.5,
              "loop": "ping-pong",
              "bones": {
                "arm": [
                  {
                    "time": 0, "rotation": 10, "x": 2, "y": 3, "scaleX": 2, "scaleY": 0.5, "easing": "QUAD_IN",
                    "turn": "AS_WRITTEN"
                  },
                  {"time": 1.5, "rotation": 730}
                ]
              }
            }
          }
        }
        """;

    /**
     * Test every data file of the examples of a registered format: the three conditions of the round trip hold, and
     * the number of files by format is the expected one.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testExamplesRoundTrip() throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new ExamplesGame().register(registry);
        final List<File> files = new ArrayList<>();
        DataFiles.collect(EXAMPLES, files);
        final Map<String, Integer> counts = new TreeMap<>();

        for (final File file : files)
        {
            final JsonValue root = new JsonReader().read(Files.readAllBytes(file.toPath()), file.getPath());
            final String format = DataFiles.formatOf(root);
            final EditFormat edit = format == null ? null : registry.getEditFormat(format);
            if (edit != null)
            {
                final DataFile data = DataFiles.open(file, file.getPath(), root, registry.getRoots());
                RoundTrip.check(file, edit, data.resources(), data.key());
                counts.merge(format, Integer.valueOf(1), Integer::sum);
            }
        }

        assertEquals(Map.ofEntries(Map.entry("lionengine.atlas", Integer.valueOf(1)),
                                   Map.entry("lionengine.background", Integer.valueOf(6)),
                                   Map.entry("lionengine.items", Integer.valueOf(1)),
                                   Map.entry("lionengine.level", Integer.valueOf(5)),
                                   Map.entry("lionengine.object", Integer.valueOf(5)),
                                   Map.entry("lionengine.packing", Integer.valueOf(1)),
                                   Map.entry("lionengine.pages", Integer.valueOf(1)),
                                   Map.entry("lionengine.panel", Integer.valueOf(3)),
                                   Map.entry("lionengine.particles", Integer.valueOf(1)),
                                   Map.entry("lionengine.playtest", Integer.valueOf(3)),
                                   Map.entry("lionengine.sheet", Integer.valueOf(3)),
                                   Map.entry("lionengine.strings", Integer.valueOf(1)),
                                   Map.entry("lionengine.theme", Integer.valueOf(8)),
                                   Map.entry("lionengine.tileset", Integer.valueOf(2)),
                                   Map.entry("lionengine.water", Integer.valueOf(2))),
                     counts);
    }

    /**
     * Test the file the theme generator makes round trips through the editor as a hand-written theme does, and the
     * loader reads it, in 8 and in 4 bits (REQ-RASTER-007, ADR-0330 decision 9, ADR-0441).
     *
     * @param temp The folder of the files.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testGeneratedThemeRoundTrip(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Resources resources = new Resources(new FileProvider(new File(EXAMPLES, "main/resources/"
                                                                                       + "com/b3dgs/lionengine/examples")));
        final ResourceKey palette = new ResourceKey("raster/tiles-palette.png");
        final RasterPalette sources = new RasterPaletteLoader(resources).load(palette);
        final ResourceKey key = new ResourceKey("raster/theme/generated.json");

        for (final int depth : new int[]
        {
            8, 4
        })
        {
            final byte[] generated = new ThemeGenerator(0x1C3C8D, 0xC9E1F1, 0xFEEFBF, 0x0F1041, 0.6, depth)
                    .generate(palette, sources, 120, 320);
            final File file = Files.write(temp.resolve("generated" + depth + ".json"), generated).toFile();

            RoundTrip.check(file, registry.getEditFormat(ThemeLoader.FORMAT), resources, key);

            final StreamProvider served = new StreamProvider();
            served.register(key, () -> new ByteArrayInputStream(generated));
            final File examples = new File(EXAMPLES, "main/resources/com/b3dgs/lionengine/examples");
            final Resources generatedFirst = new Resources(served, new FileProvider(examples));
            final ThemeDefinition definition = new ThemeLoader(generatedFirst).load(key);
            assertEquals(depth, definition.getColorDepth());
            assertEquals(palette, definition.getPaletteKey());
        }
    }

    /**
     * Test a particle effect with every member round trips, and that a particle file it names and that is missing is an
     * error at its member (REQ-PART-015, ADR-0330 decision 9).
     *
     * @param temp The folder of the files.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testParticleEffectRoundTrip(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final EditFormat format = registry.getEditFormat(ParticleEffectLoader.FORMAT);
        final Resources resources = new Resources(new FileProvider(temp.toFile()));
        final ResourceKey key = new ResourceKey("explosion.json");
        final File file = Files.writeString(temp.resolve(key.path()), EFFECT, StandardCharsets.UTF_8).toFile();

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> RoundTrip.check(file, format, resources, key));
        assertEquals("$.parts[0].particles", error.getPath());

        Files.writeString(temp.resolve("sparks.json"),
                          "{\"format\": \"lionengine.particles\", \"version\": 1}",
                          StandardCharsets.UTF_8);
        assertDoesNotThrow(() -> RoundTrip.check(file, format, resources, key));
    }

    /**
     * Test a skeleton file with every member round trips: no data file of the examples is one, their skeleton being
     * written in memory (REQ-SKEL-007, ADR-0330 decision 9, ADR-0501).
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written.
     */
    @Test
    void testSkeletonRoundTrip(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final EditFormat format = registry.getEditFormat(SkeletonLoader.FORMAT);
        final Resources resources = new Resources(new FileProvider(temp.toFile()));
        final ResourceKey key = new ResourceKey("robot.json");
        final File file = Files.writeString(temp.resolve(key.path()), SKELETON, StandardCharsets.UTF_8).toFile();
        final byte[] lost = SKELETON.replace("\"parent\": \"body\"", "\"parent\": \"legs\"")
                                    .getBytes(StandardCharsets.UTF_8);

        assertDoesNotThrow(() -> RoundTrip.check(file, format, resources, key));

        Files.write(file.toPath(), lost);
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> RoundTrip.check(file, format, resources, key));
        assertEquals("$.bones[1].parent", error.getPath());
    }

    /**
     * Test that a check which refuses the saved bytes makes the round trip fail: the check accepts the file as given
     * and refuses the next one.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written.
     */
    @Test
    void testRefusedSavedBytes(@TempDir Path temp) throws IOException
    {
        final File file = Files.writeString(temp.resolve("a.json"), STRINGS, StandardCharsets.UTF_8).toFile();
        final AtomicInteger calls = new AtomicInteger();
        final EditFormat once = new EditFormat("lionengine.strings", null, (root, resources, key) ->
        {
            if (calls.getAndIncrement() > 0)
            {
                throw new DefinitionException("refused", "test", "check");
            }
        });
        final Resources resources = new Resources(new FileProvider(temp.toFile()));

        final ResourceKey key = new ResourceKey("a.json");

        assertThrows(DefinitionException.class, () -> RoundTrip.check(file, once, resources, key));
        assertEquals(2, calls.get());
    }

    /**
     * Reads a JSON text.
     *
     * @param text The text.
     * @return Its root.
     */
    private static JsonValue read(String text)
    {
        return new JsonReader().read(text.getBytes(StandardCharsets.UTF_8), "text");
    }

    /**
     * Test the comparison of two trees: member order, kind, value, and the bits of a real.
     */
    @Test
    void testDifference()
    {
        final JsonValue root = read("{\"a\": 1, \"b\": [0.0, \"x\"]}");

        assertNull(RoundTrip.difference(root, read("{\"a\": 1, \"b\": [0.0, \"x\"]}")));
        assertNotNull(RoundTrip.difference(root, read("{\"b\": [0.0, \"x\"], \"a\": 1}")));
        assertNotNull(RoundTrip.difference(root, read("{\"a\": 1.0, \"b\": [0.0, \"x\"]}")));
        assertNotNull(RoundTrip.difference(root, read("{\"a\": 1, \"b\": [-0.0, \"x\"]}")));
        assertNotNull(RoundTrip.difference(root, read("{\"a\": 1, \"b\": [0.0]}")));
        assertTrue(RoundTrip.difference(root, read("{\"a\": 1, \"b\": [0.0, \"y\"]}")).contains("value differs"));
    }
}
