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
package com.b3dgs.lionengine.examples.editor.level;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.LevelBrush;
import com.b3dgs.lionengine.editor.PictureImporter;
import com.b3dgs.lionengine.editor.PictureReport;
import com.b3dgs.lionengine.editor.StageMap;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The tools of the level tab of the editor applied without a window (REQ-EDIT-015, REQ-EDIT-016, ADR-0436, ADR-0437,
 * ADR-0438, ADR-0447): each one a group of operations of the level document applied through the workspace and
 * undone, the stage map of the project, and a level imported from a picture.
 *
 * <p>
 * The project folder holds the meadow {@value #LEVEL} of {@link LevelPreviewExample} and the files it names. The
 * registry has the engine formats, the game data of the meadow, the mark names of the game and its start level. On the
 * level document opened in the workspace:
 * </p>
 * <ul>
 * <li>the brush ({@link LevelBrush}) learns the pairs of tiles of the meadow, then fills two empty cells of its ground
 * painted with the class of its tile {@code 0} ({@link LevelEdits#setCells(int, List)});</li>
 * <li>a block of two cells and one mark is put ({@link LevelEdits#setCells(int, List, List)});</li>
 * <li>two marks are painted ({@link LevelEdits#setMarks(int, List)});</li>
 * <li>an entry, a checkpoint and an exit back to the entry are placed ({@link LevelEdits#addEntry(int, LevelEntry)},
 * {@link LevelEdits#addCheckpoint(int, LevelCheckpoint)}, {@link LevelEdits#addExit(int, LevelExit)}); the stage map
 * ({@link StageMap}) then has one level, one arrow and no problem;</li>
 * <li>every group is undone: the document is the file again, and the stage map lists the level without exit.</li>
 * </ul>
 *
 * <p>
 * Then the ground of the meadow is drawn into a picture {@value #PICTURE}, cell by cell from the image of its tileset
 * over the background color {@value #BACKGROUND_TEXT}, and {@link PictureImporter} imports it into the project folder:
 * the level {@value #IMPORTED}, each cell found again with its tile and orientation. The command
 * {@code import-picture <picture> <tileset> --background #rrggbb <folder>} of the editor does the same.
 * </p>
 *
 * <p>
 * The assistant of the brush ({@link #assist(File)}, ADR-0447) offers the tiles seen next to the neighbours of the
 * bottom-left cell of the meadow, best first
 * ({@link LevelBrush#suggest(com.b3dgs.lionengine.level.Level, int, int, int)}); the tile of that cell turned upside
 * down makes pairs never seen ({@link LevelBrush#isSeen(com.b3dgs.lionengine.level.Level, int, int, int, int)}),
 * accepted ({@link LevelBrush#accept(com.b3dgs.lionengine.level.Level, int, int, int, int)}), and then seen.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelToolsExample
{
    /** Path of the level in the project folder. */
    public static final String LEVEL = LevelPreviewExample.LEVEL;
    /** Path of the tileset of the level in the project folder. */
    public static final String TILESET = MeadowPicture.TILESET;
    /** Name of the picture drawn and imported. */
    public static final String PICTURE = "drawn.png";
    /** Name of the level imported from the picture. */
    public static final String IMPORTED = "drawn.json";
    /** The mark names of the game. */
    public static final List<String> MARK_NAMES = List.of("water", "ladder");
    /** The background color of the picture, {@code 0xRRGGBB}. */
    public static final int BACKGROUND = MeadowPicture.BACKGROUND;
    /** The background color of the picture, as the command reads it. */
    public static final String BACKGROUND_TEXT = "#306090";

    /**
     * Private constructor.
     */
    private LevelToolsExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the registry of the example: the engine formats, the game data of the meadow, the mark names of the game
     * and its start level.
     *
     * @return The registry.
     */
    public static EditorRegistry registry()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        LevelPreviewData.register(registry);
        registry.getLevels().setMarkNames(MARK_NAMES);
        registry.getLevels().setStartLevels(List.of(new ResourceKey(LEVEL)));
        return registry;
    }

    /**
     * Applies each tool to the meadow of a project and undoes it, builds the stage map, then imports a picture of the
     * meadow.
     *
     * @param folder The project folder, holding {@value #LEVEL}, the files it names and their images.
     * @return What the tools did.
     * @throws IOException If a file cannot be read or written.
     * @throws com.b3dgs.lionengine.DefinitionException If a group or the import is refused.
     */
    public static Result run(File folder) throws IOException
    {
        final EditorRegistry registry = registry();
        final Workspace workspace = new Workspace(registry, List.of(folder));
        final File file = new File(folder, LEVEL).getAbsoluteFile().toPath().normalize().toFile();
        final EditDocument document = workspace.open(file);
        final byte[] original = document.toBytes();
        final TileLayer ground = LevelTools.ground(workspace, file);

        final int brushed = LevelTools.brush(workspace, file);
        LevelTools.block(workspace, file);
        LevelTools.marks(workspace, file);
        LevelPlaces.place(workspace, file, new ResourceKey(LEVEL));
        final StageMap linked = StageMap.of(workspace);
        final int groups = LevelTools.undoAll(workspace, file);
        final StageMap unlinked = StageMap.of(workspace);
        final boolean undone = Arrays.equals(original, workspace.getDocument(file).toBytes());

        final File picture = MeadowPicture.write(folder, ground, PICTURE);
        final PictureReport report = MeadowPicture.importPicture(registry, folder, picture);
        final int same = MeadowPicture.countSame(report.level(), ground);
        return new Result(brushed, groups, linked, undone, unlinked, report, same);
    }

    /**
     * Runs the assistant of the brush on the meadow of a project (ADR-0447).
     *
     * @param folder The project folder, holding {@value #LEVEL}, the files it names and their images.
     * @return The number of tiles offered at the bottom-left cell of the ground, negated when the tile turned upside
     *         down there was seen before its accept or is not seen after.
     * @throws IOException If a file cannot be read.
     */
    public static int assist(File folder) throws IOException
    {
        final Workspace workspace = new Workspace(registry(), List.of(folder));
        final File file = new File(folder, LEVEL).getAbsoluteFile().toPath().normalize().toFile();
        workspace.open(file);
        return LevelTools.assist(workspace, file);
    }

    /**
     * What the tools did.
     *
     * @param brushed The cells the brush filled.
     * @param groups The groups applied and undone.
     * @param linked The stage map with the entry, checkpoint and exit placed.
     * @param undone {@code true} if the document is the file again after the groups undone.
     * @param unlinked The stage map after the groups undone.
     * @param imported The report of the import of the picture.
     * @param same The cells of the level imported with the tile and orientation of the ground of the meadow.
     * @since 11.0.0
     */
    public record Result(int brushed,
                         int groups,
                         StageMap linked,
                         boolean undone,
                         StageMap unlinked,
                         PictureReport imported,
                         int same)
    {
        // Value type of the example.
    }
}
