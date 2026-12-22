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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test the stage map of a project (REQ-EDIT-015, ADR-0438): a start level, a branch, a return, a level no exit leads
 * to and a refused link; its nodes, edges, problems and layout, the same twice; the first level as the start without
 * start levels; a level read from its open document.
 */
final class StageMapTest
{
    /** The start level. */
    private static final String START = "start.json";
    /** The branch, which returns to the start. */
    private static final String BRANCH = "branch.json";
    /** The level whose exit leads to a missing level. */
    private static final String BROKEN = "broken.json";
    /** The level no exit leads to. */
    private static final String LONELY = "lonely.json";
    /** A level of the project with an entry and the exits given. */
    private static final String LEVEL = """
        {"format": "lionengine.level", "version": 1, "width": 4, "height": 2,
         "layers": [{"name": "places", "objects": [], "entries": [{"name": "in", "point": [0.5, 0.5]}],
                     "exits": [EXITS]}]}
        """;

    /**
     * Returns an exit.
     *
     * @param name The name of the exit.
     * @param target The target level.
     * @param transition The transition.
     * @return The JSON of the exit.
     */
    private static String exit(String name, String target, String transition)
    {
        return "{\"name\": \"" + name + "\", \"area\": [3.0, 0.0, 1.0, 1.0], \"level\": \"" + target
               + "\", \"entry\": \"in\", \"transition\": \"" + transition + "\"}";
    }

    /**
     * Writes the project.
     *
     * @param folder The folder.
     * @throws IOException If a file cannot be written.
     */
    private static void write(Path folder) throws IOException
    {
        write(folder, START, exit("east", BRANCH, "CUT") + ", " + exit("west", BROKEN, "FADE"));
        write(folder, BRANCH, exit("back", START, "SEAMLESS"));
        write(folder, BROKEN, exit("out", "missing.json", "FADE"));
        write(folder, LONELY, "");
    }

    /**
     * Writes a level.
     *
     * @param folder The folder.
     * @param name The name of the file.
     * @param exits The JSON of its exits.
     * @throws IOException If the file cannot be written.
     */
    private static void write(Path folder, String name, String exits) throws IOException
    {
        Files.writeString(folder.resolve(name), LEVEL.replace("EXITS", exits), StandardCharsets.UTF_8);
    }

    /**
     * Returns the node of a level.
     *
     * @param folder The folder of the project.
     * @param key The key of the level.
     * @param refusal The refusal.
     * @param column The column.
     * @param row The row.
     * @return The node.
     */
    private static StageMap.Node node(Path folder, String key, String refusal, int column, int row)
    {
        return new StageMap.Node(key,
                                 folder.resolve(key).toAbsolutePath().normalize().toFile(),
                                 refusal,
                                 column,
                                 row);
    }

    /**
     * Returns a registry with the engine formats.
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
     * Test the stage map of the project: the nodes in key order at their column and row, the broken level refused with
     * the message of the workspace, an edge per exit with its name and transition, the problems by level, the same map
     * twice.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testStageMap(@TempDir Path folder) throws IOException
    {
        write(folder);
        final EditorRegistry registry = registry();
        registry.getLevels().setStartLevels(List.of(new ResourceKey(START), new ResourceKey("other.json")));
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));

        final StageMap map = StageMap.of(workspace);

        assertEquals(List.of(node(folder, BRANCH, null, 1, 0),
                             node(folder, BROKEN, map.getNode(BROKEN).refusal(), 1, 1),
                             node(folder, LONELY, null, 2, 0),
                             node(folder, START, null, 0, 0)),
                     map.getNodes());
        assertTrue(map.getNode(BROKEN).isRefused());
        assertTrue(map.getNode(BROKEN).refusal().contains(ExitLinks.ERROR_TARGET + "missing.json"),
                   map.getNode(BROKEN).refusal());
        assertFalse(map.getNode(START).isRefused());
        assertNull(map.getNode("none.json"));
        assertEquals(3, map.getColumns());
        assertEquals(List.of(new StageMap.Edge(BRANCH, 0, 0, "back", START, "in", Transition.SEAMLESS),
                             new StageMap.Edge(BROKEN, 0, 0, "out", "missing.json", "in", Transition.FADE),
                             new StageMap.Edge(START, 0, 0, "east", BRANCH, "in", Transition.CUT),
                             new StageMap.Edge(START, 0, 1, "west", BROKEN, "in", Transition.FADE)),
                     map.getEdges());
        assertEquals(List.of(new StageMap.Issue(BROKEN, StageMap.TARGET_REFUSED + "out to missing.json"),
                             new StageMap.Issue(LONELY, StageMap.NOT_REACHED),
                             new StageMap.Issue(LONELY, StageMap.NO_EXIT),
                             new StageMap.Issue(START, StageMap.TARGET_REFUSED + "west to " + BROKEN)),
                     map.getProblems());

        final StageMap again = StageMap.of(workspace);
        assertEquals(map.getNodes(), again.getNodes());
        assertEquals(map.getEdges(), again.getEdges());
        assertEquals(map.getProblems(), again.getProblems());
    }

    /**
     * Test the stage map without start level: the first level in key order in the first column, the others no exit
     * from it reaches in the last one;
     * a level read from its open document; a file the reader refuses; refused arguments.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testWithoutStart(@TempDir Path folder) throws IOException
    {
        write(folder);
        Files.writeString(folder.resolve("bad.json"),
                          "{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 0}",
                          StandardCharsets.UTF_8);
        final Workspace workspace = new Workspace(registry(), List.of(folder.toFile()));
        workspace.open(folder.resolve(START).toFile());

        final StageMap map = StageMap.of(workspace);

        assertEquals(node(folder, "bad.json", map.getNode("bad.json").refusal(), 0, 0), map.getNodes().get(0));
        assertTrue(map.getNode("bad.json").isRefused());
        assertEquals(2, map.getColumns());
        assertEquals(1, map.getNode(START).column());
        assertTrue(map.getProblems().contains(new StageMap.Issue("bad.json", StageMap.NOT_REACHED)));
        assertFalse(map.getProblems().contains(new StageMap.Issue(START, StageMap.NOT_REACHED)));
        assertFalse(map.getProblems().contains(new StageMap.Issue("bad.json", StageMap.NO_EXIT)));
        assertEquals(4, map.getEdges().size());
        assertThrows(IllegalArgumentException.class, () -> StageMap.of(null));
    }

    /**
     * Test the stage map of a project without level.
     *
     * @param folder The folder of the project.
     */
    @Test
    void testEmpty(@TempDir Path folder)
    {
        final StageMap map = StageMap.of(new Workspace(registry(), List.of(folder.toFile())));

        assertEquals(List.of(), map.getNodes());
        assertEquals(0, map.getColumns());
    }
}
