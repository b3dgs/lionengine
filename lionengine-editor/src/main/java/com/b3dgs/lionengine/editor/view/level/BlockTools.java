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
package com.b3dgs.lionengine.editor.view.level;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.TileBlocks;
import com.b3dgs.lionengine.level.TileBlocksLoader;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The blocks of the level tab (REQ-EDIT-015, ADR-0437): the palette of the blocks of the project over the tileset of
 * the selected tile layer, read as the documents of the workspace hold them; a click of the block tool puts the
 * selected block with its bottom-left cell under the pointer (one group: its cells, and its marks when it has some);
 * a drag of the select tool on a tile layer selects a rectangle of cells, which the button of the palette cuts into a
 * blocks file chosen or created, its name and the names of its sides typed in one text. Thread: the thread of
 * the view.
 *
 * @since 11.0.0
 */
public final class BlockTools implements LevelGesture
{
    /** The question of the blocks file. */
    public static final String FILE = "Blocks file";
    /** The choice of a new blocks file. */
    public static final String NEW_FILE = "New blocks file";
    /** The question of the key of a new blocks file. */
    public static final String NEW_KEY = "Key of the new blocks file";
    /** The question of the name of a block and of its sides. */
    public static final String NAMES = "Block name; left; right; top; bottom";
    /** The refusal of a cut without rectangle. */
    public static final String ERROR_SELECTION = "Select cells of a tile layer with the select tool first";
    /** The suffix of the key offered for a new blocks file. */
    private static final String BLOCKS_SUFFIX = "-blocks.json";
    /** The tileset of a blocks file that cannot be read, which no layer uses. */
    private static final ResourceKey NONE = new ResourceKey("none");
    /** The start of the refusal of a cut. */
    private static final String NOT_APPLIED = "Not applied: ";
    /** The extension of a JSON file. */
    private static final String JSON = ".json";

    /** The view of the level. */
    private final LevelPreview preview;
    /** The questions. */
    private final LevelPrompt dialogs;
    /** The workspace. */
    private final Workspace workspace;
    /** The level file. */
    private final File levelFile;
    /** Applies the group of a gesture. */
    private final Predicate<LevelEdit> post;
    /** The palette. */
    private final BlockChoices palette;
    /** The rectangle selected. */
    private final CellStroke selection = new CellStroke();
    /** The keys of the blocks files created by this tab, listed before the workspace lists them. */
    private final List<String> created = new ArrayList<>();
    /** The layer of the selection. */
    private int layer;
    /** {@code true} while the rectangle is dragged. */
    private boolean selecting;

    /**
     * Creates the blocks of a level tab.
     *
     * @param preview The view of the level.
     * @param palette The palette.
     * @param dialogs The questions of a cut.
     * @param workspace The workspace.
     * @param file The level file.
     * @param post Applies the group of a gesture.
     */
    BlockTools(LevelPreview preview,
               BlockChoices palette,
               LevelPrompt dialogs,
               Workspace workspace,
               File file,
               Predicate<LevelEdit> post)
    {
        super();

        this.preview = preview;
        this.palette = palette;
        this.dialogs = dialogs;
        this.workspace = workspace;
        this.levelFile = file;
        this.post = post;
        palette.setCutEnabled(false);
    }

    /**
     * Shows the blocks over the tileset of a layer in the palette.
     *
     * @param tileLayer The index of the selected layer.
     * @return {@code true} if it is a tile layer of the level shown.
     */
    public boolean show(int tileLayer)
    {
        final TileLayer tiles = BrushTools.getTiles(preview.getLevel(), tileLayer);
        final TileMap map = preview.getMap(tileLayer);
        final List<String> keys = new ArrayList<>();
        final List<TileBlock> blocks = new ArrayList<>();
        if (tiles != null && map != null)
        {
            for (final String key : getFiles(tiles.tileset()))
            {
                final TileBlocks read = read(key, tiles.tileset());
                for (int i = 0; i < read.size(); i++)
                {
                    keys.add(key);
                    blocks.add(read.get(i));
                }
            }
        }
        palette.show(keys, blocks, map == null ? null : map.getTileset());
        return tiles != null && map != null;
    }

    /**
     * Puts the selected block with its bottom-left cell on a cell of a tile layer, one group.
     *
     * @param press The pointer.
     * @return {@code true} if the group was applied.
     */
    @Override
    public boolean press(LevelPress press)
    {
        final TileBlock block = palette.getSelected();
        final TileLayer tiles = BrushTools.getTiles(preview.getLevel(), press.layer());
        final int tx = press.cell().tx();
        final int ty = press.cell().ty();
        return block != null
               && tiles != null
               && press.cell().isIn(tiles)
               && post.test(edits -> BlockCut.put(edits, press.layer(), block, tx, ty));
    }

    /**
     * Starts the selection of a rectangle of cells of a tile layer: the press of the select tool.
     *
     * @param press The pointer.
     * @return {@code true} if a selection started; {@code false} for another layer or a cell outside the level.
     */
    boolean select(LevelPress press)
    {
        cancel();
        final TileLayer tiles = BrushTools.getTiles(preview.getLevel(), press.layer());
        final TileCell cell = press.cell();
        selecting = tiles != null && cell.isIn(tiles);
        if (selecting)
        {
            layer = press.layer();
            selection.begin(tiles.width(), tiles.height(), cell.tx(), cell.ty(), true);
        }
        return selecting;
    }

