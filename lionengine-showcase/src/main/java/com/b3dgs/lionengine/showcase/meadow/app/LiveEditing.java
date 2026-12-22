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
package com.b3dgs.lionengine.showcase.meadow.app;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveFrontEnd;
import com.b3dgs.lionengine.edit.live.LiveObjects;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.LevelKinds;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The in-game editor of a development build of Fox Hop (REQ-EDIT-004, REQ-EDIT-005, REQ-EDIT-007, in-game-editor.md,
 * batches 6 and 7): a {@link LiveEditor} of the development profile created with the play scene, whose interface
 * {@code F4} opens and closes over the scene. On the desktop it has the mouse front-end ({@link LiveFrontEnd#MOUSE}),
 * created by {@link FoxHop} for a development build. On Android it has the touch front-end
 * ({@link LiveFrontEnd#TOUCH}), created by {@link DevelopmentBuild} for a build with the Gradle property
 * {@code showcase.develop}:
 * two fingers held for {@value EditGesture#HOLD} second on the frame, neither on a virtual button, open the
 * interface ({@link EditGesture}), a tap selects, the rows are sized for a finger, and the back key closes it.
 *
 * <p>
 * The editor exposes the background ({@code background.json}, listed first as a box the size of the view, so a press on
 * the sky selects it), the water ({@code water.json}, listed second as a box from its surface to the bottom of the
 * view, so a press in the water selects it and any object wins over it), the rigid bodies of the level (their
 * definition files {@code levels/light-crate.json} and {@code levels/post.json}) and the three emitters (the dust of a
 * run and of a landing, the sparkles), which the reloaders of {@link LiveFiles} follow when a document changes. Opening
 * the interface pauses the world: the stage and the particles do not step until the controls bar lets them
 * ({@link LiveEditor#stepsWorld()}), and the world is flushed at each step so that a body changed while paused is seen
 * at once. The interface closes with the scene, which saves the journal of the run to the writable storage of the game
 * under {@link LiveEditor#JOURNAL}; nothing is written in the project. The texts of the interface are the engine's
 * own, in English (ADR-0354).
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
    /** The follower of the level of the game. */
    private final LiveLevel level;
    /** The input of the interface, filled from the mouse at each step. */
    private final UiInput input = new UiInput();
    /** The theme of the widgets, over the font of the game. */
    private final UiTheme theme;
    /** The front-end of the device. */
    private final LiveFrontEnd frontEnd;
    /** The gesture opening the interface on touch. */
    private final EditGesture gesture = new EditGesture();
    /** The view of the camera at the last step with the interface open, {@code null} before. */
    private ViewTransform view;
    /** The session of the desktop editor, {@code null} for none (ADR-0406). */
    private final EditorAttach attach;
    /** The editor of the play scene, {@code null} outside of it. */
    private LiveEditor editor;

    /**
     * Creates the editing of a game, without editor until the play scene starts.
     *
     * @param game The game.
     * @param log The log of the game, given what the editor refuses.
     * @param frontEnd The front-end of the device: the mouse, or a finger.
     * @param attach The session of the desktop editor, started with the editor, {@code null} for none (ADR-0406).
     */
    LiveEditing(Game game, Log log, LiveFrontEnd frontEnd, EditorAttach attach)
    {
        this.game = game;
        this.attach = attach;
        this.log = log;
        this.frontEnd = frontEnd;
        files = new LiveFiles(game.getResources(), log);
        objects = files.createObjects();
        level = new LiveLevel(game.getAssets().getLevel(), Level.MEADOW, game.getResources(), files::rebind);
        objects.setLevel(Level.MEADOW, LevelKinds.createDefinitions());
        theme = new UiTheme(game.getAssets().getFont());
    }

    /**
     * Returns the edit formats of the editor: those of the files, and the level format.
     *
     * @return The formats.
     */
    private List<EditFormat> formats()
    {
        final List<EditFormat> formats = new ArrayList<>(files.getFormats());
        formats.add(level.getFormat());
        return formats;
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
                                        formats(),
                                        game.getStore(),
                                        log);
                files.register(editor,
                               game.getParticles(),
                               game.getBackdrop().getBackground(),
                               game.getRaster().getWater());
                level.register(editor);
                files.bind(editor, stage.getLevel(), stage.getActors());
                level.bind(stage.getActors());
                startAttach();
            }
        }
    }

    /**
     * Starts the session of the desktop editor over the editor just created, when the game has one.
     */
    private void startAttach()
    {
        if (attach != null)
        {
            attach.start(editor);
        }
    }

    @Override
    public boolean update(Stage stage, Camera camera, double seconds)
    {
        boolean steps = true;
        if (editor != null)
        {
            if (attach != null)
            {
                attach.update();
            }
            final Actors actors = stage.getActors();
            files.bind(editor, stage.getLevel(), actors);
            level.bind(actors);
            final boolean held = frontEnd == LiveFrontEnd.TOUCH
                                 && gesture.update(game.getInput(), game.getControls().getTouch(), seconds);
            if (game.getControls().wasEdit() || held && !editor.isInterfaceOpen())
            {
                toggle(actors, camera);
            }
            if (editor.isInterfaceOpen())
            {
                view = camera.getViewTransform(1.0);
                LiveFiles.expose(objects, level, actors, game.getParticles(), game.getRaster(), view);
                fill();
                editor.update(input, view, seconds);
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
     * @param camera The camera, whose view gives the box of the background.
     */
    private void toggle(Actors actors, Camera camera)
    {
        if (editor.isInterfaceOpen())
        {
            editor.closeInterface();
        }
        else
        {
            LiveFiles.expose(objects,
                             level,
                             actors,
                             game.getParticles(),
                             game.getRaster(),
                             camera.getViewTransform(1.0));
            editor.openInterface(theme,
                                 game.getAssets().getCache(),
                                 game.getTextures(),
                                 objects,
                                 frontEnd);
        }
    }

    /**
     * Fills the input of the interface from the pointer.
     */
    private void fill()
    {
        fill(game.getInput(), input, frontEnd);
    }

    /**
     * Fills the input of an interface of an editor from the pointer: its position in the logical frame and its primary
     * button (the left button of a mouse, the first finger); the keys of the game keep playing the game.
     *
     * @param state The input of the game.
     * @param input The input of the interface.
     * @param frontEnd The front-end of the device.
     */
    static void fill(InputState state, UiInput input, LiveFrontEnd frontEnd)
    {
        final boolean released = state.wasReleased(Controls.CLICK);
        input.setPointer(state.getPointerX(POINTER),
                         state.getPointerY(POINTER),
                         state.isPointerInside(POINTER) || released,
                         frontEnd == LiveFrontEnd.MOUSE);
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
    public boolean back()
    {
        final boolean closes = frontEnd == LiveFrontEnd.TOUCH && editor != null && editor.isInterfaceOpen();
        if (closes)
        {
            editor.closeInterface();
        }
        return closes;
    }

    @Override
    public void exit()
    {
        if (editor != null)
        {
            final LiveEditor closing = editor;
            editor = null;
            if (attach != null)
            {
                attach.close();
            }
            closing.close();
            level.close();
        }
    }

    /**
     * Finds where the last object or effect listed with a file is drawn, for the tests: the place a pointer is put to
     * select it.
     *
     * @param file The file of the object or effect.
     * @param pixel The position found, in pixels of the frame, {@code [x, y]}; unchanged if none is found.
     * @return {@code true} if the file is listed at the last step with the interface open.
     */
    boolean locate(ResourceKey file, double[] pixel)
    {
        boolean found = false;
        for (int i = objects.getCount() - 1; i >= 0 && !found && view != null; i--)
        {
            if (file.equals(objects.getFile(i)))
            {
                pixel[0] = view.toScreenX(objects.getX(i));
                pixel[1] = view.toScreenY(objects.getY(i));
                found = true;
            }
        }
        return found;
    }

    /**
     * Returns the definition the emitter of a particle file runs with, for the tests.
     *
     * @param file The particle file of the game.
     * @return The definition, {@code null} for a file no emitter of the game is built from.
     */
    ParticleDefinition getDefinition(ResourceKey file)
    {
        return LiveFiles.getDefinition(file, game.getParticles());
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
