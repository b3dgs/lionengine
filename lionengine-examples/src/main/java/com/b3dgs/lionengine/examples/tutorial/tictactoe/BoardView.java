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
package com.b3dgs.lionengine.examples.tutorial.tictactoe;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Draws a {@link Board}: the background with its grid, the marks, the cursor, the winning line, a title and a line
 * telling whose turn it is or how the round ended.
 *
 * <p>
 * The view reads the board but never changes it. It owns the layout of the frame, in logical-frame pixels: the board
 * is a square of {@link #BOARD_SIZE} pixels whose top-left corner is at ({@link #BOARD_LEFT}, {@link #BOARD_TOP}),
 * made of cells of {@link #CELL} pixels separated by grid lines of {@link #LINE} pixels; {@link #cellAt(double,
 * double)} answers the reverse question, which cell is under a point, for the mouse. Three images are drawn: the
 * background, which already shows the empty grid, the pieces (one cell each: {@link #FRAME_X}, {@link #FRAME_O},
 * {@link #FRAME_CURSOR}, {@link #FRAME_WIN}) and the font, one glyph of white pixels per cell, tinted when drawn.
 * </p>
 *
 * <p>
 * Life cycle: {@link #load()} when the scene enters, {@link #render(Board, int)} at each frame, {@link #release()}
 * when the scene exits. The images are loaded through one {@link SheetGroup}, so that a single call releases them.
 * </p>
 *
 * @since 11.0.0
 */
public final class BoardView
{
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height, in pixels. */
    public static final int HEIGHT = 120;
    /** Key of the background, {@link #WIDTH} by {@link #HEIGHT} pixels, with the empty grid. */
    public static final ResourceKey BACKGROUND_IMAGE = new ResourceKey("background.png");
    /** Key of the pieces, one row of four cells of {@link #CELL} pixels. */
    public static final ResourceKey PIECES_IMAGE = new ResourceKey("pieces.png");
    /** Key of the font, cells of {@link #GLYPH_WIDTH} by {@link #GLYPH_HEIGHT} pixels, one per character. */
    public static final ResourceKey FONT_IMAGE = new ResourceKey("font.png");
    // #region view-layout
    /** Side of a cell, in pixels. */
    public static final int CELL = 28;
    /** Width of a grid line between two cells, in pixels. */
    public static final int LINE = 2;
    /** Distance from a cell to the next one, in pixels. */
    public static final int STEP = CELL + LINE;
    /** Side of the board, in pixels. */
    public static final int BOARD_SIZE = Board.SIZE * STEP - LINE;
    /** Left edge of the board, in pixels: the board is centered. */
    public static final int BOARD_LEFT = (WIDTH - BOARD_SIZE) / 2;
    /** Top edge of the board, in pixels. */
    public static final int BOARD_TOP = 15;
    // #endregion view-layout
    /** Cell of the pieces image showing the mark {@link Mark#X}. */
    public static final int FRAME_X = 0;
    /** Cell of the pieces image showing the mark {@link Mark#O}. */
    public static final int FRAME_O = 1;
    /** Cell of the pieces image showing the cursor. */
    public static final int FRAME_CURSOR = 2;
    /** Cell of the pieces image highlighting a cell of the winning line. */
    public static final int FRAME_WIN = 3;
    /** Width of a font cell, in pixels: a glyph of five pixels and one pixel of space. */
    public static final int GLYPH_WIDTH = 6;
    /** Height of a font cell, in pixels: a glyph of seven pixels and one pixel of space. */
    public static final int GLYPH_HEIGHT = 8;
    /** Characters of the font cells, in cell order, row by row. */
    public static final String CHARACTERS = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-:!.";
    /** Orange of the logo, packed {@code 0xAARRGGBB}: the mark {@link Mark#X}. */
    public static final int ORANGE = 0xFFF57C00;
    /** Teal of the logo, packed {@code 0xAARRGGBB}: the mark {@link Mark#O}. */
    public static final int TEAL = 0xFF26A69A;
    /** Gold of the logo, packed {@code 0xAARRGGBB}: the title, the cursor and the winning line. */
    public static final int GOLD = 0xFFFFC107;

    /** Id of the background sheet. */
    private static final ResourceKey BACKGROUND = new ResourceKey("sheets/background");
    /** Id of the pieces sheet. */
    private static final ResourceKey PIECES = new ResourceKey("sheets/pieces");
    /** Id of the font sheet. */
    private static final ResourceKey FONT = new ResourceKey("sheets/font");
    /** Title of the game. */
    private static final String TITLE = "TIC TAC TOE";
    /** End of the message of a round in progress, after the mark of the player to play. */
    private static final String PLAYING = " TO PLAY";
    /** End of the message of a won round, after the mark of the winner. */
    private static final String WON = " WINS - ENTER: AGAIN";
    /** Message of a drawn round. */
    private static final String DRAWN = "DRAW - ENTER: AGAIN";
    /** Longest message, in characters. */
    private static final int MESSAGE_LENGTH = 24;
    /** Horizontal center of the frame, in pixels. */
    private static final int CENTER_X = WIDTH / 2;
    /** Top of the title, in pixels. */
    private static final int TITLE_Y = 4;
    /** Top of the message, in pixels: below the board. */
    private static final int MESSAGE_Y = 107;

    // #region view-cell-at
    /**
     * Returns the cell under a point, for the mouse.
     *
     * @param x The horizontal position, in logical-frame pixels.
     * @param y The vertical position, in logical-frame pixels.
     * @return The cell, {@link Board#NO_CELL} outside the board. A grid line belongs to the cell on its left or above.
     */
    public static int cellAt(double x, double y)
    {
        final int left = (int) Math.floor(x) - BOARD_LEFT;
        final int top = (int) Math.floor(y) - BOARD_TOP;
        int cell = Board.NO_CELL;
        if (left >= 0 && top >= 0 && left < BOARD_SIZE && top < BOARD_SIZE)
        {
            cell = Board.cellAt(left / STEP, top / STEP);
        }
        return cell;
    }
    // #endregion view-cell-at

    /**
     * Returns the color of the mark of a player.
     *
     * @param mark The mark.
     * @return {@link #ORANGE} for {@link Mark#X}, {@link #TEAL} for {@link Mark#O}, {@link #GOLD} otherwise.
     */
    private static int colorOf(Mark mark)
    {
        return switch (mark)
        {
            case X -> ORANGE;
            case O -> TEAL;
            default -> GOLD;
        };
    }

    /** The images of the game. */
    private final ImageCache cache;
    /** The render commands of the frame. */
    private final CommandBuffer commands;
    /** The message of the frame, written again at each frame without allocating. */
    private final StringBuilder message = new StringBuilder(MESSAGE_LENGTH);
    /** The sheets of the view, loaded by {@link #load()}. */
    private SheetGroup sheets;
    /** The background, its pivot at its top-left corner. */
    private Sprite backgroundSprite;
    /** The pieces, drawn once per mark with the frame of the mark, the pivot at the top-left corner of a cell. */
    private Sprite piece;
    /** The font. */
    private BitmapFont bitmapFont;
    /** The style of the texts, centered. */
    private final TextStyle textStyle = new TextStyle().align(TextAlign.CENTER);

    /**
     * Creates the view. Nothing is loaded before {@link #load()}.
     *
     * @param resources The resources holding the images of the game.
     * @param textures The textures of the render backend.
     * @param commands The render commands of the frame, cleared and presented by the render callback.
     */
    public BoardView(Resources resources, TextureStore textures, CommandBuffer commands)
    {
        super();

        cache = new ImageCache(resources, textures);
        this.commands = commands;
    }

    // #region view-load
    /**
     * Loads the images: the background and the pieces as sheets whose pivot is the top-left corner of a cell, so that
     * a position is the corner of what is drawn, and the font over its grid of glyphs.
     */
    public void load()
    {
        sheets = new SheetGroup(cache);
        backgroundSprite = new Sprite(sheets.add(BACKGROUND, BACKGROUND_IMAGE, new SheetGrid(WIDTH, HEIGHT), 0.0, 0.0));
        piece = new Sprite(sheets.add(PIECES, PIECES_IMAGE, new SheetGrid(CELL, CELL), 0.0, 0.0));
        bitmapFont = new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(GLYPH_WIDTH, GLYPH_HEIGHT)),
                                 CHARACTERS,
                                 GLYPH_WIDTH);
    }
    // #endregion view-load

    // #region view-render
    /**
     * Draws a frame: the commands are added in drawing order, so each one covers the ones before.
     *
     * @param board The board to draw.
     * @param cursor The cell of the cursor, drawn while the round is in progress.
     */
    public void render(Board board, int cursor)
    {
        backgroundSprite.render(commands);
        for (int cell = 0; cell < Board.CELLS; cell++)
        {
            if (board.isOnWinningLine(cell))
            {
                drawPiece(FRAME_WIN, cell);
            }
            final Mark mark = board.get(cell);
            if (mark != Mark.NONE)
            {
                drawPiece(mark == Mark.X ? FRAME_X : FRAME_O, cell);
            }
        }
        if (!board.isOver())
        {
            drawPiece(FRAME_CURSOR, cursor);
        }
        bitmapFont.draw(commands, TITLE, CENTER_X, TITLE_Y, textStyle.tint(GOLD));
        drawMessage(board);
    }
    // #endregion view-render

    // #region view-release
    /**
     * Releases the images loaded. The view can be loaded again afterwards.
     */
    public void release()
    {
        if (sheets != null)
        {
            sheets.release();
        }
    }
    // #endregion view-release

    /**
     * Draws a cell of the pieces image over a cell of the board.
     *
     * @param frame The cell of the pieces image.
     * @param cell The cell of the board.
     */
    private void drawPiece(int frame, int cell)
    {
        final int x = BOARD_LEFT + Board.columnOf(cell) * STEP;
        final int y = BOARD_TOP + Board.rowOf(cell) * STEP;
        piece.setFrame(frame);
        piece.render(commands, x, y);
    }

    // #region view-message
    /**
     * Draws the message under the board, in the color of the player it is about.
     *
     * @param board The board.
     */
    private void drawMessage(Board board)
    {
        message.setLength(0);
        final Mark winner = board.getWinner();
        final int color;
        if (winner != Mark.NONE)
        {
            message.append(winner.name()).append(WON);
            color = colorOf(winner);
        }
        else if (board.isDraw())
        {
            message.append(DRAWN);
            color = GOLD;
        }
        else
        {
            message.append(board.getTurn().name()).append(PLAYING);
            color = colorOf(board.getTurn());
        }
        bitmapFont.draw(commands, message, CENTER_X, MESSAGE_Y, textStyle.tint(color));
    }
    // #endregion view-message
}
