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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Level;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Unit;
import com.b3dgs.lionengine.tilemap.TileMapChunks;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws the world of a match (ADR-0272, "Presentation and camera") through a viewport of the command buffer; the top
 * bar and the side panel are the panel's ({@link Panel}, ADR-0285).
 *
 * <p>
 * In order: the ground, the mountains and the forest from cached chunks (REQ-MAP-005), the water drawn each frame for
 * its animation, the selection marks, what stands on the map ({@link Actors}), the particles, the fog, then the health
 * bars of what is selected, hovered or hurt, the selection box and the minimap. Every sprite is placed from the pixel
 * rectangle of the camera, as the tiles. The view only reads the world.
 * </p>
 */
final class View
{
    /** Color under a health bar. */
    static final int BAR_BACK = 0xFF101010;
    /** Width of a health bar, in pixels. */
    static final int BAR_WIDTH = 16;
    /** Height of a health bar, in pixels. */
    static final int BAR_HEIGHT = 2;
    /** Tiles of a side of a chunk. */
    private static final int CHUNK = 16;
    /** Chunks kept of a layer: the whole map. */
    private static final int MAX_CHUNKS = (Level.SIZE / CHUNK) * (Level.SIZE / CHUNK);
    /** The layers drawn from chunks. */
    private static final int[] CHUNKED =
    {
        Level.GROUND_LAYER, Level.MOUNTAINS_LAYER, Level.FOREST_LAYER
    };
    /** The layer of each map, by the index of the map. */
    private static final int[] LAYERS =
    {
        Paint.GROUND_LAYER, Paint.WATER_LAYER, Paint.MOUNTAINS_LAYER, Paint.FOREST_LAYER
    };
    /** The height drawn of each building, by its frame: town hall, farm, barracks, in pixels. */
    private static final int[] DRAWN =
    {
        64, 40, 56
    };
    /** The mark row of a building of 2 by 2 cells. */
    private static final int SMALL_ROW = 1;
    /** The fill of a footprint that can be built. */
    private static final int PLACE_OK = 0x8056DC56;
    /** The fill of a footprint that cannot be built. */
    private static final int PLACE_NO = 0x80E04034;
    /** Height of a health bar over the feet of a unit, in pixels. */
    private static final int UNIT_BAR = 25;
    /** Height of a health bar over the top of a building, in pixels. */
    private static final int BUILDING_BAR = 3;
    /** Column of the marks of the player. */
    private static final int OWN = 0;
    /** Column of the marks of another side. */
    private static final int OTHER = 1;
    /** Column of the marks of a mine. */
    private static final int MINE = 2;
    /** Row of the marks of a unit. */
    private static final int UNIT_ROW = 0;
    /** Row of the marks of a building of 3 by 3 cells. */
    private static final int LARGE_ROW = 2;
    /** Marks a row. */
    private static final int COLUMNS = 3;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The command buffer. */
    private final CommandBuffer commands;
    /** The sheets. */
    private final Sprites sprites;
    /** The world as the frame shows it. */
    private final Lens lens = new Lens();
    /** The viewport of the world. */
    private final Viewport viewport = new Viewport(Lens.X, Lens.Y, Lens.WIDTH, Lens.HEIGHT);
    /** The chunks of the layers drawn from chunks, by the index of the map, while a match is shown. */
    private final TileMapChunks[] chunks = new TileMapChunks[Level.NAMES.size()];
    /** The particles of the world. */
    private final Effects effects;
    /** The minimap. */
    private final Minimap minimap = new Minimap();
    /** What stands on the map. */
    private final Actors actors;
    /** The layers of the fog of the player, {@code null} until a match opens. */
    private Veil veil;
    /** The chunks of the shroud and of the veil. */
    private final TileMapChunks[] fogChunks = new TileMapChunks[2];
    /** The shapes of the bars, the box, the footprint placed and the minimap, once a match was shown. */
    private Shapes shapes;
    /** The building placed under the pointer, {@code null} if none. */
    private Kind placing;
    /** The column of the bottom-left cell of the footprint placed. */
    private int placeX;
    /** The row of the bottom-left cell of the footprint placed. */
    private int placeY;

