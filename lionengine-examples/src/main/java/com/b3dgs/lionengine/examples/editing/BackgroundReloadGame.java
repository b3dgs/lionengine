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

import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.live.BackgroundReloader;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.graphics.Background;
import com.b3dgs.lionengine.graphics.BackgroundDefinition;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;

/**
 * The game of {@link BackgroundReloadExample}: a background advanced at each step and rendered at each frame; posts the
 * change.
 */
final class BackgroundReloadGame implements UpdateCallback, RenderCallback, AutoCloseable
{
    /** Capacity of the commands. */
    private static final int CAPACITY = 16;

    /**
     * Reads a background file with the reader of the engine: for the game, and to check the file the editor changed.
     *
     * @param resources The resources of the file.
     * @param key The key of the file.
     * @return The definition.
     */
    static BackgroundDefinition load(Resources resources, ResourceKey key)
    {
        return new BackgroundLoader(resources).load(key);
    }

    /** The clock of the loop. */
    private final SimulatedClock clock = new SimulatedClock();
    /** The background. */
    private final Background background;
    /** The reloader of the background files. */
    private final BackgroundReloader reloader;
    /** The commands of a frame. */
    private final CommandBuffer commands = new CommandBuffer(BackgroundReloadExample.WIDTH,
                                                             BackgroundReloadExample.HEIGHT,
                                                             CAPACITY);
    /** The change the editor posts: the near scale of the floor. */
    private final OperationGroup change = new OperationGroup(List.of(Operation.replace(BackgroundReloadExample.NEAR,
                                                                                         BackgroundReloadExample.DEEP)),
                                                             BackgroundReloadExample.FLOOR);
    /** The editor, set before the first step. */
    private LiveEditor editor;
    /** Steps run. */
    private int steps;
    /** Horizontal scroll, in pixels. */
    private double scroll;
    /** {@code true} if the definition changed during a step. */
    private boolean changedDuringStep;
    /** Scale of the nearest row of the floor in the frame after the step of the post. */
    private double scaleAtPost;
    /** Scale of the nearest row of the floor in the frame after it. */
    private double scaleNext;
    /** Scale of the nearest row of the floor in the last frame. */
    private double scaleFinal;

    /**
     * Creates the game: its background and the reloader that knows it.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    BackgroundReloadGame(Resources resources, TextureStore textures)
    {
        final BackgroundDefinition definition = load(resources, BackgroundReloadExample.VALLEY);
        background = new Background(definition, new ImageCache(resources, textures));
        reloader = new BackgroundReloader(resources);
        reloader.add(BackgroundReloadExample.VALLEY, background);
    }

    /**
     * Returns the clock of the loop.
     *
     * @return The clock.
     */
    SimulatedClock getClock()
    {
        return clock;
    }

    /**
     * Returns the reloader of the background files.
     *
     * @return The reloader.
     */
    BackgroundReloader getReloader()
    {
        return reloader;
    }

    /**
     * Sets the editor.
     *
     * @param editor The editor.
     */
    void setEditor(LiveEditor editor)
    {
        this.editor = editor;
    }

    /**
     * Returns the steps run.
     *
     * @return The steps.
     */
    int getSteps()
    {
        return steps;
    }

    /**
     * Returns whether the definition of the background changed during a step.
     *
     * @return {@code true} if it did.
     */
    boolean isChangedDuringStep()
    {
        return changedDuringStep;
    }

    /**
     * Returns the scale of the floor in the frame after the step of the post.
     *
     * @return The scale of its nearest row.
     */
    double getScaleAtPost()
    {
        return scaleAtPost;
    }

    /**
     * Returns the scale of the floor in the frame after it.
     *
     * @return The scale of its nearest row.
     */
    double getScaleNext()
    {
        return scaleNext;
    }

    /**
     * Returns the scale of the floor in the last frame.
     *
     * @return The scale of its nearest row.
     */
    double getScaleFinal()
    {
        return scaleFinal;
    }

    @Override
    public void update(double seconds)
    {
        steps++;
        final BackgroundDefinition before = background.getDefinition();
        if (editor.stepsWorld())
        {
            background.update(seconds);
            scroll += BackgroundReloadExample.SCROLL_SPEED * seconds;
        }
        changedDuringStep |= before != background.getDefinition();
        if (steps == BackgroundReloadExample.CHANGE_STEP)
        {
            editor.post(BackgroundReloadExample.VALLEY, change);
        }
    }

    @Override
    public void render(double alpha, double elapsedSeconds)
    {
        commands.clear();
        background.render(commands, scroll, 0.0, BackgroundReloadExample.WIDTH, BackgroundReloadExample.HEIGHT);
        scaleFinal = background.getPerspective(BackgroundReloadExample.FLOOR)
                               .getRowScale(BackgroundReloadExample.FLOOR_ROWS - 1);
        if (steps == BackgroundReloadExample.CHANGE_STEP)
        {
            scaleAtPost = scaleFinal;
        }
        else if (steps == BackgroundReloadExample.CHANGE_STEP + 1)
        {
            scaleNext = scaleFinal;
        }
    }

    @Override
    public void close()
    {
        reloader.remove(BackgroundReloadExample.VALLEY, background);
        background.close();
    }
}
