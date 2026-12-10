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

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * The scene of the game: ties the rules ({@link Board}), the drawing ({@link BoardView}), the input
 * ({@link BoardInput}) and the sounds ({@link GameSounds}) in the life cycle of an engine scene.
 *
 * <p>
 * The game loop calls the scene: {@link #enter()} once when it becomes active, {@link #update(double)} at each fixed
 * update step (60 per second), {@link #render(double, double)} at each displayed frame, and {@link #exit()} when it is
 * left. The update step plays: the cell chosen by a player receives the mark of the player to play, with a sound; once
 * the round is over, choosing any cell starts a new one. The render only draws, it never changes the game, so the game
 * runs the same at any frame rate.
 * </p>
 *
 * @since 11.0.0
 */
public final class TicTacToeScene implements Scene
{
    /** Folder of the images and the sounds in the class path: the package of the game. */
    public static final String FOLDER = "com/b3dgs/lionengine/examples/tutorial/tictactoe";

    // #region scene-resources
    /**
     * Returns the resources of the game: the images and the sounds packaged next to the classes, in the folder
     * {@link #FOLDER} of the class path, read through the class loader.
     *
     * @return The resources.
     */
    public static Resources createResources()
    {
        return new Resources(new ClassPathProvider(TicTacToeScene.class.getClassLoader(), FOLDER));
    }
    // #endregion scene-resources

    /** The rules and the state of the round. */
    private final Board board = new Board();
    /** The drawing. */
    private final BoardView view;
    /** The input. */
    private final BoardInput controls;
    /** The sounds. */
    private final GameSounds sounds;

    /**
     * Creates the scene. Nothing is loaded before {@link #enter()}.
     *
     * @param resources The resources holding the images and the sounds of the game.
     * @param textures The textures of the render backend.
     * @param commands The render commands of the frame, cleared and presented by the render callback.
     * @param audio The audio system, on the audio backend of the platform.
     * @param input The state of the actions, created with {@link BoardInput#bindings()} and fed by the input adapter of
     *            the platform.
     */
    public TicTacToeScene(Resources resources,
                          TextureStore textures,
                          CommandBuffer commands,
                          Audio audio,
                          InputState input)
    {
        super();

        view = new BoardView(resources, textures, commands);
        controls = new BoardInput(input);
        sounds = new GameSounds(audio, resources);
    }

    /**
     * Returns the board, to read the state of the round.
     *
     * @return The board.
     */
    public Board getBoard()
    {
        return board;
    }

    // #region scene-enter
    @Override
    public void enter()
    {
        view.load();
        sounds.load();
        board.reset();
        controls.resetCursor();
    }
    // #endregion scene-enter

    // #region scene-update
    @Override
    public void update(double stepSeconds)
    {
        final int cell = controls.update();
        if (cell != Board.NO_CELL)
        {
            if (board.isOver())
            {
                board.reset();
            }
            else
            {
                play(cell);
            }
        }
    }
    // #endregion scene-update

    // #region scene-render
    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        view.render(board, controls.getCursor());
    }
    // #endregion scene-render

    // #region scene-exit
    @Override
    public void exit()
    {
        view.release();
        sounds.release();
    }

    @Override
    public void dispose()
    {
        // Nothing more to release: the images and the sounds are released at exit.
    }
    // #endregion scene-exit

    // #region scene-play
    /**
     * Places the mark of the player to play on a cell, and plays the sound of what happened: a refused move (a taken
     * cell) plays nothing.
     *
     * @param cell The chosen cell.
     */
    private void play(int cell)
    {
        if (board.place(cell))
        {
            if (board.getWinner() != Mark.NONE)
            {
                sounds.playWin();
            }
            else if (board.isDraw())
            {
                sounds.playDraw();
            }
            else
            {
                sounds.playPlace();
            }
        }
    }
    // #endregion scene-play
}
