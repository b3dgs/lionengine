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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test the tile count of an auto-tiling rules file read from the tilesets of the project that name it (ADR-0469).
 */
final class RulesTilesetsTest
{
    /** The key of the rules file. */
    private static final String RULES = "tiles/ground.autotile";
    /** The name of the tileset file. */
    private static final String TILESET = "tiles/ground.json";
    /** The name of the Tiled tileset. */
    private static final String TILED = "maps/ground.tsj";
    /** The state of a project without edit. */
    private static final Function<ResourceKey, byte[]> NOT_EDITED = key -> null;

    /**
     * Creates a change of the tile of the rule.
     *
     * @param tile The tile.
     * @return The change.
     */
    private static OperationGroup tile(long tile)
    {
        return new OperationGroup(List.of(Operation.replace("/rules/0/tile", tile)));
    }

    /** The search. */
    private final RulesTilesets tilesets = new RulesTilesets();

    /**
     * Writes a tileset file of the engine that names the rules.
     *
     * @param folder The folder of the project.
     * @param name The name of the file.
     * @param columns Its columns.
     * @param rows Its rows.
     * @throws IOException If the file cannot be written.
     */
    private static void tileset(Path folder, String name, int columns, int rows) throws IOException
    {
        Projects.write(folder,
                       name,
                       "{\"format\": \"lionengine.tileset\", \"version\": 1, \"image\": \"ground.png\", \"columns\": "
                             + columns + ", \"rows\": " + rows + ", \"autoTileRules\": \"" + RULES + "\"}");
    }

    /**
     * Writes a Tiled tileset that names the rules.
     *
     * @param folder The folder of the project.
     * @param count Its tile count.
     * @throws IOException If the file cannot be written.
     */
    private static void tiled(Path folder, int count) throws IOException
    {
        Projects.write(folder,
                       TILED,
                       "{\"tilecount\": " + count + ", \"properties\": [{\"name\": \"other\", \"value\": 1}, "
                              + "{\"name\": \"autotile\", \"type\": \"file\", \"value\": \"../" + RULES + "\"}]}");
    }

