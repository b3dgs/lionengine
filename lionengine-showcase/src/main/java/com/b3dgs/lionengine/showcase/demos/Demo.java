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
package com.b3dgs.lionengine.showcase.demos;

import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * One technical demo: a capability of the engine shown alone, in the whole frame. It is created when the player enters
 * it, on the runtime thread, and closed when they leave it.
 *
 * @since 11.0.0
 */
public interface Demo
{
    /**
     * Advances the demo by one step.
     *
     * @param seconds The duration of the step, in seconds.
     */
    void update(double seconds);

    /**
     * Draws the demo, on the layers under {@link DemoKit#LAYER_PANEL}.
     *
     * @param commands The frame.
     * @param alpha The part of a step since the last one, in {@code [0, 1)}.
     */
    void render(CommandBuffer commands, double alpha);
}
