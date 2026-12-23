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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveFrontEnd;
import com.b3dgs.lionengine.edit.live.LiveObjects;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.LevelKinds;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The in-game editor of a player over their meadow (player-editor.md, "Fox Hop", ADR-0411), in every build of Fox Hop:
 * "Edit my meadow" starts the play scene with it, which opens its interface at once over the meadow of the player.
 *
 * <p>
 * The editor is a {@link LiveEditor} of the player profile, over the patches of {@link MyMeadow} and the strings of
 * the game in the language of the player. It lists every monster and rigid body of the meadow, which the player
 * selects, moves, removes, and places from the definitions the game offers, and the kind of a monster, the only value
 * the inspector shows; the world stays paused. Its close button, or the back key, ends the edit: the scene goes back
 * to the menu, and closing the editor with the scene writes the changes into the patch of the meadow. The pointer is
 * the mouse on the desktop, a finger once the game plays by touch. Runtime thread only.
 * </p>
 */
final class PlayerEditing implements Editing
{
    /** The game. */
    private final Game game;
    /** The meadow of the player. */
    private final MyMeadow meadow;
    /** The log of the game, given what the editor refuses. */
    private final Log log;
    /** What the player can select: the objects of the meadow. */
    private final LiveObjects objects = new LiveObjects();
    /** The input of the interface, filled from the pointer at each step. */
    private final UiInput input = new UiInput();
    /** The reader of the camera, sampled at each step with the interface open. */
    private final CameraView view = new CameraView();
    /** The theme of the widgets, over the font of the game. */
    private final UiTheme theme;
    /** The follower of the level, {@code null} outside of the play scene. */
    private LiveLevel level;
    /** The editor, {@code null} outside of the play scene. */
    private LiveEditor editor;
    /** {@code true} once the interface was opened in the play scene. */
    private boolean opened;

    /**
     * Creates the editing of the meadow of a player, without editor until the play scene starts.
     *
     * @param game The game.
     * @param meadow The meadow of the player.
     * @param log The log of the game.
     */
    PlayerEditing(Game game, MyMeadow meadow, Log log)
    {
        this.game = game;
        this.meadow = meadow;
        this.log = log;
        theme = new UiTheme(game.getAssets().getFont());
        objects.setLevel(MyMeadow.KEY, LevelKinds.createDefinitions());
    }

    @Override
    public void enter(Stage stage)
    {
        level = new LiveLevel(game.getAssets().getLevel(), MyMeadow.KEY, game.getResources(), () ->
        {
            // The editor of a player edits no definition file: nothing follows the bodies built again.
        });
        editor = new LiveEditor(game.getInbox(), meadow.getPatches(), game.getStrings().getTable(), log);
        level.register(editor);
        level.bind(stage.getActors());
        opened = false;
    }

    @Override
    public boolean update(Stage stage, Camera camera, double seconds)
    {
        boolean steps = true;
        if (editor != null)
        {
            final Actors actors = stage.getActors();
            level.bind(actors);
            objects.clear();
            level.expose(objects, actors, true);
            if (!opened)
            {
                opened = true;
                editor.openInterface(theme,
                                     game.getAssets().getCache(),
                                     game.getTextures(),
                                     objects,
                                     getFrontEnd(),
                                     Game.WIDTH,
                                     Game.HEIGHT);
            }
            if (editor.isInterfaceOpen())
            {
                view.sample(camera, 1.0);
                LiveEditing.fill(game.getInput(), input, getFrontEnd());
                editor.update(input, view, seconds);
                actors.getWorld().flush();
            }
            if (!editor.isInterfaceOpen())
            {
                game.showMenu();
            }
            steps = editor.beginStep();
        }
        return steps;
    }

    /**
     * Returns the front-end of the device: a finger once the game plays by touch, the mouse otherwise.
     *
     * @return The front-end.
     */
    private LiveFrontEnd getFrontEnd()
    {
        return game.getControls().getTouch().isEnabled() ? LiveFrontEnd.TOUCH : LiveFrontEnd.MOUSE;
    }

    @Override
    public void render(CameraView frame)
    {
        if (editor != null && editor.isInterfaceOpen())
        {
            editor.render(game.getCommands(), frame, LiveEditing.LAYER);
        }
    }

    @Override
    public boolean back()
    {
        // The back key ends the edit: the scene goes back to the menu, and the editor closes with it.
        return false;
    }

    @Override
    public void exit()
    {
        if (editor != null)
        {
            final LiveEditor closing = editor;
            editor = null;
            closing.close();
            level.close();
            level = null;
        }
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

    /**
     * Returns what the editor lists, for the tests.
     *
     * @return The objects of the meadow, as of the last step.
     */
    LiveObjects getObjects()
    {
        return objects;
    }
}
