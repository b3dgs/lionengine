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
package com.b3dgs.lionengine.examples.editing;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.live.BackgroundReloader;
import com.b3dgs.lionengine.edit.live.EditProfile;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * A background file changed between two steps of a running game by its in-game editor, the background following at its
 * next render (REQ-EDIT-004, ADR-0335, ADR-0349, ADR-0355).
 *
 * <p>
 * The game loads the background {@link #VALLEY} of {@code BackgroundExample} (a floor in perspective, mountains and
 * clouds, over the images of the perspective floor example, all served by the resources the caller gives) into a
 * {@code Background}, which it tells to a {@link BackgroundReloader} ({@link BackgroundReloader#add}). Each step
 * advances the background, each frame renders it. At step {@value #CHANGE_STEP} the editor posts a group that gives the
 * near scale of the floor ({@value #NEAR}) the value {@value #DEEP}, as a widget would: the group is applied at the
 * start of the next iteration, before any step, the background reader checks the new file, and the reloader gives the
 * new definition to the background, which keeps the floor in place at the scroll of its last render. The frame that
 * follows the step of the post still draws the old floor, never a half changed one; the next frame draws the new one.
 * </p>
 *
 * @since 11.0.0
 */
public final class BackgroundReloadExample
{
    /** Key of the background file, the one of {@code BackgroundExample}. */
    public static final ResourceKey VALLEY = new ResourceKey("graphics/background/valley.json");
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 640;
    /** Height of the logical frame, in pixels. */
    public static final int HEIGHT = 360;
    /** Speed of the scroll to the right, in pixels per second. */
    public static final double SCROLL_SPEED = 64.0;
    /** Pointer of the near scale of the floor, the second plane of the file. */
    public static final String NEAR = "/perspective/1/scale/near";
    /** Near scale of the floor in the file. */
    public static final double SHALLOW = 2.0;
    /** Near scale of the floor after the change. */
    public static final double DEEP = 3.0;
    /** Step in which the editor posts the change, from 1. */
    public static final int CHANGE_STEP = 20;
    /** Steps run. */
    public static final int STEPS = 40;
    /** Name of the floor plane. */
    static final String FLOOR = "floor";
    /** Rows of the image of the floor. */
    static final int FLOOR_ROWS = 96;

    /**
     * Private constructor.
     */
    private BackgroundReloadExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs the game with its editor for {@value #STEPS} steps, the change posted in step {@value #CHANGE_STEP}, then
     * closes the editor.
     *
     * @param resources The resources of the game: {@link #VALLEY} and the images it names, as the folder of the
     *            examples serves them (read only, never written).
     * @param textures The textures of the render backend.
     * @param storage The writable storage of the game, which receives the journal.
     * @param log The log of the loop and of the editor.
     * @return What the game saw.
     */
    public static Result run(Resources resources, TextureStore textures, ResourceProvider storage, Log log)
    {
        final BackgroundReloadGame game = new BackgroundReloadGame(resources, textures);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, game.getClock(), log, game, game);
        // #region background-reload
        final EditFormat format = new EditFormat(BackgroundLoader.FORMAT,
                                                 BackgroundLoader.getSchema(),
                                                 (root, res, key) -> BackgroundReloadGame.load(res, key));
        final LiveEditor editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                                 loop.getInbox(),
                                                 resources,
                                                 List.of(format),
                                                 new SaveStore(storage),
                                                 log);
        editor.register(BackgroundLoader.FORMAT, game.getReloader());
        // #endregion background-reload
        game.setEditor(editor);
        loop.iterate();
        while (game.getSteps() < STEPS)
        {
            game.getClock().advance(LoopConfig.DEFAULT.stepNanos());
            loop.iterate();
        }
        editor.close();
        game.close();
        return new Result(game.isChangedDuringStep(),
                          game.getScaleAtPost(),
                          game.getScaleNext(),
                          game.getScaleFinal(),
                          editor.getRefusalCount());
    }

    /**
     * What the game saw.
     *
     * @param changedDuringStep {@code true} if the definition of the background changed during a step, which never
     *            happens.
     * @param scaleAtPost The scale of the nearest row of the floor in the frame drawn after the step of the post.
     * @param scaleNext The same, in the next frame.
     * @param scaleFinal The same, in the last frame.
     * @param refusals The changes the editor refused.
     * @since 11.0.0
     */
    public record Result(boolean changedDuringStep,
                         double scaleAtPost,
                         double scaleNext,
                         double scaleFinal,
                         int refusals)
    {
        // Value type of the example.
    }
}