    /**
     * Creates the view.
     *
     * @param commands The command buffer.
     * @param sprites The sheets.
     * @param effects The particles of the world.
     */
    View(CommandBuffer commands, Sprites sprites, Effects effects)
    {
        this.commands = commands;
        this.sprites = sprites;
        this.effects = effects;
        actors = new Actors(commands, sprites, lens);
    }

    /**
     * Shows a match: sets the layers of its maps and creates the chunks of its layers, the fog of the player over it
     * and its minimap, and the shapes at the first match, on the runtime thread.
     *
     * @param match The match.
     * @param fog The layers of the fog.
     * @param textures The texture store of the renderer.
     */
    void open(Match match, Veil fog, TextureStore textures)
    {
        close();
        final Level level = match.getLevel();
        for (int layer = 0; layer < LAYERS.length; layer++)
        {
            level.getMap(layer).setLayer(LAYERS[layer]);
        }
        for (final int layer : CHUNKED)
        {
            chunks[layer] = TileMapChunks.create(level.getMap(layer), textures, CHUNK, MAX_CHUNKS);
        }
        veil = fog;
        veil.open(match, match.getPlayer());
        veil.getVeil().setLayer(Paint.ACTOR_LAYER);
        veil.getShroud().setLayer(Paint.ACTOR_LAYER);
        fogChunks[0] = TileMapChunks.create(veil.getVeil(), textures, CHUNK, MAX_CHUNKS);
        fogChunks[1] = TileMapChunks.create(veil.getShroud(), textures, CHUNK, MAX_CHUNKS);
        minimap.open(level, veil, textures);
        if (shapes == null)
        {
            shapes = new Shapes(textures);
        }
    }

    /**
     * Closes the chunks, the minimap and the shapes, on the runtime thread. Idempotent.
     */
    void dispose()
    {
        close();
        if (shapes != null)
        {
            shapes.close();
            shapes = null;
        }
    }

    /**
     * Closes the chunks and the minimap of the map shown, on the runtime thread.
     */
    void close()
    {
        minimap.close();
        close(fogChunks);
        close(chunks);
    }

    /**
     * Closes chunks and forgets them.
     *
     * @param closed The chunks, {@code null} for a layer without chunks.
     */
    private static void close(TileMapChunks[] closed)
    {
        for (int layer = 0; layer < closed.length; layer++)
        {
            if (closed[layer] != null)
            {
                closed[layer].close();
                closed[layer] = null;
            }
        }
    }

    /**
     * Returns the world as the frame shows it.
     *
     * @return The lens.
     */
    Lens getLens()
    {
        return lens;
    }

    /**
     * Draws a frame of a match and its minimap, the lens aimed by the caller.
     *
     * @param match The match.
     * @param selection The selection of the player.
     * @param alpha The presentation factor of the frame.
     */
    void render(Match match, Selection selection, double alpha)
    {
        commands.setViewport(viewport);
        final Level level = match.getLevel();
        final int x = lens.getPixelX();
        final int y = lens.getPixelY();
        for (int layer = 0; layer < chunks.length; layer++)
        {
            if (chunks[layer] == null)
            {
                level.getMap(layer).render(commands, x, y, Lens.WIDTH, Lens.HEIGHT);
            }
            else
            {
                chunks[layer].render(commands, x, y, Lens.WIDTH, Lens.HEIGHT);
            }
        }
        for (int i = 0; i < selection.size(); i++)
        {
            renderMark(match, selection.get(i), alpha);
        }
        actors.render(match, alpha);
        effects.render(commands, lens, alpha);
        renderFog(x, y);
        renderPlacing(match);
        for (int i = 0; i < selection.size(); i++)
        {
            renderBar(match, selection.get(i), alpha);
        }
        if (selection.getHovered() != Board.NONE && !selection.contains(selection.getHovered()))
        {
            renderBar(match, selection.getHovered(), alpha);
        }
        renderWounded(match, selection, alpha);
        commands.resetViewport();
        if (selection.isDragging())
        {
            shapes.color(Paint.GREEN).width(1.0F).layer(Paint.BAR_LAYER);
            final int left = (int) Math.floor(selection.getBoxLeft());
            final int top = (int) Math.floor(selection.getBoxTop());
            final int width = (int) Math.floor(selection.getBoxWidth()) + 1;
            final int height = (int) Math.floor(selection.getBoxHeight()) + 1;
            shapes.rectangle(commands, (float) left, (float) top, (float) width, (float) height);
        }
        minimap.render(commands, shapes, match, lens);
    }

