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
package com.b3dgs.lionengine.editor.swing.view;

import java.util.Arrays;

import com.b3dgs.lionengine.editor.view.ViewScene;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;

/**
 * A scene of a test: a square of one color at a position of the logical frame, which moves one pixel to the right per
 * step; its texture released when it closes.
 */
final class SquareScene implements ViewScene
{
    /** Side of the square in pixels. */
    static final int SIDE = 2;

    /**
     * Returns the pixels of a square of one color.
     *
     * @param argb The color.
     * @return The pixels.
     */
    private static int[] square(int argb)
    {
        final int[] pixels = new int[SIDE * SIDE];
        Arrays.fill(pixels, argb);
        return pixels;
    }

    /** Backend of the view. */
    private final RenderBackend backend;
    /** Texture of the square. */
    private final int texture;
    /** Left edge of the square at step 0. */
    private final int x;
    /** Top edge of the square. */
    private final int y;
    /** Steps run. */
    private int steps;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the scene.
     *
     * @param backend The backend of the view.
     * @param argb The color of the square.
     * @param x The left edge of the square at step 0.
     * @param y The top edge of the square.
     */
    SquareScene(RenderBackend backend, int argb, int x, int y)
    {
        this.backend = backend;
        texture = backend.getTextureStore().create(SIDE, SIDE, square(argb));
        this.x = x;
        this.y = y;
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
     * Tells whether the scene is closed.
     *
     * @return {@code true} once closed.
     */
    boolean isClosed()
    {
        return closed;
    }

    @Override
    public void update(double stepSeconds)
    {
        steps++;
    }

    @Override
    public void render(CommandBuffer buffer, double alpha)
    {
        final int left = x + steps;
        buffer.add(texture, 0, 0, SIDE, SIDE).position((float) left, (float) y);
    }

    @Override
    public void close()
    {
        closed = true;
        backend.getTextureStore().release(texture);
    }
}
