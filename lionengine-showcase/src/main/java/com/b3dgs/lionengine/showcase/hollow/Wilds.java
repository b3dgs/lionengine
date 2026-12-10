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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * Makes a random level: a hollow nobody drew, where every hunt can still be won (ADR-0188).
 *
 * <p>
 * The map, {@value #WIDTH} by {@value #HEIGHT} tiles inside a ring of mountains, is cut into four columns and three
 * rows of regions. One of the two middle regions holds the start; the others are shuffled among three burnt houses
 * (walls with a door and a breach, fires, a barrel, a lair of skeletons), two goblin camps (a camp fire, barrels, a
 * lair of goblins), two troll dens, a graveyard and three lakes. A dirt road leads from the start to each house and
 * camp, then trees, rocks and bushes are scattered: forests here, bleak lands there.
 * </p>
 *
 * <p>
 * Nothing is left out of reach: the plan is walked from the start, the cells no path leads to are filled with thorn
 * bushes, and the monsters and the lairs are placed only in cells a path leads to. A plan where a site could not be
 * reached, or where less than {@value #OPEN} percent of the map can be walked, is thrown away and another one is
 * drawn with the next seed, {@value #ATTEMPTS} times at most. The same seed gives the same level.
 * </p>
 */
final class Wilds
{
    /** Width of a random level, in tiles. */
    static final int WIDTH = 80;
    /** Height of a random level, in tiles. */
    static final int HEIGHT = 60;
    /** Plans drawn before giving up. */
    static final int ATTEMPTS = 16;
    /** Least part of the map a path must lead to, in percent. */
    static final int OPEN = 45;
    /** Columns of regions. */
    private static final int COLUMNS = 4;
    /** Rows of regions. */
    private static final int ROWS = 3;
    /** Margin of the regions from the edges of the map, in tiles. */
    private static final int MARGIN = 6;
    /** Farthest a site is moved from the middle of its region, in tiles. */
    private static final int JITTER = 2;
    /** Role of a region: a burnt house. */
    private static final int RUIN = 0;
    /** Role of a region: a goblin camp. */
    private static final int CAMP = 1;
    /** Role of a region: a troll den. */
    private static final int DEN = 2;
    /** Role of a region: a graveyard. */
    private static final int GRAVES = 3;
    /** Role of a region: a lake. */
    private static final int LAKE = 4;
    /** The roles of the regions that do not hold the start, before they are shuffled. */
    private static final int[] ROLES =
    {
        RUIN, RUIN, RUIN, CAMP, CAMP, DEN, DEN, GRAVES, LAKE, LAKE, LAKE
    };
    /** Monsters that roam far from every site, of each of the two families. */
    private static final int ROAMERS = 4;
    /** Radius of the ground of a camp, in tiles. */
    private static final int CAMP_RADIUS = 3;
    /** Farthest from its site a monster is placed, in tiles. */
    private static final int NEAR = 4;
    /** Rocks around a den. */
    private static final int ROCKS = 6;
    /** The monsters of a site, by role. */
    private static final Kind[][] CROWDS =
    {
        {
            Kind.KNIGHT, Kind.SKELETON, Kind.SKELETON
        },
        {
            Kind.BRUTE, Kind.GOBLIN, Kind.GOBLIN, Kind.GOBLIN
        },
        {
            Kind.TROLL
        },
        {
            Kind.SKELETON, Kind.SKELETON, Kind.SKELETON
        },
        {}
    };
    /** Farthest from the middle of a site its monsters are placed, by role, in tiles. */
    private static final int[] SPREADS =
    {
        NEAR + 2, NEAR, 2, NEAR, 0
    };
    /** Percent. */
    private static final int PERCENT = 100;
    /** Least half of the width of a burnt house, in tiles. */
    private static final int HALF_WIDTH = 3;
    /** Least half of the width of a lake, in tiles. */
    private static final double LAKE_WIDTH = 2.6;
    /** Least half of the height of a lake, in tiles. */
    private static final double LAKE_HEIGHT = 2.0;

    /**
     * Creates the three empty layers the random levels are drawn in, with the collisions, the animations (the
     * shimmer of the water, ADR-0268) and the auto-tiling rules (the borders of the grounds and the banks of the
     * water, ADR-0320) of the tileset of the game.
     * They are created once, while the game loads: the sheets serve only the thread that loaded them, which is not
     * the thread of the game loop on every platform (ADR-0055).
     *
     * @param group The sheets of the game, which hold the tileset.
     * @param tileset The tileset of the game.
     * @return The layers, which the caller closes: the ground, the things and the tops.
     */
    static List<TileMap> layers(SheetGroup group, Tileset tileset)
    {
        final List<TileMap> maps = new ArrayList<>();
        for (int layer = 0; layer < Plan.LAYERS; layer++)
        {
            final TileMap map = new TileMap(group, tileset.getId(), WIDTH, HEIGHT);
            for (int tile = 0; tile < tileset.getTileCount(); tile++)
            {
                map.getTileset().setCollision(tile, tileset.getCollision(tile));
                map.getTileset().setAnimation(tile, tileset.getAnimation(tile));
            }
            map.getTileset().setAutoTileRules(tileset.getAutoTileRules());
            maps.add(map);
        }
        return List.copyOf(maps);
    }

    /**
     * Makes a random level.
     *
     * @param layers The layers the level is drawn in, from {@link #layers(SheetGroup, Tileset)}.
     * @param seed The seed: the same seed gives the same level.
     * @return The level, which stands until the next one is made in the same layers; {@code null} if no plan could be
     *         kept, which no seed is known to cause.
     */
    static Level create(List<TileMap> layers, long seed)
    {
        Level level = null;
        for (int attempt = 0; attempt < ATTEMPTS && level == null; attempt++)
        {
            final Wilds wilds = new Wilds(layers.get(0).getTileset(), seed + attempt);
            if (wilds.build())
            {
                level = wilds.plan.toLevel(layers);
            }
        }
        return level;
    }

    /** The random source. */
    private final RandomSource random;
    /** The plan. */
    private final Plan plan;
    /** Column of the start. */
    private int startX;
    /** Row of the start. */
    private int startY;
    /** Columns of the sites monsters are placed around, once the plan is walked. */
    private final int[] siteX = new int[COLUMNS * ROWS];
    /** Rows of the sites. */
    private final int[] siteY = new int[COLUMNS * ROWS];
    /** Roles of the sites. */
    private final int[] siteRole = new int[COLUMNS * ROWS];
    /** Count of sites. */
    private int sites;
    /** Columns of the lairs. */
    private final int[] lairX = new int[COLUMNS * ROWS];
    /** Rows of the lairs. */
    private final int[] lairY = new int[COLUMNS * ROWS];
    /** {@code true} for each lair of skeletons, {@code false} for goblins. */
    private final boolean[] lairBony = new boolean[COLUMNS * ROWS];
    /** Count of lairs. */
    private int lairs;

    /**
     * Creates the maker of one plan.
     *
     * @param tileset The tileset of the game.
     * @param seed The seed.
     */
    private Wilds(Tileset tileset, long seed)
    {
        random = new RandomSource(seed);
        plan = new Plan(WIDTH, HEIGHT, tileset, random);
    }

    /**
     * Draws the plan.
     *
     * @return {@code true} if the plan can be played: enough of it can be walked, and every lair and every site has
     *         its monsters within reach.
     */
    private boolean build()
    {
        plan.mountains();
        final int[] roles = ROLES.clone();
        for (int i = roles.length - 1; i > 0; i--)
        {
            final int other = random.nextInt(i + 1);
            final int role = roles[i];
            roles[i] = roles[other];
            roles[other] = role;
        }
        final int home = COLUMNS + 1 + random.nextInt(2);
        final int regionWidth = (WIDTH - 2 * MARGIN) / COLUMNS;
        final int regionHeight = (HEIGHT - 2 * MARGIN) / ROWS;
        startX = MARGIN + home % COLUMNS * regionWidth + regionWidth / 2 + jitter();
        startY = MARGIN + home / COLUMNS * regionHeight + regionHeight / 2 + jitter();
        plan.disc(startX, startY, 1, Plan.DIRT);
        plan.reserve(startX - 2, startY - 2, startX + 2, startY + 2);
        int next = 0;
        for (int region = 0; region < COLUMNS * ROWS; region++)
        {
            if (region != home)
            {
                final int x = MARGIN + region % COLUMNS * regionWidth + regionWidth / 2 + jitter();
                final int y = MARGIN + region / COLUMNS * regionHeight + regionHeight / 2 + jitter();
                site(roles[next], x, y);
                next++;
            }
        }
        plan.dry();
        plan.dry();
        plan.scatter();
        plan.raise();
        final int walked = plan.close(startX, startY);
        return populate() && walked * PERCENT >= WIDTH * HEIGHT * OPEN;
    }

    /**
     * Draws the move of a site from the middle of its region.
     *
     * @return The move, in tiles.
     */
    private int jitter()
    {
        return random.nextInt(2 * JITTER + 1) - JITTER;
    }

    /**
     * Writes a site on the plan.
     *
     * @param role The role of its region.
     * @param x The column of its middle.
     * @param y The row of its middle.
     */
    private void site(int role, int x, int y)
    {
        siteX[sites] = x;
        siteY[sites] = y;
        siteRole[sites] = role;
        sites++;
        switch (role)
        {
            case RUIN -> ruin(x, y);
            case CAMP -> camp(x, y);
            case DEN -> den(x, y);
            case GRAVES -> graves(x, y);
            default -> plan.lake(x, y, LAKE_WIDTH + random.nextDouble() * 2.0, LAKE_HEIGHT + random.nextDouble());
        }
    }

    /**
     * Writes a burnt house: its walls with a door to the south and a breach in a side, its floor, a fire and a
     * barrel inside, two fires outside, a lair of skeletons in its middle, and the road to its door.
     *
     * @param x The column of its middle.
     * @param y The row of its middle.
     */
    private void ruin(int x, int y)
    {
        final int halfWidth = HALF_WIDTH + random.nextInt(2);
        final int halfHeight = 2 + random.nextInt(2);
        final int left = x - halfWidth;
        final int right = x + halfWidth;
        final int bottom = y - halfHeight;
        final int top = y + halfHeight;
        final int door = left + 1 + random.nextInt(right - left - 1);
        final int breachX = random.nextBoolean() ? left : right;
        final int breachY = bottom + 1 + random.nextInt(top - bottom - 1);
        final int floor = random.nextBoolean() ? Plan.PLANKS : Plan.COBBLE;
        plan.disc(x, y, halfWidth + 2, Plan.ASH);
        plan.fill(left, bottom, right, top, floor);
        for (int column = left; column <= right; column++)
        {
            if (column != door)
            {
                plan.wall(column, bottom);
            }
            plan.wall(column, top);
        }
        for (int row = bottom + 1; row < top; row++)
        {
            wall(left, row, breachX, breachY);
            wall(right, row, breachX, breachY);
        }
        plan.prop(left + 1, top - 1, PropKind.FIRE);
        plan.prop(right - 1, top - 1, PropKind.BARREL);
        plan.prop(left - 1, bottom - 1, PropKind.FIRE);
        plan.prop(right + 1, top + 1, PropKind.FIRE);
        plan.reserve(left - 1, bottom - 2, right + 1, top + 1);
        plan.road(startX, startY, door, bottom - 2);
        lair(true, x, y);
    }

    /**
     * Writes a cell of a side wall, or the rubble of its breach.
     *
     * @param x The column.
     * @param y The row.
     * @param breachX The column of the breach.
     * @param breachY The row of the breach.
     */
    private void wall(int x, int y, int breachX, int breachY)
    {
        if (x == breachX && y == breachY)
        {
            plan.put(x, y, Tiles.RUBBLE);
        }
        else
        {
            plan.wall(x, y);
        }
    }

    /**
     * Writes a goblin camp: ash around a camp fire, two barrels, a lair of goblins, and the road to it.
     *
     * @param x The column of its middle.
     * @param y The row of its middle.
     */
    private void camp(int x, int y)
    {
        plan.disc(x, y, CAMP_RADIUS, Plan.ASH);
        plan.put(x, y, Tiles.CAMPFIRE);
        plan.prop(x - 2, y + 1, PropKind.BARREL);
        plan.prop(x - 1, y - 2, PropKind.BARREL);
        plan.road(startX, startY, x, y - CAMP_RADIUS - 1);
        lair(false, x + 2, y);
    }

    /**
     * Writes a troll den: trampled dirt among rocks and bones.
     *
     * @param x The column of its middle.
     * @param y The row of its middle.
     */
    private void den(int x, int y)
    {
        plan.disc(x, y, 2, Plan.DIRT);
        for (int i = 0; i < ROCKS; i++)
        {
            final double angle = 2.0 * Math.PI * (i + random.nextDouble()) / ROCKS;
            final int rockX = x + (int) Math.round(Math.cos(angle) * NEAR);
            final int rockY = y + (int) Math.round(Math.sin(angle) * NEAR);
            plan.put(rockX, rockY, i % 2 == 0 ? Tiles.ROCK : Tiles.STONES);
        }
        plan.put(x + 1, y - 1, Tiles.BONES);
        plan.put(x - 1, y + 1, Tiles.BONES);
    }

    /**
     * Writes a graveyard: two rows of graves and crosses between dead trees, and a lair of skeletons.
     *
     * @param x The column of its middle.
     * @param y The row of its middle.
     */
    private void graves(int x, int y)
    {
        plan.reserve(x - NEAR - 1, y - NEAR + 1, x + NEAR + 1, y + NEAR - 1);
        for (int column = x - NEAR + 1; column < x + NEAR; column += 2)
        {
            plan.put(column, y + 1, random.nextBoolean() ? Tiles.GRAVE : Tiles.CROSS);
            plan.put(column, y - 1, random.nextBoolean() ? Tiles.GRAVE : Tiles.CROSS);
        }
        plan.prop(x - NEAR, y + 2, PropKind.DEAD_TREE);
        plan.prop(x + NEAR, y + 2, PropKind.DEAD_TREE);
        lair(true, x, y);
    }

    /**
     * Notes a lair, placed once the plan is walked.
     *
     * @param bony {@code true} for skeletons, {@code false} for goblins.
     * @param x The column.
     * @param y The row.
     */
    private void lair(boolean bony, int x, int y)
    {
        lairX[lairs] = x;
        lairY[lairs] = y;
        lairBony[lairs] = bony;
        lairs++;
    }

    /**
     * Places the lairs and the monsters in the cells a path leads to.
     *
     * @return {@code true} if every lair can be reached and every monster found a place.
     */
    private boolean populate()
    {
        boolean done = true;
        for (int i = 0; i < lairs; i++)
        {
            done = plan.lair(lairBony[i] ? Kind.SKELETON : Kind.GOBLIN, lairX[i], lairY[i]) && done;
        }
        for (int i = 0; i < sites; i++)
        {
            done = crowd(siteRole[i], siteX[i], siteY[i]) && done;
        }
        for (int i = 0; i < ROAMERS; i++)
        {
            done = plan.monster(Kind.SKELETON, WIDTH / 2, HEIGHT / 2, HEIGHT / 2 - MARGIN) && done;
            done = plan.monster(Kind.GOBLIN, WIDTH / 2, HEIGHT / 2, HEIGHT / 2 - MARGIN) && done;
        }
        return done;
    }

    /**
     * Places the monsters of a site around it.
     *
     * @param role The role of the site.
     * @param x The column of its middle.
     * @param y The row of its middle.
     * @return {@code true} if every monster found a place.
     */
    private boolean crowd(int role, int x, int y)
    {
        boolean done = true;
        for (final Kind kind : CROWDS[role])
        {
            done = plan.monster(kind, x, y, SPREADS[role]) && done;
        }
        return done;
    }
}
