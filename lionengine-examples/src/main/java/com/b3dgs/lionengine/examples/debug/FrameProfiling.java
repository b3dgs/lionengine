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
package com.b3dgs.lionengine.examples.debug;

import com.b3dgs.lionengine.composition.LoopHook;
import com.b3dgs.lionengine.debug.DebugOverlay;
import com.b3dgs.lionengine.debug.Profiler;
import com.b3dgs.lionengine.input.InputState;

/**
 * The loop hook of {@link DebugOverlayDesktop}: measures the parts of a frame with a {@link Profiler}, its update
 * steps, its drawing and its present, and shows and hides the overlay on {@link DebugKeys#TOGGLE} (REQ-DEBUG-001,
 * REQ-DEBUG-006, ADR-0587).
 *
 * <p>
 * The world given the same profiler adds a section per system inside the update. The profiler only measures while the
 * overlay is shown.
 * </p>
 *
 * @since 11.0.0
 */
final class FrameProfiling implements LoopHook
{
    /** Section of the update steps. */
    static final String UPDATE = "update";
    /** Section of the drawing. */
    static final String DRAW = "draw";
    /** Section of the present, which waits for the screen when it is synchronized. */
    static final String PRESENT = "present";

    /** The profiler. */
    private final Profiler profiler;
    /** The overlay that shows it. */
    private final DebugOverlay overlay;
    /** The state of the keyboard. */
    private final InputState input;

    /**
     * Creates the hook.
     *
     * @param profiler The profiler.
     * @param overlay The overlay that shows it.
     * @param input The state of the keyboard.
     */
    FrameProfiling(Profiler profiler, DebugOverlay overlay, InputState input)
    {
        super();

        this.profiler = profiler;
        this.overlay = overlay;
        this.input = input;
    }

    @Override
    public void beforeStep()
    {
        profiler.begin(UPDATE);
    }

    @Override
    public void afterStep()
    {
        if (input.wasPressed(DebugKeys.TOGGLE))
        {
            overlay.setVisible(!overlay.isVisible());
            profiler.setEnabled(overlay.isVisible());
        }
        profiler.end();
    }

    @Override
    public void beforeRender()
    {
        profiler.begin(DRAW);
    }

    @Override
    public void beforePresent(double alpha, double unscaledDeltaSeconds)
    {
        profiler.end();
        profiler.begin(PRESENT);
    }

    @Override
    public void afterRender()
    {
        profiler.end();
        profiler.frame();
    }
}
