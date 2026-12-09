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

import java.util.List;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.tilemap.TileMapOverview;

/**
 * The minimap (ADR-0272, "Minimap"; REQ-MAP-017, ADR-0282, ADR-0285, ADR-0286): the overview of the layers
 * {@code ground}, {@code water}, {@code mountains} and {@code forest} of the match and of the {@code veil} and the
 * {@code shroud} of the fog of the player over them, one pixel per cell, the mean color of each tile,
 * drawn at scale {@value #SCALE} at {@code (}{@value #X}{@code , }{@value #Y}{@code )}, 128 by 128 pixels, the width of
 * the panel; its texture is updated every {@value #UPDATE_STEPS} steps, four times a second, so that a felled tree
 * shows at the next update.
 *
 * <p>
 * Over it, with {@link Shapes}, what the player sees ({@link Selection#isSeen(Match, int, long)}): each unit as 2 by 2
 * pixels in the color of its side, each building and site as its footprint in that color, the mines explored in gold
 * (grey once caved in); the start of the other side as a frame of its color, known from the start; the view as a white
 * frame, and an alert as a red ring growing for {@value #ALERT_TIME} s where the side is attacked, at most one every
 * {@value #ALERT_PAUSE} s. A left click or a drag on it centers the view on the cell under the pointer; a right click
 * gives the own units selected a move to the middle of that cell.
 * The overview is created when a match is shown and closed with it, on the runtime thread.
 * </p>
 */
final class Minimap
{
    /** Left of the minimap, in pixels of the frame. */
    static final int X = 0;
    /** Top of the minimap, in pixels of the frame. */
    static final int Y = Lens.Y;
    /** Pixels of a side of a cell. */
    static final int SCALE = 2;
    /** Side of the minimap, in pixels. */
    static final int SIZE = Level.SIZE * SCALE;
    /** Steps between two updates of the overview. */
    static final int UPDATE_STEPS = 15;
    /** Time an alert ring grows, in seconds. */
    static final double ALERT_TIME = 1.0;
    /** Shortest time between two alerts, in seconds. */
    static final double ALERT_PAUSE = 10.0;
    /** Layer of the overview, over the frame. */
    static final int MAP_LAYER = View.FRAME_LAYER + 1;
    /** Layer of the marks over the overview. */
    static final int MARK_LAYER = MAP_LAYER + 1;
    /** Color of the side 1. */
    static final int CRIMSON = 0xFFB02424;
    /** Color of the side 2. */
    static final int AZURE = 0xFF3070C8;
    /** Color of a mine. */
    static final int GOLD = 0xFFE8BA48;
    /** Color of a mine caved in. */
    static final int CAVED = 0xFF626068;
    /** Color of the view. */
    static final int VIEW = 0xFFFFFFFF;
    /** Color of an alert. */
    static final int ALERT_COLOR = 0xFFFF4030;
    /** Radius of an alert ring at its start, in pixels. */
    private static final double ALERT_START = 2.0;
    /** Radius an alert ring grows by, in pixels. */
    private static final double ALERT_GROWTH = 10.0;
    /** Height of the view, in meters. */
    private static final double VIEW_HEIGHT = (double) Lens.HEIGHT / Lens.SCALE;
    /** The middle of a cell. */
    private static final double HALF = 0.5;

    /** The overview, while a match is shown. */
    private TileMapOverview overview;
    /** Steps since the last update. */
    private int steps;
    /** {@code true} while a drag that started on the minimap centers the view. */
    private boolean dragging;
    /** Time of the match shown, in seconds. */
    private double time;
    /** Time of the last alert, in seconds. */
    private double alertTime = Double.NEGATIVE_INFINITY;
    /** Horizontal coordinate of the last alert, in meters. */
    private double alertX;
    /** Vertical coordinate of the last alert, in meters. */
    private double alertY;
    /** The column of the start of the other side, known from the start. */
    private int otherX;
    /** The side of the player. */
    private int player = PlayScene.PLAYER;
    /** The row of the start of the other side. */
    private int otherY;

    /**
     * Creates the minimap, closed.
     */
    Minimap()
    {
        super();
    }

    /**
     * Shows the layers of a map and the fog of the player over them: creates their overview, on the runtime thread.
     *
     * @param level The map.
     * @param fog The layers of the fog, opened for the match.
     * @param textures The texture store of the renderer.
     * @param side The side of the player.
     */
    void open(Level level, Veil fog, TextureStore textures, int side)
    {
        close();
        overview = TileMapOverview.create(textures,
                                          List.of(level.getMap(Level.GROUND_LAYER),
                                                  level.getMap(Level.WATER_LAYER),
                                                  level.getMap(Level.MOUNTAINS_LAYER),
                                                  level.getMap(Level.FOREST_LAYER),
                                                  fog.getVeil(),
                                                  fog.getShroud()));
        player = side;
        otherX = level.getStartX(Side.COUNT + 1 - side);
        otherY = level.getStartY(Side.COUNT + 1 - side);
        steps = 0;
        dragging = false;
        time = 0.0;
        alertTime = Double.NEGATIVE_INFINITY;
    }

