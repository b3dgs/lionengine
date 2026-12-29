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
package com.b3dgs.lionengine.debug;

import java.util.ArrayList;
import java.util.List;

/**
 * One section of a {@link Profiler}: its place in the tree and its times over the window.
 */
final class ProfilerSection
{
    /** What the section measures, a name or a system, {@code null} for the root. */
    private final Object key;
    /** Name shown. */
    private final String name;
    /** Section it is in, itself for the root. */
    private final ProfilerSection parent;
    /** Number of sections it is in, the root not counted, {@code -1} for the root. */
    private final int depth;
    /** Sections in it, in the order of their first call. */
    private final List<ProfilerSection> children = new ArrayList<>();
    /** Time of each frame of the window, in nanoseconds, a ring. */
    private final long[] nanos;
    /** Time of the window, in nanoseconds. */
    private long total;
    /** Time of the frame that runs, in nanoseconds. */
    private long current;
    /** Clock at the last start, in nanoseconds. */
    private long start;
    /** Calls of the frame that runs. */
    private int running;
    /** Calls of the last frame. */
    private int calls;

    /**
     * Creates the root, which holds the sections that are in no other.
     */
    ProfilerSection()
    {
        super();

        key = null;
        name = "";
        parent = this;
        depth = -1;
        nanos = new long[1];
    }

    /**
     * Creates a section never called.
     *
     * @param key What it measures.
     * @param name The name shown.
     * @param parent The section it is in.
     * @param frames The number of frames of the window.
     */
    ProfilerSection(Object key, String name, ProfilerSection parent, int frames)
    {
        super();

        this.key = key;
        this.name = name;
        this.parent = parent;
        depth = parent.depth + 1;
        nanos = new long[frames];
    }

    /**
     * Returns the section in this one that measures something. Allocates nothing.
     *
     * @param searched A name, compared by value, or a system, by identity.
     * @return The section, {@code null} if none.
     */
    ProfilerSection find(Object searched)
    {
        ProfilerSection found = null;
        final int count = children.size();
        for (int i = 0; i < count && found == null; i++)
        {
            final ProfilerSection child = children.get(i);
            if (child.key == searched || searched instanceof String && searched.equals(child.key))
            {
                found = child;
            }
        }
        return found;
    }

    /**
     * Adds a section in this one, after the others.
     *
     * @param child The section.
     */
    void add(ProfilerSection child)
    {
        children.add(child);
    }

    /**
     * Returns the number of sections in this one, at any depth.
     *
     * @return The number of sections.
     */
    int countInside()
    {
        int count = children.size();
        for (final ProfilerSection child : children)
        {
            count += child.countInside();
        }
        return count;
    }

    /**
     * Starts a call.
     *
     * @param now The clock, in nanoseconds.
     */
    void open(long now)
    {
        start = now;
        running++;
    }

    /**
     * Ends a call.
     *
     * @param now The clock, in nanoseconds.
     */
    void close(long now)
    {
        current += Math.max(0L, now - start);
    }

    /**
     * Puts the frame that runs in the window, in place of the oldest one.
     *
     * @param slot The slot of the frame in the ring.
     */
    void frame(int slot)
    {
        total += current - nanos[slot];
        nanos[slot] = current;
        calls = running;
        current = 0L;
        running = 0;
    }

    /**
     * Returns what the section measures.
     *
     * @return The key, {@code null} for the root.
     */
    Object getKey()
    {
        return key;
    }

    /**
     * Returns the name shown.
     *
     * @return The name.
     */
    String getName()
    {
        return name;
    }

    /**
     * Returns the section it is in.
     *
     * @return The section, itself for the root.
     */
    ProfilerSection getParent()
    {
        return parent;
    }

    /**
     * Returns the number of sections it is in.
     *
     * @return The depth, {@code 0} for a section in no other.
     */
    int getDepth()
    {
        return depth;
    }

    /**
     * Returns the calls of the last frame.
     *
     * @return The number of calls.
     */
    int getCalls()
    {
        return calls;
    }

    /**
     * Returns the time of the window.
     *
     * @return The time, in nanoseconds.
     */
    long getTotal()
    {
        return total;
    }

    /**
     * Returns the longest time in a frame of the window.
     *
     * @return The time, in nanoseconds.
     */
    long getMax()
    {
        long max = 0L;
        for (final long value : nanos)
        {
            max = Math.max(max, value);
        }
        return max;
    }
}
