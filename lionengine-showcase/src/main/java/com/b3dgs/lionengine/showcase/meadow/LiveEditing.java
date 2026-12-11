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
package com.b3dgs.lionengine.showcase.meadow;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveFrontEnd;
import com.b3dgs.lionengine.edit.live.LiveObjects;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The in-game editor of a development build of Fox Hop on the desktop (REQ-EDIT-004, REQ-EDIT-005, REQ-EDIT-007,
 * in-game-editor.md, batch 6): a {@link LiveEditor} of the development profile created with the play scene, whose
 * interface {@code F4} opens and closes over the scene, with the mouse front-end ({@link LiveFrontEnd#MOUSE}). A
 * desktop source, like {@code DebugProbe}: the game creates it from {@link FoxHop} for a development build only, and
 * the Android build leaves it out.
 *
 * <p>
 * The editor exposes the rigid bodies of the level (their definition files {@code levels/light-crate.json} and
 * {@code levels/post.json}) and the three emitters (the dust of a run and of a landing, the sparkles), which the
 * reloaders of {@link LiveFiles} follow when a document changes. Opening the interface pauses the world: the stage and
 * the particles do not step until the controls bar lets them ({@link LiveEditor#stepsWorld()}), and the world is
 * flushed at each step so that a body changed while paused is seen at once. The interface closes with the scene,
 * which saves the journal of the run to the writable storage of the game under {@link LiveEditor#JOURNAL}; nothing is
 * written in the project. The texts of the interface are the engine's own, in English (ADR-0354).
 * </p>
 *
 * @since 11.0.0
 */
final class LiveEditing implements Editing
{
    /** Layer of the interface: above the flash and the text of the game. */
    static final int LAYER = 20;
    /** Index of the mouse pointer in the input state. */
    private static final int POINTER = 0;
    /** Message of a game with no writable storage. */
    private static final String NO_STORAGE = "No writable storage, the in-game editor is not created";

    /** The game. */
    private final Game game;
    /** The log of the game. */
    private final Log log;
    /** The files the editor edits. */
    private final LiveFiles files;
    /** What the player can select. */
    private final LiveObjects objects;
    /** The input of the interface, filled from the mouse at each step. */
    private final UiInput input = new UiInput();
    /** The theme of the widgets, over the font of the game. */
    private final UiTheme theme;
    /** The editor of the play scene, {@code null} outside of it. */
    private LiveEditor editor;

    /**
     * Creates the editing of a game, without editor until the play scene starts.
     *
     * @param game The game.
     * @param log The log of the game, given what the editor refuses.
     */
    LiveEditing(Game game, Log log)
    {
        this.game = game;
        this.log = log;
        files = new LiveFiles(game.getResources(), log);
        objects = files.createObjects();
        theme = new UiTheme(game.getAssets().getFont());
    }

    @Override
    public void enter(Stage stage)
    {
        if (editor == null)
        {
            if (game.getStore() == null)
            {
                log.log(LogLevel.WARNING, NO_STORAGE);
            }
            else
            {
                editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                        game.getInbox(),
                                        game.getResources(),
                                        files.getFormats(),
                                        game.getStore(),
                                        log);
                files.register(editor, game.getParticles());
                files.bind(editor, stage.getActors());
            }
        }
    }

    @Override
    public boolean update(Stage stage, Camera camera, double seconds)
    {
        boolean steps = true;
        if (editor != null)
        {
            final Actors actors = stage.getActors();
            files.bind(editor, actors);
            if (game.getControls().wasEdit())
            {
                toggle(actors);
            }
            if (editor.isInterfaceOpen())
            {
                files.expose(objects, actors, game.getParticles());
                fill();
                editor.update(input, camera.getViewTransform(1.0), seconds);
                actors.getWorld().flush();
            }
            steps = editor.stepsWorld();
        }
        return steps;
    }

    /**
     * Opens the interface, or closes it, which saves the journal.
     *
     * @param actors The actors of the stage.
     */
    private void toggle(Actors actors)
    {
        if (editor.isInterfaceOpen())
        {
            editor.closeInterface();
        }
        else
        {
            files.expose(objects, actors, game.getParticles());
            editor.openInterface(theme,
                                 game.getAssets().getCache(),
                                 game.getTextures(),
                                 objects,
                                 LiveFrontEnd.MOUSE);
        }
    }

    /**
     * Fills the input of the interface from the mouse: its position in the logical frame and its left button; the keys
     * of the game keep playing the game.
     */
    private void fill()
    {
        final InputState state = game.getInput();
        final boolean released = state.wasReleased(Controls.CLICK);
        input.setPointer(state.getPointerX(POINTER),
                         state.getPointerY(POINTER),
                         state.isPointerInside(POINTER) || released,
                         true);
        input.setPrimary(state.wasPressed(Controls.CLICK), state.isDown(Controls.CLICK), released);
    }

    @Override
    public void render(Camera camera, double alpha)
    {
        if (editor != null && editor.isInterfaceOpen())
        {
            editor.render(game.getCommands(), camera.getViewTransform(alpha), LAYER);
        }
    }

    @Override
    public void exit()
    {
        if (editor != null)
        {
            final LiveEditor closing = editor;
            editor = null;
            closing.close();
        }
    }

    /**
     * Returns what the editor lists, for the tests.
     *
     * @return The list of the bodies and effects, as of the last step with the interface open.
     */
    LiveObjects getObjects()
    {
        return objects;
    }

    /**
     * Returns the editor of the play scene, for the tests.
     *
     * @return The editor, {@code null} outside of the play scene.
     */
    LiveEditor getEditor()
    {
        return editor;
    }
}
