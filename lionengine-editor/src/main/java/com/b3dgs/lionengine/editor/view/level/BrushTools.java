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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.LevelBrush;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.WorkspaceChange;
import com.b3dgs.lionengine.editor.WorkspaceListener;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileAdjacency;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileFillResult;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The brush of the level tab (REQ-EDIT-015, ADR-0437): a drag paints the class of the palette on the cells it passes
 * (a rectangle with the menu shortcut key of the system); at the release the painted cells are filled by the
 * {@link LevelBrush}, one group of the cells it changed, the cells it reported kept for the overlay and listed in the
 * palette until the next gesture. The pairs are learnt from every tile layer of the levels of the project and of the
 * document, their tilesets included as edited (ADR-0491), at the first use of the brush in the tab and again after each
 * save of a file of the workspace and each change of an opened tileset. Nothing is learnt while the tilesets as edited
 * refuse the document. Thread: the thread of the view.
 *
 * @since 11.0.0
 */
public final class BrushTools implements LevelGesture, WorkspaceListener
{
    /** The start of the report of the cells a stroke could not fill, before their number and their positions. */
    public static final String REPORTED = "Cells reported: ";
    /** The separator of the cells reported. */
    private static final String SEPARATOR = " ";

    /** The view of the level. */
    private final LevelPreview preview;
    /** The workspace, which gives the levels and their saves. */
    private final Workspace workspace;
    /** The level file. */
    private final File file;
    /** Applies the group of a gesture. */
    private final Predicate<LevelEdit> post;
    /** The palette. */
    private final ClassChoices palette;
    /** The cells of the gesture. */
    private final CellStroke stroke = new CellStroke();
    /** The cells reported by the last fill. */
    private final List<TileCell> reportedCells = new ArrayList<>();
    /** The brush, created at its first use, {@code null} before. */
    private LevelBrush brush;
    /** The hash of each opened tileset the brush reads, by file. */
    private Map<File, String> tilesets = Map.of();
    /** {@code true} while the pairs learnt follow the files. */
    private boolean learnt;
    /** The hash of the document its tilesets refused at the last learning, {@code null} if they did not. */
    private String refused;
    /** The layer of the gesture. */
    private int layer;
    /** The seed of the next fill. */
    private long seed;
    /** The level files the last learning could not read. */
    private int skipped;

    /**
     * Creates the brush of a level tab, listening to the saves of the workspace until {@link #close()}.
     *
     * @param preview The view of the level.
     * @param palette The palette.
     * @param workspace The workspace.
     * @param file The level file.
     * @param post Applies the group of a gesture, {@code true} if the document took it.
     * @return The brush, listening to the workspace.
     */
    static BrushTools create(LevelPreview preview,
                             ClassChoices palette,
                             Workspace workspace,
                             File file,
                             Predicate<LevelEdit> post)
    {
        final BrushTools tools = new BrushTools(preview, palette, workspace, file, post);
        workspace.addListener(tools);
        return tools;
    }

    /**
     * Creates the brush of a level tab.
     *
     * @param preview The view of the level.
     * @param palette The palette.
     * @param workspace The workspace.
     * @param file The level file.
     * @param post Applies the group of a gesture.
     */
    private BrushTools(LevelPreview preview,
                       ClassChoices palette,
                       Workspace workspace,
                       File file,
                       Predicate<LevelEdit> post)
    {
        super();

        this.preview = preview;
        this.palette = palette;
        this.workspace = workspace;
        this.file = file;
        this.post = post;
    }

    /**
     * Shows the classes of the tileset of a layer in the palette, the pairs learnt first if needed.
     *
     * @param tileLayer The index of the selected layer.
     * @return {@code true} if it is a tile layer of the level shown.
     */
    public boolean show(int tileLayer)
    {
        final TileMap map = preview.getMap(tileLayer);
        final Level level = preview.getLevel();
        final boolean tiles = map != null && level != null;
        if (tiles)
        {
            final TileLayer layerShown = (TileLayer) level.layers().get(tileLayer);
            learn();
            final TileAdjacency adjacency = brush.getAdjacency(layerShown.tileset());
            palette.show(adjacency == null ? new TileClasses(map.getTileset()) : adjacency.getClasses(),
                         map.getTileset());
        }
        return tiles;
    }

