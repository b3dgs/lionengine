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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.tilemap.TileMapChunks;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws a match (ADR-0272, "Presentation and camera"): the world through a viewport of the command buffer, then the
 * bands of the top bar and the side panel, filled with a plain dark color until the panel of batch 3.
 *
 * <p>
 * In order: the ground, the mountains and the forest from cached chunks (REQ-MAP-005), the water drawn each frame for
 * its animation, the selection marks, the buildings, the mines and the units sorted from the farthest (top) to the
 * nearest by the {@code y} of their base, then the health bars of what is selected or hovered and the selection box.
 * Every sprite is placed from the pixel rectangle of the camera, as the tiles. A unit is drawn from its sheet in the
 * colors of its side baked once, the three facings to the left mirrored. The view only reads the world.
 * </p>
 */
final class View
{
    /** Layer of the ground. */
    static final int GROUND_LAYER = 1;
    /** Layer of the water. */
    static final int WATER_LAYER = 2;
    /** Layer of the mountains. */
    static final int MOUNTAINS_LAYER = 3;
    /** Layer of the forest. */
    static final int FOREST_LAYER = 4;
    /** Layer of the selection marks. */
    static final int MARK_LAYER = 5;
    /** Layer of the buildings, the mines and the units. */
    static final int ACTOR_LAYER = 6;
    /** Layer of the health bars and the selection box. */
    static final int BAR_LAYER = 7;
    /** Layer of the bands of the top bar and the panel. */
    static final int FRAME_LAYER = 8;
    /** Color of the bands. */
    static final int BAND = 0xFF17151B;
    /** Color of the edges of the bands. */
    static final int EDGE = 0xFF3B3441;
    /** Color of the selection box and of a whole health bar. */
    static final int GREEN = 0xFF56DC56;
    /** Color of a health bar above a quarter. */
    static final int YELLOW = 0xFFF0D040;
    /** Color of a health bar below a quarter. */
    static final int RED = 0xFFE04034;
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
        GROUND_LAYER, WATER_LAYER, MOUNTAINS_LAYER, FOREST_LAYER
    };
    /** The ends of the names of the animations of the drawn sides, in the order of {@link Facing#getView()}. */
    private static final String[] VIEWS =
    {
        "down", "downside", "side", "upside", "up"
    };
    /** The poses: standing, walking. */
    private static final String[] POSES =
    {
        "idle-", "walk-", "carrywood-", "carrygold-", "strike-", "build-"
    };
    /** The poses of a unit that is not a worker: idle and walk. */
    private static final int SOLDIER_POSES = 2;
    /** The first frame of the stages of the sites in the sheet of the buildings. */
    private static final int FIRST_STAGE = 3;
    /** The stages of a site. */
    private static final int STAGES = 3;
    /** The height drawn of each building, by its frame: town hall, farm, barracks, in pixels. */
    private static final int[] DRAWN =
    {
        64, 40, 56
    };
    /** The mark row of a building of 2 by 2 cells. */
    private static final int SMALL_ROW = 1;
    /** The frame of the mine with workers inside. */
    private static final int MINE_LIT = 1;
    /** The frame of the mine caved in. */
    private static final int MINE_CAVED = 2;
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
    /** Health of a bar shown green, in parts of the whole. */
    private static final double HEALTHY = 0.5;
    /** Health of a bar shown yellow, in parts of the whole. */
    private static final double HURT = 0.25;

    /**
     * Returns the cell an animation shows after a time.
     *
     * @param animation The animation.
     * @param time The time since its start, in seconds.
     * @return The cell: an animation that does not loop keeps its last one.
     */
    static int frame(Animation animation, double time)
    {
        final int frames = animation.getFrameCount();
        final int index = (int) (Math.max(0.0, time) / animation.getFrameDuration(0));
        final boolean loop = animation.getLoop() == AnimationLoop.LOOP;
        return animation.getFrame(loop ? index % frames : Math.min(index, frames - 1));
    }

    /** The command buffer. */
    private final CommandBuffer commands;
    /** The sheets. */
    private final Sprites sprites;
    /** The world as the frame shows it. */
    private final Lens lens = new Lens();
    /** The viewport of the world. */
    private final Viewport viewport = new Viewport(Lens.X, Lens.Y, Lens.WIDTH, Lens.HEIGHT);
    /** The animations of the units, by kind, pose and drawn side. */
    private final Animation[] animations;
    /** The chunks of the layers drawn from chunks, by the index of the map, while a match is shown. */
    private final TileMapChunks[] chunks = new TileMapChunks[Level.NAMES.size()];
    /** The particles of the world. */
    private final Effects effects;
    /** The resources bar and the messages. */
    private final Hud hud = new Hud();
    /** The building placed under the pointer, {@code null} if none. */
    private Kind placing;
    /** The column of the bottom-left cell of the footprint placed. */
    private int placeX;
    /** The row of the bottom-left cell of the footprint placed. */
    private int placeY;
    /** The objects of the frame, sorted from the farthest to the nearest. */
    private long[] actors = new long[Board.CAPACITY];
    /** The height of the base of each sorted object, in meters. */
    private double[] heights = new double[Board.CAPACITY];
    /** Count of sorted objects. */
    private int count;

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
        final Kind[] kinds = Kind.values();
        animations = new Animation[kinds.length * POSES.length * VIEWS.length];
        for (final Kind kind : kinds)
        {
            if (kind.isUnit())
            {
                readAnimations(kind);
            }
        }
    }

    /**
     * Reads the animations of a unit, by pose and drawn side, so that a frame looks none up by its name.
     *
     * @param kind The kind of the unit.
     */
    private void readAnimations(Kind kind)
    {
        final SpriteSheet sheet = sprites.getUnit(kind);
        final int poses = kind.isWorker() ? POSES.length : SOLDIER_POSES;
        for (int pose = 0; pose < poses; pose++)
        {
            for (int view = 0; view < VIEWS.length; view++)
            {
                final String name = POSES[pose] + VIEWS[view];
                animations[(kind.ordinal() * POSES.length + pose) * VIEWS.length + view] = sheet.getAnimation(name);
            }
        }
    }

    /**
     * Shows a map: sets the layers of its maps and creates the chunks of its layers, on the runtime thread.
     *
     * @param level The map.
     * @param textures The texture store of the renderer.
     */
    void open(Level level, TextureStore textures)
    {
        close();
        for (int layer = 0; layer < LAYERS.length; layer++)
        {
            level.getMap(layer).setLayer(LAYERS[layer]);
        }
        for (final int layer : CHUNKED)
        {
            chunks[layer] = TileMapChunks.create(level.getMap(layer), textures, CHUNK, MAX_CHUNKS);
        }
    }

    /**
     * Closes the chunks, on the runtime thread.
     */
    void close()
    {
        for (int layer = 0; layer < chunks.length; layer++)
        {
            if (chunks[layer] != null)
            {
                chunks[layer].close();
                chunks[layer] = null;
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
     * Draws a frame of a match, the lens aimed by the caller.
     *
     * @param match The match.
     * @param selection The selection of the player.
     * @param shapes The shapes of the bars, the box and the bands.
     * @param alpha The presentation factor of the frame.
     */
    void render(Match match, Selection selection, Shapes shapes, double alpha)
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
        sort(match, alpha);
        for (int i = 0; i < count; i++)
        {
            renderActor(match, actors[i], alpha);
        }
        effects.render(commands, lens, alpha);
        renderPlacing(match, shapes);
        for (int i = 0; i < selection.size(); i++)
        {
            renderBar(match, selection.get(i), shapes, alpha);
        }
        if (selection.getHovered() != Selection.NONE && !selection.contains(selection.getHovered()))
        {
            renderBar(match, selection.getHovered(), shapes, alpha);
        }
        commands.resetViewport();
        if (selection.isDragging())
        {
            shapes.color(GREEN).width(1.0F).layer(BAR_LAYER);
            final int left = (int) Math.floor(selection.getBoxLeft());
            final int top = (int) Math.floor(selection.getBoxTop());
            final int width = (int) Math.floor(selection.getBoxWidth()) + 1;
            final int height = (int) Math.floor(selection.getBoxHeight()) + 1;
            shapes.rectangle(commands, (float) left, (float) top, (float) width, (float) height);
        }
        renderBands(shapes, commands);
    }

    /**
     * Draws the bands of the top bar and the side panel, plain until the panel of batch 3.
     *
     * @param shapes The shapes.
     * @param commands The command buffer, the whole frame as its viewport.
     */
    static void renderBands(Shapes shapes, CommandBuffer commands)
    {
        shapes.color(BAND).layer(FRAME_LAYER);
        shapes.fillRectangle(commands, 0.0F, 0.0F, Game.WIDTH, Lens.Y);
        shapes.fillRectangle(commands, 0.0F, Lens.Y, Lens.X, Lens.HEIGHT);
        final int edgeY = Lens.Y - 1;
        final int edgeX = Lens.X - 1;
        shapes.color(EDGE);
        shapes.fillRectangle(commands, 0.0F, (float) edgeY, Game.WIDTH, 1.0F);
        shapes.fillRectangle(commands, (float) edgeX, Lens.Y, 1.0F, Lens.HEIGHT);
    }

    /**
     * Sorts the buildings, the mines and the units from the farthest to the nearest by the {@code y} of their base.
     *
     * @param match The match.
     * @param alpha The presentation factor of the frame.
     */
    private void sort(Match match, double alpha)
    {
        count = 0;
        final Board board = match.getBoard();
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            if (Selection.isShown(board, buildings.getId(i)))
            {
                insert(buildings.getId(i), board.getBuilding(buildings.getId(i)).getCellY());
            }
        }
        final Query mines = board.getMines();
        for (int i = 0; i < mines.getCount(); i++)
        {
            insert(mines.getId(i), board.getMine(mines.getId(i)).getCellY());
        }
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final Transformable position = board.getPosition(units.getId(i));
            if (Selection.isShown(board, units.getId(i)))
            {
                insert(units.getId(i), interpolate(position.getPreviousY(), position.getY(), alpha));
            }
        }
    }

    /**
     * Inserts an object in the sorted objects of the frame.
     *
     * @param id The object.
     * @param height The height of its base, in meters.
     */
    private void insert(long id, double height)
    {
        if (count == actors.length)
        {
            final long[] grownActors = new long[count * 2];
            final double[] grownHeights = new double[count * 2];
            System.arraycopy(actors, 0, grownActors, 0, count);
            System.arraycopy(heights, 0, grownHeights, 0, count);
            actors = grownActors;
            heights = grownHeights;
        }
        int index = count;
        while (index > 0 && heights[index - 1] < height)
        {
            heights[index] = heights[index - 1];
            actors[index] = actors[index - 1];
            index--;
        }
        heights[index] = height;
        actors[index] = id;
        count++;
    }

    /**
     * Returns a coordinate between two steps.
     *
     * @param previous The coordinate at the previous step.
     * @param current The coordinate at the current step.
     * @param alpha The presentation factor of the frame.
     * @return The coordinate shown.
     */
    private static double interpolate(double previous, double current, double alpha)
    {
        return previous + (current - previous) * alpha;
    }

    /**
     * Draws a building, a mine or a unit.
     *
     * @param match The match.
     * @param id The object.
     * @param alpha The presentation factor of the frame.
     */
    private void renderActor(Match match, long id, double alpha)
    {
        final Board board = match.getBoard();
        if (board.isUnit(id))
        {
            renderUnit(board, id, alpha);
        }
        else if (board.isBuilding(id))
        {
            final Building building = board.getBuilding(id);
            final Faction faction = building.getKind().getFaction();
            renderFootprint(sprites.getBuildings(faction),
                            sprites.getBuildingImage(faction, building.getSide()),
                            getFrame(building),
                            building.getCellX(),
                            building.getCellY());
        }
        else
        {
            final Mine mine = board.getMine(id);
            final SpriteSheet sheet = sprites.getMine();
            renderFootprint(sheet, sheet.getImage(), getFrame(mine), mine.getCellX(), mine.getCellY());
        }
    }

    /**
     * Draws a cell of a sheet over a footprint, its bottom on the bottom of the footprint.
     *
     * @param sheet The sheet.
     * @param image The image drawn, laid out as the sheet.
     * @param frame The cell.
     * @param cellX The column of the bottom-left cell of the footprint.
     * @param cellY The row of the bottom-left cell of the footprint.
     */
    private void renderFootprint(SpriteSheet sheet, Image image, int frame, int cellX, int cellY)
    {
        final Image laid = sheet.getImage();
        final int left = lens.toViewX(cellX);
        final int top = lens.toViewY(cellY) - sheet.getCellHeight();
        commands.add(image.getTexture(),
                     sheet.getCellX(frame) - laid.getTextureX() + image.getTextureX(),
                     sheet.getCellY(frame) - laid.getTextureY() + image.getTextureY(),
                     sheet.getCellWidth(),
                     sheet.getCellHeight())
                .position((float) left, (float) top)
                .layer(ACTOR_LAYER);
    }

    /**
     * Draws a unit in the colors of its side, its feet at its position.
     *
     * @param board The objects.
     * @param id The unit.
     * @param alpha The presentation factor of the frame.
     */
    private void renderUnit(Board board, long id, double alpha)
    {
        final Unit unit = board.getUnit(id);
        final Kind kind = unit.getKind();
        final SpriteSheet sheet = sprites.getUnit(kind);
        final Image image = sprites.getUnitImage(kind, unit.getSide());
        final Image laid = sheet.getImage();
        final Facing facing = unit.getFacing();
        final int pose = Poses.of(unit);
        final Animation animation = animations[(kind.ordinal() * POSES.length + pose) * VIEWS.length
                                               + facing.getView()];
        final int cell = frame(animation, unit.getPoseTime());
        final Transformable position = board.getPosition(id);
        final int x = lens.toViewX(interpolate(position.getPreviousX(), position.getX(), alpha));
        final int y = lens.toViewY(interpolate(position.getPreviousY(), position.getY(), alpha));
        commands.add(image.getTexture(),
                     sheet.getCellX(cell) - laid.getTextureX() + image.getTextureX(),
                     sheet.getCellY(cell) - laid.getTextureY() + image.getTextureY(),
                     sheet.getCellWidth(),
                     sheet.getCellHeight())
                .position((float) x, (float) y)
                .pivot((float) sheet.getPivotX(), (float) sheet.getPivotY())
                .scale(facing.isMirrored() ? -1.0F : 1.0F, 1.0F)
                .layer(ACTOR_LAYER);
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
        final int cell = getMarkRow(board, id) * COLUMNS + getMarkColumn(board, id);
        final double x = unit ? interpolate(position.getPreviousX(), position.getX(), alpha) : position.getX();
        final double y = unit ? interpolate(position.getPreviousY(), position.getY(), alpha) : position.getY() - HALF;
        final SpriteSheet marks = sprites.getMarks();
        final int viewX = lens.toViewX(x);
        final int viewY = lens.toViewY(y);
        commands.add(marks.getImage().getTexture(),
                     marks.getCellX(cell),
                     marks.getCellY(cell),
                     marks.getCellWidth(),
                     marks.getCellHeight())
                .position((float) viewX, (float) viewY)
                .pivot((float) (marks.getCellWidth() * HALF), (float) (marks.getCellHeight() * HALF))
                .layer(MARK_LAYER);
    }

    /**
     * Returns the column of the mark of an object.
     *
     * @param board The objects.
     * @param id The unit, the building or the mine.
     * @return {@link #OWN} for the player's own, {@link #OTHER} for another side's, {@link #MINE} for a mine.
     */
    private static int getMarkColumn(Board board, long id)
    {
        final int side;
        if (board.isUnit(id))
        {
            side = board.getUnit(id).getSide();
        }
        else
        {
            side = board.isBuilding(id) ? board.getBuilding(id).getSide() : 0;
        }
        final int column;
        if (side == 0)
        {
            column = MINE;
        }
        else
        {
            column = side == PlayScene.PLAYER ? OWN : OTHER;
        }
        return column;
    }

    /**
     * Draws the health bar of a unit or a building.
     *
     * @param match The match.
     * @param id The object.
     * @param shapes The shapes.
     * @param alpha The presentation factor of the frame.
     */
    private void renderBar(Match match, long id, Shapes shapes, double alpha)
    {
        final Board board = match.getBoard();
        if (board.isUnit(id))
        {
            final Unit unit = board.getUnit(id);
            final Transformable position = board.getPosition(id);
            final int left = lens.toViewX(interpolate(position.getPreviousX(), position.getX(), alpha)) - BAR_WIDTH / 2;
            final int top = lens.toViewY(interpolate(position.getPreviousY(), position.getY(), alpha)) - UNIT_BAR;
            renderBar(shapes, left, top, unit.getHealth() / (double) unit.getKind().getHealth());
        }
        else if (board.isBuilding(id))
        {
            final Building building = board.getBuilding(id);
            final int height = DRAWN[building.getKind().getFrame()];
            final int left = lens.toViewX(board.getPosition(id).getX()) - BAR_WIDTH / 2;
            final int top = lens.toViewY(building.getCellY()) - height - BUILDING_BAR;
            renderBar(shapes, left, top, building.getHealth() / (double) building.getKind().getHealth());
        }
    }

    /**
     * Draws a health bar: green above half, yellow above a quarter, red below.
     *
     * @param shapes The shapes.
     * @param left The left edge, in pixels of the viewport.
     * @param top The top edge, in pixels of the viewport.
     * @param part The health left, in parts of the whole.
     */
    private void renderBar(Shapes shapes, int left, int top, double part)
    {
        final int color;
        if (part > HEALTHY)
        {
            color = GREEN;
        }
        else
        {
            color = part > HURT ? YELLOW : RED;
        }
        shapes.color(BAR_BACK).layer(BAR_LAYER);
        shapes.fillRectangle(commands, (float) left, (float) top, BAR_WIDTH, BAR_HEIGHT);
        final int filled = (int) Math.ceil(BAR_WIDTH * part);
        shapes.color(color).fillRectangle(commands, (float) left, (float) top, (float) filled, BAR_HEIGHT);
    }

    /**
     * Returns the frame of a building: complete, or the stage of its site by its progress.
     *
     * @param building The building, a site or complete.
     * @return The frame in the sheet of its faction.
     */
    static int getFrame(Building building)
    {
        final int frame = building.getKind().getFrame();
        final int shown;
        if (building.isComplete())
        {
            shown = frame;
        }
        else
        {
            final int stage = Math.min(STAGES - 1, (int) (building.getProgress() * STAGES));
            shown = FIRST_STAGE + frame * STAGES + stage;
        }
        return shown;
    }

    /**
     * Returns the frame of a mine: caved in, lit with workers inside, or still.
     *
     * @param mine The mine.
     * @return The frame.
     */
    static int getFrame(Mine mine)
    {
        final int frame;
        if (mine.isCaved())
        {
            frame = MINE_CAVED;
        }
        else
        {
            frame = mine.getInside() > 0 ? MINE_LIT : 0;
        }
        return frame;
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
     * @param shapes The shapes.
     */
    private void renderPlacing(Match match, Shapes shapes)
    {
        if (placing != null)
        {
            final int size = placing.getSize();
            shapes.color(match.canBuild(placing, placeX, placeY) ? PLACE_OK : PLACE_NO).layer(BAR_LAYER);
            final int left = lens.toViewX(placeX);
            final int edge = placeY + size;
            final int top = lens.toViewY(edge);
            final int side = size * Lens.SCALE;
            shapes.fillRectangle(commands, (float) left, (float) top, (float) side, (float) side);
        }
    }

    /**
     * Returns the resources bar and the messages.
     *
     * @return The bar.
     */
    Hud getHud()
    {
        return hud;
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
