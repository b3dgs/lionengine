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
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.showcase.bog.Board;
import com.b3dgs.lionengine.showcase.bog.Body;
import com.b3dgs.lionengine.showcase.bog.Building;
import com.b3dgs.lionengine.showcase.bog.Facing;
import com.b3dgs.lionengine.showcase.bog.Faction;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.Mine;
import com.b3dgs.lionengine.showcase.bog.Shot;
import com.b3dgs.lionengine.showcase.bog.Unit;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws what stands on the map (real-time-strategy.md, "Display" and "Combat"; ADR-0286), only what the player sees
 * ({@link Picking#isSeen(Match, int, long)}): the buildings, the mines, the units and the bodies sorted from the
 * farthest (top) to the nearest by the {@code y} of their base, then the shots.
 *
 * <p>
 * A unit is drawn from its sheet in the colors of its side baked once, the three facings to the left mirrored. A body
 * shows its death first ({@code die}, 4 frames facing down) then {@code body} until it vanishes. A shot flies half a
 * meter above its shadow, the arrow turned to its flight. What is under the pointer has a line around it, green for the
 * player, red for the other side, gold for a mine (ADR-0599).
 * </p>
 */
final class Actors
{
    /** Height of a shot above its shadow, in pixels. */
    static final int FLIGHT = 8;
    /** The ends of the names of the animations of the drawn sides, in the order of {@link Facing#getView()}. */
    private static final String[] VIEWS =
    {
        "down", "downside", "side", "upside", "up"
    };
    /** First frame of the damaged look of the buildings in their sheet. */
    private static final int DAMAGED = 12;
    /** Part of its health under which a building looks damaged. */
    private static final double BATTERED = 0.5;
    /** The first frame of the stages of the sites in the sheet of the buildings. */
    private static final int FIRST_STAGE = 3;
    /** The stages of a site. */
    private static final int STAGES = 3;
    /** The frame of the mine with workers inside. */
    private static final int MINE_LIT = 1;
    /** The frame of the mine caved in. */
    private static final int MINE_CAVED = 2;
    /** Frame of the arrow in the sheet of the shots. */
    private static final int ARROW = 0;
    /** Frame of the sling stone. */
    private static final int STONE = 1;
    /** Frame of the shadow of a shot. */
    private static final int SHADOW = 2;

    /** The command buffer. */
    private final CommandBuffer commands;
    /** The sheets. */
    private final Sprites sprites;
    /** The world as the frame shows it. */
    private final Lens lens;
    /** The animations of the units, by the ordinal of the kind, pose and drawn side. */
    private final Animation[][][] animations;
    /** The deaths of the units, by the ordinal of the kind. */
    private final Animation[] deaths;
    /** The bodies of the units, by the ordinal of the kind. */
    private final Animation[] bodies;
    /** The line around what is under the pointer, by what it is: own, of the other side, a mine. */
    private final Material[] lines =
    {
        GameShader.OUTLINE.createMaterial(Paint.GREEN),
        GameShader.OUTLINE.createMaterial(Paint.RED),
        GameShader.OUTLINE.createMaterial(Minimap.GOLD)
    };
    /** The objects of the frame, sorted from the farthest to the nearest. */
    private long[] sortedIds = new long[Board.CAPACITY];
    /** The height of the base of each sorted object, in meters. */
    private double[] heights = new double[Board.CAPACITY];
    /** Count of sorted objects. */
    private int count;

    /**
     * Creates the drawing: reads the animations of the units, so that a frame looks none up by its name.
     *
     * @param commands The command buffer.
     * @param sprites The sheets.
     * @param lens The world as the frame shows it.
     */
    Actors(CommandBuffer commands, Sprites sprites, Lens lens)
    {
        this.commands = commands;
        this.sprites = sprites;
        this.lens = lens;
        final Kind[] kinds = Kind.values();
        animations = new Animation[kinds.length][][];
        deaths = new Animation[kinds.length];
        bodies = new Animation[kinds.length];
        for (final Kind kind : kinds)
        {
            if (kind.isUnit())
            {
                final SpriteSheet sheet = sprites.getUnit(kind);
                animations[kind.ordinal()] = readAnimations(kind, sheet);
                deaths[kind.ordinal()] = sheet.getAnimation("die");
                bodies[kind.ordinal()] = sheet.getAnimation("body");
            }
        }
    }

    /**
     * Reads the animations of a unit.
     *
     * @param kind The kind of the unit.
     * @param sheet Its sheet.
     * @return The animations, by pose and drawn side, {@code null} for a pose it does not have.
     */
    private static Animation[][] readAnimations(Kind kind, SpriteSheet sheet)
    {
        final Animation[][] read = new Animation[Poses.NAMES.size()][VIEWS.length];
        for (int pose = 0; pose < read.length; pose++)
        {
            for (int view = 0; view < VIEWS.length && Poses.has(kind, pose); view++)
            {
                read[pose][view] = sheet.getAnimation(Poses.NAMES.get(pose) + VIEWS[view]);
            }
        }
        return read;
    }

    /**
     * Draws the objects of a frame, then the shots.
     *
     * @param match The match.
     * @param hovered The object under the pointer, {@link Board#NONE} for none.
     * @param alpha The presentation factor of the frame.
     */
    void render(Match match, long hovered, double alpha)
    {
        final Board board = match.getBoard();
        count = 0;
        sort(match, board.getBuildings(), alpha);
        sort(match, board.getMines(), alpha);
        sort(match, board.getUnits(), alpha);
        sort(match, board.getBodies(), alpha);
        for (int i = 0; i < count; i++)
        {
            render(board, sortedIds[i], alpha);
            if (sortedIds[i] == hovered && !board.isBody(hovered))
            {
                commands.material(getLine(board, match.getPlayer(), hovered));
            }
        }
        renderShots(match, alpha);
    }

    /**
     * Returns the line around an object under the pointer.
     *
     * @param board The objects.
     * @param player The side of the player.
     * @param id The object.
     * @return The material.
     */
    private Material getLine(Board board, int player, long id)
    {
        final int line;
        if (board.isMine(id))
        {
            line = 2;
        }
        else
        {
            line = board.getSideOf(id) == player ? 0 : 1;
        }
        return lines[line];
    }

    /**
     * Sorts objects the player sees among those of the frame.
     *
     * @param match The match.
     * @param objects The objects.
     * @param alpha The presentation factor of the frame.
     */
    private void sort(Match match, Query objects, double alpha)
    {
        for (int i = 0; i < objects.getCount(); i++)
        {
            final long id = objects.getId(i);
            if (Picking.isSeen(match, match.getPlayer(), id))
            {
                insert(id, getBase(match.getBoard(), id, alpha));
            }
        }
    }

    /**
     * Returns the height of the base of an object, which sorts it.
     *
     * @param board The objects.
     * @param id The object.
     * @param alpha The presentation factor of the frame.
     * @return The height, in meters.
     */
    private static double getBase(Board board, long id, double alpha)
    {
        final double base;
        if (board.isBuilding(id))
        {
            base = board.getBuilding(id).getCellY();
        }
        else if (board.isMine(id))
        {
            base = board.getMine(id).getCellY();
        }
        else
        {
            final Transformable position = board.getPosition(id);
            base = board.isUnit(id) ? position.getY(alpha)
                                    : position.getY();
        }
        return base;
    }

    /**
     * Inserts an object in the sorted objects of the frame.
     *
     * @param id The object.
     * @param height The height of its base, in meters.
     */
    private void insert(long id, double height)
    {
        if (count == sortedIds.length)
        {
            final long[] grownIds = new long[count * 2];
            final double[] grownHeights = new double[count * 2];
            System.arraycopy(sortedIds, 0, grownIds, 0, count);
            System.arraycopy(heights, 0, grownHeights, 0, count);
            sortedIds = grownIds;
            heights = grownHeights;
        }
        int index = count;
        while (index > 0 && heights[index - 1] < height)
        {
            heights[index] = heights[index - 1];
            sortedIds[index] = sortedIds[index - 1];
            index--;
        }
        heights[index] = height;
        sortedIds[index] = id;
        count++;
    }

    /**
     * Draws a building, a mine, a unit or a body.
     *
     * @param board The objects.
     * @param id The object.
     * @param alpha The presentation factor of the frame.
     */
    private void render(Board board, long id, double alpha)
    {
        if (board.isUnit(id))
        {
            renderUnit(board.getUnit(id), board.getPosition(id), alpha);
        }
        else if (board.isBody(id))
        {
            renderBody(board.getBody(id), board.getPosition(id));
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
     * @param cell The cell.
     * @param cellX The column of the bottom-left cell of the footprint.
     * @param cellY The row of the bottom-left cell of the footprint.
     */
    private void renderFootprint(SpriteSheet sheet, Image image, int cell, int cellX, int cellY)
    {
        final int left = lens.toViewX(cellX);
        final int top = lens.toViewY(cellY) - sheet.getCellHeight();
        sheet.draw(commands, cell, image).position((float) left, (float) top).layer(Paint.ACTOR_LAYER);
    }

    /**
     * Draws a unit in the colors of its side, its feet at its position.
     *
     * @param unit The unit.
     * @param position Its position.
     * @param alpha The presentation factor of the frame.
     */
    private void renderUnit(Unit unit, Transformable position, double alpha)
    {
        final int pose = Poses.of(unit);
        final Animation animation = animations[unit.getKind().ordinal()][pose][unit.getFacing().getView()];
        final int cell;
        if (pose == Poses.ATTACK)
        {
            // The frames of the blow spread over the time of the attack of the unit.
            cell = animation.getFrameAtProgress(unit.getFight().getTime() / unit.getKind().getAttackTime());
        }
        else
        {
            cell = animation.getFrameAt(unit.getPoseTime());
        }
        final int x = lens.toViewX(position, alpha);
        final int y = lens.toViewY(position, alpha);
        renderFigure(unit.getKind(), unit.getSide(), unit.getFacing(), cell, x, y);
    }

    /**
     * Draws a body: its death, then the body.
     *
     * @param body The body.
     * @param position Its position.
     */
    private void renderBody(Body body, Transformable position)
    {
        final Animation death = deaths[body.getKind().ordinal()];
        final int cell = body.getTime() < death.getDuration() ? death.getFrameAt(body.getTime())
                                                              : bodies[body.getKind().ordinal()].getFrame(0);
        final int x = lens.toViewX(position.getX());
        final int y = lens.toViewY(position.getY());
        renderFigure(body.getKind(), body.getSide(), body.getFacing(), cell, x, y);
    }

    /**
     * Draws a cell of a unit in the colors of its side, turned to its facing.
     *
     * @param kind The kind of the unit.
     * @param side Its side.
     * @param facing Its facing.
     * @param cell The cell.
     * @param x The horizontal position of its feet, in pixels of the view.
     * @param y The vertical position of its feet, in pixels of the view.
     */
    private void renderFigure(Kind kind, int side, Facing facing, int cell, int x, int y)
    {
        final SpriteSheet sheet = sprites.getUnit(kind);
        sheet.draw(commands, cell, sprites.getUnitImage(kind, side))
               .position((float) x, (float) y)
               .pivot((float) sheet.getPivotX(), (float) sheet.getPivotY())
               .scale(facing.isMirrored() ? -1.0F : 1.0F, 1.0F)
               .layer(Paint.ACTOR_LAYER);
    }

    /**
     * Draws the shots the player sees: the shadow on the ground, the shot above it.
     *
     * @param match The match.
     * @param alpha The presentation factor of the frame.
     */
    private void renderShots(Match match, double alpha)
    {
        final Board board = match.getBoard();
        final Query shots = board.getShots();
        for (int i = 0; i < shots.getCount(); i++)
        {
            final long id = shots.getId(i);
            if (Picking.isSeen(match, match.getPlayer(), id))
            {
                final Shot shot = board.getShot(id);
                final Transformable position = board.getPosition(id);
                final int x = lens.toViewX(position, alpha);
                final int y = lens.toViewY(position, alpha);
                renderShot(SHADOW, x, y);
                final double angle = Math.toDegrees(Math.atan2(shot.getAimY() - position.getY(),
                                                               shot.getAimX() - position.getX()));
                renderShot(shot.isArrow() ? ARROW : STONE, x, y - FLIGHT).rotation((float) angle);
            }
        }
    }

    /**
     * Adds a cell of the sheet of the shots centered on a point.
     *
     * @param cell The cell.
     * @param x The horizontal coordinate of the point, in pixels of the view.
     * @param y The vertical coordinate of the point, in pixels of the view.
     * @return The command buffer, to set the rotation.
     */
    private CommandBuffer renderShot(int cell, int x, int y)
    {
        final SpriteSheet sheet = sprites.getShots();
        return sheet.draw(commands, cell)
                    .position((float) x, (float) y)
                    .pivot((float) sheet.getPivotX(), (float) sheet.getPivotY())
                    .layer(Paint.ACTOR_LAYER);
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
            final boolean battered = building.getHealth() < building.getKind().getHealth() * BATTERED;
            shown = battered ? DAMAGED + frame : frame;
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
}