    /**
     * Starts a gesture on a cell of a tile layer, of a rectangle when free; the cells reported before are dropped.
     *
     * @param press The pointer.
     * @return {@code true} if a gesture started; {@code false} for a cell outside the level or another layer.
     */
    @Override
    public boolean press(LevelPress press)
    {
        cancel();
        reportedCells.clear();
        palette.setReport("");
        final TileLayer tiles = getTiles(preview.getLevel(), press.layer());
        final TileCell cell = press.cell();
        final boolean done = tiles != null && cell.isIn(tiles);
        if (done)
        {
            layer = press.layer();
            stroke.begin(tiles.width(), tiles.height(), cell.tx(), cell.ty(), press.free());
        }
        return done;
    }

    @Override
    public void drag(LevelPress press)
    {
        stroke.drag(press.cell().tx(), press.cell().ty());
    }

    /**
     * Ends the gesture: the painted cells filled, one group, with the seed set ({@link #setSeed(long)}).
     *
     * @param press The pointer.
     * @return {@code true} if a group was applied.
     */
    @Override
    public boolean release(LevelPress press)
    {
        boolean applied = false;
        if (stroke.isActive())
        {
            final List<TileCell> cells = stroke.getCells();
            final int painted = palette.getSelected();
            final int painting = layer;
            final long next = seed;
            stroke.cancel();
            applied = post.test(edits -> paint(edits, painting, cells, painted, next));
        }
        return applied;
    }

    /**
     * Sets the seed of the next fill.
     *
     * @param seed The seed.
     */
    public void setSeed(long seed)
    {
        this.seed = seed;
    }

    /**
     * Drops the gesture in progress.
     */
    @Override
    public void cancel()
    {
        stroke.cancel();
    }

    /**
     * Tells whether a gesture is in progress.
     *
     * @return {@code true} from a press to its release.
     */
    @Override
    public boolean isActive()
    {
        return stroke.isActive();
    }

    /**
     * Returns the cells of the gesture in progress.
     *
     * @return The cells, the cells of the rectangle for an area.
     */
    public List<TileCell> getStroke()
    {
        return stroke.getCells();
    }

    /**
     * Returns the rectangle of the gesture in progress.
     *
     * @return The rectangle, {@code null} for a line or without gesture.
     */
    public TileArea getRectangle()
    {
        return stroke.getRectangle();
    }

    /**
     * Returns the cells the last fill reported.
     *
     * @return The cells, until the next gesture.
     */
    public List<TileCell> getReported()
    {
        return List.copyOf(reportedCells);
    }

    /**
     * Returns the brush, its pairs learnt from the levels of the project first when they do not follow the files.
     *
     * @return The brush.
     */
    public LevelBrush getLearnt()
    {
        learn();
        return brush;
    }

    /**
     * Returns the level files the last learning could not read.
     *
     * @return The number of files.
     */
    public int getSkipped()
    {
        return skipped;
    }

    /**
     * Stops listening to the workspace and releases the brush.
     */
    void close()
    {
        workspace.removeListener(this);
        release();
    }

    @Override
    public void notifyWorkspaceChanged(WorkspaceChange change, File changed)
    {
        if (change == WorkspaceChange.SAVED || change == WorkspaceChange.FILES)
        {
            learnt = false;
        }
    }

    /**
     * Fills the painted cells on the level of the groups, and keeps the cells reported.
     *
     * @param edits The groups of the document.
     * @param tileLayer The layer.
     * @param cells The cells painted.
     * @param painted The class painted.
     * @param seed The seed.
     * @return The group of the cells changed, {@code null} if none.
     */
    private OperationGroup paint(LevelEdits edits, int tileLayer, List<TileCell> cells, int painted, long seed)
    {
        learn();
        final Level level = edits.getLevel();
        final TileLayer tiles = (TileLayer) level.layers().get(tileLayer);
        final int[] classes = new int[tiles.width() * tiles.height()];
        Arrays.fill(classes, LevelBrush.KEEP);
        for (final TileCell cell : cells)
        {
            classes[cell.ty() * tiles.width() + cell.tx()] = painted;
        }
        final LevelBrush.Painted result = brush.paint(level, tileLayer, classes, seed);
        report(result.result());
        return result.cells().isEmpty() ? null : edits.setCells(tileLayer, result.cells());
    }

