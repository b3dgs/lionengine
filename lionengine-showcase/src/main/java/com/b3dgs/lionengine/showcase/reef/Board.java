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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws a round through the camera: the floor of the maze, its walls as a {@link TileMap}, the pearls and the sea
 * stars, the jellies, the puffers and the points won, at the positions interpolated between the last two steps.
 *
 * <p>
 * The walls are the 16 tiles of the walls sheet, one per set of wall neighbors (bit {@code 1} north, {@code 2} east,
 * {@code 4} south, {@code 8} west), so each wall joins its neighbors; the door is tile {@value #DOOR}. The map is
 * filled again when the maze changes, and drawn from the pixel rectangle of the camera, so it shakes with it. A puffer
 * faces its direction (turned a quarter for up and down, mirrored for left), puffed up during the power of a sea star,
 * and bursts when caught. A jelly pulses in its color, its eyes looking where it goes; scared, it turns blue and blinks
 * at the end of the power; eaten, only its eyes go home. A jelly of a player shows its label above it.
 * </p>
 */
final class Board
{
    /** Layer of the floor. */
    static final int FLOOR_LAYER = 2;
    /** Layer of the walls. */
    static final int WALL_LAYER = 3;
    /** Layer of the pearls and the sea stars. */
    static final int ITEM_LAYER = 4;
    /** Layer of the jellies. */
    static final int HUNTER_LAYER = 5;
    /** Layer of the puffers. */
    static final int ACTOR_LAYER = 6;
    /** Layer of the eyes of the jellies. */
    static final int EYES_LAYER = 7;
    /** Tile of the door. */
    static final int DOOR = 16;
    /** Color of player 1. */
    static final int PLAYER1 = MenuScene.GOLD;
    /** Color of player 2. */
    static final int PLAYER2 = 0xFF8CFF96;

    /** Bit of a wall above. */
    private static final int NORTH = 1;
    /** Bit of a wall on the right. */
    private static final int EAST = 2;
    /** Bit of a wall below. */
    private static final int SOUTH = 4;
    /** Bit of a wall on the left. */
    private static final int WEST = 8;
    /** Frames per animation row. */
    private static final int FRAMES = 4;
    /** Rows per puffer colors: swimming, puffed up, caught. */
    private static final int PUFF_ROWS = 3;
    /** Row of the scared jelly. */
    private static final int SCARED_ROW = 1;
    /** Row of the eyes. */
    private static final int EYES_ROW = 2;
    /** Row of the sea star. */
    private static final int STAR_ROW = 1;
    /** Tint of a scared jelly. */
    private static final int SCARED = 0xFF5A78FF;
    /** Tint of the floor when a level is cleared. */
    private static final int CLEARED = 0xFF70FFF0;
    /** Blinks per second. */
    private static final double BLINK = 8.0;
    /** Bob of a jelly in the house, in meters. */
    private static final double BOB = 0.15;
    /** Speed of the bob. */
    private static final double BOB_SPEED = 4.0;
    /** Rotation of a puffer facing up, in degrees. */
    private static final float UP = 90.0F;
    /** Height of a label above a jelly, in pixels. */
    private static final int LABEL_RISE = 18;
    /** Height of a popup above its actor at its start, in pixels. */
    private static final int POPUP_RISE = 12;
    /** Rise of a popup over its life, in pixels. */
    private static final int POPUP_FLOAT = 10;
    /** Keys of the texts of the labels of the players. */
    private static final String[] LABELS =
    {
        "board.p1", "board.p2"
    };

    /** Images. */
    private final Assets assets;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Text drawer. */
    private final GameText text;
    /** The texts of the game. */
    private final GameStrings strings;
    /** Background, for the animation time. */
    private final Backdrop backdrop;
    /** Walls of the maze shown. */
    private final TileMap map;
    /** Maze shown, {@code null} before the first. */
    private Maze shown;

    /**
     * Creates the board.
     *
     * @param game The game.
     */
    Board(Game game)
    {
        assets = game.getAssets();
        text = game.getText();
        strings = game.getStrings();
        backdrop = game.getBackdrop();
        map = assets.getWalls();
        map.setLayer(WALL_LAYER);
        commands = game.getCommands();
    }

    /**
     * Draws a round.
     *
     * @param round The round.
     * @param camera The camera.
     * @param alpha The presentation factor of the loop, in {@code [0, 1]}.
     */
    void render(Round round, Camera camera, double alpha)
    {
        if (round.getMaze() != shown)
        {
            build(round.getMaze());
        }
        final ViewTransform view = camera.getViewTransform(alpha);
        final Image floor = assets.getFloor();
        final boolean blink = round.getState() == RoundState.CLEARED && isBlinking();
        commands.add(floor.getTexture(), 0, 0, floor.getWidth(), floor.getHeight())
                .position((float) view.toScreenX(0.0), (float) view.toScreenY(Maze.HEIGHT))
                .tint(blink ? CLEARED : CommandBuffer.NO_TINT)
                .layer(FLOOR_LAYER);
        map.render(commands, camera.getPixelX(alpha), camera.getPixelY(alpha), Game.WIDTH, Game.HEIGHT);
        renderItems(round, view);
        renderHunters(round, view, alpha);
        renderEaters(round, view, alpha);
        final Popups popups = round.getPopups();
        for (int i = 0; i < Popups.COUNT; i++)
        {
            final double life = popups.getTime(i);
            if (life > 0.0)
            {
                final double rise = POPUP_RISE + (1.0 - life / Tuning.POPUP_TIME) * POPUP_FLOAT;
                text.drawNumber(popups.getPoints(i),
                                view.toScreenX(popups.getX(i)),
                                view.toScreenY(popups.getY(i)) - rise,
                                1,
                                MenuScene.WHITE);
            }
        }
    }

    /**
     * Fills the walls of a maze.
     *
     * @param maze The maze.
     */
    private void build(Maze maze)
    {
        for (int y = 0; y < Maze.HEIGHT; y++)
        {
            for (int x = 0; x < Maze.WIDTH; x++)
            {
                if (maze.isWall(x, y))
                {
                    map.set(x, y, getWallTile(maze, x, y));
                }
                else if (maze.isDoor(Maze.tile(x, y)))
                {
                    map.set(x, y, DOOR);
                }
                else
                {
                    map.clear(x, y);
                }
            }
        }
        shown = maze;
    }

    /**
     * Returns the wall tile joining the walls around a position.
     *
     * @param maze The maze.
     * @param x The column.
     * @param y The row, from the bottom.
     * @return The tile.
     */
    private static int getWallTile(Maze maze, int x, int y)
    {
        int tile = maze.isWall(x, y + 1) ? NORTH : 0;
        tile |= maze.isWall(x + 1, y) ? EAST : 0;
        tile |= maze.isWall(x, y - 1) ? SOUTH : 0;
        return tile | (maze.isWall(x - 1, y) ? WEST : 0);
    }

    /**
     * Tells whether a blinking drawing is lit at this frame.
     *
     * @return {@code true} half of the time.
     */
    private boolean isBlinking()
    {
        return (int) (backdrop.getTime() * BLINK) % 2 == 0;
    }

    /**
     * Draws the pearls and the sea stars.
     *
     * @param round The round.
     * @param view The view of the frame.
     */
    private void renderItems(Round round, ViewTransform view)
    {
        final SpriteSheet items = assets.getItems();
        final boolean[] pearls = round.getPearls();
        final boolean[] stars = round.getStars();
        for (int tile = 0; tile < Maze.SIZE; tile++)
        {
            if (pearls[tile] || stars[tile])
            {
                final int cell = stars[tile] ? STAR_ROW * FRAMES + backdrop.getFrame(0) : backdrop.getFrame(tile);
                drawCell(items, cell, view.toScreenX(Maze.getCenterX(tile)), view.toScreenY(Maze.getCenterY(tile)));
                commands.layer(ITEM_LAYER);
            }
        }
    }

    /**
     * Draws the jellies.
     *
     * @param round The round.
     * @param view The view of the frame.
     * @param alpha The presentation factor of the loop.
     */
    private void renderHunters(Round round, ViewTransform view, double alpha)
    {
        final Cast cast = round.getCast();
        final Query query = cast.getHunterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Transformable position = cast.getTransformables().get(id);
            final boolean home = cast.getHunters().get(id).getMode() == HunterMode.HOME;
            final double bob = home ? Math.sin(backdrop.getTime() * BOB_SPEED + i) * BOB : 0.0;
            final double x = view.toScreenX(interpolate(position.getPreviousX(), position.getX(), alpha));
            final double y = view.toScreenY(interpolate(position.getPreviousY(), position.getY(), alpha) + bob);
            drawJelly(round, id, backdrop.getFrame(i), x, y);
            final int player = cast.getPlayer(id);
            if (player != Cast.COMPUTER)
            {
                text.drawCentered(strings.get(LABELS[player]), x, y - LABEL_RISE, 1, player == 0 ? PLAYER1 : PLAYER2);
            }
        }
    }

    /**
     * Draws a jelly: pulsing in its color with its eyes, blue and blinking when scared, its eyes only when eaten.
     *
     * @param round The round.
     * @param id The jelly.
     * @param frame The frame of its pulse.
     * @param x The horizontal center, in logical-frame pixels.
     * @param y The vertical center, in logical-frame pixels.
     */
    private void drawJelly(Round round, long id, int frame, double x, double y)
    {
        final Cast cast = round.getCast();
        final SpriteSheet jellies = assets.getJellies();
        final Hunter hunter = cast.getHunters().get(id);
        final HunterMode mode = hunter.getMode();
        if (mode == HunterMode.SCARED)
        {
            final boolean white = round.getPower() < Tuning.BLINK_TIME && isBlinking();
            drawCell(jellies, SCARED_ROW * FRAMES + frame, x, y);
            commands.tint(white ? CommandBuffer.NO_TINT : SCARED).layer(HUNTER_LAYER);
        }
        else
        {
            if (mode != HunterMode.RETURNING)
            {
                drawCell(jellies, frame, x, y);
                commands.tint(Backdrop.JELLY_COLORS[hunter.getIndex() % Backdrop.JELLY_COLORS.length])
                        .layer(HUNTER_LAYER);
            }
            drawCell(jellies, EYES_ROW * FRAMES + look(cast.getWalkers().get(id).getDirection()), x, y);
            commands.layer(EYES_LAYER);
        }
    }

    /**
     * Draws the puffers.
     *
     * @param round The round.
     * @param view The view of the frame.
     * @param alpha The presentation factor of the loop.
     */
    private void renderEaters(Round round, ViewTransform view, double alpha)
    {
        final Cast cast = round.getCast();
        final SpriteSheet puffs = assets.getPuffs();
        final Query query = cast.getEaterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Transformable position = cast.getTransformables().get(id);
            final int row = cast.getEaters().get(id).getColors() * PUFF_ROWS;
            final int cell;
            if (id == round.getCaught())
            {
                final double done = 1.0 - Math.max(0.0, round.getClock()) / Tuning.CAUGHT_TIME;
                cell = (row + 2) * FRAMES + Math.min(FRAMES - 1, (int) (done * FRAMES));
            }
            else
            {
                cell = (row + (round.getPower() > 0.0 ? 1 : 0)) * FRAMES + backdrop.getFrame(i);
            }
            drawCell(puffs,
                     cell,
                     view.toScreenX(interpolate(position.getPreviousX(), position.getX(), alpha)),
                     view.toScreenY(interpolate(position.getPreviousY(), position.getY(), alpha)));
            face(cast.getWalkers().get(id).getDirection());
        }
    }

    /**
     * Turns the last puffer drawn to face its direction.
     *
     * @param direction The direction.
     */
    private void face(Direction direction)
    {
        if (direction == Direction.LEFT)
        {
            commands.scale(-1.0F, 1.0F);
        }
        else if (direction == Direction.UP || direction == Direction.DOWN)
        {
            commands.rotation(direction == Direction.UP ? UP : -UP);
        }
        commands.layer(ACTOR_LAYER);
    }

    /**
     * Returns the frame of the eyes looking in a direction.
     *
     * @param direction The direction.
     * @return The frame: up, right, down, left; down when still.
     */
    private static int look(Direction direction)
    {
        return switch (direction)
        {
            case UP -> 0;
            case RIGHT -> 1;
            case LEFT -> FRAMES - 1;
            case DOWN, NONE -> 2;
        };
    }

    /**
     * Adds the command of a cell centered on a position; the caller completes it.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param x The horizontal center, in logical-frame pixels.
     * @param y The vertical center, in logical-frame pixels.
     */
    private void drawCell(SpriteSheet sheet, int cell, double x, double y)
    {
        final float half = (float) (sheet.getCellWidth() / 2.0);
        commands.add(sheet.getImage().getTexture(),
                     sheet.getCellX(cell),
                     sheet.getCellY(cell),
                     sheet.getCellWidth(),
                     sheet.getCellHeight())
                .position((float) x, (float) y)
                .pivot(half, half);
    }

    /**
     * Interpolates between two values.
     *
     * @param previous The value at the start of the step.
     * @param current The value at its end.
     * @param alpha The presentation factor of the loop.
     * @return The value drawn.
     */
    private static double interpolate(double previous, double current, double alpha)
    {
        return previous + (current - previous) * alpha;
    }
}
