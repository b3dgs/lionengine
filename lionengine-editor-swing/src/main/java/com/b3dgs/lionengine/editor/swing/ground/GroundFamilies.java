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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Gives each floor the slopes the maps join to it, and those only. Slopes that no floor continues, as a rope, make a
 * ground of their own, which has no floor.
 */
final class GroundFamilies
{
    /** How many times the maps repeat a rope at least. */
    private static final int ROPE = 12;
    /** How many times the maps put two floors of a ground side by side at least: fewer are single things, as a post. */
    private static final int FLOOR = 25;
    /** The part of the columns of a slope that touch its floor at least. */
    private static final double JOINED = 0.08;
    /** The part of the columns of a slope that touch another slope of its rope at least. */
    private static final double TIED = 0.1;
    /** The part of the columns of a thin floor that have nothing over them, from which it is a rope. */
    private static final double BARE = 0.9;

    /** The columns. */
    private final GroundLearner learner;
    /** The value around the grounds. */
    private final int outside;
    /** The groups of columns by style. */
    private final Map<Integer, Group> groups = new TreeMap<>();

    /**
     * Sort the styles.
     * 
     * @param learner The columns.
     * @param styles The style of each surface.
     * @param outside The value around the grounds.
     */
    GroundFamilies(GroundLearner learner, Map<Integer, Integer> styles, int outside)
    {
        super();
        this.learner = learner;
        this.outside = outside;
        final List<GroundColumn> columns = learner.getColumns();
        final Group[] own = new Group[columns.size()];
        for (int i = 0; i < own.length; i++)
        {
            final Integer style = styles.get(Integer.valueOf(columns.get(i).surface()));
            if (style != null)
            {
                own[i] = groups.computeIfAbsent(style, key -> new Group());
                own[i].add(i, learner.getUses(i), columns.get(i).slope() == 0);
            }
        }
        for (final Long follow : learner.getFollows())
        {
            final int first = (int) (follow.longValue() >>> Integer.SIZE);
            final int second = follow.intValue();
            if (own[first] != null && own[second] != null)
            {
                final Integer uses = Integer.valueOf(Math.min(learner.getUses(first), learner.getUses(second)));
                if (own[first] == own[second] && columns.get(first).slope() == 0 && columns.get(second).slope() == 0)
                {
                    own[first].repeats += uses.intValue();
                }
                own[first].links.merge(own[second], uses, Integer::sum);
                own[second].links.merge(own[first], uses, Integer::sum);
            }
        }
    }

    /**
     * Get the families: those with floors first, the most used first.
     * 
     * @return The families.
     */
    List<Family> getFamilies()
    {
        final List<Family> families = new ArrayList<>();
        final List<Group> floors = groups.values()
                                         .stream()
                                         .filter(group -> !group.isSlope() && group.repeats >= FLOOR)
                                         .sorted(Comparator.comparingInt((Group group) -> group.flats).reversed())
                                         .toList();
        final List<Group> alone = new ArrayList<>(groups.values().stream().filter(Group::isSlope).toList());
        for (final Group floor : floors)
        {
            final List<Group> joined = groups.values()
                                             .stream()
                                             .filter(group -> group.isSlope() && group.isLinked(floor, JOINED))
                                             .toList();
            families.add(new Family(floor.columns, getColumns(joined), true, isRope(floor)));
            alone.removeAll(joined);
        }
        alone.sort(Comparator.comparingInt((Group group) -> group.slopes).reversed());
        while (!alone.isEmpty())
        {
            final Family rope = new Family(getColumns(tie(alone)), List.of(), false, true);
            if (countSlopes(rope.own()) >= ROPE)
            {
                families.add(rope);
            }
        }
        return families;
    }

