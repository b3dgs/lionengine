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
package com.b3dgs.lionengine.editor.swing.ground;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.SwingWorker;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Learns the grounds of a tileset away from the window.
 */
final class GroundLearning extends SwingWorker<GroundSet, Void>
{
    /** The logger. */
    private static final Logger LOG = Logger.getLogger(GroundLearning.class.getName());

    /** The grounds of each tileset. */
    private final GroundLibrary grounds;
    /** The maps. */
    private final List<GroundLibrary.Source> sources;
    /** The tileset. */
    private final ResourceKey key;
    /** Told at the end what went wrong, {@code null} for nothing. */
    private final Consumer<String> ended;

    /**
     * Create the work.
     * 
     * @param grounds The grounds of each tileset.
     * @param sources The maps.
     * @param key The tileset.
     * @param ended Told at the end what went wrong, {@code null} for nothing.
     */
    GroundLearning(GroundLibrary grounds,
                   List<GroundLibrary.Source> sources,
                   ResourceKey key,
                   Consumer<String> ended)
    {
        super();
        this.grounds = grounds;
        this.sources = sources;
        this.key = key;
        this.ended = ended;
    }

    @Override
    protected GroundSet doInBackground() throws Exception
    {
        return grounds.learn(sources, key);
    }

    @Override
    protected void done()
    {
        String failure = null;
        try
        {
            get();
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
            failure = "stopped";
        }
        catch (final ExecutionException exception)
        {
            failure = String.valueOf(exception.getCause().getMessage());
            LOG.log(Level.FINE, exception, () -> "Grounds not learnt: " + key);
        }
        ended.accept(failure);
    }
}
