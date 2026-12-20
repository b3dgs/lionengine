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
package com.b3dgs.lionengine.examples.raster;

import com.b3dgs.lionengine.EighthTurn;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.LineScroll;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Shows three effects the games of the Amiga drew with their Copper, with the same pixels on every renderer: a color
 * gradient by bands of lines, a palette split at a line that moves, and a horizontal shift per line (REQ-RASTER-001 to
 * REQ-RASTER-004, REQ-DOC-001, ADR-0245, ADR-0249, ADR-0292, ADR-0452).
 *
 * <p>
 * The scene is a shore of {@value #WIDTH} by {@value #HEIGHT} pixels. A camera travels over a tile map and swings up
 * and down; a tide moves the surface of the water up and down; a hero wades along the sea floor and hops out of the
 * water. Each frame:
 * </p>
 *
 * <ul>
 * <li>{@link RasterTiles} draws the map with a palette per line: the sky by bands anchored to the world, everything
 * under the water line in the colors of the water, darker with the depth;</li>
 * <li>{@link RasterHero} draws the hero with a palette of his own, split at the water line: his pixels under it take
 * his colors under water, exactly at the line;</li>
 * <li>a {@link LineScroll} run after the layer of the hero shifts the lines under the water line as a wave that
 * travels up to the surface, two lines sharing each shift, as the water of those games; the map is drawn with a guard
 * band of {@value #GUARD} columns left and right of the frame (ADR-0452), so that a shifted line brings in the
 * columns of the map beyond the edge of the frame instead of repeating its edge pixel;</li>
 * <li>the heads-up display is drawn at a layer above: no raster and no line scroll changes it, though it shares
 * colors with the art.</li>
 * </ul>
 *
 * <p>
 * The art is drawn once, with its own colors: no image is baked per color variant, and nothing is allocated per frame
 * (the swings of the camera, of the tide and of the hero are read from tables computed once).
 * The scene is driven by its step count alone, with whole numbers, so the same step gives the same frame everywhere,
 * and it comes back to its first frame every {@value #LOOP} steps. Headless: the game owns the image cache and
 * gives it; {@link RasterEffectsDesktop} and {@link RasterEffectsLwjgl} show the scene in a window.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterEffectsExample
{
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = 320;
    /** Height of the logical frame, in pixels: the number of lines of the line programs. */
    public static final int HEIGHT = 240;
    /** Layer of the heads-up display, above the line scroll. */
    public static final int HUD_LAYER = 2;
    /** Height of the heads-up display, in pixels: the last lines of the frame. */
    public static final int HUD_HEIGHT = 16;
    /** Frame column of the middle of the hero. */
    public static final int HERO_X = WIDTH / 2;
    /** World line of the surface of the water at mid-tide. */
    public static final int WATER_LINE = RasterTiles.FLOOR_LINE - 16;
    /** Steps after which the scene is back at its first frame: a common multiple of every period of the scene. */
    public static final int LOOP = 28_800;
    /** Columns of the guard band drawn left and right of the frame: the largest shift of a line of the water. */
    public static final int GUARD = 2;

    /** Travel of the camera, in pixels: from the left edge of the map to its right edge. */
    private static final int TRAVEL = RasterTiles.WIDTH - WIDTH;
    /** World line shown by the top of the frame when the camera is at rest. */
    private static final int CAMERA_LINE = 60;
    /** Largest move of the camera above and under its rest line, in lines. */
    private static final int CAMERA_SWING = 20;
    /** Steps of one swing of the camera. */
    private static final int CAMERA_PERIOD = 400;
    /** Largest move of the water above and under its mid-tide line, in lines. */
    private static final int TIDE = 6;
    /** Steps of one tide. */
    private static final int TIDE_PERIOD = 240;
    /** Height of a hop of the hero, in lines. */
    private static final int HOP = 20;
    /** Steps between two hops of the hero. */
    private static final int HOP_PERIOD = 120;
    /** Largest shift of a line of the water, in pixels. */
    private static final double RIPPLE = GUARD;
    /** Viewport of the map and of the line scroll: the frame and its guard band on each side. */
    private static final Viewport GUARDED = new Viewport(-GUARD, 0, WIDTH + 2 * GUARD, HEIGHT);
    /** Lines of the water that share a shift. */
    private static final int RIPPLE_STRIP = 2;
    /** Lines of one wave of the water. */
    private static final double RIPPLE_LENGTH = 12.0;
    /** Steps of the scene between two moves of the wave of the water by one line: twenty moves per second. */
    private static final int RIPPLE_STEPS = 3;
    /** Moves of the camera around its rest line, one per step of a swing, computed once. */
    private static final int[] CAMERA_MOVES = swing(CAMERA_PERIOD, CAMERA_SWING);
    /** Moves of the water around its mid-tide line, one per step of a tide, computed once. */
    private static final int[] TIDE_MOVES = swing(TIDE_PERIOD, TIDE);
    /** Heights of the hero above the sea floor, one per step between two hops, computed once. */
    private static final int[] HOP_MOVES = swing(HOP_PERIOD, HOP);

    /** The tile layer. */
    private final RasterTiles tiles;
    /** The hero. */
    private final RasterHero hero;
    /** The line scroll of the water. */
    private final LineScroll water;
    /** The image of the heads-up display. */
    private final Image hudImage;
    /** The heads-up display. */
    private final Sprite hud;
    /** Number of steps played. */
    private int step;

    /**
     * Creates the scene: its tile layer, its hero, its line scroll and its heads-up display.
     *
     * @param resources The resources holding the files of {@link RasterArt}, for the palettes.
     * @param cache The image cache of the game, over the same resources and the texture store of the render backend:
     *            the scene loads its images and bakes its index maps in it, and releases them in {@link #close()}.
     * @param textures The texture store of the render backend, for the line palettes.
     */
    public RasterEffectsExample(Resources resources, ImageCache cache, TextureStore textures)
    {
        super();

        tiles = new RasterTiles(resources, cache, textures);
        hero = new RasterHero(resources, cache, textures);
        water = new LineScroll(HEIGHT);
        hudImage = cache.load(RasterArt.HUD_IMAGE);
        hud = new Sprite(hudImage);
        hud.setPosition(WIDTH / 2.0, HEIGHT - HUD_HEIGHT / 2.0);
        hud.setLayer(HUD_LAYER);
    }

    /**
     * Computes the whole numbers of pixels of one swing as a sine, once: a frame then reads a table, computes no
     * sine. The sine is taken by {@link EighthTurn}, the same on every platform, on an angle of the first eighth of a
     * turn only: the first quarter of the swing is computed, and the rest is its mirror.
     *
     * @param period The steps of one swing, a multiple of 8.
     * @param amplitude The largest value.
     * @return The values of each step of the swing, from the amplitude negated to the amplitude.
     */
    private static int[] swing(int period, int amplitude)
    {
        final int[] moves = new int[period];
        final int half = period / 2;
        final int quarter = half / 2;
        final int eighth = quarter / 2;
        final double turn = 2.0 * Math.PI / period;
        for (int step = 0; step <= quarter; step++)
        {
            final double sine = step <= eighth ? EighthTurn.sin(step * turn) : EighthTurn.cos((quarter - step) * turn);
            final int move = (int) Math.round(amplitude * sine);
            moves[step] = move;
            moves[half - step] = move;
            moves[(half + step) % period] = -move;
            moves[(period - step) % period] = -move;
        }
        return moves;
    }

    /**
     * Plays one step: the camera, the tide, the hero and the ripples move on, and the hero faces his way.
     */
    public void update()
    {
        step = (step + 1) % LOOP;
        hero.setFacing(isHeroLeft() ? RasterHero.LEFT : RasterHero.RIGHT);
    }

    /**
     * Adds the render commands of the frame of the current step: the tiles, the hero, the line scroll of the water,
     * then the heads-up display. Resolves the line palettes first, so call it before the present.
     *
     * @param commands The command buffer of the frame, of {@value #WIDTH} by {@value #HEIGHT} pixels, cleared.
     */
    public void render(CommandBuffer commands)
    {
        final int cameraLine = getCameraLine();
        final int waterLine = getWaterLine();

        // The map is drawn over the frame and its guard band, which the line scroll reads and the screen never shows.
        commands.getGuardBand().setColumns(GUARD);
        commands.setViewport(GUARDED);
        tiles.resolve(cameraLine, cameraLine + waterLine);
        tiles.render(commands, getCameraX() - GUARD, cameraLine, WIDTH + 2 * GUARD);

        commands.resetViewport();
        hero.resolve(waterLine);
        hero.render(commands, HERO_X, getHeroFeet());

        // The lines under the surface, shifted as a wave that travels up; run after the layer of the hero.
        final int phase = step / RIPPLE_STEPS;
        water.clear();
        water.wave(waterLine, HEIGHT, RIPPLE, RIPPLE_LENGTH, phase, RIPPLE_STRIP);
        commands.setViewport(GUARDED);
        water.render(commands, RasterHero.LAYER);
        commands.resetViewport();

        // Above the stage: neither shifted nor recolored.
        hud.render(commands);
    }

    /**
     * Returns the number of steps played since the scene was at its first frame.
     *
     * @return The steps, from {@code 0} to {@value #LOOP} excluded.
     */
    public int getStep()
    {
        return step;
    }

    /**
     * Returns the world column shown by the left column of the frame: the camera travels to the right edge of the
     * map and back, one pixel per step.
     *
     * @return The column, from {@code 0}.
     */
    public int getCameraX()
    {
        final int travelled = step % (2 * TRAVEL);
        return travelled <= TRAVEL ? travelled : 2 * TRAVEL - travelled;
    }

    /**
     * Returns the world line shown by the top line of the frame: the camera swings around its rest line.
     *
     * @return The line.
     */
    public int getCameraLine()
    {
        return CAMERA_LINE + CAMERA_MOVES[step % CAMERA_PERIOD];
    }

    /**
     * Returns the frame line of the surface of the water: its world line moved by the tide, seen by the camera.
     *
     * @return The first line of the frame under water.
     */
    public int getWaterLine()
    {
        return WATER_LINE + TIDE_MOVES[step % TIDE_PERIOD] - getCameraLine();
    }

    /**
     * Returns the frame line under the feet of the hero: the sea floor, less the height of his hop.
     *
     * @return The line.
     */
    public int getHeroFeet()
    {
        return RasterTiles.FLOOR_LINE - getCameraLine() - Math.max(0, HOP_MOVES[step % HOP_PERIOD]);
    }

    /**
     * Tells whether the hero faces left: on the way back of the camera.
     *
     * @return {@code true} if he faces left.
     */
    public boolean isHeroLeft()
    {
        return step % (2 * TRAVEL) > TRAVEL;
    }

    /**
     * Returns the tile layer.
     *
     * @return The tile layer.
     */
    public RasterTiles getTiles()
    {
        return tiles;
    }

    /**
     * Returns the hero.
     *
     * @return The hero.
     */
    public RasterHero getHero()
    {
        return hero;
    }

    /**
     * Returns the shift of a line of the frame by the line scroll of the last frame rendered.
     *
     * @param line The frame line.
     * @return The shift in pixels, positive to the right, {@code 0} above the water.
     */
    public int getShift(int line)
    {
        return water.getOffset(line);
    }

    /**
     * Closes the scene: the hero, the tile layer and the image of the heads-up display.
     */
    public void close()
    {
        hero.close();
        tiles.close();
        hudImage.release();
    }
}
