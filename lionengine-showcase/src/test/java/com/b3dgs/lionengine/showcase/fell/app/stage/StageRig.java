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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The parts of the stage over the files of the game and a recording backend, for the tests of the package.
 */
final class StageRig implements AutoCloseable
{
    /** Step of the game, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** Seconds of the cycle of the hours. */
    static final double PERIOD = 240.0;
    /** Middle of the dawn, in seconds of the cycle. */
    static final double DAWN = 4.0;
    /** Middle of the day. */
    static final double DAY = 58.0;
    /** Middle of the dusk. */
    static final double DUSK = 126.0;
    /** Middle of the night. */
    static final double NIGHT = 186.0;

    /** Entries of a command buffer. */
    private static final int CAPACITY = 512;

    /**
     * Returns the resources of the game.
     *
     * @return The resources.
     */
    static Resources resources()
    {
        return PackagedResources.create(Tuning.class);
    }

    /** The backend. */
    final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    final CommandBuffer commands = new CommandBuffer(StageCamera.WIDTH, StageCamera.HEIGHT, CAPACITY);
    /** The camera. */
    final StageCamera camera = new StageCamera();
    /** The hours. */
    final Hours hours;
    /** The weather, clear until a test chooses another one. */
    final Weather weather;
    /** The pictures of the parts made by a test. */
    final Pictures pictures;

    /**
     * Loads the hours.
     */
    StageRig()
    {
        super();

        backend.keepLastFrames(1);
        final Resources resources = resources();
        final ImageCache cache = new ImageCache(resources, backend);
        hours = new Hours(resources, cache, backend, StageCamera.HEIGHT);
        pictures = new Pictures(resources, cache, hours);
        weather = new Weather(hours.getCycle());
        weather.choose(Stage.WEATHER_CLEAR);
        weather.start(1L);
    }

    /**
     * Sets the hour.
     *
     * @param second The second of the cycle.
     */
    void hour(double second)
    {
        hours.setPosition(second / PERIOD);
    }

    /**
     * Holds a weather, at its full strength.
     *
     * @param kind The constant of the stage.
     */
    void weather(int kind)
    {
        weather.choose(kind);
        weather.start(1L);
        for (int i = 0; i < Math.ceil(Weather.QUICK_FADE / STEP) + 1; i++)
        {
            weather.update(STEP);
        }
        weather.sample();
    }

    /**
     * Presents the commands and clears them.
     *
     * @return The commands drawn, by layer then submission.
     */
    List<RecordedCommand> present()
    {
        backend.present(commands);
        commands.clear();
        return backend.getLastFrame();
    }

    @Override
    public void close()
    {
        pictures.release();
        hours.release();
    }
}
