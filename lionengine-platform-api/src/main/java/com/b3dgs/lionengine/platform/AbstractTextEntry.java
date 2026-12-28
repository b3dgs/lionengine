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
package com.b3dgs.lionengine.platform;

import java.util.concurrent.atomic.AtomicReference;

import com.b3dgs.lionengine.Checks;

/**
 * Base of the {@link TextEntry} of a platform: holds what the game asked, which the platform applies on its own thread
 * (REQ-PLATFORM-010, ADR-0550).
 *
 * <p>
 * Threads: the methods of {@link TextEntry} on the runtime thread, {@link #setCoveredHeight(int)} and the readings from
 * any thread.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class AbstractTextEntry implements TextEntry
{
    /** Whether the entry is started. */
    private volatile boolean started;
    /** Place of the caret. */
    private final AtomicReference<Caret> caret = new AtomicReference<>(new Caret(0.0, 0.0, 0.0));
    /** Height covered. */
    private volatile int coveredHeight;

    /**
     * Creates the entry, not started.
     */
    protected AbstractTextEntry()
    {
        super();
    }

    /**
     * Called on the runtime thread when the game starts the entry, again if it is already started.
     */
    protected abstract void onStarted();

    /**
     * Called on the runtime thread when the game stops the started entry.
     */
    protected abstract void onStopped();

    /**
     * Called on the runtime thread when the caret moves.
     */
    protected abstract void onCaretMoved();

    /**
     * Sets the height the on-screen keyboard covers.
     *
     * @param height The height in device pixels, a negative one taken as none.
     */
    public final void setCoveredHeight(int height)
    {
        coveredHeight = Math.max(0, height);
    }

    /**
     * Returns the left edge of the caret on the surface.
     *
     * @param geometry The presentation geometry.
     * @return The position in device pixels.
     */
    public final int getCaretX(PresentationGeometry geometry)
    {
        return (int) Math.floor(geometry.x() + caret.get().x() * geometry.scaleX());
    }

    /**
     * Returns the top edge of the caret on the surface.
     *
     * @param geometry The presentation geometry.
     * @return The position in device pixels, Y down.
     */
    public final int getCaretY(PresentationGeometry geometry)
    {
        return (int) Math.floor(geometry.y() + caret.get().y() * geometry.scaleY());
    }

    /**
     * Returns the height of the caret on the surface.
     *
     * @param geometry The presentation geometry.
     * @return The height in device pixels (one or more).
     */
    public final int getCaretHeight(PresentationGeometry geometry)
    {
        return Math.max(1, (int) Math.ceil(caret.get().height() * geometry.scaleY()));
    }

    @Override
    public final void start()
    {
        started = true;
        onStarted();
    }

    @Override
    public final void stop()
    {
        if (started)
        {
            started = false;
            onStopped();
        }
    }

    @Override
    public final boolean isStarted()
    {
        return started;
    }

    @Override
    public final void setCaret(double x, double y, double height)
    {
        Checks.finite(x, y, "Caret");
        final double size = Checks.notNegative(height, "Caret height");
        final Caret last = caret.get();
        final boolean moved = Double.compare(x, last.x()) != 0 || Double.compare(y, last.y()) != 0;
        if (moved || Double.compare(size, last.height()) != 0)
        {
            caret.set(new Caret(x, y, size));
            onCaretMoved();
        }
    }

    @Override
    public final int getCoveredHeight()
    {
        return coveredHeight;
    }

    /**
     * Place of the caret.
     *
     * @param x The left edge in pixels of the logical frame.
     * @param y The top edge in pixels of the logical frame.
     * @param height The height in pixels of the logical frame.
     */
    private record Caret(double x, double y, double height)
    {
        // Values only.
    }
}
