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
package com.b3dgs.lionengine.showcase.meadow.app;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.debug.AllocationCounter;
import com.b3dgs.lionengine.debug.DebugOverlay;
import com.b3dgs.lionengine.debug.FrameStats;
import com.b3dgs.lionengine.debug.LogConsole;
import com.b3dgs.lionengine.debug.Profiler;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.meadow.Actors;

/**
 * The debug overlay of a development build of Fox Hop (REQ-DEBUG-001 to REQ-DEBUG-004, ADR-0215): the frame times, the
 * draw calls, the heap and the allocation of the runtime thread, the collision boxes of the actors, and the log
 * console, and the time each system of the world takes ({@link Profiler}, REQ-DEBUG-006, ADR-0621), drawn over the play
 * scene with the font of the game, hidden until the debug key is pressed. A desktop source: the game enables it from
 * {@link FoxHop} on the launch argument, and the Android build leaves it out.
 *
 * <p>
 * The tools allocate nothing per frame. The boxes are bound to the world of the actors of the stage and bound again
 * when the stage starts over with other actors.
 * </p>
 *
 * @since 11.0.0
 */
final class DebugProbe implements Probe
{
    /** Log of the game, whose sink the console is in front of. */
    private final Log log;
    /** Commands of the frame. */
    private final CommandBuffer commands;
    /** Render backend, for the draw calls. */
    private final RenderBackend backend;
    /** Shapes of the boxes and the overlay. */
    private final Shapes shapes;
    /** Log console. */
    private final LogConsole console;
    /** Frame statistics. */
    private final FrameStats stats = new FrameStats();
    /** Time of each system of the world, measured while the overlay is shown. */
    private final Profiler profiler = new Profiler();
    /** Overlay. */
    private final DebugOverlay overlay;
    /** The actors the boxes are bound to. */
    private Actors boundActors;
    /** The collision boxes of the bound actors. */
    private CollisionBoxes boxes;

    /**
     * Creates the tools, hidden, and installs the console in the log.
     *
     * @param game The game: its font and its commands.
     * @param backend The render backend of the game.
     * @param log The log of the game; its level chooses what reaches the console.
     * @param counter The allocation counter of the runtime thread, {@code null} for none.
     */
    DebugProbe(Game game, RenderBackend backend, Log log, AllocationCounter counter)
    {
        this.log = log;
        this.backend = backend;
        commands = game.getCommands();
        console = new LogConsole(log.getSink());
        log.setSink(console);
        shapes = new Shapes(backend.getTextureStore());
        overlay = new DebugOverlay(game.getAssets().getFont(), shapes, stats, console);
        overlay.setAllocationCounter(counter);
        overlay.setProfiler(profiler);
        overlay.setVisible(false);
        profiler.setEnabled(false);
    }

    @Override
    public void step()
    {
        stats.step();
    }

    @Override
    public void toggle()
    {
        overlay.setVisible(!overlay.isVisible());
        profiler.setEnabled(overlay.isVisible());
    }

    @Override
    public void render(Actors actors, CameraView view, double alpha, double unscaledDeltaSeconds)
    {
        stats.frame(unscaledDeltaSeconds);
        if (overlay.isVisible())
        {
            profiler.frame();
            if (actors != boundActors)
            {
                actors.getWorld().setSystemListener(profiler);
                boxes = new CollisionBoxes(actors.getWorld(),
                                           actors.getTransformables(),
                                           actors.getCollidables(),
                                           shapes);
                boundActors = actors;
            }
            boxes.draw(commands, view, Game.WIDTH, Game.HEIGHT, alpha);
            overlay.draw(commands, backend);
        }
    }

    @Override
    public void close()
    {
        log.setSink(console.getNext());
        shapes.close();
    }

    /**
     * Returns the overlay.
     *
     * @return The overlay.
     */
    DebugOverlay getOverlay()
    {
        return overlay;
    }

    /**
     * Returns the profiler of the systems of the world.
     *
     * @return The profiler, enabled while the overlay is shown.
     */
    Profiler getProfiler()
    {
        return profiler;
    }

    /**
     * Returns the log console.
     *
     * @return The console installed in the log.
     */
    LogConsole getConsole()
    {
        return console;
    }
}
