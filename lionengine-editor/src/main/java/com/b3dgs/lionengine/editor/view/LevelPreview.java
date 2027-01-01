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
package com.b3dgs.lionengine.editor.view;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.composition.level.LevelObjects;
import com.b3dgs.lionengine.debug.drawing.BodyOutlines;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorImages;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelData;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCells;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The scene of the view of a level file ({@value LevelReader#FORMAT}) in the desktop editor, headless (level-format.md,
 * "Level view", REQ-EDIT-006, REQ-EDIT-012, ADR-0387): the level as the game draws it, its tile maps, the objects of
 * its files built as the game builds them, their sprites and the outlines of their collision shapes, over its
 * backgrounds and with its particle emitters.
 *
 * <p>
 * <b>The level.</b> The document is read by {@link LevelReader} with the tileset files of its tile layers and the
 * schema of the level properties of the game ({@link LevelData#getProperties()}). Its tile layers become the
 * {@link TileMap}s of {@link LevelMaps}, in a sheet group of the view; its backgrounds are loaded by
 * {@code BackgroundLoader} and its particle emitters by {@code ParticleLoader} (the capacity and seed of the
 * {@link ParticlePreview}), started at their positions; the music is not played. The objects of its files are built
 * by the builder of the engine ({@link LevelObjects}) in a {@link World} of the view, whose trait factory registry is a
 * copy of {@link EditorRegistry#getTraits()} ({@link TraitFactoryRegistry#copy(World)}), which must register an id of
 * the {@code Transformable} trait; the world of the registry never holds an object, and two views keep their objects
 * apart. An object of a registry id is never created (its factory is game code): it is a {@link LevelMarker}, drawn by
 * the overlay of the editor, with the sprite the launcher pairs with its kind when there is one.
 * </p>
 *
 * <p>
 * <b>The frame</b>. Meters become pixels through a {@code Camera} of the logical frame at the scale of
 * the game ({@link EditorRegistry#getPixelsPerMeter()}), centered on the center of the level at the creation, moved by
 * {@link #setPosition(double, double)} and zoomed by a whole factor ({@link #setZoom(int)}), drawn as a game draws the
 * view of its camera: the tile maps and the backgrounds over the whole-pixel rectangle of the camera, the rest through
 * its view transform. The zoom is a {@link Viewport} of the whole logical frame zoomed by the factor (ADR-0351) over a
 * camera at the scale of the game whose frame is the logical frame divided by the factor, about the same center. A
 * frame adds, in this order: the backgrounds of the level at the scroll of the view; each layer from the bottom, a
 * tile layer by its map (the culled rendering of the engine), an object layer by the sprites of its objects, each the
 * sprite the launcher pairs with its file ({@link EditorRegistry#getObjectSprite(ResourceKey)}) or its kind
 * ({@link LevelData#getSprite(String)}) with the pivot of its sheet on the position of the object; the
 * particles of the emitters; then the outlines of the {@code Collidable}s by {@link CollisionBoxes} and of the
 * {@code RigidBody}s by {@link BodyOutlines}, with one {@link Shapes} of default line width, layer and blend mode. Each
 * command keeps the render layer its object gives, as in a game that sets none. The markers, the shapes and paths of
 * the level, the grid, the selection and the cell under the pointer are drawn by the overlay of the editor, outside the
 * commands of the engine, through the conversions of this view. The same file, sprites, scale and steps give, at the
 * zoom {@value #MIN_ZOOM}, the commands a game scene gives when it loads the same level, builds its objects with the
 * builder of the engine and draws the same backgrounds, maps, sprites and emitters through the same camera
 * (REQ-EDIT-006).
 * </p>
 *
 * <p>
 * <b>No simulation</b>. No system of the world runs: a step advances the animations of the tiles and of
 * the sprites, the drift of the backgrounds and the particles, by the seconds of the step; the pause, one step and the
 * time scale are those of the {@link EngineView}.
 * </p>
 *
 * <p>
 * <b>Following the document</b>. After each group, undo or redo applied to the document,
 * {@link #reload(EditDocument)} reads the level again: when it has the size, the tile size, and the names and the
 * tilesets of the tile layers of the level shown in the same order, whatever its object layers, the cells that changed
 * are set in their maps, which reload nothing; otherwise the maps are created again. The backgrounds and the emitters
 * are loaded again when the references of the level changed. The objects of files are built again from the new level,
 * the objects shown removed. A level the reader refuses, or a tileset, image, sheet, background, particle or object
 * file that cannot be loaded, leaves the view as it was and is kept as the refusal ({@link #getRefusal()}).
 * </p>
 *
 * <p>
 * <b>Hidden layers</b> (level-format.md, "Level tab", ADR-0389). A layer of the level can be hidden by its name
 * ({@link #setLayerVisible(String, boolean)}), the editor's own state, never written in the file: a hidden tile layer
 * draws no tile, a hidden object layer no sprite; the outlines of the collision shapes of its objects stay drawn, the
 * debug drawing covering the whole world of the view. A layer keeps its state across the reloads while it keeps its
 * name.
 * </p>
 *
 * <p>
 * Thread: the runtime thread of its view, the Swing event thread in the desktop editor, which must be the thread of
 * its creation (the owner of its image cache, ADR-0055). Not thread-safe. {@link #close()} removes the objects and
 * releases the maps, the sheets, the backgrounds, the emitters, their images and the texture of the shapes.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelPreview implements ViewScene
{
    /** Smallest zoom, the initial one. */
    public static final int MIN_ZOOM = 1;
    /** Largest zoom. */
    public static final int MAX_ZOOM = 8;
    /** Name of the size of the frame in a refusal. */
    private static final String LOGICAL_FRAME = "Logical frame";
    /** No cell: a position outside the level, or no level shown. */
    public static final int NO_CELL = LevelCells.NONE;
    /** Half. */
    private static final double HALF = 0.5;
    /** Error of a use after the close. */
    private static final String ERROR_CLOSED = "Preview closed";

    /** Key of the level file. */
    private final ResourceKey key;
    /** Registry of the editor, which gives the schema of the level properties. */
    private final EditorRegistry registry;
    /** Resources of the level file, which serve the files it names. */
    private final Resources resources;
    /** What the view shows of its level. */
    private final LevelContent content;
    /** Where the view looks. */
    private final LevelFrame frame;
    /** Shapes of the outlines. */
    private final Shapes shapes;
    /** Visibility of the layers by their name, a layer not named drawn. */
    private final Map<String, Boolean> layersVisible = new HashMap<>();
    /** Refusal of the last level asked, {@code null} if it is shown. */
    private RuntimeException refusal;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the view of a level document: its maps, backdrop, sprites and objects loaded, the view centered on the
     * level at the zoom {@value #MIN_ZOOM}. A file the level names that cannot be loaded leaves the view without a
     * level, the refusal kept.
     *
     * @param document The document of the level file (never {@code null}), at its current revision.
     * @param registry The registry of the editor, filled by the extensions of the launcher: its trait factories, which
     *            register an id of the {@code Transformable} trait, the scale of the game, the schema of its level
     *            properties and the sprites of its object files and object kinds (never {@code null}).
     * @param resources The resources the level file is read with, its resource root, which serve the files the level
     *            names and their images (never {@code null}).
     * @param textures The texture store of the render backend of the view (never {@code null}).
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive, the document is not of
     *             the level format, the trait factories register no id of the {@code Transformable} trait, or the
     *             center of the level is too far from the origin for the view.
     * @throws DefinitionException If the level reader refuses the document, or a tileset file of its tile layers.
     * @throws ResourceException If a tileset file of its tile layers is missing or cannot be read.
     */
    public LevelPreview(EditDocument document,
                        EditorRegistry registry,
                        Resources resources,
                        TextureStore textures,
                        int logicalWidth,
                        int logicalHeight)
    {
        Checks.notNull(document, "Document");
        Checks.notNull(registry, "Registry");
        Checks.notNull(resources, "Resources");
        Checks.notNull(textures, "Textures");
        Checks.positive(logicalWidth, logicalHeight, LOGICAL_FRAME);
        if (!LevelReader.FORMAT.equals(document.getFormat()))
        {
            throw new IllegalArgumentException("Not a level file: " + document.getFormat());
        }
        key = document.getKey();
        this.registry = registry;
        this.resources = resources;
        final Level level = read(document);
        frame = new LevelFrame(logicalWidth, logicalHeight, registry.getPixelsPerMeter());
        final LevelCells cells = new LevelCells(level);
        frame.setPosition(cells.getWidth() * HALF, cells.getHeight() * HALF);
        content = new LevelContent(registry, EditorImages.createCache(resources, textures), resources, textures);
        shapes = new Shapes(textures);
        content.setShapes(shapes);
        show(level, true);
    }

    /**
     * Follows the document as it is now: the cells that changed set in the maps, or the maps created again for
     * another size, tile size, or tile layers of other names or tilesets; the backdrop loaded again for other
     * references; the objects built again.
     *
     * @param document The document of the level file, just changed, undone, redone or opened again (never
     *            {@code null}).
     * @return {@code true} if the view follows the document, {@code false} if the level or a file it names was
     *         refused: the view unchanged, the refusal kept.
     * @throws IllegalArgumentException If the document is {@code null} or of another file.
     * @throws IllegalStateException If the preview is closed.
     */
    public boolean reload(EditDocument document)
    {
        return reload(document, true);
    }

    /**
     * Follows a change of a file the level names, as {@link #reload(EditDocument)} follows one of the level (ADR-0480):
     * its tilesets, its backdrop, the sheets of its sprites and its object files are read again through the resources
     * given at the creation, which must give the new content ({@code Workspace.getLiveResources}).
     *
     * @param document The document of the level file (never {@code null}).
     * @return {@code true} if the view follows the files, {@code false} if the level or a file it names was refused:
     *         the view unchanged, the refusal kept.
     * @throws IllegalArgumentException If the document is {@code null} or of another file.
     * @throws IllegalStateException If the preview is closed.
     */
    public boolean refresh(EditDocument document)
    {
        return reload(document, false);
    }

    /**
     * Shows the document as it is now.
     *
     * @param document The document of the level file.
     * @param keep {@code true} to keep what is loaded and still fits, {@code false} to read every file again.
     * @return {@code true} if the view follows the document.
     */
    private boolean reload(EditDocument document, boolean keep)
    {
        checkOpen();
        if (document == null || !key.equals(document.getKey()))
        {
            throw new IllegalArgumentException("Not the document of " + key);
        }
        Level level = null;
        try
        {
            level = read(document);
        }
        catch (final DefinitionException | ResourceException exception)
        {
            refusal = exception;
        }
        if (level != null)
        {
            show(level, keep);
        }
        return refusal == null;
    }

    /**
     * Returns the refusal of the last level asked.
     *
     * @return Its message, {@code null} if the level is shown.
     */
    public String getRefusal()
    {
        return refusal == null ? null : refusal.getMessage();
    }

    /**
     * Returns the level the view shows, whose object layers give the overlay the shapes and the objects of the level
     * by layer and index.
     *
     * @return The level, {@code null} if none could be shown since the creation.
     */
    public Level getLevel()
    {
        return content.getLevel();
    }

    /**
     * Returns the map of a tile layer of the level shown.
     *
     * @param layer The index of the layer in the level, from the bottom.
     * @return The map the view draws for the layer, owned by the view; {@code null} for an object layer, an index
     *         outside the layers, or no level shown.
     */
    public TileMap getMap(int layer)
    {
        return content.getMap(layer);
    }

    /**
     * Returns the objects of the level shown.
     *
     * @return The IDs of the objects in {@link #getWorld()}, alive, one per object of the level in its order (its
     *         object layers from the bottom, each in its order), {@link World#NO_OBJECT} for an object of a registry
     *         id; a new array, other IDs after each reload that succeeded.
     */
    public long[] getObjects()
    {
        return content.getObjects();
    }

    /**
     * Returns the objects of registry ids of the level shown, which the overlay draws as markers.
     *
     * @return The markers, in the order of the level; unmodifiable.
     */
    public List<LevelMarker> getMarkers()
    {
        return content.getMarkers();
    }

    /**
     * Returns the shapes and paths of an object layer of the level shown, which the overlay draws.
     *
     * @param layer The index of the layer in the level, from the bottom.
     * @return The shapes of the layer, in its order, by their index in the layer; unmodifiable, empty for a tile layer,
     *         an index outside the layers, or no level shown.
     */
    public List<LevelShape> getShapes(int layer)
    {
        final Level level = content.getLevel();
        List<LevelShape> found = List.of();
        if (level != null && layer >= 0 && layer < level.layers().size()
            && level.layers().get(layer) instanceof final ObjectLayer objects)
        {
            found = objects.shapes();
        }
        return found;
    }

    /**
     * Returns the world of the view.
     *
     * @return The world of its own, holding the objects of the files of the level only; its trait types are those of
     *         the registry of the editor.
     */
    public World getWorld()
    {
        return content.getWorld();
    }

    /**
     * Returns the trait factory registry of the world of the view, whose storages hold the traits of the objects
     * ({@link TraitFactoryRegistry#getStorage(com.b3dgs.lionengine.ecs.TraitType)}).
     *
     * @return The copy of the registry of the editor, over {@link #getWorld()}.
     */
    public TraitFactoryRegistry getTraits()
    {
        return content.getTraits();
    }

    /**
     * Shows or hides a layer of the level in the next frames, by its name: the editor's own state, never written in
     * the file (ADR-0389). A hidden tile layer draws no tile, a hidden object layer no sprite; the outlines of the
     * collision shapes of its objects stay drawn. A name no layer has is kept, and applies to a layer that takes it
     * later.
     *
     * @param name The name of the layer (never {@code null}).
     * @param visible {@code true} to draw the layer, {@code false} to hide it.
     * @throws IllegalArgumentException If the name is {@code null}.
     * @throws IllegalStateException If the preview is closed.
     */
    public void setLayerVisible(String name, boolean visible)
    {
        checkOpen();
        Checks.notNull(name, "Layer name");
        layersVisible.put(name, Boolean.valueOf(visible));
    }

    /**
     * Tells whether a layer is drawn.
     *
     * @param name The name of the layer.
     * @return {@code false} if the layer of that name is hidden ({@link #setLayerVisible(String, boolean)}),
     *         {@code true} otherwise, by default.
     */
    public boolean isLayerVisible(String name)
    {
        return layersVisible.getOrDefault(name, Boolean.TRUE).booleanValue();
    }

    /**
     * Moves the center of the view, without a sweep: the next frame shows it.
     *
     * @param x The horizontal coordinate of the center, in meters.
     * @param y The vertical coordinate of the center, in meters, Y up.
     * @throws IllegalArgumentException If a coordinate is not finite, or too far from the origin for the view (past
     *             2<sup>30</sup> pixels at the scale of the game); the view is left unchanged.
     * @throws IllegalStateException If the preview is closed.
     */
    public void setPosition(double x, double y)
    {
        checkOpen();
        frame.setPosition(x, y);
    }

    /**
     * Returns the horizontal coordinate of the center of the view.
     *
     * @return The coordinate, in meters.
     */
    public double getX()
    {
        return frame.getX();
    }

    /**
     * Returns the vertical coordinate of the center of the view.
     *
     * @return The coordinate, in meters, Y up.
     */
    public double getY()
    {
        return frame.getY();
    }

    /**
     * Sets the zoom of the view: the frame of the camera divided by the zoom about the center of the view, enlarged by
     * the viewport.
     *
     * @param value The zoom, a whole factor in {@code [}{@value #MIN_ZOOM}{@code , }{@value #MAX_ZOOM}{@code ]}.
     * @throws IllegalArgumentException If the zoom is out of its range.
     * @throws IllegalStateException If the preview is closed.
     */
    public void setZoom(int value)
    {
        checkOpen();
        if (value < MIN_ZOOM || value > MAX_ZOOM)
        {
            throw new IllegalArgumentException("Zoom out of [1, " + MAX_ZOOM + "]: " + value);
        }
        frame.setZoom(value);
    }

    /**
     * Sets the size of the logical frame the preview draws, its center and its zoom kept: the view shows more of the
     * level in a larger place (ADR-0630), once it has that size ({@code EngineView.resize}).
     *
     * @param logicalWidth The logical frame width in pixels (positive).
     * @param logicalHeight The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive; nothing changes then.
     * @throws IllegalStateException If the preview is closed.
     */
    public void resize(int logicalWidth, int logicalHeight)
    {
        checkOpen();
        Checks.positive(logicalWidth, logicalHeight, LOGICAL_FRAME);
        frame.resize(logicalWidth, logicalHeight);
    }

    /**
     * Returns the zoom of the view.
     *
     * @return The whole zoom, {@value #MIN_ZOOM} at the creation.
     */
    public int getZoom()
    {
        return frame.getZoom();
    }

    /**
     * Returns the pixels of the logical frame per meter.
     *
     * @return The scale of the game times the zoom.
     */
    public double getScale()
    {
        return frame.getScale();
    }

    /**
     * Converts a horizontal position of the logical frame into meters, as the last frame drew the level.
     *
     * @param frameX The position, in logical-frame pixels from the left.
     * @return The position, in meters from the origin of the level.
     */
    public double toMetersX(double frameX)
    {
        return frame.toMetersX(frameX);
    }

    /**
     * Converts a vertical position of the logical frame into meters, as the last frame drew the level.
     *
     * @param frameY The position, in logical-frame pixels from the top.
     * @return The position, in meters from the origin of the level, Y up.
     */
    public double toMetersY(double frameY)
    {
        return frame.toMetersY(frameY);
    }

    /**
     * Converts a horizontal position in meters into the logical frame, where the view draws it.
     *
     * @param metersX The position, in meters from the origin of the level.
     * @return The position, in logical-frame pixels from the left.
     */
    public double toFrameX(double metersX)
    {
        return frame.toFrameX(metersX);
    }

    /**
     * Converts a vertical position in meters into the logical frame, where the view draws it.
     *
     * @param metersY The position, in meters from the origin of the level, Y up.
     * @return The position, in logical-frame pixels from the top.
     */
    public double toFrameY(double metersY)
    {
        return frame.toFrameY(metersY);
    }

    /**
     * Returns the cells of the level shown, in meters, whatever the shape of its grid (REQ-MAP-028).
     *
     * @return The cells, {@code null} without a level shown.
     */
    public LevelCells getCells()
    {
        return content.getCells();
    }

    /**
     * Returns the column of the cell of the level under a position of the logical frame.
     *
     * @param frameX The horizontal position, in logical-frame pixels from the left.
     * @param frameY The vertical position, in logical-frame pixels from the top.
     * @return The column, from {@code 0}, {@link #NO_CELL} outside the cells or without a level shown.
     */
    public int getColumn(double frameX, double frameY)
    {
        final int cell = getCell(frameX, frameY);
        return cell == NO_CELL ? NO_CELL : content.getCells().getColumn(cell);
    }

    /**
     * Returns the row of the cell of the level under a position of the logical frame.
     *
     * @param frameX The horizontal position, in logical-frame pixels from the left.
     * @param frameY The vertical position, in logical-frame pixels from the top.
     * @return The row, from {@code 0}, {@link #NO_CELL} outside the cells or without a level shown.
     */
    public int getRow(double frameX, double frameY)
    {
        final int cell = getCell(frameX, frameY);
        return cell == NO_CELL ? NO_CELL : content.getCells().getRow(cell);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Advances the animations of the tiles and the sprites, the drift of the backgrounds and the particles: no system
     * of the world runs.
     * </p>
     *
     * @throws IllegalStateException If the preview is closed.
     */
    @Override
    public void update(double stepSeconds)
    {
        checkOpen();
        content.update(stepSeconds);
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException If the preview is closed.
     */
    @Override
    public void render(CommandBuffer buffer, double alpha)
    {
        checkOpen();
        buffer.setViewport(frame.getViewport());
        content.render(buffer, frame, alpha, layersVisible);
        buffer.resetViewport();
    }

    /**
     * Closes the preview: the objects removed from its world, the maps closed, the sheets, the backgrounds, the
     * emitters and their images released, the texture of the shapes released. Nothing if already closed.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            content.close();
            shapes.close();
        }
    }

    /**
     * Reads the level of a document with its tileset files and the schema of the level properties of the game.
     *
     * @param document The document of the level file.
     * @return The level.
     * @throws DefinitionException If the reader refuses the level or a tileset file.
     * @throws ResourceException If a tileset file is missing or cannot be read.
     */
    private Level read(EditDocument document)
    {
        return LevelReader.read(document.getRoot(),
                                registry.getLevels().getProperties(),
                                null,
                                new TilesetLoader(resources));
    }

    /**
     * Shows a level, or keeps the level shown and the refusal.
     *
     * @param level The level.
     * @param keep {@code true} to keep what is loaded and still fits, {@code false} to read every file again.
     */
    private void show(Level level, boolean keep)
    {
        try
        {
            if (keep)
            {
                content.show(level);
            }
            else
            {
                content.refresh(level);
            }
            refusal = null;
        }
        catch (final DefinitionException | ResourceException | ImageDecodingException | IllegalArgumentException cause)
        {
            refusal = cause;
        }
    }

    /**
     * Returns the cell of the level under a position of the logical frame.
     *
     * @param frameX The horizontal position, in logical-frame pixels from the left.
     * @param frameY The vertical position, in logical-frame pixels from the top.
     * @return The index of the cell, {@link #NO_CELL} outside the cells or without a level shown.
     */
    private int getCell(double frameX, double frameY)
    {
        final LevelCells cells = content.getCells();
        return cells == null ? NO_CELL : cells.getCellAt(frame.toMetersX(frameX), frame.toMetersY(frameY));
    }

    /**
     * Checks that the preview is open.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