    /**
     * Closes the overview, on the runtime thread. Idempotent.
     */
    void close()
    {
        if (overview != null)
        {
            overview.close();
            overview = null;
        }
    }

    /**
     * Counts a step: the overview is updated every {@value #UPDATE_STEPS} steps.
     *
     * @param seconds The step, in seconds.
     */
    void step(double seconds)
    {
        time += seconds;
        steps++;
        if (steps >= UPDATE_STEPS)
        {
            steps = 0;
            overview.update();
        }
    }

    /**
     * Shows an alert where the side is attacked, unless one was shown less than {@value #ALERT_PAUSE} s before.
     *
     * @param x The horizontal coordinate of the attack, in meters.
     * @param y The vertical coordinate of the attack, in meters.
     * @return {@code true} if the alert is shown.
     */
    boolean alert(double x, double y)
    {
        final boolean shown = time - alertTime >= ALERT_PAUSE;
        if (shown)
        {
            alertTime = time;
            alertX = x;
            alertY = y;
        }
        return shown;
    }

    /**
     * Tells whether an alert ring is growing.
     *
     * @return {@code true} during the {@value #ALERT_TIME} s after an alert.
     */
    boolean isAlerting()
    {
        return time - alertTime < ALERT_TIME;
    }

    /**
     * Tells whether a point of the frame is on the minimap.
     *
     * @param x The horizontal coordinate, in pixels of the frame.
     * @param y The vertical coordinate, in pixels of the frame, Y down.
     * @return {@code true} if on it.
     */
    static boolean isInside(double x, double y)
    {
        return x >= X && x < X + SIZE && y >= Y && y < Y + SIZE;
    }

    /**
     * Reads the pointer of a step: a left click or a drag that started on the minimap centers the view, a right click
     * on it orders a move of the own units selected.
     *
     * @param controls The input.
     * @param scroll The scroll of the view.
     * @param commands The orders of the player.
     * @param match The match.
     * @param selection The selection.
     */
    void control(Controls controls, Scroll scroll, Commands commands, Match match, Selection selection)
    {
        final double x = controls.getPointerX();
        final double y = controls.getPointerY();
        final boolean inside = controls.isPointerInside() && isInside(x, y);
        dragging = controls.isDown(Controls.CLICK) && (dragging || inside && controls.wasPressed(Controls.CLICK));
        if (dragging)
        {
            scroll.center(getCellX(x) + HALF, getCellY(y) + HALF);
        }
        if (inside && controls.wasPressed(Controls.COMMAND))
        {
            commands.moveTo(match, selection, getCellX(x) + HALF, getCellY(y) + HALF);
        }
    }

    /**
     * Returns the column under a point of the frame, the nearest one when the point is beside the minimap.
     *
     * @param x The horizontal coordinate, in pixels of the frame.
     * @return The column.
     */
    int getCellX(double x)
    {
        final int clamped = (int) Math.clamp(Math.floor(x), X, X + SIZE - 1.0);
        return overview.getCellX(clamped, X, SCALE);
    }

    /**
     * Returns the row under a point of the frame, from the bottom as in the map, the nearest one when the point is
     * beside the minimap.
     *
     * @param y The vertical coordinate, in pixels of the frame, Y down.
     * @return The row.
     */
    int getCellY(double y)
    {
        final int clamped = (int) Math.clamp(Math.floor(y), Y, Y + SIZE - 1.0);
        return overview.getCellY(clamped, Y, SCALE);
    }

