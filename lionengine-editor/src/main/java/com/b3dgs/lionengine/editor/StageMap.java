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
package com.b3dgs.lionengine.editor;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The stage map of a project, headless (REQ-EDIT-015, ADR-0438): every level file of the project
 * ({@value LevelReader#FORMAT}) is a node named by its key; each exit of a level is an edge to its target level,
 * labelled with the name of the exit and its transition; a level the reader refuses, a missing target of an exit
 * included, is a node marked refused with its message.
 *
 * <p>
 * Problems, listed with their level in the order of the keys: a level no exit of another level leads to that is not a
 * start level ({@value #NOT_REACHED}); a level read without exit ({@value #NO_EXIT}); an exit whose target is refused
 * or is not a level of the project ({@value #TARGET_REFUSED}).
 * </p>
 *
 * <p>
 * The layout is computed, never stored: the column of a level is the fewest exits from a start level (breadth first,
 * the start levels of the registry in column {@code 0}; without a start level of the project, the first level in key
 * order), the levels no start reaches in one last column; in a column, the levels in key order. The same project gives
 * the same map.
 * </p>
 *
 * <p>
 * A level is read as its open document holds it, else as its file holds it; a level whose file has a problem in the
 * workspace is refused with that problem, its exits still read when the reader accepts its structure. Immutable once
 * built.
 * </p>
 *
 * @since 11.0.0
 */
public final class StageMap
{
    /** The problem of a level no exit leads to. */
    public static final String NOT_REACHED = "No exit leads to this level and it is not a start level";
    /** The problem of a level without exit. */
    public static final String NO_EXIT = "No exit";
    /** The problem of an exit whose target is refused, followed by the name of the exit and the target key. */
    public static final String TARGET_REFUSED = "Exit leads to a level that is refused or missing: ";

    /**
     * Builds the stage map of the project of a workspace.
     *
     * @param workspace The workspace (never {@code null}).
     * @return The stage map of its level files.
     * @throws IllegalArgumentException If the workspace is {@code null}.
     * @since 11.0.0
     */
    public static StageMap of(Workspace workspace)
    {
        if (workspace == null)
        {
            throw new IllegalArgumentException("Workspace must not be null");
        }
        final Map<String, Read> levels = new TreeMap<>();
        for (final ProjectFile data : workspace.getFiles())
        {
            if (LevelReader.FORMAT.equals(data.format()))
            {
                final String key = workspace.getKey(data.file()).path();
                levels.put(key, read(workspace, data));
            }
        }
        final List<String> starts = new ArrayList<>();
        for (final ResourceKey start : workspace.getRegistry().getLevels().getStartLevels())
        {
            if (levels.containsKey(start.path()))
            {
                starts.add(start.path());
            }
        }
        return new StageMap(levels, starts);
    }

    /**
     * Reads a level file of the project.
     *
     * @param workspace The workspace.
     * @param data The level file.
     * @return Its exits and its refusal.
     */
    private static Read read(Workspace workspace, ProjectFile data)
    {
        final File file = data.file();
        String refusal = data.hasProblem() ? data.problem().message() : null;
        List<Edge> exits = List.of();
        try
        {
            final EditDocument document = workspace.getDocument(file);
            final JsonValue root;
            if (document != null)
            {
                root = document.getRoot();
            }
            else
            {
                root = new JsonReader().read(Files.readAllBytes(file.toPath()), file.getPath());
            }
            final Level level = LevelReader.read(root, workspace.getRegistry().getLevels().getProperties(), null);
            exits = exits(workspace.getKey(file).path(), level);
        }
        catch (final IOException | DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            refusal = refusal == null ? Diagnostics.describe(exception) : refusal;
        }
        return new Read(file, refusal, exits);
    }

    /**
     * Returns the exits of a level as edges.
     *
     * @param key The key of the level.
     * @param level The level.
     * @return The edges, by layer then by exit.
     */
    private static List<Edge> exits(String key, Level level)
    {
        final List<Edge> edges = new ArrayList<>();
        final List<LevelLayer> layers = level.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                final List<LevelExit> exits = objects.exits();
                for (int j = 0; j < exits.size(); j++)
                {
                    final LevelExit exit = exits.get(j);
                    edges.add(new Edge(key, i, j, exit.name(), exit.level().path(), exit.entry(), exit.transition()));
                }
            }
        }
        return edges;
    }

    /** The nodes, in key order. */
    private final List<Node> nodes = new ArrayList<>();
    /** The edges, by level in key order then by exit. */
    private final List<Edge> edges = new ArrayList<>();
    /** The problems, by level in key order. */
    private final List<Issue> problems = new ArrayList<>();
    /** The number of columns. */
    private final int columns;

    /**
     * Builds the map.
     *
     * @param levels The levels read, by key in key order.
     * @param starts The start levels of the project.
     */
    private StageMap(Map<String, Read> levels, List<String> starts)
    {
        super();

        final Map<String, Integer> incoming = new HashMap<>();
        for (final Read read : levels.values())
        {
            edges.addAll(read.exits());
            for (final Edge edge : read.exits())
            {
                if (!edge.from().equals(edge.to()))
                {
                    incoming.merge(edge.to(), Integer.valueOf(1), (a, b) -> Integer.valueOf(a.intValue() + 1));
                }
            }
        }
        final Map<String, Integer> distances = distances(levels, starts);
        int last = 0;
        for (final Integer distance : distances.values())
        {
            last = Math.max(last, distance.intValue() + 1);
        }
        final boolean unreached = distances.size() < levels.size();
        columns = unreached ? last + 1 : last;
        final int[] rows = new int[columns];
        for (final Map.Entry<String, Read> level : levels.entrySet())
        {
            final String key = level.getKey();
            final Integer distance = distances.get(key);
            final int column = distance == null ? last : distance.intValue();
            nodes.add(new Node(key, level.getValue().file(), level.getValue().refusal(), column, rows[column]));
            rows[column]++;
            check(levels, starts, incoming, level);
        }
    }

    /**
     * Lists the problems of a level.
     *
     * @param levels The levels read.
     * @param starts The start levels.
     * @param incoming The number of exits of other levels leading to each level.
     * @param level The level.
     */
    private void check(Map<String, Read> levels,
                       List<String> starts,
                       Map<String, Integer> incoming,
                       Map.Entry<String, Read> level)
    {
        final String key = level.getKey();
        final Read read = level.getValue();
        if (!starts.contains(key) && !incoming.containsKey(key))
        {
            problems.add(new Issue(key, NOT_REACHED));
        }
        if (read.exits().isEmpty() && read.refusal() == null)
        {
            problems.add(new Issue(key, NO_EXIT));
        }
        for (final Edge edge : read.exits())
        {
            final Read target = levels.get(edge.to());
            if (target == null || target.refusal() != null)
            {
                problems.add(new Issue(key, TARGET_REFUSED + edge.exit() + " to " + edge.to()));
            }
        }
    }

    /**
     * Computes the fewest exits from a start level to each level reached.
     *
     * @param levels The levels read.
     * @param starts The start levels of the project.
     * @return The distance of each level reached.
     */
    private static Map<String, Integer> distances(Map<String, Read> levels, List<String> starts)
    {
        final Map<String, Integer> distances = new HashMap<>();
        final Deque<String> queue = new ArrayDeque<>();
        final List<String> first = starts.isEmpty() && !levels.isEmpty()
                                   ? List.of(levels.keySet().iterator().next())
                                   : starts;
        for (final String start : first)
        {
            distances.put(start, Integer.valueOf(0));
            queue.add(start);
        }
        while (!queue.isEmpty())
        {
            final String key = queue.remove();
            final int next = distances.get(key).intValue() + 1;
            for (final Edge edge : levels.get(key).exits())
            {
                if (levels.containsKey(edge.to()) && !distances.containsKey(edge.to()))
                {
                    distances.put(edge.to(), Integer.valueOf(next));
                    queue.add(edge.to());
                }
            }
        }
        return distances;
    }

    /**
     * Returns the nodes.
     *
     * @return The levels of the project, in key order (unmodifiable).
     * @since 11.0.0
     */
    public List<Node> getNodes()
    {
        return List.copyOf(nodes);
    }

    /**
     * Returns the node of a level.
     *
     * @param key The key of the level.
     * @return The node, {@code null} if the project has no such level.
     * @since 11.0.0
     */
    public Node getNode(String key)
    {
        Node found = null;
        for (int i = 0; found == null && i < nodes.size(); i++)
        {
            if (nodes.get(i).key().equals(key))
            {
                found = nodes.get(i);
            }
        }
        return found;
    }

    /**
     * Returns the edges.
     *
     * @return An edge per exit, by level in key order then by layer and exit (unmodifiable).
     * @since 11.0.0
     */
    public List<Edge> getEdges()
    {
        return List.copyOf(edges);
    }

    /**
     * Returns the problems.
     *
     * @return The problems, by level in key order (unmodifiable).
     * @since 11.0.0
     */
    public List<Issue> getProblems()
    {
        return List.copyOf(problems);
    }

    /**
     * Returns the number of columns of the layout.
     *
     * @return The columns, {@code 0} for a project without level.
     * @since 11.0.0
     */
    public int getColumns()
    {
        return columns;
    }

    /**
     * A level of the stage map, at its place in the layout.
     *
     * @param key The key of the level file.
     * @param file The level file of the project, absolute and normalized.
     * @param refusal The message of its refusal, {@code null} if the reader accepts it.
     * @param column The column: the fewest exits from a start level, the last column for a level no start reaches.
     * @param row The row in its column, in key order.
     * @since 11.0.0
     */
    public record Node(String key, File file, String refusal, int column, int row)
    {
        /**
         * Tells whether the level is refused.
         *
         * @return {@code true} if the reader refuses it.
         * @since 11.0.0
         */
        public boolean isRefused()
        {
            return refusal != null;
        }
    }

    /**
     * An exit of a level, from its level to its target.
     *
     * @param from The key of the level of the exit.
     * @param layer The index of the object layer of the exit.
     * @param index The index of the exit in its layer.
     * @param exit The name of the exit.
     * @param to The key of the target level.
     * @param entry The entry of the target level.
     * @param transition The transition.
     * @since 11.0.0
     */
    public record Edge(String from, int layer, int index, String exit, String to, String entry, Transition transition)
    {
        // Value type.
    }

    /**
     * A problem of a level of the stage map.
     *
     * @param level The key of the level.
     * @param message The problem.
     * @since 11.0.0
     */
    public record Issue(String level, String message)
    {
        // Value type.
    }

    /**
     * A level read.
     *
     * @param file The level file.
     * @param refusal The message of its refusal, {@code null} if accepted.
     * @param exits Its exits.
     */
    private record Read(File file, String refusal, List<Edge> exits)
    {
        // Value type.
    }
}
