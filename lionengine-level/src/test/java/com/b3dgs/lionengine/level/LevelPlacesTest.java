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
package com.b3dgs.lionengine.level;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the entries, the checkpoints and the exits of a level file: each list read, written and read again, each
 * refusal at its place, and the links of the exits checked when a level is loaded: a target missing, a target without
 * the entry, two levels linking to each other, a level linking to itself (REQ-EDIT-014, ADR-0428).
 */
final class LevelPlacesTest
{
    /** Source name of the documents. */
    private static final String SOURCE = "levels/meadow.json";
    /** Key of the level. */
    private static final ResourceKey MEADOW = new ResourceKey(SOURCE);
    /** Key of the other level. */
    private static final ResourceKey CAVE = new ResourceKey("levels/cave.json");
    /** A level with every list in two object layers, as the writer writes it. */
    private static final String FULL = """
        {
          "format": "lionengine.level",
          "version": 1,
          "width": 8,
          "height": 3,
          "layers": [
            {
              "name": "places",
              "objects": [],
              "entries": [
                {
                  "name": "start",
                  "point": [
                    1.5,
                    1.0
                  ]
                },
                {
                  "name": "back",
                  "point": [
                    7.0,
                    1.0
                  ]
                }
              ],
              "checkpoints": [
                {
                  "name": "middle",
                  "area": [
                    4.0,
                    1.0,
                    0.5,
                    2.0
                  ],
                  "restart": [
                    4.0,
                    1.0
                  ],
                  "order": 2
                }
              ],
              "exits": [
                {
                  "name": "door",
                  "area": [
                    7.5,
                    1.0,
                    0.5,
                    2.0
                  ],
                  "level": "levels/cave.json",
                  "entry": "start",
                  "transition": "CUT"
                },
                {
                  "name": "loop",
                  "area": [
                    0.0,
                    0.0,
                    0.5,
                    3.0
                  ],
                  "level": "levels/meadow.json",
                  "entry": "back"
                }
              ]
            },
            {
              "name": "more",
              "objects": [],
              "checkpoints": [
                {
                  "name": "first",
                  "area": [
                    2.0,
                    1.0,
                    0.5,
                    2.0
                  ],
                  "restart": [
                    2.0,
                    1.0
                  ],
                  "order": 0
                }
              ],
              "exits": [
                {
                  "name": "pipe",
                  "area": [
                    5.0,
                    0.0,
                    1.0,
                    0.5
                  ],
                  "level": "levels/cave.json",
                  "entry": "start",
                  "transition": "SEAMLESS"
                }
              ]
            }
          ]
        }
        """;
    /** The other level: an entry and an exit back to the first. */
    private static final String OTHER = """
        {
          "format": "lionengine.level",
          "version": 1,
          "width": 4,
          "height": 2,
          "layers": [
            {
              "name": "places",
              "objects": [],
              "entries": [
                {"name": "start", "point": [0.5, 0.5]}
              ],
              "exits": [
                {"name": "out", "area": [3.5, 0.0, 0.5, 2.0], "level": "levels/meadow.json", "entry": "back"}
              ]
            }
          ]
        }
        """;
    /** A level of one exit, on line {@value #EXIT_LINE}. */
    private static final String ONE_EXIT = """
        {
          "format": "lionengine.level",
          "version": 1,
          "width": 4,
          "height": 2,
          "layers": [
            {
              "name": "places",
              "objects": [],
              "exits": [
                {"name": "door", "area": [3.0, 0.0, 1.0, 2.0], "level": "levels/cave.json", "entry": "%s"}
              ]
            }
          ]
        }
        """;
    /** The line of the exit of {@link #ONE_EXIT}. */
    private static final int EXIT_LINE = 11;
    /** The name of the first entry. */
    private static final String START = "start";

    /**
     * Reads a level document.
     *
     * @param text The text.
     * @return The root.
     */
    private static JsonValue json(String text)
    {
        return new JsonReader().read(text, SOURCE);
    }

    /**
     * Returns a level of one object layer with the given members.
     *
     * @param members The members of the layer after its objects, each starting with a comma.
     * @return The level.
     */
    private static String layer(String members)
    {
        return "{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 4, \"height\": 2, \"layers\": "
               + "[{\"name\": \"a\", \"objects\": []"
               + members
               + "}]}";
    }