    /**
     * Keeps and lists the cells a fill reported.
     *
     * @param result The result of the fill, {@code null} for none.
     */
    private void report(TileFillResult result)
    {
        reportedCells.clear();
        final StringBuilder text = new StringBuilder();
        if (result != null && result.getReported() > 0)
        {
            text.append(REPORTED).append(result.getReported());
            for (int i = 0; i < result.getReported(); i++)
            {
                final TileCell cell = new TileCell(result.getReportedX(i), result.getReportedY(i));
                reportedCells.add(cell);
                text.append(SEPARATOR).append('(').append(cell.tx()).append(", ").append(cell.ty()).append(')');
            }
        }
        palette.setReport(text.toString());
    }

    /**
     * Learns the pairs of the levels of the project, unless they follow the files: each level and each tileset as its
     * open document holds it, else as its file holds it. The brush is created again when an opened tileset changed,
     * since it keeps the sheets it loaded.
     */
    private void learn()
    {
        final Map<File, String> edited = getTilesets();
        if (brush == null || !edited.equals(tilesets))
        {
            release();
            brush = new LevelBrush(workspace.getLiveResources(file));
            tilesets = edited;
            learnt = false;
        }
        final EditDocument own = workspace.getDocument(file);
        final boolean corrected = refused != null && own != null && !refused.equals(own.getHash());
        if (!learnt || corrected)
        {
            brush.clear();
            skipped = 0;
            final LevelLinks links = new LevelLinks(workspace, file);
            for (final String key : links.getLevels())
            {
                learn(links, key);
            }
            refused = null;
            if (own != null)
            {
                learn(own);
            }
            learnt = true;
        }
    }

    /**
     * Learns the pairs of the document; when its tilesets as edited refuse it, the view shows the refusal, and the
     * pairs of the other levels are dropped, which may not know the tiles shown.
     *
     * @param own The document.
     */
    private void learn(EditDocument own)
    {
        final Refusals.Attempt<Level> read = Refusals.attempt(() -> learnt(new LevelEdits(own.getRoot())));
        if (read.isRefused())
        {
            brush.clear();
            skipped++;
            refused = own.getHash();
        }
    }

    /**
     * Returns the state of the opened tilesets.
     *
     * @return The hash of the content of each, by file.
     */
    private Map<File, String> getTilesets()
    {
        final Map<File, String> hashes = new HashMap<>();
        for (final File open : workspace.getOpened())
        {
            final EditDocument document = workspace.getDocument(open);
            if (TilesetLoader.FORMAT.equals(document.getFormat()))
            {
                hashes.put(open, document.getHash());
            }
        }
        return hashes;
    }

    /**
     * Releases the images of the brush, if created.
     */
    private void release()
    {
        if (brush != null)
        {
            brush.close();
        }
    }

    /**
     * Learns the pairs of another level file; a level that cannot be read teaches nothing.
     *
     * @param links The levels of the project.
     * @param key The key of the level file.
     */
    private void learn(LevelLinks links, String key)
    {
        final EditDocument own = workspace.getDocument(file);
        if (own == null || !key.equals(own.getKey().path()))
        {
            // A level that cannot be read is a problem of the workspace, shown there: it teaches no pair
            final Refusals.Attempt<Level> read = Refusals.attempt(() -> learnt(new LevelEdits(links.getRoot(key)
                                                                                                   .asObject())));
            if (read.isRefused())
            {
                skipped++;
            }
        }
    }

    /**
     * Learns the pairs of a level.
     *
     * @param edits The level file.
     * @return The level learnt.
     */
    private Level learnt(LevelEdits edits)
    {
        final Level level = edits.getLevel();
        brush.learn(level);
        return level;
    }

    /**
     * Returns a tile layer of a level.
     *
     * @param level The level, may be {@code null}.
     * @param index The index of the layer.
     * @return The tile layer, {@code null} if the level has no tile layer at this index.
     */
    public static TileLayer getTiles(Level level, int index)
    {
        TileLayer tiles = null;
        if (level != null && index >= 0 && index < level.layers().size()
            && level.layers().get(index) instanceof final TileLayer found)
        {
            tiles = found;
        }
        return tiles;
    }
}
