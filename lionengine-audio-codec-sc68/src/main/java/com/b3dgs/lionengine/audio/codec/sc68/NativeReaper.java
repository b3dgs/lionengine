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
package com.b3dgs.lionengine.audio.codec.sc68;

import java.lang.ref.PhantomReference;
import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.util.HashSet;
import java.util.Set;

import com.b3dgs.sc68.Sc68;

/**
 * Releases the native decoder of a source dropped before the end of its track (ADR-0355).
 *
 * <p>
 * {@code PcmSource} has no close: the engine drops a source when its sound is stopped or released. Each source is
 * watched by a phantom reference holding its native decoder; the decoders of the sources found unreachable are closed
 * at the next opening of a source, so no thread is added and at most the decoders of the sources dropped since the last
 * opening are held. {@code java.lang.ref.Cleaner} would do the same with a thread, but Android has it only from API 33.
 * </p>
 *
 * <p>
 * Threads: thread-safe; sources are opened by the loading workers and the backend thread.
 * </p>
 */
final class NativeReaper
{
    /** The references of the sources found unreachable. */
    private static final ReferenceQueue<Sc68Source> DROPPED = new ReferenceQueue<>();
    /** The references of the watched sources, kept reachable until they are polled. */
    private static final Set<Watch> WATCHED = new HashSet<>();

    /**
     * Watches a source, so that its native decoder is closed once the source is unreachable.
     *
     * @param source The source.
     * @param music Its native decoder.
     */
    static void watch(Sc68Source source, Sc68 music)
    {
        synchronized (WATCHED)
        {
            WATCHED.add(new Watch(source, music));
        }
    }

    /**
     * Closes the native decoders of the sources found unreachable.
     */
    static void releaseDropped()
    {
        Reference<?> reference = DROPPED.poll();
        while (reference != null)
        {
            final Watch watch = (Watch) reference;
            synchronized (WATCHED)
            {
                WATCHED.remove(watch);
            }
            watch.release();
            reference = DROPPED.poll();
        }
    }

    /**
     * Returns the number of watched sources not released yet, for the tests.
     *
     * @return The number of sources.
     */
    static int getWatched()
    {
        synchronized (WATCHED)
        {
            return WATCHED.size();
        }
    }

    /**
     * Private constructor.
     */
    private NativeReaper()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The phantom reference of a source, holding its native decoder.
     */
    private static final class Watch extends PhantomReference<Sc68Source>
    {
        /** The native decoder of the source. */
        private final Sc68 music;

        /**
         * Creates a watch.
         *
         * @param source The source.
         * @param music Its native decoder.
         */
        Watch(Sc68Source source, Sc68 music)
        {
            super(source, DROPPED);

            this.music = music;
        }

        /**
         * Closes the native decoder, if the source did not already.
         */
        void release()
        {
            synchronized (music)
            {
                music.close();
            }
        }
    }
}
