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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.debug.DebugOverlay;
import com.b3dgs.lionengine.debug.FrameStats;
import com.b3dgs.lionengine.debug.LogConsole;
import com.b3dgs.lionengine.debug.Profiler;
import com.b3dgs.lionengine.debug.drawing.BodyOutlines;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * Shows the debug overlay over a small world: crates bouncing across a trigger zone, a ball and a turning plank, their
 * collision shapes outlined, and the panel of the frame times, the draw calls, the memory and the last log messages
 * (REQ-DEBUG-001 to REQ-DEBUG-004, REQ-DOC-001, ADR-0215, ADR-0377).
 *
 * <p>
 * The example is the scene of the loop wiring. Each update counts a step in the {@link FrameStats} and moves the
 * crates; each render gives the stats the real elapsed time of the frame, writes the frame (background, crates, then
 * the outlines of {@link CollisionBoxes}, a circle for the ball, and of {@link BodyOutlines}, the oriented box of the
 * plank at its angle), resets the viewport and draws the {@link DebugOverlay} last, before the wiring presents it. The
 * game adds a line of its own to the panel, the number of bounces ({@link
 * DebugOverlay#addLine(com.b3dgs.lionengine.debug.DebugLine)}). The {@link LogConsole} is installed in front of the
 * sink of the game's log, so the bounces the log lets through reach both the console and the usual output; {@link
 * #exit()} puts the sink back. On the desktop, {@link DebugOverlayDesktop} gives the overlay the allocation counter of
 * the JDK and a {@link Profiler} ({@link #setProfiler(Profiler)}), and toggles it with {@code F3}.
 * </p>
 *
 * @since 11.0.0
 */
public final class DebugOverlayExample implements Scene
{
    /** Logical frame width, in pixels. */
    public static final int WIDTH = 320;
    /** Logical frame height, in pixels. */
    public static final int HEIGHT = 180;
    /** Color of the background: dark blue. */
    public static final int BACKGROUND = 0xFF203040;
    /** Text of the line of the game in the overlay, before the number of bounces. */
    public static final String BOUNCES = "Bounces: ";

    /** Render backend. */
    private final RenderBackend backend;
    /** Log of the game, whose sink is the console. */
    private final Log log;
    /** Log console. */
    private final LogConsole console;
    /** Shapes of the frame and the overlay. */
    private final Shapes shapes;
    /** Frame statistics. */
    private final FrameStats stats = new FrameStats();
    /** Overlay. */
    private final DebugOverlay overlay;
    /** Commands of the frame. */
    private final CommandBuffer commands;
    /** The world. */
    private final Crates crates;

    /**
     * Creates the example and installs the console in the log.
     *
     * @param backend The render backend.
     * @param commands The commands of the frame.
     * @param font The font of the overlay.
     * @param log The log of the game; its level chooses what reaches the console.
     */
    public DebugOverlayExample(RenderBackend backend, CommandBuffer commands, BitmapFont font, Log log)
    {
        this.backend = backend;
        this.commands = commands;
        this.log = log;
        console = new LogConsole(log.getSink());
        log.setSink(console);
        shapes = new Shapes(backend.getTextureStore());
        overlay = new DebugOverlay(font, shapes, stats, console);
        crates = new Crates(WIDTH, HEIGHT, shapes, log);
        overlay.addLine(line -> line.append(BOUNCES).append(crates.getBounces()));
    }

    @Override
    public void enter()
    {
        // Everything is made with the example.
    }

    /**
     * Counts the step and moves the crates.
     *
     * @param stepSeconds The step, in seconds.
     */
    @Override
    public void update(double stepSeconds)
    {
        stats.step();
        crates.update(stepSeconds);
    }

    /**
     * Counts the frame, writes it with the overlay last.
     *
     * @param alpha The interpolation factor.
     * @param unscaledDeltaSeconds The real time elapsed since the previous frame, in seconds.
     */
    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        stats.frame(unscaledDeltaSeconds);
        shapes.layer(0).color(BACKGROUND).fillRectangle(commands, 0.0F, 0.0F, WIDTH, HEIGHT);
        crates.draw(commands, alpha);
        commands.resetViewport();
        overlay.draw(commands, backend);
    }

    /**
     * Sets the profiler shown by the overlay, which measures each system of the crates.
     *
     * @param profiler The profiler, whose frames the caller ends.
     */
    public void setProfiler(Profiler profiler)
    {
        crates.setSystemListener(profiler);
        overlay.setProfiler(profiler);
    }

    /**
     * Returns the overlay, to show, hide or give a counter to.
     *
     * @return The overlay.
     */
    public DebugOverlay getOverlay()
    {
        return overlay;
    }

    /**
     * Returns the frame statistics.
     *
     * @return The statistics.
     */
    public FrameStats getStats()
    {
        return stats;
    }

    /**
     * Returns the log console.
     *
     * @return The console installed in the log.
     */
    public LogConsole getConsole()
    {
        return console;
    }

    /**
     * Returns the bounces of the crates.
     *
     * @return The number of bounces.
     */
    public int getBounces()
    {
        return crates.getBounces();
    }

    /**
     * Returns the angle of the turning plank, whose outline {@link BodyOutlines} draws.
     *
     * @return The angle, in degrees, counter-clockwise.
     */
    public double getPlankAngle()
    {
        return crates.getPlankAngle();
    }

    /**
     * Puts the previous sink back in the log and releases the shapes.
     */
    @Override
    public void exit()
    {
        log.setSink(console.getNext());
        shapes.close();
    }
}
