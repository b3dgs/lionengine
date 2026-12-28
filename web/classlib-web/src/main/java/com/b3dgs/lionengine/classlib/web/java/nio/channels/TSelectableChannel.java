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
package com.b3dgs.lionengine.classlib.web.java.nio.channels;

import java.io.IOException;

/**
 * {@code java.nio.channels.SelectableChannel} in the browser.
 *
 * @since 11.0.0
 */
public abstract class TSelectableChannel
{
    /**
     * Creates the channel.
     */
    protected TSelectableChannel()
    {
        super();
    }

    /**
     * Sets whether the channel blocks.
     *
     * @param block Whether it blocks.
     * @return The channel.
     * @throws IOException If it fails.
     */
    public abstract TSelectableChannel configureBlocking(boolean block) throws IOException;

    /**
     * Closes the channel.
     *
     * @throws IOException If it fails.
     */
    public abstract void close() throws IOException;
}