    /**
     * Draws the fog of the player over the world: the veil, then the shroud, after everything of the world.
     *
     * @param x The left of the view, in pixels of the world.
     * @param y The bottom of the view, in pixels of the world.
     */
    private void renderFog(int x, int y)
    {
        if (veil != null && veil.isDrawn())
        {
            for (final TileMapChunks fog : fogChunks)
            {
                fog.render(commands, x, y, Lens.WIDTH, Lens.HEIGHT);
            }
        }
    }

    /**
     * Draws a health bar over each unit and building the player sees that is hurt, neither selected nor hovered.
     *
     * @param match The match.
     * @param selection The selection.
     * @param alpha The interpolation of the positions.
     */
    private void renderWounded(Match match, Selection selection, double alpha)
    {
        final Board board = match.getBoard();
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            final Unit unit = board.getUnit(id);
            if (unit.getHealth() < unit.getKind().getHealth() && isBare(match, selection, id))
            {
                renderBar(match, id, alpha);
            }
        }
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final long id = buildings.getId(i);
            final Building building = board.getBuilding(id);
            if (building.isComplete() && building.getHealth() < building.getKind().getHealth()
                && isBare(match, selection, id))
            {
                renderBar(match, id, alpha);
            }
        }
    }

    /**
     * Tells whether an object seen has no bar yet: neither selected nor hovered.
     *
     * @param match The match.
     * @param selection The selection.
     * @param id The object.
     * @return {@code true} if seen without a bar.
     */
    private static boolean isBare(Match match, Selection selection, long id)
    {
        final boolean marked = selection.contains(id) || selection.getHovered() == id;
        return !marked && Picking.isSeen(match, match.getPlayer(), id);
    }

    /**
     * Draws the mark of an object selected: an ellipse under a unit, around a building or a mine, green for the
     * player's own, red for another side's, yellow for a mine.
     *
     * @param match The match.
     * @param id The object.
     * @param alpha The presentation factor of the frame.
     */
    private void renderMark(Match match, long id, double alpha)
    {
        final Board board = match.getBoard();
        final Transformable position = board.getPosition(id);
        final boolean unit = board.isUnit(id);
        final int cell = getMarkRow(board, id) * COLUMNS + getMarkColumn(board, id, match.getPlayer());
        final int x = unit ? lens.toViewX(position, alpha) : lens.toViewX(position.getX());
        final int y = unit ? lens.toViewY(position, alpha) : lens.toViewY(position.getY() - HALF);
        final SpriteSheet marks = sprites.getMarks();
        Draw.cell(commands, marks, cell)
            .position((float) x, (float) y)
            .pivot((float) (marks.getCellWidth() * HALF), (float) (marks.getCellHeight() * HALF))
            .layer(Paint.MARK_LAYER);
    }

    /**
     * Returns the column of the mark of an object.
     *
     * @param board The objects.
     * @param id The unit, the building or the mine.
     * @param player The side of the player.
     * @return {@link #OWN} for the player's own, {@link #OTHER} for another side's, {@link #MINE} for a mine.
     */
    private static int getMarkColumn(Board board, long id, int player)
    {
        final int column;
        if (board.isMine(id))
        {
            column = MINE;
        }
        else
        {
            column = board.getSideOf(id) == player ? OWN : OTHER;
        }
        return column;
    }

    /**
     * Draws the health bar of a unit or a building.
     *
     * @param match The match.
     * @param id The object.
     * @param alpha The presentation factor of the frame.
     */
    private void renderBar(Match match, long id, double alpha)
    {
        final Board board = match.getBoard();
        if (board.isUnit(id))
        {
            final Unit unit = board.getUnit(id);
            final Transformable position = board.getPosition(id);
            final int left = lens.toViewX(position, alpha) - BAR_WIDTH / 2;
            final int top = lens.toViewY(position, alpha) - UNIT_BAR;
            renderBar(left, top, unit.getHealth() / (double) unit.getKind().getHealth());
        }
        else if (board.isBuilding(id))
        {
            final Building building = board.getBuilding(id);
            final int height = DRAWN[building.getKind().getFrame()];
            final int left = lens.toViewX(board.getPosition(id).getX()) - BAR_WIDTH / 2;
            final int top = lens.toViewY(building.getCellY()) - height - BUILDING_BAR;
            renderBar(left, top, building.getHealth() / (double) building.getKind().getHealth());
        }
    }

    /**
     * Draws a health bar: green above half, yellow above a quarter, red below.
     *
     * @param left The left edge, in pixels of the viewport.
     * @param top The top edge, in pixels of the viewport.
     * @param part The health left, in parts of the whole.
     */
    private void renderBar(int left, int top, double part)
    {
        final int color = Paint.healthColor(part);
        shapes.color(BAR_BACK).layer(Paint.BAR_LAYER);
        shapes.fillRectangle(commands, (float) left, (float) top, BAR_WIDTH, BAR_HEIGHT);
        final int filled = (int) Math.ceil(BAR_WIDTH * part);
        shapes.color(color).fillRectangle(commands, (float) left, (float) top, (float) filled, BAR_HEIGHT);
    }

    /**
     * Returns the row of the mark of an object: a unit, a building of 2 by 2 cells, or of 3 by 3 and a mine.
     *
     * @param board The objects.
     * @param id The object.
     * @return The row.
     */
    private static int getMarkRow(Board board, long id)
    {
        final int row;
        if (board.isUnit(id))
        {
            row = UNIT_ROW;
        }
        else
        {
            row = board.isBuilding(id) && board.getBuilding(id).getKind().getSize() == 2 ? SMALL_ROW : LARGE_ROW;
        }
        return row;
    }

    /**
     * Sets the building placed under the pointer, its footprint drawn in green where it can be built and in red where
     * not.
     *
     * @param kind The building, {@code null} for none.
     * @param x The column of the bottom-left cell of the footprint.
     * @param y The row of the bottom-left cell of the footprint.
     */
    void setPlacing(Kind kind, int x, int y)
    {
        placing = kind;
        placeX = x;
        placeY = y;
    }

    /**
     * Draws the footprint of the building placed, if any.
     *
     * @param match The match.
     */
    private void renderPlacing(Match match)
    {
        if (placing != null)
        {
            final int size = placing.getSize();
            final boolean free = match.canBuild(placing, match.getPlayer(), placeX, placeY);
            shapes.color(free ? PLACE_OK : PLACE_NO).layer(Paint.BAR_LAYER);
            final int left = lens.toViewX(placeX);
            final int edge = placeY + size;
            final int top = lens.toViewY(edge);
            final int side = size * Lens.SCALE;
            shapes.fillRectangle(commands, (float) left, (float) top, (float) side, (float) side);
        }
    }

    /**
     * Returns the minimap.
     *
     * @return The minimap.
     */
    Minimap getMinimap()
    {
        return minimap;
    }

    /**
     * Returns the fog of the player of the match shown.
     *
     * @return The fog, {@code null} before the first match.
     */
    Veil getVeil()
    {
        return veil;
    }

    /**
     * Returns the shapes.
     *
     * @return The shapes, {@code null} before the first map shown.
     */
    Shapes getShapes()
    {
        return shapes;
    }

    /**
     * Returns the particles of the world.
     *
     * @return The effects.
     */
    Effects getEffects()
    {
        return effects;
    }
}