    @Override
    public void drag(LevelPress press)
    {
        if (selecting)
        {
            selection.drag(press.cell().tx(), press.cell().ty());
        }
    }

    /**
     * Ends the selection, kept for a cut.
     *
     * @param press The pointer.
     * @return Always {@code false}: a selection changes nothing in the document.
     */
    @Override
    public boolean release(LevelPress press)
    {
        selecting = false;
        palette.setCutEnabled(getSelection() != null);
        return false;
    }

    /**
     * Drops the selection.
     */
    @Override
    public void cancel()
    {
        selecting = false;
        selection.cancel();
        palette.setCutEnabled(false);
    }

    @Override
    public void update()
    {
        // The selection is kept: a cut adds a block without changing the level
    }

    /**
     * Tells whether a selection is dragged.
     *
     * @return {@code true} from a press of the select tool on a tile layer to its release.
     */
    @Override
    public boolean isActive()
    {
        return selecting;
    }

    /**
     * Returns the rectangle selected.
     *
     * @return The rectangle of cells, {@code null} for none.
     */
    public TileArea getSelection()
    {
        return selection.getRectangle();
    }

    /**
     * Cuts the rectangle selected into a blocks file chosen or created; a refusal is shown in the palette.
     *
     * @return {@code true} if the block was added.
     */
    public boolean cut()
    {
        final TileArea area = getSelection();
        final TileLayer tiles = BrushTools.getTiles(preview.getLevel(), layer);
        boolean done = false;
        if (area == null || tiles == null)
        {
            palette.setRefusal(ERROR_SELECTION);
        }
        else
        {
            final String key = chooseFile(tiles.tileset());
            final String text = key == null
                                ? null
                                : dialogs.askText(NAMES, BlockCut.offered(read(key, tiles.tileset()).size()));
            if (text != null)
            {
                done = cut(tiles, area, key, text);
            }
        }
        return done;
    }

    /**
     * Cuts a rectangle into a blocks file.
     *
     * @param tiles The tile layer.
     * @param area The rectangle.
     * @param key The key of the blocks file.
     * @param text The names of the block and of its sides.
     * @return {@code true} if the block was added.
     */
    private boolean cut(TileLayer tiles, TileArea area, String key, String text)
    {
        boolean done = false;
        try
        {
            final TileBlock block = BlockCut.block(tiles, area, text);
            final File blocksFile = new File(LevelLinks.getResourceFolder(workspace, levelFile), key);
            if (workspace.getFile(blocksFile) == null && blocksFile.isFile())
            {
                BlockCut.append(blocksFile, read(key, tiles.tileset()), block);
            }
            else if (workspace.getFile(blocksFile) == null)
            {
                BlockCut.create(blocksFile, tiles.tileset(), block);
                created.add(key);
            }
            else
            {
                BlockCut.add(workspace, blocksFile, tiles.tileset(), block);
            }
            palette.setRefusal("");
            done = true;
        }
        catch (final IOException | DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            palette.setRefusal(NOT_APPLIED + Problem.describe(exception));
        }
        show(layer);
        return done;
    }

    /**
     * Asks the blocks file of a cut: one of the files over the tileset, or a new one.
     *
     * @param tileset The tileset of the layer.
     * @return The key of the file, {@code null} if cancelled.
     */
    private String chooseFile(ResourceKey tileset)
    {
        final List<String> choices = new ArrayList<>(getFiles(tileset));
        choices.add(NEW_FILE);
        String key = dialogs.choose(FILE, choices);
        if (NEW_FILE.equals(key))
        {
            final String path = tileset.path();
            final String base = path.endsWith(JSON) ? path.substring(0, path.length() - JSON.length()) : path;
            key = dialogs.askText(NEW_KEY, base + BLOCKS_SUFFIX);
        }
        return key == null || key.isBlank() ? null : key.strip();
    }

    /**
     * Returns the blocks files over a tileset: those of the project, then those created by the tab.
     *
     * @param tileset The tileset.
     * @return Their keys.
     */
    private List<String> getFiles(ResourceKey tileset)
    {
        final List<String> keys = new ArrayList<>();
        final List<String> found = new ArrayList<>(LevelLinks.getKeys(workspace, levelFile, TileBlocksLoader.FORMAT));
        for (final String key : created)
        {
            if (!found.contains(key))
            {
                found.add(key);
            }
        }
        for (final String key : found)
        {
            if (tileset.equals(read(key, null).getTileset()))
            {
                keys.add(key);
            }
        }
        return keys;
    }

    /**
     * Reads a blocks file as the workspace holds it.
     *
     * @param key The key of the file.
     * @param tileset The tileset of the blocks when the file cannot be read, {@code null} for none.
     * @return Its blocks; none over the tileset given if it cannot be read (a problem of the workspace, shown there).
     */
    private TileBlocks read(String key, ResourceKey tileset)
    {
        final Refusals.Attempt<TileBlocks> attempt = Refusals.attempt(() -> new TileBlocksLoader(workspace
                .getEditedResources(levelFile)).load(new ResourceKey(key)));
        final TileBlocks blocks;
        if (attempt.isRefused())
        {
            blocks = new TileBlocks(tileset == null ? NONE : tileset);
        }
        else
        {
            blocks = attempt.value();
        }
        return blocks;
    }
}