    /**
     * Returns resources holding the levels.
     *
     * @param meadow The text of the first level.
     * @param cave The text of the other level, {@code null} for none.
     * @return The resources.
     */
    private static Resources resources(String meadow, String cave)
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(MEADOW, meadow.getBytes(StandardCharsets.UTF_8));
        if (cave != null)
        {
            provider.put(CAVE, cave.getBytes(StandardCharsets.UTF_8));
        }
        return new Resources(provider);
    }

    /**
     * Each list is read in the order of the file, written as the file, and read again equal.
     */
    @Test
    void testReadWrite()
    {
        final Level level = LevelReader.read(json(FULL), null, null);

        final ObjectLayer places = (ObjectLayer) level.layers().get(0);
        assertEquals(List.of(new LevelEntry(START, 1.5, 1.0), new LevelEntry("back", 7.0, 1.0)), places.entries());
        assertEquals(List.of(new LevelCheckpoint("middle", new LevelArea(4.0, 1.0, 0.5, 2.0), 4.0, 1.0, 2)),
                     places.checkpoints());
        assertEquals(new LevelExit("door", new LevelArea(7.5, 1.0, 0.5, 2.0), CAVE, START, Transition.CUT),
                     places.exits().get(0));
        assertEquals(Transition.FADE, places.exits().get(1).transition());
        final ObjectLayer more = (ObjectLayer) level.layers().get(1);
        assertEquals(List.of(), more.entries());
        assertEquals(0, more.checkpoints().get(0).order());
        assertEquals(Transition.SEAMLESS, more.exits().get(0).transition());

        final byte[] written = new LevelWriter().write(level);
        assertEquals(FULL, new String(written, StandardCharsets.UTF_8));
        assertEquals(level, LevelReader.read(new JsonReader().read(written, SOURCE), null, null));
        assertArrayEquals(written, new LevelWriter().write(LevelReader.read(json(FULL), null, null)));
    }

    /**
     * The mistakes of the lists and of their rules.
     *
     * @return The levels, the JSON path of the faulty value, the member named and the start of the message.
     */
    static Stream<Arguments> invalid()
    {
        final String entry = "{\"name\": \"s\", \"point\": [0, 0]}";
        final String checkpoint = "{\"name\": \"c\", \"area\": [0, 0, 1, 1], \"restart\": [0, 0], \"order\": 1}";
        return Stream.of(Arguments.of(layer(", \"entries\": [" + entry + ", " + entry + "]"),
                                      "$.layers[0].entries[1].name",
                                      "layers.entries.name",
                                      LevelPlaces.ERROR_ENTRY + "s"),
                         Arguments.of(layer(", \"entries\": [{\"name\": \"" + "e".repeat(65) + "\", \"point\": [0, 0]}]"),
                                      "$.layers[0].entries[0].name",
                                      "layers.entries.name",
                                      ""),
                         Arguments.of(layer(", \"entries\": [{\"name\": \"s\", \"point\": [0]}]"),
                                      "$.layers[0].entries[0].point",
                                      "layers.entries.point",
                                      ""),
                         Arguments.of(layer(", \"checkpoints\": [" + checkpoint + ", " + checkpoint + "]"),
                                      "$.layers[0].checkpoints[1].order",
                                      "layers.checkpoints.order",
                                      LevelPlaces.ERROR_ORDER + "1"),
                         Arguments.of(layer(", \"checkpoints\": [{\"name\": \"c\", \"area\": [0, 0, 0, 1], "
                                            + "\"restart\": [0, 0], \"order\": 1}]"),
                                      "$.layers[0].checkpoints[0].area",
                                      "layers.checkpoints.area",
                                      LevelPlaces.ERROR_AREA),
                         Arguments.of(layer(", \"checkpoints\": [{\"name\": \"c\", \"area\": [0, 0, 1, 1], "
                                            + "\"restart\": [0, 0], \"order\": -1}]"),
                                      "$.layers[0].checkpoints[0].order",
                                      "layers.checkpoints.order",
                                      ""),
                         Arguments.of(layer(", \"exits\": [{\"name\": \"x\", \"area\": [0, 0, 1, -1], "
                                            + "\"level\": \"l.json\", \"entry\": \"s\"}]"),
                                      "$.layers[0].exits[0].area",
                                      "layers.exits.area",
                                      LevelPlaces.ERROR_AREA),
                         Arguments.of(layer(", \"exits\": [{\"name\": \"x\", \"area\": [0, 0, 1, 1], "
                                            + "\"level\": \"l.json\", \"entry\": \"s\", \"transition\": \"WIPE\"}]"),
                                      "$.layers[0].exits[0].transition",
                                      "layers.exits.transition",
                                      ""),
                         Arguments.of(layer(", \"exits\": [{\"name\": \"x\", \"area\": [0, 0, 1, 1], "
                                            + "\"level\": \"a//l.json\", \"entry\": \"s\"}]"),
                                      "$.layers[0].exits[0].level",
                                      "layers.exits.level",
                                      ""),
                         Arguments.of(layer(", \"exits\": [{\"name\": \"x\", \"area\": [0, 0, 1, 1], "
                                            + "\"level\": \"l.json\"}]"),
                                      "$.layers[0].exits[0]",
                                      "layers.exits.entry",
                                      "Missing value"));
    }

    /**
     * Each mistake is refused with its file, path, member and message.
     *
     * @param text The level.
     * @param path The JSON path of the faulty value.
     * @param member The member named.
     * @param message The start of the message.
     */
    @ParameterizedTest
    @MethodSource("invalid")
    void testInvalid(String text, String path, String member, String message)
    {
        final JsonValue root = json(text);

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, null));
        assertEquals(SOURCE, error.getSource(), error.getMessage());
        assertEquals(path, error.getPath(), error.getMessage());
        assertEquals(member, error.getParameter(), error.getMessage());
        assertTrue(error.getMessage().startsWith(message), error.getMessage());
    }

    /**
     * An entry name and a checkpoint order are unique in the whole level, across its layers.
     */
    @Test
    void testUniqueInLevel()
    {
        final String twice = FULL.replace("\"name\": \"first\"", "\"name\": \"again\"")
                                 .replace("\"order\": 0", "\"order\": 2");
        final JsonValue root = json(twice);

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, null));

        assertEquals("$.layers[1].checkpoints[0].order", error.getPath(), error.getMessage());
    }

    /**
     * Two levels linking to each other load, each with its links checked; the read of the document alone checks no
     * link.
     */
    @Test
    void testLinked()
    {
        final Resources resources = resources(FULL, OTHER);

        final Level meadow = new LevelLoader(resources).load(MEADOW);
        final Level cave = new LevelLoader(resources).load(CAVE);

        assertEquals(LevelReader.read(json(FULL), null, null), meadow);
        assertEquals(1, ((ObjectLayer) cave.layers().get(0)).exits().size());
        final Level alone = LevelReader.read(json(ONE_EXIT.formatted("nowhere")), null, null);
        assertEquals("nowhere", ((ObjectLayer) alone.layers().get(0)).exits().get(0).entry());
    }

    /**
     * An exit whose target level is missing is refused at its {@code level}, on its line, the error of the resource as
     * its cause.
     */
    @Test
    void testTargetMissing()
    {
        final Resources resources = resources(ONE_EXIT.formatted(START), null);

        final LevelLoader errorLoader = new LevelLoader(resources);
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> errorLoader.load(MEADOW));

        assertEquals(SOURCE, error.getSource(), error.getMessage());
        assertEquals(EXIT_LINE, error.getLine(), error.getMessage());
        assertEquals("$.layers[0].exits[0].level", error.getPath(), error.getMessage());
        assertEquals("layers.exits.level", error.getParameter(), error.getMessage());
        assertTrue(error.getMessage().startsWith(LevelLinks.ERROR_TARGET + CAVE.path()), error.getMessage());
        assertInstanceOf(ResourceException.class, error.getCause(), error.getMessage());
    }

    /**
     * An exit whose target level has no entry of its name is refused at its {@code entry}, on its line; a target that
     * is not a level is refused at its {@code level}.
     */
    @Test
    void testEntryMissing()
    {
        final Resources resources = resources(ONE_EXIT.formatted("top"), OTHER);

        final LevelLoader errorLoader = new LevelLoader(resources);
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> errorLoader.load(MEADOW));

        assertEquals(EXIT_LINE, error.getLine(), error.getMessage());
        assertEquals("$.layers[0].exits[0].entry", error.getPath(), error.getMessage());
        assertTrue(error.getMessage().startsWith(LevelLinks.ERROR_ENTRY + "top"), error.getMessage());

        final Resources broken = resources(ONE_EXIT.formatted(START), "{\"format\": \"lionengine.object\"}");
        final LevelLoader wrongLoader = new LevelLoader(broken);
        final DefinitionException wrong = assertThrows(DefinitionException.class,
                                                       () -> wrongLoader.load(MEADOW));
        assertEquals("$.layers[0].exits[0].level", wrong.getPath(), wrong.getMessage());
        assertInstanceOf(DefinitionException.class, wrong.getCause(), wrong.getMessage());
    }

    /**
     * An exit to the level itself is checked against its own entries.
     */
    @Test
    void testSelfLink()
    {
        final String self = layer(", \"entries\": [{\"name\": \"s\", \"point\": [0, 0]}], \"exits\": [{\"name\": \"x\", "
                                  + "\"area\": [0, 0, 1, 1], \"level\": \"" + SOURCE + "\", \"entry\": \"%s\"}]");

        final Level level = new LevelLoader(resources(self.formatted("s"), null)).load(MEADOW);
        assertEquals(MEADOW, ((ObjectLayer) level.layers().get(0)).exits().get(0).level());

        final Resources wrong = resources(self.formatted("t"), null);
        final LevelLoader errorLoader = new LevelLoader(wrong);
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> errorLoader.load(MEADOW));
        assertEquals("$.layers[0].exits[0].entry", error.getPath(), error.getMessage());
    }

    /**
     * The records refuse their wrong values; a level refuses an entry name or a checkpoint order given twice across
     * its layers; an object layer created without them has none.
     */
    @Test
    void testModel()
    {
        final LevelArea area = new LevelArea(0.0, 0.0, 1.0, 1.0);
        assertThrows(IllegalArgumentException.class, () -> new LevelArea(0.0, 0.0, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new LevelArea(0.0, 0.0, 1.0, -1.0));
        assertThrows(IllegalArgumentException.class, () -> new LevelArea(Double.NaN, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new LevelEntry("", 0.0, 0.0));
        final String longName = "n".repeat(LevelEntry.MAX_NAME_LENGTH + 1);
        assertThrows(IllegalArgumentException.class, () -> new LevelEntry(longName, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new LevelEntry("e", Double.POSITIVE_INFINITY, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new LevelCheckpoint("c", area, 0.0, 0.0, -1));
        assertThrows(IllegalArgumentException.class, () -> new LevelCheckpoint("c", null, 0.0, 0.0, 1));
        assertThrows(IllegalArgumentException.class, () -> new LevelExit("x", area, null, START, Transition.CUT));
        assertThrows(IllegalArgumentException.class, () -> new LevelExit("x", area, CAVE, "", Transition.CUT));
        assertThrows(IllegalArgumentException.class, () -> new LevelExit("x", area, CAVE, START, null));

        final ObjectLayer plain = new ObjectLayer("plain", List.of(), List.of());
        assertEquals(List.of(), plain.entries());
        assertEquals(List.of(), plain.checkpoints());
        assertEquals(List.of(), plain.exits());
        final ObjectLayer first = new ObjectLayer("a",
                                                  List.of(),
                                                  List.of(),
                                                  List.of(new LevelEntry(START, 0.0, 0.0)),
                                                  List.of(new LevelCheckpoint("c", area, 0.0, 0.0, 1)),
                                                  List.of());
        final ObjectLayer second = new ObjectLayer("b",
                                                   List.of(),
                                                   List.of(),
                                                   List.of(new LevelEntry(START, 1.0, 0.0)),
                                                   List.of(),
                                                   List.of());
        final ObjectLayer order = new ObjectLayer("c",
                                                  List.of(),
                                                  List.of(),
                                                  List.of(),
                                                  List.of(new LevelCheckpoint("d", area, 0.0, 0.0, 1)),
                                                  List.of());
        final List<LevelLayer> names = List.of(first, second);
        assertThrows(IllegalArgumentException.class, () -> new Level(4, 2, 1.0, names, null, null));
        final List<LevelLayer> orders = List.of(first, order);
        assertThrows(IllegalArgumentException.class, () -> new Level(4, 2, 1.0, orders, null, null));
        final List<LevelLayer> valid = List.of(first, plain);
        assertEquals(2, new Level(4, 2, 1.0, valid, null, null).layers().size());
    }
}
