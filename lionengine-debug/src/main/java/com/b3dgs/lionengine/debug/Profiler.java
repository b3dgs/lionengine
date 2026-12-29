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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.SystemListener;

/**
 * Tells what takes the time of a frame: the time the runtime thread spends in named sections, that hold others, over
 * the last frames (REQ-DEBUG-006, ADR-0587).
 *
 * <p>
 * The game surrounds what it wants to measure with {@link #begin(String)} and {@link #end()}, each section inside the
 * one that is open, and calls {@link #frame()} once per frame, with no section open. Given to a world with
 * {@link com.b3dgs.lionengine.ecs.World#setSystemListener(SystemListener)}, it measures each system as a section of its
 * own, named after its class or by {@link #setName(GameSystem, String)}. In a game wired by {@code composition}, the
 * loop hook gives the outer sections: the steps, the drawing and the present of a frame. A section called several times
 * in a frame, such as a step that is caught up, adds its times.
 * </p>
 *
 * <p>
 * The sections are read by their index, in the order of a tree: a section, then those in it, in the order of their
 * first call. A section keeps its place for good, so the order does not move while it is read, but the discovery of a
 * new one shifts those that follow. The times are those of the frames ended, over a window of
 * {@value FrameStats#DEFAULT_FRAMES} frames by default; a section not called in a frame counts {@code 0} there. The
 * time of a section holds the time of those in it. It is the time that passed, so it holds the time the thread waited
 * too: a present often waits for the screen.
 * </p>
 *
 * <p>
 * A {@link DebugOverlay} shows the profiler ({@link DebugOverlay#setProfiler(Profiler)}), and
 * {@link #write(StringBuilder)} writes it as text, for a log or a server without a screen. Runtime thread only. A
 * section allocates at its first call, nothing after; so its name is a constant, never made of a changing value.
 * </p>
 *
 * @since 11.0.0
 */
public final class Profiler implements SystemListener
{
    /** Start of the synthetic part of the class name of a lambda. */
    private static final String LAMBDA = "$$";
    /** Error of a section not ended, before its name. */
    private static final String ERROR_OPEN = "Section still open: ";
    /** Nanoseconds in a second. */
    private static final double NANOS = 1.0E9;
    /** Hundredths of a millisecond in a second. */
    private static final double HUNDREDTHS_FACTOR = 100_000.0;
    /** Hundredths in a unit. */
    private static final long HUNDREDTHS = 100L;
    /** Limit under which hundredths need a leading zero. */
    private static final long TWO_DIGITS = 10L;
    /** Space between two values of a line, and before a section for each one that holds it. */
    private static final String GAP = "  ";
    /** Name of the argument in the message of a check. */
    private static final String TARGET_NAME = "Target";
    /** Unit of the times written. */
    private static final String MILLISECONDS = " ms";

    /** Time source. */
    private final Clock clock;
    /** Number of frames of the window. */
    private final int window;
    /** Sections in the order of the tree, the root not included. */
    private final List<ProfilerSection> sections = new ArrayList<>();
    /** Systems named by the game. */
    private final List<GameSystem> namedSystems = new ArrayList<>();
    /** Names of {@link #namedSystems}. */
    private final List<String> systemNames = new ArrayList<>();
    /** Sections that hold the one open, the root first. */
    private final List<ProfilerSection> path = new ArrayList<>();
    /** Root of the sections. */
    private ProfilerSection root;
    /** Section open, the root if none. */
    private ProfilerSection open;
    /** Number of frames in the window. */
    private int frames;
    /** Slot of the next frame. */
    private int next;
    /** Whether the calls are measured. */
    private boolean measuring = true;
    /** Whether the calls are measured from the next frame. */
    private boolean enabled = true;

    /**
     * Creates a profiler over {@value FrameStats#DEFAULT_FRAMES} frames that reads {@code System.nanoTime}.
     */
    public Profiler()
    {
        this(System::nanoTime, FrameStats.DEFAULT_FRAMES);
    }

    /**
     * Creates a profiler with its time source, for example a controllable clock in tests.
     *
     * @param clock The time source (never {@code null}).
     * @param frames The number of frames of the window, in [1, {@value FrameStats#MAX_FRAMES}].
     * @throws IllegalArgumentException If the clock is {@code null} or the number is outside its range.
     */
    public Profiler(Clock clock, int frames)
    {
        super();

        Checks.notNull(clock, "Clock");
        if (frames < 1 || frames > FrameStats.MAX_FRAMES)
        {
            throw new IllegalArgumentException("Frames outside [1, " + FrameStats.MAX_FRAMES + "]: " + frames);
        }
        this.clock = clock;
        window = frames;
        root = new ProfilerSection(null, "", -1, 1);
        open = root;
    }

    /**
     * Returns the name of a system the game did not name: the simple name of its class, without the synthetic part of
     * a lambda.
     *
     * @param system The system.
     * @return The name.
     */
    private static String nameOf(GameSystem system)
    {
        final String full = system.getClass().getName();
        final String simple = full.substring(full.lastIndexOf('.') + 1);
        final int lambda = simple.indexOf(LAMBDA);
        return lambda > 0 ? simple.substring(0, lambda) : simple;
    }

