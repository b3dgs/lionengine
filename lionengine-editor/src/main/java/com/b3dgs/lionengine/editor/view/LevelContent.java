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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCells;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * What a {@link LevelPreview} shows of a level (level-format.md, "Level view", ADR-0387): its tile maps, its
 * backgrounds and emitters, the sprites of its objects and the objects of its files in the world of the view, all
 * replaced at once by those of the next level ({@link #show(Level)}).
 *
 * <p>
 * The next level is prepared before it replaces the one shown, in this order: its maps, created only when the maps
 * shown do not fit it (another size, tile size, or tile layers of other names or tilesets); its backdrop, loaded only
 * when its references changed; its sprites, the ones still used kept; its objects of files, built by the builder of the
 * engine. Any failure releases what the preparation created and leaves the level shown as it was. Then the cells that
 * changed are set in the maps kept, the replaced parts are closed and the objects shown are removed from the world.
 * </p>
 */
final class LevelContent
{
    /** The registry of the editor. */
    private final EditorRegistry registry;
    /** The image cache of the view. */
    private final ImageCache cache;
    /** The resources of the level file. */
    private final Resources resources;
    /** The texture store of the view. */
    private final TextureStore textures;
    /** The world of the view and its objects. */
    private final LevelWorld world;
    /** The sprites of the objects. */
    private LevelSprites sprites;
    /** The tile maps, {@code null} before a level is shown. */
    private LevelTiles tiles;
    /** The backgrounds and the emitters, {@code null} before a level is shown. */
    private LevelBackdrop backdrop;
    /** The level shown, {@code null} before one is shown. */
    private Level level;
    /** The cells of the level shown, {@code null} before one is shown. */
    private LevelCells cells;
    /** The index of the first object of each layer of the level shown, in the order of the level. */
    private int[] firstObjects = new int[0];
    /** The objects of registry ids of the level shown. */
    private List<LevelMarker> markers = List.of();

    /**
     * Creates the content of a view, showing no level.
     *
     * @param registry The registry of the editor.
     * @param cache The image cache of the view.
     * @param resources The resources of the level file.
     * @param textures The texture store of the view.
     * @throws IllegalArgumentException If the registry registers no id of the {@code Transformable} trait.
     */
    LevelContent(EditorRegistry registry, ImageCache cache, Resources resources, TextureStore textures)
    {
        super();

        this.registry = registry;
        this.cache = cache;
        this.resources = resources;
        this.textures = textures;
        world = new LevelWorld(registry.getTraits(), resources);
        sprites = new LevelSprites(registry, cache, resources);
    }

    /**
     * Gives the shapes that draw the outlines of the objects, once, before the first frame.
     *
     * @param shapes The shapes of the view, which closes them.
     */
    void setShapes(Shapes shapes)
    {
        world.setShapes(shapes);
    }

    /**
     * Shows a level in place of the one shown, or leaves the one shown as it is.
     *
     * @param next The level.
     * @throws IllegalArgumentException If the maps refuse the level, or a sheet lacks the animation of a sprite.
     * @throws com.b3dgs.lionengine.DefinitionException If a tileset, background, particle, sheet or object file, or a
     *             value of an object, is refused.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file or an image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     */
    void show(Level next)
    {
        show(next, true);
    }

    /**
     * Shows a level in place of the one shown, or leaves the one shown as it is.
     * The files the level names are read again: its tilesets, its backdrop, its sheets.
     *
     * @param next The level.
     * @throws IllegalArgumentException If the maps refuse the level, or a sheet lacks the animation of a sprite.
     * @throws com.b3dgs.lionengine.DefinitionException If a tileset, background, particle, sheet or object file, or a
     *             value of an object, is refused.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file or an image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     */
    void refresh(Level next)
    {
        show(next, false);
    }

    /**
     * Shows a level in place of the one shown, or leaves the one shown as it is.
     *
     * @param next The level.
     * @param keep {@code true} to keep what is loaded and still fits, {@code false} to read every file again.
     */
    private void show(Level next, boolean keep)
    {
        LevelTiles nextTiles = tiles;
        LevelBackdrop nextBackdrop = backdrop;
        LevelSprites nextSprites = null;
        long[] ids = null;
        try
        {
            nextTiles = keep && fitsTiles(next) ? tiles : LevelTiles.load(next, cache, resources);
            nextBackdrop = keep && fitsBackdrop(next)
                ? backdrop
                : LevelBackdrop.load(next.references(), cache, resources, textures);
            nextSprites = (keep ? sprites : new LevelSprites(registry, cache, resources)).next(next);
            ids = world.build(next);
        }
        finally
        {
            if (ids == null)
            {
                discard(nextTiles, nextBackdrop, nextSprites);
            }
        }
        replace(next, nextTiles, nextBackdrop);
        sprites.release(nextSprites);
        sprites = nextSprites;
        world.replace(ids);
        index(next);
    }

    /**
     * Tells whether the tile maps shown can follow a level.
     *
     * @param next The level.
     * @return {@code true} if they fit it.
     */
    private boolean fitsTiles(Level next)
    {
        return tiles != null && tiles.fits(next);
    }

    /**
     * Tells whether the backdrop shown is the one of a level.
     *
     * @param next The level.
     * @return {@code true} if it is.
     */
    private boolean fitsBackdrop(Level next)
    {
        return backdrop != null && backdrop.fits(next.references());
    }

    /**
     * Shows the tile maps and the backdrop of a level, those shown closed when they are others.
     *
     * @param next The level.
     * @param nextTiles Its tile maps.
     * @param nextBackdrop Its backdrop.
     */
    private void replace(Level next, LevelTiles nextTiles, LevelBackdrop nextBackdrop)
    {
        if (nextTiles == tiles)
        {
            tiles.follow(next);
        }
        else
        {
            closeTiles(tiles);
            tiles = nextTiles;
        }
        if (nextBackdrop != backdrop)
        {
            closeBackdrop(backdrop);
            backdrop = nextBackdrop;
        }
    }

    /**
     * Returns the level shown.
     *
     * @return The level, {@code null} if none could be shown.
     */
    Level getLevel()
    {
        return level;
    }

    /**
     * Returns the cells of the level shown.
     *
     * @return The cells, {@code null} if none could be shown.
     */
    LevelCells getCells()
    {
        return cells;
    }

    /**
     * Returns the map of a layer of the level shown.
     *
     * @param layer The index of the layer.
     * @return The map of the tile layer, {@code null} for an object layer, an index outside the layers or no level
     *         shown.
     */
    TileMap getMap(int layer)
    {
        return tiles == null ? null : tiles.getMap(layer);
    }

    /**
     * Returns the objects of the level shown.
     *
     * @return The IDs of the objects in the world of the view, in the order of the level, {@link World#NO_OBJECT} for
     *         an object of a registry id; a new array.
     */
    long[] getObjects()
    {
        return world.getObjects();
    }

    /**
     * Returns the objects of registry ids of the level shown.
     *
     * @return The markers, in the order of the level; unmodifiable.
     */
    List<LevelMarker> getMarkers()
    {
        return markers;
    }

    /**
     * Returns the world of the view.
     *
     * @return The world.
     */
    World getWorld()
    {
        return world.getWorld();
    }

    /**
     * Returns the registry over the world of the view.
     *
     * @return The copy of the registry of the editor.
     */
    TraitFactoryRegistry getTraits()
    {
        return world.getTraits();
    }

    /**
     * Plays one step of the animations: the tiles, the sprites, the drift of the backgrounds and the particles.
     *
     * @param stepSeconds The step, in seconds of game time.
     */
    void update(double stepSeconds)
    {
        if (level != null)
        {
            tiles.update(stepSeconds);
            sprites.update(stepSeconds);
            backdrop.update(stepSeconds);
        }
    }

    /**
     * Draws the level shown: its backgrounds, its layers from the bottom but the hidden ones (a tile layer by its map,
     * an object layer by the sprites of its objects), its emitters, then the outlines of the collision shapes of its
     * objects.
     *
     * @param buffer The buffer of the frame, under the viewport of the frame.
     * @param frame The frame.
     * @param alpha The presentation factor.
     * @param visible The visibility of the layers by their name, a layer not named drawn.
     */
    void render(CommandBuffer buffer, LevelFrame frame, double alpha, Map<String, Boolean> visible)
    {
        if (level != null)
        {
            backdrop.renderBackgrounds(buffer, frame);
            final List<LevelLayer> layers = level.layers();
            final int count = layers.size();
            for (int i = 0; i < count; i++)
            {
                final LevelLayer layer = layers.get(i);
                final boolean shown = visible.getOrDefault(layer.name(), Boolean.TRUE).booleanValue();
                if (shown && layer instanceof final ObjectLayer objects)
                {
                    renderObjects(buffer, frame, firstObjects[i], objects.objects(), alpha);
                }
                else if (shown)
                {
                    tiles.render(buffer, i, frame);
                }
            }
            backdrop.renderEmitters(buffer, frame, alpha);
            world.drawShapes(buffer, frame, alpha);
        }
    }

    /**
     * Removes the objects from the world and releases the maps, the backdrop and the sprites.
     */
    void close()
    {
        world.close();
        sprites.release(null);
        closeTiles(tiles);
        closeBackdrop(backdrop);
        tiles = null;
        backdrop = null;
        level = null;
        cells = null;
    }

    /**
     * Draws the sprites of the objects of a layer: an object of a file at its position in the world, an object of a
     * registry id at the position of its record.
     *
     * @param buffer The buffer of the frame.
     * @param frame The frame.
     * @param first The index of the first object of the layer in the order of the level.
     * @param objects The objects of the layer.
     * @param alpha The presentation factor.
     */
    private void renderObjects(CommandBuffer buffer,
                               LevelFrame frame,
                               int first,
                               List<LevelObject> objects,
                               double alpha)
    {
        final int count = objects.size();
        for (int i = 0; i < count; i++)
        {
            final int index = first + i;
            if (sprites.hasSprite(index))
            {
                final LevelObject object = objects.get(i);
                final double x;
                final double y;
                if (object.file() == null)
                {
                    x = object.x();
                    y = object.y();
                }
                else
                {
                    x = world.getX(index, alpha);
                    y = world.getY(index, alpha);
                }
                sprites.render(buffer, index, frame.getCameraView().toScreenX(x), frame.getCameraView().toScreenY(y));
            }
        }
    }

    /**
     * Keeps the level shown, the index of the first object of each of its layers and its markers.
     *
     * @param next The level shown.
     */
    private void index(Level next)
    {
        final List<LevelLayer> layers = next.layers();
        final int count = layers.size();
        final int[] firsts = new int[count];
        final List<LevelMarker> found = new ArrayList<>();
        int first = 0;
        for (int i = 0; i < count; i++)
        {
            firsts[i] = first;
            if (layers.get(i) instanceof final ObjectLayer layer)
            {
                addMarkers(found, i, first, layer.objects());
                first += layer.objects().size();
            }
        }
        level = next;
        cells = new LevelCells(next);
        firstObjects = firsts;
        markers = Collections.unmodifiableList(found);
    }

    /**
     * Adds the markers of the objects of registry ids of a layer.
     *
     * @param found The markers, completed.
     * @param layer The index of the layer.
     * @param first The index of the first object of the layer in the order of the level.
     * @param objects The objects of the layer.
     */
    private void addMarkers(List<LevelMarker> found, int layer, int first, List<LevelObject> objects)
    {
        final int count = objects.size();
        for (int i = 0; i < count; i++)
        {
            final LevelObject object = objects.get(i);
            if (object.id() != null)
            {
                found.add(new LevelMarker(layer, i, object, sprites.hasSprite(first + i)));
            }
        }
    }

    /**
     * Releases what the preparation of a level created, the parts shown kept.
     *
     * @param nextTiles The maps prepared.
     * @param nextBackdrop The backdrop prepared.
     * @param nextSprites The sprites prepared, {@code null} if not.
     */
    private void discard(LevelTiles nextTiles, LevelBackdrop nextBackdrop, LevelSprites nextSprites)
    {
        if (nextSprites != null)
        {
            nextSprites.release(sprites);
        }
        if (nextBackdrop != backdrop)
        {
            closeBackdrop(nextBackdrop);
        }
        if (nextTiles != tiles)
        {
            closeTiles(nextTiles);
        }
    }

    /**
     * Closes maps, if any.
     *
     * @param closed The maps, {@code null} for none.
     */
    private static void closeTiles(LevelTiles closed)
    {
        if (closed != null)
        {
            closed.close();
        }
    }

    /**
     * Closes a backdrop, if any.
     *
     * @param closed The backdrop, {@code null} for none.
     */
    private static void closeBackdrop(LevelBackdrop closed)
    {
        if (closed != null)
        {
            closed.close();
        }
    }
}
