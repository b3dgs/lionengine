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

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.LiveObjects;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;
import com.b3dgs.lionengine.ui.UiInput;

/**
 * The game of {@link PointerEdit}: fills the input of the editor as a mouse, steps its world when the editor says so,
 * draws the editor.
 */
final class PointerGame implements UpdateCallback, RenderCallback
{
    /** Width of the frame, in pixels. */
    static final int WIDTH = 640;
    /** Height of the frame, in pixels. */
    static final int HEIGHT = 360;

    /** Layer of the interface. */
    private static final int LAYER = 100;
    /** Capacity of the command buffer. */
    private static final int COMMANDS = 512;
    /** Pixels per meter, the zoom of the camera included. */
    private static final double SCALE = 32.0;
    /** Horizontal position of the world origin, in pixels. */
    private static final double ORIGIN_X = 320.0;
    /** Vertical position of the world origin, in pixels. */
    private static final double ORIGIN_Y = 300.0;
    /** Horizontal center of the crate, in meters. */
    private static final double CRATE_X = 2.0;
    /** Vertical center of the crate, in meters. */
    private static final double CRATE_Y = 1.0;
    /** Size of the crate, in meters. */
    private static final double CRATE_SIZE = 1.0;
    /** Height of a row with a mouse, plus the spacing. */
    private static final int ROW = LiveEditor.MOUSE_ROW + LiveEditor.SPACING;
    /** Row of the button of the movable trait in the page of the file. */
    private static final int TRAIT_ROW = 1;
    /** Row of the stepper of {@code maxSpeed} in the page of the trait. */
    private static final int SPEED_ROW = 3;
    /** Index of the step button in the controls bar. */
    private static final int STEP_BUTTON = 1;
    /** Horizontal position over the {@code +} part of a stepper of the panel. */
    private static final double PLUS_X = LiveEditor.PANEL_WIDTH - 4.0;

    /**
     * Returns the vertical center of a row of the panel.
     *
     * @param row The row.
     * @return The pixel.
     */
    private static double row(int row)
    {
        return 2.0 * ROW + row * ROW + LiveEditor.MOUSE_ROW / 2.0;
    }

    /**
     * Creates the view of the game: its camera does not move, so it is sampled once.
     *
     * @return The view, the world origin at {@link #ORIGIN_X}, {@link #ORIGIN_Y}.
     */
    private static CameraView createView()
    {
        final Camera camera = new Camera(WIDTH, HEIGHT, WIDTH / SCALE);
        camera.setPosition((WIDTH / 2.0 - ORIGIN_X) / SCALE, (ORIGIN_Y - HEIGHT / 2.0) / SCALE);
        final CameraView created = new CameraView();
        created.sample(camera, 1.0);
        return created;
    }

    /** The clock of the loop. */
    private final SimulatedClock clock = new SimulatedClock();
    /** The view of the camera. */
    private final CameraView view = createView();
    /** The input of the editor, filled as a mouse. */
    private final UiInput input = new UiInput();
    /** The command buffer of the frame. */
    private final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, COMMANDS);
    /** What the game exposes: the crate. */
    private final LiveObjects objects;
    /** The crate. */
    private final PointerCrate crate;
    /** The horizontal positions of the clicks, in pixels. */
    private final double[] clickX;
    /** The vertical positions of the clicks, in pixels. */
    private final double[] clickY;
    /** The editor, set before the first step. */
    private LiveEditor editor;
    /** Steps run. */
    private int steps;
    /** Maximum speed of the crate just before the click of the step button. */
    private double pausedSpeed;
    /** Render commands of the last frame. */
    private int drawn;

    /**
     * Creates the game.
     *
     * @param crate The crate.
     */
    PointerGame(PointerCrate crate)
    {
        this.crate = crate;
        objects = new LiveObjects(crate.getRegistry());
        objects.addObject(LiveEditExample.CRATE, crate.getId(), CRATE_X, CRATE_Y, CRATE_SIZE, CRATE_SIZE);
        clickX = new double[]
        {
            view.toScreenX(CRATE_X), LiveEditor.PANEL_WIDTH / 2.0, PLUS_X, STEP_BUTTON * (LiveEditor.BUTTON_WIDTH
                                                                                          + LiveEditor.SPACING)
                                                                           + LiveEditor.BUTTON_WIDTH / 2.0
        };
        clickY = new double[]
        {
            view.toScreenY(CRATE_Y), row(TRAIT_ROW), row(SPEED_ROW), LiveEditor.MOUSE_ROW / 2.0
        };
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
     * Returns what the game exposes.
     *
     * @return The objects.
     */
    LiveObjects getObjects()
    {
        return objects;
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
     * Returns the maximum speed of the crate just before the click of the step button.
     *
     * @return The speed, in m/s.
     */
    double getPausedSpeed()
    {
        return pausedSpeed;
    }

    /**
     * Returns the render commands of the last frame.
     *
     * @return The number of commands.
     */
    int getDrawn()
    {
        return drawn;
    }

    @Override
    public void update(double seconds)
    {
        steps++;
        final int click = steps / 2 - 1;
        if (click >= 0 && click < clickX.length)
        {
            final boolean press = steps % 2 == 0;
            input.setPointer(clickX[click], clickY[click], true, true);
            input.setPrimary(press, press, !press);
        }
        else
        {
            input.setPrimary(false, false, false);
        }
        if (steps == PointerEdit.STEP_BUTTON_STEP)
        {
            pausedSpeed = crate.getMaxSpeed();
        }
        editor.update(input, view, seconds);
        if (editor.beginStep())
        {
            crate.flush();
        }
    }

    @Override
    public void render(double alpha, double elapsedSeconds)
    {
        buffer.clear();
        editor.render(buffer, view, LAYER);
        drawn = buffer.size();
    }
}
