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
package com.b3dgs.lionengine.debug.drawing;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Describes the entries of a recorded frame by their geometry, to compare what a drawing adds with what the shapes and
 * the font add when called directly, in the tests of the drawings of the module.
 */
final class EntrySignatures
{
    /** Logical frame width. */
    static final int WIDTH = 160;
    /** Logical frame height. */
    static final int HEIGHT = 120;

    /**
     * Private constructor.
     */
    private EntrySignatures()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Describes the entries of a frame that have a tint, in the order of the frame.
     *
     * @param frame The recorded frame.
     * @param tint The tint.
     * @return One line per entry.
     */
    static List<String> of(List<RecordedCommand> frame, int tint)
    {
        final List<String> signatures = new ArrayList<>();
        for (final RecordedCommand command : frame)
        {
            if (command.getTint() == tint)
            {
                signatures.add(command.getX()
                               + " "
                               + command.getY()
                               + " "
                               + command.getScaleX()
                               + " "
                               + command.getScaleY()
                               + " "
                               + command.getRotation());
            }
        }
        return signatures;
    }

    /**
     * Describes what a call adds to a fresh buffer, for the entries of a tint.
     *
     * @param backend The recording backend.
     * @param tint The tint.
     * @param call The call, given a fresh buffer.
     * @return One line per entry.
     */
    static List<String> expected(RecordingBackend backend, int tint, Consumer<CommandBuffer> call)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        call.accept(commands);
        backend.present(commands);
        return of(backend.getLastFrame(), tint);
    }

    /**
     * Describes the lines of a color, drawn directly by the shapes.
     *
     * @param backend The recording backend.
     * @param shapes The shapes.
     * @param color The color of the lines.
     * @param lines The lines, each {@code x1, y1, x2, y2}, in pixels.
     * @return One line per entry.
     */
    static List<String> lines(RecordingBackend backend, Shapes shapes, int color, float[]... lines)
    {
        return expected(backend, color, commands ->
        {
            shapes.color(color);
            for (final float[] line : lines)
            {
                shapes.line(commands, line[0], line[1], line[2], line[3]);
            }
        });
    }

    /**
     * Creates the view of a frame from its scale and the place of the world origin on the screen.
     *
     * @param scale The scale, in pixels per meter.
     * @param offsetX The horizontal screen position of the world origin, in pixels.
     * @param offsetY The vertical screen position of the world origin, in pixels, Y down.
     * @return The view.
     */
    static CameraView view(double scale, double offsetX, double offsetY)
    {
        final Camera camera = new Camera(WIDTH, HEIGHT, WIDTH / scale);
        camera.setPosition((WIDTH / 2.0 - offsetX) / scale, (offsetY - HEIGHT / 2.0) / scale);
        final CameraView view = new CameraView();
        view.sample(camera, 1.0);
        return view;
    }
}
