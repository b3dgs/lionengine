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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The grounds a tileset can draw, learnt from the maps that use it.
 * 
 * @param pairs The pairs seen in the maps.
 * @param walls The sides of the filled grounds.
 * @param examples The styles, the most used first, each with a line drawn with it.
 * @param rims The clean rims of the grounds.
 * @param things What stands on the grounds, each once.
 * @param skyline What the maps show when they have no ground, {@code null} for nothing that comes back.
 */
// CHECKSTYLE OFF: ClassDataAbstractionCoupling
record GroundSet(GroundPairs pairs, GroundWalls walls, List<Example> examples, GroundRims rims,
        List<GroundThing> things, Skyline skyline)
// CHECKSTYLE ON: ClassDataAbstractionCoupling
{
    /** The columns of an example. */
    private static final int WIDTH = 10;
    /** The columns of the one of a rope. */
    private static final int ROPE = 6;
    /** The columns of the one of a skyline. */
    private static final int EXAMPLE_WIDTH = 48;
    /** The columns around it. */
    private static final int SIDE = 1;
    /** The rows of its map. */
    private static final int HEIGHT = 24;
    /** The height of its line, half tiles. */
    private static final int LINE = 32;
    /** The part of the columns of an example that belong to its style. */
    private static final double OWN = 0.7;

    /**
     * Learn the grounds.
     * 
     * @param tiles The tiles.
     * @param maps The maps.
     * @return The grounds.
     */
    static GroundSet learn(GroundTiles tiles, List<GroundMap> maps)
    {
        final GroundPairs pairs = new GroundPairs(tiles, maps);
        final GroundWalls walls = new GroundWalls(pairs, maps);
        final List<GroundScan> scans = maps.stream().map(map -> new GroundScan(pairs, map)).toList();
        final GroundRims rims = new GroundRims(pairs, scans);
        final GroundLearner learner = new GroundLearner(pairs, rims);
        scans.forEach(learner::learn);
        final List<Example> examples = new ArrayList<>();
        final Map<Integer, Integer> styles = new GroundStyles(learner, pairs.getOutside()).getStyles();
        for (final GroundFamilies.Family family : new GroundFamilies(learner, styles).getFamilies())
        {
            final Example example = draw(new GroundStyle(pairs, learner, family), pairs, walls, rims);
            if (example != null)
            {
                examples.add(example);
            }
        }
        final Skyline skyline = examples.isEmpty() ? Skyline.learn(pairs, maps) : null;
        if (skyline != null)
        {
            examples.add(draw(pairs, skyline));
        }
        final GroundPrefabs prefabs = new GroundPrefabs(pairs);
        scans.forEach(scan -> prefabs.learn(new GroundThings(pairs, rims, scan)));
        final GroundSet all = new GroundSet(pairs, walls, examples, rims, prefabs.getThings(), skyline);
        return new GroundSet(pairs, walls, examples, rims, new GroundSamples(all).getPlaceable(), skyline);
    }

    /**
     * Draw an example of a style.
     * 
     * @param style The style.
     * @param pairs The pairs seen.
     * @param walls The sides of the filled grounds.
     * @param rims The clean rims.
     * @return The example, {@code null} if the style draws no line by itself.
     */
    private static Example draw(GroundStyle style, GroundPairs pairs, GroundWalls walls, GroundRims rims)
    {
        final GroundMap map = new GroundMap(WIDTH + 2 * SIDE, HEIGHT, pairs.getOutside());
        final GroundBrush brush = new GroundBrush(pairs, walls, rims, map);
        final GroundStroke stroke = getLine(style);
        final boolean filled = style.isFilled();
        final GroundMap drawn = brush.draw(style, stroke, new GroundOptions(filled, 1));
        int own = 0;
        for (final GroundScan.Found found : new GroundScan(pairs, drawn).getFound())
        {
            own += style.isOwn(drawn.get(found.x(), found.y())) ? 1 : 0;
        }
        return own >= OWN * stroke.width() ? new Example(style, drawn) : null;
    }

    /**
     * Get the styles of ground.
     * 
     * @return The styles, the most used first.
     */
    List<GroundStyle> getStyles()
    {
        return examples.stream().map(Example::style).filter(Objects::nonNull).toList();
    }

    /**
     * Draw an example of a skyline.
     * 
     * @param pairs The pairs seen.
     * @param skyline The skyline.
     * @return The example.
     */
    private static Example draw(GroundPairs pairs, Skyline skyline)
    {
        final int high = skyline.getColumns().stream().mapToInt(SkylineColumn::top).max().orElse(1);
        final int[] tops = new int[EXAMPLE_WIDTH - 2 * SIDE];
        Arrays.fill(tops, high);
        final GroundMap map = new GroundMap(EXAMPLE_WIDTH, high, pairs.getOutside());
        return new Example(null, new SkylineBrush(pairs, skyline, map).draw(SIDE, tops, 1));
    }

    /**
     * Get the line of an example: a floor, or the first slope of a rope.
     * 
     * @param style The style.
     * @return The line.
     */
    private static GroundStroke getLine(GroundStyle style)
    {
        int slope = 0;
        int width = WIDTH;
        if (!style.hasSlope(0) && !style.getSlopes().isEmpty())
        {
            slope = style.getSlopes().last().intValue();
            width = ROPE;
        }
        final int start = (slope < 0 ? LINE : LINE - slope * width) - (style.isEnd(slope, 0) ? 0 : 1);
        return new GroundStroke(SIDE, start, SIDE + width, start + slope * width);
    }

    /**
     * A style.
     * 
     * @param style The style, {@code null} for a skyline.
     * @param map A map with a line of it.
     */
    record Example(GroundStyle style, GroundMap map)
    {
        /**
         * Get what the brush draws with it.
         * 
         * @return The text, after "Drag to draw".
         */
        String describe()
        {
            return style == null ? "a skyline whose height follows the hand" : GroundTrail.describe(style);
        }
    }
}
