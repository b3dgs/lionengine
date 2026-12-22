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
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveFrontEnd;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * Fox Hop as a development build on Android (REQ-EDIT-004, REQ-EDIT-005, in-game-editor.md, batch 7): the decision of
 * the application, the creation of the game with its in-game editor with the touch front-end, and what the device
 * tests of the editor read in the game.
 *
 * <p>
 * An application is a development build when it was built with the Gradle property {@code showcase.develop=true},
 * which sets the boolean meta-data {@value #META_DATA} of its manifest ({@link #isDevelopment(Object)}); the activity
 * reads it and creates the game with the editor or without. The packaging workflows of ADR-0310 set no such
 * property, so a packaged application never holds an editor. The editor needs the settings store of the game
 * ({@link Game#keepSettings(com.b3dgs.lionengine.resources.SaveStore)}) before the play scene: its journal is saved
 * there.
 * </p>
 *
 * @since 11.0.0
 */
public final class DevelopmentBuild
{
    /** Name of the meta-data of the manifest telling that the application is a development build. */
    public static final String META_DATA = "com.b3dgs.lionengine.showcase.develop";

    /**
     * Decides whether an application is a development build from the meta-data of its manifest: only the boolean
     * {@code true}, or the text {@code true} in any case, is one; an absent value, {@code false} and anything else
     * are not.
     *
     * @param metaData The value of the meta-data {@value #META_DATA}, {@code null} if the manifest has none.
     * @return {@code true} for a development build.
     */
    public static boolean isDevelopment(Object metaData)
    {
        return metaData != null && Boolean.parseBoolean(metaData.toString());
    }

    /**
     * Creates the game on a platform with its files read from given resources, without an in-game editor: a game that
     * is not a development build.
     *
     * @param platform The platform, not started; the game attaches the render backend to it.
     * @param renderer The render backend.
     * @param resources The resources serving the game files under their keys.
     * @param clock The clock of the loop.
     * @param log The log of the game.
     * @return The game.
     */
    public static Game create(Platform platform, RenderBackend renderer, Resources resources, Clock clock, Log log)
    {
        return Game.create(platform, renderer, resources, clock, log);
    }

    /**
     * Creates the game on a platform with its files read from given resources and its in-game editor with the touch
     * front-end, for a development build ({@link #isDevelopment(Object)}): two fingers held on the frame open it, a
     * tap selects, the back key closes it.
     *
     * @param platform The platform, not started; the game attaches the render backend to it.
     * @param renderer The render backend.
     * @param resources The resources serving the game files under their keys.
     * @param clock The clock of the loop.
     * @param log The log of the game; the editor logs the changes it refuses there.
     * @param attach The session of the desktop editor, started with the in-game editor, {@code null} for none
     *            (editor-attachment.md batch 7, ADR-0407).
     * @return The game.
     */
    public static Game createEditing(Platform platform,
                                     RenderBackend renderer,
                                     Resources resources,
                                     Clock clock,
                                     Log log,
                                     EditorAttach attach)
    {
        final Game game = Game.create(platform, renderer, resources, clock, log);
        game.setEditing(new LiveEditing(game, log, LiveFrontEnd.TOUCH, attach));
        return game;
    }

    /**
     * Returns the editor of the play scene, for the device tests.
     *
     * @param game The game.
     * @return The editor, {@code null} outside of the play scene, or when the game holds no in-game editor.
     */
    public static LiveEditor getEditor(Game game)
    {
        LiveEditor editor = null;
        if (game.getEditing() instanceof LiveEditing live)
        {
            editor = live.getEditor();
        }
        return editor;
    }

    /**
     * Finds where the in-game editor draws an object or an effect listed with a file, for the device tests: the place
     * a finger is put to select it. Runtime thread only.
     *
     * @param game The game.
     * @param file The file of the object or effect.
     * @param pixel The position found, in pixels of the frame, {@code [x, y]}; unchanged if none is found.
     * @return {@code true} if the interface is open and lists the file.
     */
    public static boolean locate(Game game, ResourceKey file, double[] pixel)
    {
        return game.getEditing() instanceof LiveEditing live && live.locate(file, pixel);
    }

    /**
     * Returns the definition the emitter of a particle file runs with, for the device tests. Runtime thread only.
     *
     * @param game The game.
     * @param file The particle file of the game.
     * @return The definition, {@code null} for a file no emitter of the game is built from, or for a game that holds
     *         no in-game editor.
     */
    public static ParticleDefinition getDefinition(Game game, ResourceKey file)
    {
        ParticleDefinition definition = null;
        if (game.getEditing() instanceof LiveEditing live)
        {
            definition = live.getDefinition(file);
        }
        return definition;
    }

    /**
     * Private constructor.
     */
    private DevelopmentBuild()
    {
        throw new UnsupportedOperationException();
    }
}
