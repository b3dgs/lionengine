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
package com.b3dgs.lionengine.showcase.demos.world;

import com.b3dgs.lionengine.debug.DebugOverlay;
import com.b3dgs.lionengine.debug.FrameStats;
import com.b3dgs.lionengine.debug.Profiler;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The time of each frame and of each system, and the panel that shows them.
 *
 * @since 11.0.0
 */
final class Measures
{
    /** The letters of the panel. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Left edge of the panel, in pixels. */
    private static final int PANEL_X = 340;
    /** Top of the panel, in pixels. */
    private static final int PANEL_Y = 30;
    /** Nanoseconds of a second. */
    private static final double NANOS = 1.0e9;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The time of each frame. */
    private final FrameStats stats = new FrameStats();
    /** The time of each system. */
    private final Profiler profiler = new Profiler();
    /** The panel. */
    private final DebugOverlay overlay;
    /** Time of the last frame, in nanoseconds. */
    private long last = System.nanoTime();

    /**
     * Creates the panel.
     *
     * @param kit What the demo uses.
     */
    Measures(DemoKit kit)
    {
        super();

        this.kit = kit;
        overlay = new DebugOverlay(new FontLoader(kit.getResources()).load(kit.getSheets(), FONT),
                                   kit.getShapes(),
                                   stats,
                                   null);
        overlay.setLayer(DemoKit.LAYER_PANEL - 1);
        overlay.setPosition(PANEL_X, PANEL_Y);
        overlay.setProfiler(profiler);
    }

    /**
     * Returns the time of each system.
     *
     * @return The profiler.
     */
    Profiler getProfiler()
    {
        return profiler;
    }

    /**
     * Shows or hides the panel.
     */
    void toggle()
    {
        overlay.setVisible(!overlay.isVisible());
    }

    /**
     * Counts a step.
     */
    void step()
    {
        stats.step();
    }

    /**
     * Ends a frame and draws the panel.
     *
     * @param commands The commands of the frame.
     */
    void render(CommandBuffer commands)
    {
        final long now = System.nanoTime();
        stats.frame((now - last) / NANOS);
        last = now;
        profiler.frame();
        overlay.draw(commands, kit.getRenderer());
    }
}
