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
package com.b3dgs.lionengine.examples.launcher;

import com.b3dgs.lionengine.composition.GameContext;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.composition.LoopHook;
import com.b3dgs.lionengine.launcher.desktop.DesktopLauncher;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Draws over every scene of a game from one place: a bar on the top rows of the frame, as long as the last frame took
 * time, added by a {@link LoopHook} once the scenes rendered and before the frame is presented (REQ-DOC-001, ADR-0542).
 *
 * <p>
 * The game is the one of {@link LaunchExample}, with two more things. Its options give the capacity of its command
 * buffer, the entries of its busiest frame, so that the buffer never grows while the game runs. Its factory sets the
 * hook: no scene knows the bar, which is drawn over the title, over the level and over any scene pushed on them. A fade
 * between two scenes, a debug view or a frame the game shows instead of its scenes are drawn the same way.
 * </p>
 *
 * @since 11.0.0
 */
public final class FrameBarExample implements LoopHook
{
    /** Entries of the busiest frame of the game: the color of a scene, and the bar. */
    public static final int CAPACITY = 2;
    /** Layer of the bar, over the layers of the scenes. */
    public static final int LAYER = 100;
    /** Color of the bar. */
    public static final int COLOR = 0xFFFFC040;
    /** Height of the bar, in logical pixels. */
    public static final int BAR_HEIGHT = 2;
    /** Frame time that fills the width of the frame, in seconds: two frames of a display at 60 Hz. */
    public static final double FULL_SECONDS = 1.0 / 30.0;

    /**
     * Creates the options of the game: those of {@link LaunchExample}, with the capacity of the command buffer.
     *
     * @return The options.
     */
    public static LaunchOptions createOptions()
    {
        return LaunchExample.createOptions().withCommandCapacity(CAPACITY);
    }

    /**
     * Creates the game of {@link LaunchExample}, and sets the hook that draws the bar over its scenes.
     *
     * @param context What the launcher gives the game.
     * @return {@code null}: the scene flow of the game gives the first scene.
     */
    public static Scene create(GameContext context)
    {
        final Shapes shapes = new Shapes(context.getRenderer().getTextureStore());
        context.onClose(shapes::close);
        context.getWiring().setLoopHook(new FrameBarExample(shapes, context.getWiring().getCommands()));
        return LaunchExample.create(context);
    }

    /**
     * Opens the window and runs the game until it ends.
     *
     * @param args The launch arguments: {@value DesktopLauncher#AWT_ARGUMENT} for the AWT window, none for the default.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        DesktopLauncher.launch(createOptions(), FrameBarExample::create, args);
    }

    /** The shapes of the bar. */
    private final Shapes shapes;
    /** The command buffer of the frame. */
    private final CommandBuffer commands;

    /**
     * Creates the hook.
     *
     * @param shapes The shapes of the bar, released by the game.
     * @param commands The command buffer of the frame.
     */
    private FrameBarExample(Shapes shapes, CommandBuffer commands)
    {
        this.shapes = shapes;
        this.commands = commands;
    }

    /**
     * Adds the bar to the frame the scenes rendered: as long as the frame for {@link #FULL_SECONDS}, shorter for a
     * shorter frame time.
     */
    @Override
    public void beforePresent(double alpha, double unscaledDeltaSeconds)
    {
        final double part = Math.min(1.0, unscaledDeltaSeconds / FULL_SECONDS);
        final float length = (float) (part * commands.getLogicalWidth());
        shapes.layer(LAYER).color(COLOR).fillRectangle(commands, 0.0F, 0.0F, length, BAR_HEIGHT);
    }
}