    /**
     * Draws the minimap and its marks.
     *
     * @param commands The command buffer, the whole frame as its viewport.
     * @param shapes The shapes of the marks.
     * @param match The match.
     * @param lens The world as the frame shows it, aimed for the frame.
     */
    void render(CommandBuffer commands, Shapes shapes, Match match, Lens lens)
    {
        overview.render(commands, X, Y, SCALE);
        commands.layer(MAP_LAYER);
        shapes.layer(MARK_LAYER).width(1.0F);
        final Board board = match.getBoard();
        final Query mines = board.getMines();
        for (int i = 0; i < mines.getCount(); i++)
        {
            final Mine mine = board.getMine(mines.getId(i));
            if (Selection.isSeen(match, player, mines.getId(i)))
            {
                shapes.color(mine.isCaved() ? CAVED : GOLD);
                footprint(commands, shapes, mine.getCellX(), mine.getCellY(), Mine.SIZE);
            }
        }
        renderStart(commands, shapes);
        final Query buildings = board.getBuildings();
        for (int i = 0; i < buildings.getCount(); i++)
        {
            final long id = buildings.getId(i);
            if (Selection.isSeen(match, player, id))
            {
                final Building building = board.getBuilding(id);
                shapes.color(getColor(building.getSide()));
                footprint(commands, shapes, building.getCellX(), building.getCellY(), building.getKind().getSize());
            }
        }
        final Query units = board.getUnits();
        for (int i = 0; i < units.getCount(); i++)
        {
            final long id = units.getId(i);
            if (Selection.isSeen(match, player, id))
            {
                final int left = toFrameX(board.getPosition(id).getX()) - 1;
                final int top = toFrameY(board.getPosition(id).getY()) - 1;
                shapes.color(getColor(board.getUnit(id).getSide()));
                shapes.fillRectangle(commands, (float) left, (float) top, SCALE, SCALE);
            }
        }
        renderView(commands, shapes, lens);
        renderAlert(commands, shapes);
    }

    /**
     * Draws the start of the other side, known from the start (ADR-0272, "Fog"): a frame of its color around the
     * footprint of its town hall.
     *
     * @param commands The command buffer.
     * @param shapes The shapes of the view.
     */
    private void renderStart(CommandBuffer commands, Shapes shapes)
    {
        final int size = Kind.GREAT_HUT.getSize();
        final int left = X + otherX * SCALE;
        final int top = Y + (Level.SIZE - otherY - size) * SCALE;
        final int side = size * SCALE;
        shapes.color(getColor(Side.COUNT + 1 - player));
        shapes.rectangle(commands, (float) left, (float) top, (float) side, (float) side);
    }

    /**
     * Draws a footprint.
     *
     * @param commands The command buffer.
     * @param shapes The shapes, colored.
     * @param cellX The column of its bottom-left cell.
     * @param cellY The row of its bottom-left cell.
     * @param size Its side, in cells.
     */
    private static void footprint(CommandBuffer commands, Shapes shapes, int cellX, int cellY, int size)
    {
        final int left = X + cellX * SCALE;
        final int top = Y + (Level.SIZE - cellY - size) * SCALE;
        final int side = size * SCALE;
        shapes.fillRectangle(commands, (float) left, (float) top, (float) side, (float) side);
    }

    /**
     * Draws the view as a white frame.
     *
     * @param commands The command buffer.
     * @param shapes The shapes.
     * @param lens The world as the frame shows it.
     */
    private static void renderView(CommandBuffer commands, Shapes shapes, Lens lens)
    {
        final int left = toFrameX(lens.toWorldX(Lens.X));
        final int top = toFrameY(lens.toWorldY(Lens.Y));
        final int width = (int) Math.round(Lens.VIEW * SCALE);
        final int height = (int) Math.round(VIEW_HEIGHT * SCALE);
        shapes.color(VIEW).rectangle(commands, (float) left, (float) top, (float) width, (float) height);
    }

    /**
     * Draws the ring of an alert while it grows.
     *
     * @param commands The command buffer.
     * @param shapes The shapes.
     */
    private void renderAlert(CommandBuffer commands, Shapes shapes)
    {
        if (isAlerting())
        {
            final double radius = ALERT_START + ALERT_GROWTH * ((time - alertTime) / ALERT_TIME);
            final int x = toFrameX(alertX);
            final int y = toFrameY(alertY);
            shapes.color(ALERT_COLOR).circle(commands, (float) x, (float) y, (float) radius);
        }
    }

    /**
     * Returns the color of a side.
     *
     * @param side The side.
     * @return Crimson for the side 1, azure for the side 2.
     */
    static int getColor(int side)
    {
        return side == 1 ? CRIMSON : AZURE;
    }

    /**
     * Returns the horizontal position of a point of the world on the minimap.
     *
     * @param x The horizontal coordinate, in meters.
     * @return The position, in pixels of the frame.
     */
    static int toFrameX(double x)
    {
        return X + (int) Math.floor(x * SCALE);
    }

    /**
     * Returns the vertical position of a point of the world on the minimap.
     *
     * @param y The vertical coordinate, in meters.
     * @return The position, in pixels of the frame, Y down.
     */
    static int toFrameY(double y)
    {
        return Y + (int) Math.floor((Level.SIZE - y) * SCALE);
    }

    /**
     * Returns the overview.
     *
     * @return The overview, {@code null} while closed.
     */
    TileMapOverview getOverview()
    {
        return overview;
    }
}
