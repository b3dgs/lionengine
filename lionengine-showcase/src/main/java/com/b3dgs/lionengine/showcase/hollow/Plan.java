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
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.tilemap.MapLayers;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledObject;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * A level under construction: the grid {@link Wilds} writes its sites on, then turns into a {@link Level}.
 *
 * <p>
 * Cells count from the bottom-left corner, as in the tile maps. The plan keeps what each cell is made of (its ground,
 * the thing or the prop standing on it, a wall, water, the mountain) and which cells are reserved: the scattered
 * trees and rocks stay out of those. Once every site is written, {@link #raise()} turns the walls, the water and the
 * mountains into their tiles and {@link #close(int, int)} walks the plan from the start: a cell no path leads to is
 * filled with a thorn bush, so that nothing of the hunt ever stands out of reach (ADR-0188).
 * </p>
 *
 * <p>
 * The plan writes the plain tile of each ground and of the water; the auto-tiling rules of the tileset then shape the
 * borders of the dirt and of the ash on the grass and the banks of the water ({@link TileMap#autoTile()}, ADR-0318,
 * ADR-0320), and the cells left plain draw their variants (ADR-0313).
 * </p>
 */
final class Plan
{
    /** No tile in a cell. */
    private static final int NONE = -1;
    /** Middle of a cell, from its corner. */
    private static final double MIDDLE = 0.5;
    /** Thickness of the mountains, at least. */
    private static final int RIDGE = 2;
    /** One edge cell in this many is a tile thicker. */
    private static final int THICKER = 3;
    /** Sum of the distances to two edges under which a corner is mountain. */
    private static final int CORNER = 7;
    /** Size of a cell of the noise that spreads the forests, in tiles. */
    private static final int NOISE = 8;
    /** Noise above which a forest grows. */
    private static final double FOREST = 0.62;
    /** Noise above which the land is bleak. */
    private static final double BLEAK = 0.66;
    /** Draws of the scattering are in a thousand. */
    private static final int THOUSAND = 1000;
    /** A scattered tree, among the tiles. */
    private static final int TREE = -1;
    /** A scattered dead tree, among the tiles. */
    private static final int DEAD_TREE = -2;
    /** What a forest scatters. */
    private static final Chance[] FOREST_CHANCES =
    {
        new Chance(200, TREE),
        new Chance(250, Tiles.BUSH),
        new Chance(270, Tiles.STUMP),
        new Chance(290, Tiles.ROCK),
        new Chance(300, DEAD_TREE)
    };
    /** What a bleak land scatters. */
    private static final Chance[] BLEAK_CHANCES =
    {
        new Chance(50, DEAD_TREE),
        new Chance(70, Tiles.ROCK),
        new Chance(90, Tiles.STONES),
        new Chance(110, Tiles.BONES),
        new Chance(120, Tiles.STUMP)
    };
    /** What the plain scatters. */
    private static final Chance[] PLAIN_CHANCES =
    {
        new Chance(40, TREE),
        new Chance(60, DEAD_TREE),
        new Chance(80, Tiles.ROCK),
        new Chance(95, Tiles.STONES),
        new Chance(115, Tiles.BUSH)
    };
    /** Choices of a grass tile of the bleak lands: the dry ones as often as the plain ones. */
    private static final int[] BLEAK_GRASSES = Ground.mix(new int[]
    {
        0, 0, 0, 0, 1, 1, 2, 3
    }, Tiles.BLEAK_GRASSES, Tiles.VARIANT_COUNT, 2);
    /** Horizontal move to each neighbor: north, east, south, west. */
    private static final int[] SIDE_X =
    {
        0, 1, 0, -1
    };
    /** Vertical move to each neighbor. */
    private static final int[] SIDE_Y =
    {
        1, 0, -1, 0
    };
    /** Draws of a place for a monster before giving up. */
    private static final int TRIES = 60;
    /** Closest to the start a monster is placed, in tiles. */
    private static final double AWAY = 8.0;
    /** How uneven the edge of a lake is, as a part of its size. */
    private static final double UNEVEN = 0.3;
    /** The layers of a level: the ground, the things and the tops. */
    static final int LAYERS = 3;

    /** Width, in tiles. */
    private final int width;
    /** Height, in tiles. */
    private final int height;
    /** The random source of the plan. */
    private final RandomSource random;
    /** {@code true} for each tile that stops the walkers. */
    private final boolean[] solid;
    /** Ground of each cell. */
    private final Ground[] grounds;
    /** Thing standing in each cell. */
    private final int[] things;
    /** Tile over the walkers in each cell. */
    private final int[] tops;
    /** Prop standing in each cell, {@code null} for none. */
    private final PropKind[] props;
    /** The wall cells. */
    private final boolean[] walls;
    /** The water cells. */
    private final boolean[] water;
    /** The mountain cells. */
    private final boolean[] mountain;
    /** The cells the scattered things stay out of. */
    private final boolean[] reserved;
    /** The cells a path leads to from the start, once {@link #close(int, int)} ran. */
    private final boolean[] reached;
    /** The start, the monsters and the lairs. */
    private final List<TiledObject> objects = new ArrayList<>();
    /** The noise that spreads the forests, once scattered; {@code null} before. */
    private double[] forests;
    /** The noise that spreads the bleak lands, once scattered; {@code null} before. */
    private double[] bleaks;
    /** Column of the start. */
    private int startX;
    /** Row of the start. */
    private int startY;

    /**
     * Creates an empty plan: grass everywhere.
     *
     * @param width The width, in tiles.
     * @param height The height, in tiles.
     * @param tileset The tileset of the game, which tells the tiles that stop the walkers.
     * @param random The random source.
     */
    Plan(int width, int height, Tileset tileset, RandomSource random)
    {
        this.width = width;
        this.height = height;
        this.random = random;
        solid = new boolean[tileset.getTileCount()];
        for (int tile = 0; tile < solid.length; tile++)
        {
            solid[tile] = tileset.getCollision(tile) == TileCollision.SOLID;
        }
        final int cells = width * height;
        grounds = new Ground[cells];
        things = new int[cells];
        tops = new int[cells];
        props = new PropKind[cells];
        walls = new boolean[cells];
        water = new boolean[cells];
        mountain = new boolean[cells];
        reserved = new boolean[cells];
        reached = new boolean[cells];
        Arrays.fill(grounds, Ground.GRASS);
        Arrays.fill(things, NONE);
        Arrays.fill(tops, NONE);
    }

    /**
     * Raises the ring of mountains around the plan: two or three tiles thick, thicker in the corners.
     */
    void mountains()
    {
        final int[] north = ridge(width);
        final int[] south = ridge(width);
        final int[] west = ridge(height);
        final int[] east = ridge(height);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final boolean corner = Math.min(x, width - 1 - x) + Math.min(y, height - 1 - y) < CORNER;
                final boolean rows = y < south[x] || y >= height - north[x];
                final boolean columns = x < west[y] || x >= width - east[y];
                mountain[y * width + x] = corner || rows || columns;
            }
        }
    }

    /**
     * Draws the thickness of an edge of the mountains.
     *
     * @param length The length of the edge, in tiles.
     * @return The thickness at each tile of the edge.
     */
    private int[] ridge(int length)
    {
        final int[] thickness = new int[length];
        for (int i = 0; i < length; i++)
        {
            thickness[i] = random.nextInt(THICKER) == 0 ? RIDGE + 1 : RIDGE;
        }
        return thickness;
    }

    /**
     * Sets the ground of a rectangle and keeps the scattered things out of it.
     *
     * @param left The first column.
     * @param bottom The first row.
     * @param right The last column.
     * @param top The last row.
     * @param kind The ground.
     */
    void fill(int left, int bottom, int right, int top, Ground kind)
    {
        for (int y = bottom; y <= top; y++)
        {
            for (int x = left; x <= right; x++)
            {
                grounds[y * width + x] = kind;
            }
        }
        reserve(left, bottom, right, top);
    }

    /**
     * Keeps the scattered things out of a rectangle.
     *
     * @param left The first column.
     * @param bottom The first row.
     * @param right The last column.
     * @param top The last row.
     */
    void reserve(int left, int bottom, int right, int top)
    {
        for (int y = bottom; y <= top; y++)
        {
            for (int x = left; x <= right; x++)
            {
                reserved[y * width + x] = true;
            }
        }
    }

    /**
     * Sets the ground of a disc where it is grass, and keeps the scattered things out of it.
     *
     * @param centerX The column of its middle.
     * @param centerY The row of its middle.
     * @param radius The radius, in tiles.
     * @param kind The ground.
     */
    void disc(int centerX, int centerY, int radius, Ground kind)
    {
        for (int y = centerY - radius; y <= centerY + radius; y++)
        {
            for (int x = centerX - radius; x <= centerX + radius; x++)
            {
                final int dx = x - centerX;
                final int dy = y - centerY;
                if (dx * dx + dy * dy <= radius * radius + 1)
                {
                    paint(x, y, kind);
                }
            }
        }
    }

    /**
     * Lays a dirt road two tiles wide: along the column of its first end, then along the row of its last.
     *
     * @param fromX The column of the first end.
     * @param fromY The row of the first end.
     * @param toX The column of the last end.
     * @param toY The row of the last end.
     */
    void road(int fromX, int fromY, int toX, int toY)
    {
        for (int y = Math.min(fromY, toY); y <= Math.max(fromY, toY) + 1; y++)
        {
            paint(fromX, y, Ground.DIRT);
            paint(fromX + 1, y, Ground.DIRT);
        }
        for (int x = Math.min(fromX, toX); x <= Math.max(fromX, toX) + 1; x++)
        {
            paint(x, toY, Ground.DIRT);
            paint(x, toY + 1, Ground.DIRT);
        }
    }

    /**
     * Sets the ground of a cell if it is grass, and keeps the scattered things out of it.
     *
     * @param x The column.
     * @param y The row.
     * @param kind The ground.
     */
    private void paint(int x, int y, Ground kind)
    {
        final int cell = y * width + x;
        if (grounds[cell] == Ground.GRASS)
        {
            grounds[cell] = kind;
        }
        reserved[cell] = true;
    }

    /**
     * Places a thing.
     *
     * @param x The column.
     * @param y The row.
     * @param tile The tile of the thing.
     */
    void put(int x, int y, int tile)
    {
        things[y * width + x] = tile;
        reserved[y * width + x] = true;
    }

    /**
     * Stands a prop in a cell.
     *
     * @param x The column.
     * @param y The row.
     * @param kind The prop.
     */
    void prop(int x, int y, PropKind kind)
    {
        props[y * width + x] = kind;
        reserved[y * width + x] = true;
    }

    /**
     * Marks a wall cell.
     *
     * @param x The column.
     * @param y The row.
     */
    void wall(int x, int y)
    {
        walls[y * width + x] = true;
        reserved[y * width + x] = true;
    }

    /**
     * Digs a lake: an uneven ellipse of still water, over the bare grass only.
     *
     * @param centerX The column of its middle.
     * @param centerY The row of its middle.
     * @param halfWidth Half of its width, in tiles.
     * @param halfHeight Half of its height, in tiles.
     */
    void lake(int centerX, int centerY, double halfWidth, double halfHeight)
    {
        final int spanX = (int) halfWidth + 1;
        final int spanY = (int) halfHeight + 1;
        for (int y = centerY - spanY; y <= centerY + spanY; y++)
        {
            for (int x = centerX - spanX; x <= centerX + spanX; x++)
            {
                final double value = Math.pow((x - centerX) / halfWidth, 2.0)
                                     + Math.pow((y - centerY) / halfHeight, 2.0);
                final int cell = y * width + x;
                if (value <= 1.0 + (random.nextDouble() - MIDDLE) * UNEVEN && isBare(cell))
                {
                    water[cell] = true;
                }
            }
        }
        reserve(centerX - spanX - 1, centerY - spanY - 1, centerX + spanX + 1, centerY + spanY + 1);
    }

    /**
     * Dries the water cells held by fewer than two others: they would draw as puddles with a bank on every side.
     */
    void dry()
    {
        for (int y = 1; y < height - 1; y++)
        {
            for (int x = 1; x < width - 1; x++)
            {
                final int cell = y * width + x;
                water[cell] = water[cell] && count(water, x, y) >= 2;
            }
        }
    }

    /**
     * Counts the neighbors of a cell that carry a flag.
     *
     * @param flags The flags.
     * @param x The column, not on an edge.
     * @param y The row, not on an edge.
     * @return The count, from {@code 0} to {@code 4}.
     */
    private int count(boolean[] flags, int x, int y)
    {
        int near = 0;
        for (int side = 0; side < SIDE_X.length; side++)
        {
            if (flags[(y + SIDE_Y[side]) * width + x + SIDE_X[side]])
            {
                near++;
            }
        }
        return near;
    }

    /**
     * Tells whether a cell is bare grass: nothing built, nothing reserved.
     *
     * @param cell The cell.
     * @return {@code true} if a scattered thing or water may take it.
     */
    private boolean isBare(int cell)
    {
        final boolean empty = things[cell] == NONE && props[cell] == null && !walls[cell];
        return empty && !reserved[cell] && !mountain[cell] && grounds[cell] == Ground.GRASS;
    }

    /**
     * Scatters trees, rocks and bushes over the bare grass: thick in the forests, dead and stony in the bleak lands,
     * sparse in the plain. A tree never grows right under another one.
     */
    void scatter()
    {
        forests = noise();
        bleaks = noise();
        for (int y = height - RIDGE - 1; y >= RIDGE; y--)
        {
            for (int x = RIDGE; x < width - RIDGE; x++)
            {
                final int cell = y * width + x;
                final boolean bare = isBare(cell) && !water[cell];
                if (bare && value(forests, x, y) > FOREST)
                {
                    scatter(cell, FOREST_CHANCES);
                }
                else if (bare && value(bleaks, x, y) > BLEAK)
                {
                    scatter(cell, BLEAK_CHANCES);
                }
                else if (bare)
                {
                    scatter(cell, PLAIN_CHANCES);
                }
            }
        }
    }

    /**
     * Draws what stands on a bare cell.
     *
     * @param cell The cell.
     * @param chances The things that may stand there, by increasing draw.
     */
    private void scatter(int cell, Chance[] chances)
    {
        final int draw = random.nextInt(THOUSAND);
        int choice = 0;
        while (choice < chances.length && draw >= chances[choice].under())
        {
            choice++;
        }
        if (choice < chances.length)
        {
            final int thing = chances[choice].thing();
            if (thing >= 0)
            {
                things[cell] = thing;
            }
            else if (props[cell + width] == null)
            {
                props[cell] = thing == TREE ? PropKind.TREE : PropKind.DEAD_TREE;
            }
        }
    }

    /**
     * Draws a lattice of noise.
     *
     * @return The values of the lattice, from {@code 0} to {@code 1}, row by row.
     */
    private double[] noise()
    {
        final int columns = width / NOISE + 2;
        final double[] lattice = new double[columns * (height / NOISE + 2)];
        for (int i = 0; i < lattice.length; i++)
        {
            lattice[i] = random.nextDouble();
        }
        return lattice;
    }

    /**
     * Reads the noise at a cell, smoothed between the points of its lattice.
     *
     * @param lattice The lattice.
     * @param x The column.
     * @param y The row.
     * @return The value, from {@code 0} to {@code 1}.
     */
    private double value(double[] lattice, int x, int y)
    {
        final int columns = width / NOISE + 2;
        final int cellX = x / NOISE;
        final int cellY = y / NOISE;
        final double partX = (double) (x % NOISE) / NOISE;
        final double partY = (double) (y % NOISE) / NOISE;
        final int corner = cellY * columns + cellX;
        final double low = lattice[corner] + (lattice[corner + 1] - lattice[corner]) * partX;
        final int above = corner + columns;
        final double high = lattice[above] + (lattice[above + 1] - lattice[above]) * partX;
        return low + (high - low) * partY;
    }

    /**
     * Turns the wall cells, the water and the mountains into tiles: a wall shows a face where the ground lies to the
     * south, a top elsewhere, and an upper edge drawn over what walks behind; the water is plain, its banks shaped with
     * the level ({@link #toLevel(List)}); a mountain shows a cliff to the south and its peak over the cell behind.
     */
    void raise()
    {
        for (int y = 1; y < height - 1; y++)
        {
            for (int x = 1; x < width - 1; x++)
            {
                final int cell = y * width + x;
                if (walls[cell])
                {
                    build(cell);
                }
                else if (water[cell])
                {
                    things[cell] = Tiles.WATER;
                    props[cell] = null;
                }
            }
        }
        for (int cell = 0; cell < mountain.length; cell++)
        {
            if (mountain[cell])
            {
                rise(cell);
            }
        }
    }

    /**
     * Turns a wall cell into its tile, with its upper edge over the cell behind.
     *
     * @param cell The cell.
     */
    private void build(int cell)
    {
        things[cell] = walls[cell - width] ? Tiles.WALL_TOP : Tiles.WALL;
        if (!walls[cell + width] && tops[cell + width] == NONE)
        {
            tops[cell + width] = Tiles.WALL_TOP_EDGE;
        }
    }

    /**
     * Turns a mountain cell into its tile.
     *
     * @param cell The cell.
     */
    private void rise(int cell)
    {
        final boolean south = cell >= width && !mountain[cell - width];
        things[cell] = south ? Tiles.CLIFF : Tiles.CLIFF_TOP;
        tops[cell] = NONE;
        props[cell] = null;
        if (cell + width < mountain.length && !mountain[cell + width])
        {
            tops[cell + width] = Tiles.PEAK;
        }
    }

    /**
     * Tells whether a cell stops the walkers: a solid thing, or a prop that stands.
     *
     * @param cell The cell.
     * @return {@code true} if no walker enters it.
     */
    private boolean isBlocked(int cell)
    {
        final boolean thing = things[cell] != NONE && solid[things[cell]];
        return thing || props[cell] != null && props[cell].isStanding();
    }

    /**
     * Walks the plan from the start, then fills every open cell no path leads to with a thorn bush.
     *
     * @param x The column of the start.
     * @param y The row of the start.
     * @return The count of cells a path leads to.
     */
    int close(int x, int y)
    {
        final int[] todo = new int[width * height];
        int count = 0;
        startX = x;
        startY = y;
        todo[count] = y * width + x;
        reached[todo[count]] = true;
        count++;
        for (int next = 0; next < count; next++)
        {
            final int cell = todo[next];
            for (int side = 0; side < SIDE_X.length; side++)
            {
                final int near = cell + SIDE_Y[side] * width + SIDE_X[side];
                if (!reached[near] && !isBlocked(near))
                {
                    reached[near] = true;
                    todo[count] = near;
                    count++;
                }
            }
        }
        for (int cell = 0; cell < reached.length; cell++)
        {
            if (!reached[cell] && !isBlocked(cell))
            {
                things[cell] = Tiles.BUSH;
                props[cell] = null;
            }
        }
        objects.add(point(Level.TYPE_START, null, x, y));
        return count;
    }

    /**
     * Places a monster on a free cell a path leads to, near a place and away from the start. The cell is then taken:
     * no other monster nor lair is placed in it.
     *
     * @param kind The kind of the monster.
     * @param centerX The column of the place.
     * @param centerY The row of the place.
     * @param radius The farthest from the place, in tiles.
     * @return {@code true} if a cell was found.
     */
    boolean monster(Kind kind, int centerX, int centerY, int radius)
    {
        boolean placed = false;
        for (int i = 0; i < TRIES && !placed; i++)
        {
            final int x = centerX - radius + random.nextInt(2 * radius + 1);
            final int y = centerY - radius + random.nextInt(2 * radius + 1);
            final boolean inside = x > 0 && x < width - 1 && y > 0 && y < height - 1;
            if (inside && isOpen(x, y) && Math.hypot((double) x - startX, (double) y - startY) >= AWAY)
            {
                objects.add(point(Level.TYPE_MONSTER, kind.getLabel(), x, y));
                reached[y * width + x] = false;
                placed = true;
            }
        }
        return placed;
    }

    /**
     * Places a lair, if a path leads to its cell.
     *
     * @param kind The kind of the monsters that come out of it.
     * @param x The column.
     * @param y The row.
     * @return {@code true} if the lair can be reached.
     */
    boolean lair(Kind kind, int x, int y)
    {
        final boolean open = isOpen(x, y);
        if (open)
        {
            objects.add(point(Level.TYPE_LAIR, kind.getLabel(), x, y));
        }
        return open;
    }

    /**
     * Tells whether a walker can be placed in a cell.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} if a path leads to the cell and nothing stands or burns in it.
     */
    private boolean isOpen(int x, int y)
    {
        final int cell = y * width + x;
        return reached[cell] && props[cell] == null;
    }

    /**
     * Creates a point object in the middle of a cell.
     *
     * @param type The type of the object.
     * @param kind The value of its kind, {@code null} for none.
     * @param x The column.
     * @param y The row.
     * @return The object.
     */
    private static TiledObject point(String type, String kind, int x, int y)
    {
        final Map<String, String> properties = kind == null ? Map.of() : Map.of(Level.KIND, kind);
        return new TiledObject("", type, x + MIDDLE, y + MIDDLE, 0.0, 0.0, properties);
    }

    /**
     * Draws the variants of the ground cells left plain by the auto-tiling, in the order of the cells: a grass, a
     * floor or a paving cell always, a dirt or ash cell where the grass lies on no side and no diagonal (ADR-0313).
     *
     * @param ground The layer of the ground, shaped.
     */
    private void vary(TileMap ground)
    {
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final Ground kind = grounds[y * width + x];
                if (ground.get(x, y) == kind.getPlain())
                {
                    final boolean bleak = kind == Ground.GRASS && isBleak(x, y);
                    ground.set(x, y, bleak ? BLEAK_GRASSES[random.nextInt(BLEAK_GRASSES.length)] : kind.draw(random));
                }
            }
        }
    }

    /**
     * Tells whether a cell lies in the bleak lands, where the grass is dry in patches: out of the forests, where the
     * noise of the bleak lands is high, as the scattering spreads them.
     *
     * @param x The column.
     * @param y The row.
     * @return {@code true} in the bleak lands; {@code false} everywhere before the scattering.
     */
    private boolean isBleak(int x, int y)
    {
        return bleaks != null && value(forests, x, y) <= FOREST && value(bleaks, x, y) > BLEAK;
    }

    /**
     * Draws the plan in three layers of its size and builds the level of them, with its objects: the plain tiles
     * first, then the ground and the things shaped by the auto-tiling rules of their tileset (the borders of the dirt
     * and of the ash, the banks of the water, ADR-0320), then the variants of the plain ground cells.
     *
     * @param maps The layers: the ground, the things and the tops, which are drawn over; their tileset holds the
     *            auto-tiling rules of the game.
     * @return The level, which stands until the layers are drawn over again.
     */
    Level toLevel(List<TileMap> maps)
    {
        final List<TiledObject> all = new ArrayList<>(objects);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final int cell = y * width + x;
                maps.get(0).set(x, y, grounds[cell].getPlain());
                final boolean mirrored = things[cell] == Tiles.CLIFF_TOP && (x + y) % 2 != 0;
                set(maps.get(1), x, y, things[cell], mirrored ? TileOrientation.FLIP_HORIZONTAL : TileOrientation.NONE);
                set(maps.get(2), x, y, tops[cell], TileOrientation.NONE);
                if (props[cell] != null)
                {
                    all.add(point(Level.TYPE_PROP, props[cell].getLabel(), x, y));
                }
            }
        }
        maps.get(0).autoTile();
        maps.get(1).autoTile();
        vary(maps.get(0));
        final MapLayers layers = new MapLayers(List.of(Level.GROUND_LAYER, Level.THINGS_LAYER, Level.TOPS_LAYER), maps);
        return new Level(new TiledLayers(layers, all));
    }

    /**
     * Sets a tile of a layer, or clears the cell if it has none.
     *
     * @param map The layer.
     * @param x The column.
     * @param y The row.
     * @param tile The tile, or none.
     * @param orientation The orientation of the tile ({@link TileOrientation}).
     */
    private static void set(TileMap map, int x, int y, int tile, int orientation)
    {
        if (tile == NONE)
        {
            map.clear(x, y);
        }
        else
        {
            map.set(x, y, tile, orientation);
        }
    }

    /**
     * A thing a land scatters.
     *
     * @param under The draw, in a thousand, under which it stands, unless a thing before it in the list does.
     * @param thing The thing: a tile, or a tree.
     */
    private record Chance(int under, int thing)
    {
        // Row of a table.
    }
}