    /**
     * Appends a time in milliseconds with two decimals.
     *
     * @param target The builder.
     * @param seconds The time, in seconds, positive or zero.
     * @return The builder.
     */
    private static StringBuilder appendMillis(StringBuilder target, double seconds)
    {
        final long hundredths = Math.round(seconds * HUNDREDTHS_FACTOR);
        final long decimals = hundredths % HUNDREDTHS;
        target.append(hundredths / HUNDREDTHS).append('.');
        if (decimals < TWO_DIGITS)
        {
            target.append(0);
        }
        return target.append(decimals).append(MILLISECONDS);
    }

    /**
     * Opens a section, in the one that is open. Does nothing while the profiler is disabled.
     *
     * @param name The name of the section, a constant (never {@code null}); two sections of the same name in the same
     *            section are one.
     * @throws IllegalArgumentException If the name is {@code null}.
     */
    public void begin(String name)
    {
        Checks.notNull(name, "Section name");
        if (measuring)
        {
            ProfilerSection section = open.find(name);
            if (section == null)
            {
                section = create(name, name);
            }
            enter(section);
        }
    }

    /**
     * Ends the section open. Does nothing while the profiler is disabled.
     *
     * @throws IllegalStateException If no section is open.
     */
    public void end()
    {
        if (measuring)
        {
            if (open == root)
            {
                throw new IllegalStateException("No section is open");
            }
            open.close(clock.nanoTime());
            open = path.remove(path.size() - 1);
        }
    }

    /**
     * Opens the section of a system. Called by the world the profiler is given to.
     *
     * @param system The system.
     */
    @Override
    public void onSystemStart(GameSystem system)
    {
        if (measuring)
        {
            ProfilerSection section = open.find(system);
            if (section == null)
            {
                section = create(system, getSystemName(system));
            }
            enter(section);
        }
    }

    /**
     * Ends the section of a system. Called by the world the profiler is given to.
     *
     * @param system The system.
     * @throws IllegalStateException If the system left open a section it began, or ended one it did not begin.
     */
    @Override
    public void onSystemEnd(GameSystem system)
    {
        if (measuring && open.getKey() != system)
        {
            throw new IllegalStateException(ERROR_OPEN + open.getName() + " after the system "
                                            + getSystemName(system));
        }
        end();
    }

    /**
     * Ends the frame: its times enter the window, the oldest frame leaving a full one, and {@link #setEnabled(boolean)}
     * applies.
     *
     * @throws IllegalStateException If a section is still open.
     */
    public void frame()
    {
        if (open != root)
        {
            throw new IllegalStateException(ERROR_OPEN + open.getName());
        }
        if (measuring)
        {
            final int size = sections.size();
            for (int i = 0; i < size; i++)
            {
                sections.get(i).frame(next);
            }
            next = (next + 1) % window;
            frames = Math.min(frames + 1, window);
        }
        measuring = enabled;
    }

    /**
     * Enables or disables the measures from the next frame, so that no section is left half measured. Disabled, the
     * calls of the game do nothing and the window keeps its frames.
     *
     * @param value {@code true} to measure, the default.
     */
    public void setEnabled(boolean value)
    {
        enabled = value;
    }

    /**
     * Returns whether the profiler measures, or will from the next frame.
     *
     * @return The last value set, {@code true} by default.
     */
    public boolean isEnabled()
    {
        return enabled;
    }

    /**
     * Names the section of a system, before its first run: two systems of one class, or a lambda, are told apart.
     *
     * @param system The system (never {@code null}).
     * @param name The name (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public void setName(GameSystem system, String name)
    {
        namedSystems.add(Checks.notNull(system, "System"));
        systemNames.add(Checks.notNull(name, "System name"));
    }

    /**
     * Forgets every section and every frame; the names of the systems are kept.
     *
     * @throws IllegalStateException If a section is open.
     */
    public void clear()
    {
        if (open != root)
        {
            throw new IllegalStateException(ERROR_OPEN + open.getName());
        }
        root = new ProfilerSection(null, "", -1, 1);
        open = root;
        sections.clear();
        frames = 0;
        next = 0;
    }

    /**
     * Returns the number of sections.
     *
     * @return The sections called since the creation or {@link #clear()}.
     */
    public int getCount()
    {
        return sections.size();
    }

    /**
     * Returns the number of frames in the window.
     *
     * @return The number of frames, up to the size of the window.
     */
    public int getFrames()
    {
        return frames;
    }

    /**
     * Returns the name of a section.
     *
     * @param index The index of the section, in the order of the tree, in [0, {@link #getCount()}).
     * @return The name given to {@link #begin(String)}, or the one of the system.
     * @throws IllegalArgumentException If there is no such section.
     */
    public String getName(int index)
    {
        return get(index).getName();
    }