    /**
     * Tell whether a floor is a rope that hangs level: thin, with nothing over it, as no ground is.
     * 
     * @param floor The floor.
     * @return {@code true} if it is.
     */
    private boolean isRope(Group floor)
    {
        int all = 0;
        int bare = 0;
        int thin = 0;
        for (final Integer index : floor.columns)
        {
            final GroundColumn column = learner.getColumns().get(index.intValue());
            final int uses = learner.getUses(index.intValue());
            all += uses;
            bare += column.over() == outside ? uses : 0;
            thin += column.depth(outside) <= GroundStyles.THIN ? uses : 0;
        }
        return bare >= BARE * all && 2 * thin > all;
    }

    /**
     * Take the groups of a rope: the first one and those that touch it, directly or not.
     * 
     * @param alone The groups left, those of the rope taken away.
     * @return The groups of the rope.
     */
    private static List<Group> tie(List<Group> alone)
    {
        final List<Group> rope = new ArrayList<>();
        rope.add(alone.remove(0));
        for (int i = 0; i < rope.size(); i++)
        {
            final Group one = rope.get(i);
            final List<Group> tied = alone.stream()
                                          .filter(group -> group.isLinked(one, TIED) || one.isLinked(group, TIED))
                                          .toList();
            rope.addAll(tied);
            alone.removeAll(tied);
        }
        return rope;
    }

    /**
     * Get the columns of groups.
     * 
     * @param groups The groups.
     * @return The indexes of their columns.
     */
    private static List<Integer> getColumns(List<Group> groups)
    {
        return groups.stream().flatMap(group -> group.columns.stream()).toList();
    }

    /**
     * Count the columns of a slope followed by another one of the same slope.
     * 
     * @param columns The indexes of the columns.
     * @return How many times they are seen.
     */
    private int countSlopes(List<Integer> columns)
    {
        int count = 0;
        final List<GroundColumn> all = learner.getColumns();
        for (final Long follow : learner.getFollows())
        {
            final int first = (int) (follow.longValue() >>> Integer.SIZE);
            final int second = follow.intValue();
            final int slope = all.get(first).slope();
            if (slope != 0
                && slope == all.get(second).slope()
                && columns.contains(Integer.valueOf(first))
                && columns.contains(Integer.valueOf(second)))
            {
                count += Math.min(learner.getUses(first), learner.getUses(second));
            }
        }
        return count;
    }

    /**
     * The columns of a ground.
     * 
     * @param own The indexes of its columns.
     * @param slopes The indexes of the columns of its slopes that are not among them.
     * @param floors {@code true} if it has floors, {@code false} if its line is always a slope.
     * @param rope {@code true} for a rope, which hangs in the open and carries nothing.
     */
    record Family(List<Integer> own, List<Integer> slopes, boolean floors, boolean rope)
    {
        // Data only.
    }

    /**
     * The columns of a style of surfaces.
     */
    private static final class Group
    {
        /** The indexes of the columns. */
        private final List<Integer> columns = new ArrayList<>();
        /** How many times they follow those of each group. */
        private final Map<Group, Integer> links = new HashMap<>();
        /** How many times its floors are seen. */
        private int flats;
        /** How many times two of them are side by side. */
        private int repeats;
        /** How many times its slopes are. */
        private int slopes;

        /**
         * Create the group.
         */
        Group()
        {
            super();
        }

        /**
         * Add a column.
         * 
         * @param column Its index.
         * @param uses How many times it is seen.
         * @param flat {@code true} for a floor.
         */
        void add(int column, int uses, boolean flat)
        {
            columns.add(Integer.valueOf(column));
            flats += flat ? uses : 0;
            slopes += flat ? 0 : uses;
        }

        /**
         * Tell whether the group holds slopes above all.
         * 
         * @return {@code true} if it does, with maybe the floors at their ends.
         */
        boolean isSlope()
        {
            return slopes > flats;
        }

        /**
         * Tell whether the group touches another one often.
         * 
         * @param other The other one.
         * @param part The part of the columns of this group that must.
         * @return {@code true} if it does.
         */
        boolean isLinked(Group other, double part)
        {
            return links.getOrDefault(other, Integer.valueOf(0)).intValue() >= part * (flats + slopes);
        }
    }
}