    /**
     * Test the order of the sources: the tileset files of the engine, the smallest first, then the Tiled tilesets.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testSources(@TempDir Path folder) throws IOException
    {
        final File project = folder.toFile();
        assertEquals(0, tilesets.findTileCount(project, RULES, NOT_EDITED));
        tiled(folder, 7);
        assertEquals(7, tilesets.findTileCount(project, RULES, NOT_EDITED));
        tileset(folder, TILESET, 4, 3);
        assertEquals(12, tilesets.findTileCount(project, RULES, NOT_EDITED));
        tileset(folder, "tiles/small.json", 5, 2);
        assertEquals(10, tilesets.findTileCount(project, RULES, NOT_EDITED));
        assertEquals(0, tilesets.findTileCount(project, "tiles/other.autotile", NOT_EDITED));

        tileset(folder, "tiles/small.json", 50, 2);
        assertEquals(12, tilesets.findTileCount(project, RULES, NOT_EDITED));
    }

    /**
     * Test the tilesets that name nothing: not JSON, without rules, of a wrong type, of an impossible size, of more
     * tiles than a tileset file may ask for.
     *
     * @param text The content of the tileset.
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "{", "{}", "[]", "{\"format\": \"lionengine.tileset\", \"columns\": 2, \"rows\": 2}",
        "{\"format\": \"lionengine.tileset\", \"columns\": \"2\", \"rows\": 2, \"autoTileRules\": \"" + RULES + "\"}",
        "{\"format\": \"lionengine.tileset\", \"rows\": 2, \"autoTileRules\": \"" + RULES + "\"}",
        "{\"format\": \"lionengine.tileset\", \"columns\": 2000000000, \"rows\": 2000000000, \"autoTileRules\": \""
                                                                                                                 + RULES
                                                                                                                 + "\"}",
        "{\"format\": \"lionengine.tileset\", \"columns\": 2048, \"rows\": 1024, \"autoTileRules\": \"" + RULES
                                                                                                         + "\"}"
    })
    void testNothingNamed(String text, @TempDir Path folder) throws IOException
    {
        Projects.write(folder, TILESET, text);
        Projects.write(folder, TILED, text);

        assertEquals(0, tilesets.findTileCount(folder.toFile(), RULES, NOT_EDITED));
    }

    /**
     * Test the files that cannot be read, each with its place and its reason; a file that is no tileset is not told.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testUnread(@TempDir Path folder) throws IOException
    {
        final File project = folder.toFile();
        Projects.write(folder, "data.json", "[]");
        assertEquals("", tilesets.describeUnread(project, NOT_EDITED));

        Projects.write(folder, TILED, "{\"properties\": 1}");
        Projects.write(folder,
                       TILESET,
                       "{\"format\": \"lionengine.tileset\",\n\"columns\": \"2\", \"rows\": 2, "
                                + "\"autoTileRules\": \"" + RULES + "\"}");
        final String unread = tilesets.describeUnread(project, NOT_EDITED);

        final int second = unread.indexOf("; " + TILED + ":1:16: ");
        assertTrue(unread.startsWith(TILESET + ":2:12: "), unread);
        assertTrue(second > 0, unread);
        assertFalse(unread.contains(project.getPath()), unread);
        assertEquals(0, tilesets.findTileCount(project, RULES, NOT_EDITED));

        final File rules = Projects.write(folder,
                                          RULES,
                                          "{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": []}");
        assertEquals(RulesReader.ERROR_NO_TILE_COUNT + RULES + RulesReader.ERROR_UNREAD + unread,
                     Projects.engine(project).getFile(rules).problem().message());
    }

    /**
     * Test the rules of a project checked for the tileset that names them, without a count given by the game: when the
     * project opens and at each change of the document.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testWorkspace(@TempDir Path folder) throws IOException
    {
        tileset(folder, TILESET, 2, 2);
        final File rules = Projects.write(folder,
                                          RULES,
                                          "{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": "
                                                 + "[{\"neighbors\": 0, \"care\": 0, \"tile\": 3}]}");

        final Workspace workspace = Projects.engine(folder.toFile());

        assertFalse(workspace.getFile(rules).hasProblem(), () -> workspace.getProblems().toString());
        workspace.open(rules);
        workspace.apply(rules, tile(2L));
        final OperationGroup outside = tile(4L);
        assertThrows(DefinitionException.class, () -> workspace.apply(rules, outside));
    }

    /**
     * Test the rules checked for the tileset as edited: a tile that only the edited tileset has is accepted at a change
     * and at a save, refused once the edit is undone, which the rules that need it refuse first (ADR-0491).
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testEditedTileset(@TempDir Path folder) throws IOException
    {
        AgentProject.copy(folder);
        final File tiles = AgentProject.writeTileset(folder, 3L);
        final File rules = Projects.write(folder,
                                          RULES,
                                          "{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": "
                                                 + "[{\"neighbors\": 0, \"care\": 0, \"tile\": 3}]}");
        Files.writeString(tiles.toPath(),
                          Files.readString(tiles.toPath())
                               .replace("\"tiles\"", "\"autoTileRules\": \"" + RULES + "\", \"tiles\""));
        final Workspace workspace = Projects.engine(folder.toFile());
        workspace.open(rules);
        workspace.open(tiles);
        final OperationGroup last = tile(31L);
        assertThrows(DefinitionException.class, () -> workspace.apply(rules, last));

        workspace.apply(tiles, new OperationGroup(List.of(Operation.replace("/rows", 4L))));
        workspace.apply(rules, last);
        workspace.save(rules);

        assertFalse(workspace.isChanged(rules));
        assertEquals(List.of(tiles.getAbsoluteFile()), workspace.findUnsavedCauses(rules));
        assertFalse(workspace.checkEdited(rules).hasProblem());
        assertThrows(DefinitionException.class, () -> workspace.undo(tiles), "the rules as edited name the tile 31");
        workspace.undo(rules);
        workspace.undo(tiles);
        assertThrows(DefinitionException.class, () -> workspace.redo(rules));
    }
}