    /**
     * Returns the number of sections that hold a section.
     *
     * @param index The index of the section, in the order of the tree, in [0, {@link #getCount()}).
     * @return The depth, {@code 0} for a section in no other.
     * @throws IllegalArgumentException If there is no such section.
     */
    public int getDepth(int index)
    {
        return get(index).getDepth();
    }

    /**
     * Returns the mean time a section takes in a frame.
     *
     * @param index The index of the section, in the order of the tree, in [0, {@link #getCount()}).
     * @return The mean time over the window, in seconds, {@code 0} for an empty window.
     * @throws IllegalArgumentException If there is no such section.
     */
    public double getAverageSeconds(int index)
    {
        return get(index).getTotal() / NANOS / Math.max(1, frames);
    }

    /**
     * Returns the longest time a section took in a frame.
     *
     * @param index The index of the section, in the order of the tree, in [0, {@link #getCount()}).
     * @return The longest time of the window, in seconds, {@code 0} for an empty window.
     * @throws IllegalArgumentException If there is no such section.
     */
    public double getMaxSeconds(int index)
    {
        return get(index).getMax() / NANOS;
    }

    /**
     * Returns the number of calls of a section in the last frame.
     *
     * @param index The index of the section, in the order of the tree, in [0, {@link #getCount()}).
     * @return The number of calls.
     * @throws IllegalArgumentException If there is no such section.
     */
    public int getCalls(int index)
    {
        return get(index).getCalls();
    }

    /**
     * Writes every section on a line of its own ended by a line feed, as {@link #writeSection(StringBuilder, int)}.
     *
     * @param target The builder written at its end (never {@code null}).
     * @throws IllegalArgumentException If the builder is {@code null}.
     */
    public void write(StringBuilder target)
    {
        Checks.notNull(target, TARGET_NAME);
        for (int i = 0; i < sections.size(); i++)
        {
            writeSection(target, i);
            target.append('\n');
        }
    }

    /**
     * Writes a section: two spaces per section that holds it, its name, its mean time, its longest time and its calls
     * in the last frame, for example {@code "  Movement  0.42 ms  max 1.10 ms  x1"}.
     *
     * @param target The builder written at its end (never {@code null}).
     * @param index The index of the section, in the order of the tree, in [0, {@link #getCount()}).
     * @throws IllegalArgumentException If the builder is {@code null} or there is no such section.
     */
    public void writeSection(StringBuilder target, int index)
    {
        Checks.notNull(target, TARGET_NAME);
        final ProfilerSection section = get(index);
        for (int i = 0; i < section.getDepth(); i++)
        {
            target.append(GAP);
        }
        appendMillis(target.append(section.getName()).append(GAP), getAverageSeconds(index));
        appendMillis(target.append("  max "), getMaxSeconds(index)).append("  x").append(section.getCalls());
    }

    /**
     * Returns whether a section is among the ones that take the most time, a section always coming with those that hold
     * it. Allocates nothing.
     *
     * @param index The index of the section.
     * @param limit The number of sections kept.
     * @return {@code true} if fewer than {@code limit} sections take more time, or as much and come first.
     */
    boolean isAmongLongest(int index, int limit)
    {
        final long total = sections.get(index).getTotal();
        int before = 0;
        final int size = sections.size();
        for (int i = 0; i < size && before < limit; i++)
        {
            final long other = sections.get(i).getTotal();
            if (other > total || other == total && i < index)
            {
                before++;
            }
        }
        return before < limit;
    }

    /**
     * Opens a section.
     *
     * @param section The section, in the one that is open.
     */
    private void enter(ProfilerSection section)
    {
        path.add(open);
        open = section;
        section.open(clock.nanoTime());
    }

    /**
     * Creates a section in the one that is open, after the sections it holds.
     *
     * @param key What the section measures.
     * @param name The name shown.
     * @return The section.
     */
    private ProfilerSection create(Object key, String name)
    {
        final ProfilerSection section = new ProfilerSection(key, name, open.getDepth() + 1, window);
        final int parent = open == root ? -1 : sections.indexOf(open);
        sections.add(parent + 1 + open.countInside(), section);
        open.add(section);
        return section;
    }

    /**
     * Returns the name of a system.
     *
     * @param system The system.
     * @return The last name the game gave, or the one of its class.
     */
    private String getSystemName(GameSystem system)
    {
        String name = null;
        for (int i = namedSystems.size() - 1; i >= 0 && name == null; i--)
        {
            if (namedSystems.get(i) == system)
            {
                name = systemNames.get(i);
            }
        }
        return name == null ? nameOf(system) : name;
    }

    /**
     * Returns a section.
     *
     * @param index The index of the section.
     * @return The section.
     * @throws IllegalArgumentException If there is no such section.
     */
    private ProfilerSection get(int index)
    {
        if (index < 0 || index >= sections.size())
        {
            throw new IllegalArgumentException("Section outside [0, " + sections.size() + "): " + index);
        }
        return sections.get(index);
    }
}
