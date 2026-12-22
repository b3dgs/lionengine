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

import com.b3dgs.lionengine.Inbox;

/**
 * Posts the events of a platform to the inbox of its loop, and keeps the state a full inbox refuses (ADR-0018,
 * ADR-0459, REQ-PLATFORM-002).
 *
 * <p>
 * The last surface size and the last change to the background or the foreground must reach the loop: a lost one would
 * leave a wrong geometry until the next resize, or the loop paused. When the inbox refuses one of them, it is kept, the
 * newest of its kind only, and posted again by {@link #retry(Inbox)} at the frame boundary, once the loop has emptied
 * its inbox. The other events (focus, close, context) are not kept: the inbox logs their loss.
 * </p>
 *
 * <p>
 * Threads: {@link #post(Inbox, PlatformEvent)} on any thread, {@link #retry(Inbox)} on the runtime thread. Nothing is
 * allocated by {@link #retry(Inbox)}, called at each frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlatformEvents
{
    /**
     * Tells whether a kind of event moves the application between the background and the foreground.
     *
     * @param kind The kind of event.
     * @return {@code true} for {@code BACKGROUND} and {@code FOREGROUND}.
     */
    private static boolean isLifecycle(PlatformEvent.Kind kind)
    {
        return kind == PlatformEvent.Kind.BACKGROUND || kind == PlatformEvent.Kind.FOREGROUND;
    }

    /** Lock of the kept events. */
    private final Object lock = new Object();
    /** Resize refused, {@code null} if none. */
    private PlatformEvent surface;
    /** Background or foreground event refused, {@code null} if none. */
    private PlatformEvent lifecycle;
    /** {@code true} while an event is kept, read without the lock. */
    private volatile boolean kept;

    /**
     * Creates the poster of a platform, no event kept.
     */
    public PlatformEvents()
    {
        super();
    }

    /**
     * Posts an event. A resize replaces the one kept, if any; a background or foreground event kept and followed by the
     * opposite one leaves the application where the loop last saw it, so neither is posted.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param event The event (never {@code null}).
     * @return {@code true} if the inbox accepted the event, {@code false} if it was refused (then kept if it is a
     *         resize, a background or a foreground event) or annulled the one kept.
     */
    public boolean post(Inbox inbox, PlatformEvent event)
    {
        final PlatformEvent.Kind kind = event.getKind();
        synchronized (lock)
        {
            final boolean annulled = isLifecycle(kind) && lifecycle != null && lifecycle.getKind() != kind;
            final boolean accepted = !annulled && inbox.post(event);
            final PlatformEvent refused = accepted || annulled ? null : event;
            if (isLifecycle(kind))
            {
                lifecycle = refused;
            }
            else if (kind == PlatformEvent.Kind.SURFACE_RESIZED)
            {
                surface = refused;
            }
            kept = surface != null || lifecycle != null;
            return accepted;
        }
    }

    /**
     * Posts again the events kept, if any, for the next delivery. Called by the platform on the runtime thread after
     * each iteration of the loop, which emptied the inbox.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     */
    public void retry(Inbox inbox)
    {
        if (kept)
        {
            synchronized (lock)
            {
                if (surface != null && inbox.post(surface))
                {
                    surface = null;
                }
                if (lifecycle != null && inbox.post(lifecycle))
                {
                    lifecycle = null;
                }
                kept = surface != null || lifecycle != null;
            }
        }
    }
}
