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
package com.b3dgs.lionengine.showcase.reef.app;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.reef.Cast;
import com.b3dgs.lionengine.showcase.reef.Direction;
import com.b3dgs.lionengine.showcase.reef.Hunter;
import com.b3dgs.lionengine.showcase.reef.HunterMode;
import com.b3dgs.lionengine.showcase.reef.Maze;
import com.b3dgs.lionengine.showcase.reef.Popups;
import com.b3dgs.lionengine.showcase.reef.Round;
import com.b3dgs.lionengine.showcase.reef.RoundState;
import com.b3dgs.lionengine.showcase.reef.Tuning;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws a round through the camera: the maze, the pearls and the sea
 * stars, the jellies, the puffers and the points won, at the positions interpolated between the last two steps.
 *
 * <p>
 * The floor, the walls and the place of everything belong to a {@link MazeView}, the one of the {@link Projection}
 * chosen in the menu. A puffer
 * faces its direction (turned a quarter for up and down, mirrored for left), puffed up during the power of a sea star,
 * and bursts when caught. A jelly pulses in its color, its eyes looking where it goes; scared, it turns blue and blinks
 * at the end of the power; eaten, only its eyes go home. A jelly of a player shows its label above it.
 * </p>
 */
final class Board
{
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
    /** Last seconds of the power, when the scared jellies blink. */
    private static final double BLINK_TIME = 1.6;
    /** Blinks per second. */
    private static final double BLINK = 8.0;
    /** Bob of a jelly in the house, in meters. */
    private static final double BOB = 0.15;
    /** Speed of the bob. */
    private static final double BOB_SPEED = 4.0;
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
    /** The maze seen from above. */
    private final MazeView above;
    /** The maze seen from a corner. */
    private final MazeView corner;
    /** Where the round is drawn: one of the two. */
    private MazeView view;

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
        commands = game.getCommands();
        above = new FlatMazeView(assets, commands);
        corner = new IsometricMazeView(assets, commands);
        view = above;
    }

    /**
     * Chooses how the maze is seen, before a round.
     *
     * @param projection The projection.
     */
    void setProjection(Projection projection)
    {
        view = projection == Projection.ISOMETRIC ? corner : above;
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
        view.begin(round.getMaze(), camera, alpha);
        final boolean blink = round.getState() == RoundState.CLEARED && isBlinking();
        view.render(blink ? CLEARED : CommandBuffer.NO_TINT);
        renderItems(round);
        renderHunters(round, alpha);
        renderEaters(round, alpha);
        final Popups popups = round.getPopups();
        for (int i = 0; i < Popups.COUNT; i++)
        {
            final double life = popups.getTime(i);
            if (life > 0.0)
            {
                final double rise = POPUP_RISE + (1.0 - life / Tuning.POPUP_TIME) * POPUP_FLOAT;
                text.drawNumber(popups.getPoints(i),
                                view.toScreenX(popups.getX(i), popups.getY(i)),
                                view.toScreenY(popups.getX(i), popups.getY(i)) - rise,
                                1,
                                Palette.WHITE);
            }
        }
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
     */
    private void renderItems(Round round)
    {
        final SpriteSheet items = assets.getItems();
        final boolean[] pearls = round.getPearls();
        final boolean[] stars = round.getStars();
        for (int tile = 0; tile < Maze.SIZE; tile++)
        {
            if (pearls[tile] || stars[tile])
            {
                final int cell = stars[tile] ? STAR_ROW * FRAMES + backdrop.getFrame(0) : backdrop.getFrame(tile);
                drawCell(items, cell, Layers.ITEMS, Maze.getCenterX(tile), Maze.getCenterY(tile));
            }
        }
    }

    /**
     * Draws the jellies.
     *
     * @param round The round.
     * @param alpha The presentation factor of the loop.
     */
    private void renderHunters(Round round, double alpha)
    {
        final Cast cast = round.getCast();
        final Query query = cast.getHunterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Transformable position = cast.getTransformables().get(id);
            final boolean home = cast.getHunters().get(id).getMode() == HunterMode.HOME;
            final double bob = home ? Math.sin(backdrop.getTime() * BOB_SPEED + i) * BOB : 0.0;
            final double x = position.getX(alpha);
            final double y = position.getY(alpha) + bob;
            drawJelly(round, id, backdrop.getFrame(i), x, y);
            final int player = cast.getPlayer(id);
            if (player != Cast.COMPUTER)
            {
                final int color = player == 0 ? Palette.PLAYER1 : Palette.PLAYER2;
                text.drawCentered(strings.get(LABELS[player]),
                                  view.toScreenX(x, y),
                                  view.toScreenY(x, y) - LABEL_RISE,
                                  1,
                                  color);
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
            final boolean white = round.getPower() < BLINK_TIME && isBlinking();
            drawCell(jellies,
                     SCARED_ROW * FRAMES + frame,
                     Layers.HUNTERS,
                     x,
                     y).tint(white ? CommandBuffer.NO_TINT : SCARED);
        }
        else
        {
            if (mode != HunterMode.RETURNING)
            {
                final int color = Palette.JELLIES[hunter.getIndex() % Palette.JELLIES.length];
                drawCell(jellies, frame, Layers.HUNTERS, x, y).tint(color);
            }
            final int look = look(cast.getWalkers().get(id).getDirection());
            drawCell(jellies, EYES_ROW * FRAMES + look, Layers.EYES, x, y);
        }
    }

    /**
     * Draws the puffers.
     *
     * @param round The round.
     * @param alpha The presentation factor of the loop.
     */
    private void renderEaters(Round round, double alpha)
    {
        final Cast cast = round.getCast();
        final SpriteSheet puffs = assets.getPuffs();
        final Query query = cast.getEaterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Transformable position = cast.getTransformables().get(id);
            final int row = Math.max(0, cast.getPlayer(id)) * PUFF_ROWS;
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
            drawCell(puffs, cell, Layers.EATERS, position.getX(alpha), position.getY(alpha));
            view.face(commands, cast.getWalkers().get(id).getDirection());
        }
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
     * Adds the command of a cell centered on a position.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param layer The layer when nothing can hide it.
     * @param x The horizontal position, in tiles.
     * @param y The vertical position, in tiles.
     * @return The render commands, on the cell added.
     */
    private CommandBuffer drawCell(SpriteSheet sheet, int cell, int layer, double x, double y)
    {
        final float half = (float) (sheet.getCellWidth() / 2.0);
        return sheet.draw(commands, cell)
                    .position((float) view.toScreenX(x, y), (float) view.toScreenY(x, y))
                    .pivot(half, half)
                    .layer(view.getLayer(layer, x, y));
    }
}
