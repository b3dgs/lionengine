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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.StageKind;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Effects;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordedStage;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the raster effects of the game (REQ-RASTER-001 to REQ-RASTER-004, REQ-DOC-001, ADR-0301): the
 * rows of the palette of the tiles by bands of world lines, the water from its surface, its tide, its tint and its
 * wave, the camera line the scene gives, the cells of the tileset drawn outside the map, the menu left alone, and
 * what a frame allocates. The figures are those of the decision record, written here as numbers.
 */
final class RasterTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** One frame at 60 frames per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Height of the level, in lines. */
    private static final int LEVEL = 480;
    /** World line shown by the top of the frame when the camera is at the bottom of the level. */
    private static final int BOTTOM = LEVEL - Game.HEIGHT;
    /** World line of the first band of the air, as the decision record gives it (ADR-0301). */
    private static final int AIR = 272;
    /** World line of the grass of the ground: the first line under the 18 bands of 8 lines of the air. */
    private static final int GROUND = 416;
    /** World line of the first band of the earth, under the grass. */
    private static final int EARTH = 426;
    /** World line of the surface of the water at rest. */
    private static final int SURFACE = 440;
    /** First row of the earth in the palette, after the 18 rows of the air. */
    private static final int EARTH_ROW = 19;
    /** First row of the water in the palette, after the 4 rows of the earth. */
    private static final int WATER_ROW = 23;
    /** Last row of the water, the sixth. */
    private static final int LAST_ROW = 28;
    /** Seconds of one tide. */
    private static final double TIDE_SECONDS = 6.0;
    /** Color of the water over what it covers. */
    private static final int TINT = 0xFF3896E6;
    /** Color of the line of the surface. */
    private static final int LINE = 0xFFECFAFF;
    /** Shifts of one wave of the water, in pixels: twice the sine of each fourteenth of a turn, rounded. */
    private static final int[] WAVE =
    {
        0, 1, 2, 2, 2, 2, 1, 0, -1, -2, -2, -2, -2, -1
    };

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    RasterTest()
    {
        super();
    }

    /**
     * Creates and starts the game on the headless platform, the menu shown.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()));
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
        }
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Starts a game from the menu and waits for the end of the ready pause.
     *
     * @return The scene.
     */
    private PlayScene play()
    {
        game.getInput().press(Key.ENTER);
        frames(1);
        game.getInput().release(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        return assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Returns the row of the palette a world line takes, the surface of the water given.
     *
     * @param world The world line.
     * @param surface The world line of the surface of the water.
     * @return The row.
     */
    private static int row(int world, int surface)
    {
        final int row;
        if (world >= surface)
        {
            row = Math.min(WATER_ROW + (world - surface) / 7, LAST_ROW);
        }
        else if (world < AIR)
        {
            row = 1;
        }
        else if (world < GROUND)
        {
            row = 1 + (world - AIR) / 8;
        }
        else if (world < EARTH)
        {
            row = LineProgram.NO_ROW;
        }
        else
        {
            row = EARTH_ROW + (world - EARTH) / 4;
        }
        return row;
    }

    /**
     * Returns the world line of the surface of the water at a time: its rest line moved by the tide.
     *
     * @param time The time of the background, in seconds.
     * @return The world line.
     */
    private static int surface(double time)
    {
        return SURFACE + (int) Math.round(2.0 * Math.sin(2.0 * Math.PI * time / TIDE_SECONDS));
    }

    /**
     * Draws the frame of a scene with its camera somewhere, without a step, and presents it.
     *
     * @param scene The scene.
     * @param x The horizontal center of the view, in meters.
     * @param y The vertical center of the view, in meters.
     * @return The commands of the frame.
     */
    private List<RecordedCommand> frame(PlayScene scene, double x, double y)
    {
        scene.getCamera().setPosition(x, y);
        game.getCommands().clear();
        scene.render(1.0, STEP);
        renderer.present(game.getCommands());
        return renderer.getLastFrame();
    }

    /**
     * Checks that the entries of a frame drawn from the tileset image carry the raster of the map, those drawn from
     * the sheet of the fox the palette of the fox, those drawn from the sheet of the monsters the palette of the
     * monsters, and no other entry any raster.
     *
     * @param frame The commands of the frame.
     * @return The number of entries drawn from the tileset image.
     */
    private int checkRaster(List<RecordedCommand> frame)
    {
        final Assets assets = game.getAssets();
        final Raster raster = game.getRaster();
        final int tileset = assets.getTiles().getImage().getTexture();
        final int fox = assets.getFox().getImage().getTexture();
        final int monsters = assets.getMonsters().getImage().getTexture();
        int tiles = 0;
        for (int i = 0; i < frame.size(); i++)
        {
            final RecordedCommand command = frame.get(i);
            final int texture = command.getTexture();
            final int palette;
            final int map;
            if (texture == tileset)
            {
                palette = raster.getPalette().getHandle();
                map = raster.getIndexMap().getHandle();
                tiles++;
            }
            else if (texture == fox)
            {
                palette = raster.getFox().getPalette().getHandle();
                map = raster.getFox().getIndexMap().getHandle();
            }
            else if (texture == monsters)
            {
                palette = raster.getMonsters().getPalette().getHandle();
                map = raster.getMonsters().getIndexMap().getHandle();
            }
            else
            {
                palette = CommandBuffer.NO_RASTER;
                map = CommandBuffer.NO_RASTER;
            }
            assertEquals(palette, command.getLinePalette(), "Entry " + i);
            assertEquals(map, command.getIndexMap(), "Entry " + i);
        }
        return tiles;
    }

    /**
     * Whatever the camera line, every line of the frame takes the row of its world line: the first band of the air
     * above its bands, one row per band down to the grass, the colors of the art on the grass, the bands of the earth
     * under it and, from the surface of the water, its bands, the last one kept; the colors of the line palette in
     * the texture store are those of these rows of the palette image.
     */
    @Test
    void testBands()
    {
        final Raster raster = game.getRaster();
        final RasterPalette palette = new RasterPaletteLoader(Assets.createResources()).load(Raster.PALETTE_IMAGE);
        final int[] colors = renderer.getLineColors(raster.getPalette().getHandle());
        final int count = palette.getColorCount();

        assertEquals(LAST_ROW, palette.getRowCount());
        assertEquals(GROUND, (game.getAssets().getLevel().getHeight() - 2) * Assets.CELL);
        for (int camera = -40; camera <= BOTTOM + 40; camera += 7)
        {
            raster.resolve(camera, 0.0);
            assertEquals(Math.clamp(SURFACE - camera, 0, Game.HEIGHT), raster.getWaterLine());
            for (int line = 0; line < Game.HEIGHT; line++)
            {
                final int expected = row(camera + line, SURFACE);
                assertEquals(expected, raster.getRow(line), "Camera " + camera + ", line " + line);
                assertEquals(palette.getColor(expected, line % count), colors[line * count + line % count]);
            }
        }
    }

    /**
     * Every color of the tileset is a source color of the palette, so no pixel of a tile keeps its color by mistake,
     * and no row of the palette leaves the colors as they are.
     */
    @Test
    void testPalette()
    {
        final Raster raster = game.getRaster();
        final IndexMap map = raster.getIndexMap();
        final int[] pixels = renderer.getPixels(game.getAssets().getTiles().getImage().getTexture());
        final RasterPalette palette = raster.getPalette().getPalette();
        int opaque = 0;
        for (int y = 0; y < map.getHeight(); y++)
        {
            for (int x = 0; x < map.getWidth(); x++)
            {
                final int pixel = pixels[(map.getTextureY() + y) * renderer.getTextureWidth(game.getAssets()
                                                                                              .getTiles()
                                                                                              .getImage()
                                                                                              .getTexture())
                                         + map.getTextureX()
                                         + x];
                if (pixel >>> 24 == 0xFF)
                {
                    opaque++;
                    assertNotEquals(0, map.getSlot(x, y), "Pixel " + x + ", " + y);
                }
                else
                {
                    assertEquals(0, map.getSlot(x, y));
                }
            }
        }
        assertTrue(opaque > 20_000, "Opaque pixels: " + opaque);
        assertEquals(palette.getColorCount(), map.getColorCount());
        for (int row = 1; row <= palette.getRowCount(); row++)
        {
            int changed = 0;
            for (int color = 0; color < palette.getColorCount(); color++)
            {
                changed += palette.getColor(row, color) == palette.getSource(color) ? 0 : 1;
            }
            assertTrue(changed > palette.getColorCount() / 2, "Row " + row + ": " + changed);
        }
    }

    /**
     * The rows of the palette image are those of their bands, for every color of the tileset: in the air more red and
     * less blue than the art, the more the higher the band; in the earth darker than the art, and darker band after
     * band; under water less red than the art, and darker band after band.
     */
    @Test
    void testRows()
    {
        final RasterPalette palette = game.getRaster().getPalette().getPalette();
        for (int color = 0; color < palette.getColorCount(); color++)
        {
            final int source = palette.getSource(color);
            for (int row = 1; row < EARTH_ROW; row++)
            {
                assertTrue(red(palette.getColor(row, color)) >= red(source), "Air row " + row);
                assertTrue(blue(palette.getColor(row, color)) <= blue(source), "Air row " + row);
                assertTrue(blue(palette.getColor(row, color)) <= blue(palette.getColor(EARTH_ROW - 1, color)));
            }
            for (int row = EARTH_ROW; row < WATER_ROW; row++)
            {
                final int above = row == EARTH_ROW ? source : palette.getColor(row - 1, color);
                assertTrue(sum(palette.getColor(row, color)) <= sum(above), "Earth row " + row);
            }
            for (int row = WATER_ROW; row <= LAST_ROW; row++)
            {
                final int above = row == WATER_ROW ? source : palette.getColor(row - 1, color);
                assertTrue(red(palette.getColor(row, color)) <= red(above), "Water row " + row);
                assertTrue(row == WATER_ROW || sum(palette.getColor(row, color)) <= sum(above), "Water row " + row);
            }
        }
    }

    /**
     * Returns the red of a color.
     *
     * @param color The color.
     * @return Its red, from 0 to 255.
     */
    private static int red(int color)
    {
        return color >> 16 & 0xFF;
    }

    /**
     * Returns the blue of a color.
     *
     * @param color The color.
     * @return Its blue, from 0 to 255.
     */
    private static int blue(int color)
    {
        return color & 0xFF;
    }

    /**
     * Returns the sum of the red, the green and the blue of a color.
     *
     * @param color The color.
     * @return The sum.
     */
    private static int sum(int color)
    {
        return red(color) + (color >> 8 & 0xFF) + blue(color);
    }

    /**
     * Over one tide of six seconds the surface of the water takes its two extremes, its rest line less and plus two
     * lines, and no value beyond them: at rest at the start and at half the tide, lowest on screen after a quarter of
     * it, highest after three quarters; the bands of the water follow it, and every band of the earth shows above it.
     */
    @Test
    void testTide()
    {
        final Raster raster = game.getRaster();
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int i = 0; i <= 600; i++)
        {
            raster.resolve(BOTTOM, i * TIDE_SECONDS / 600.0);
            final int line = raster.getWaterLine();
            lowest = Math.min(lowest, line);
            highest = Math.max(highest, line);
            assertEquals(WATER_ROW, raster.getRow(line));
            assertEquals(WATER_ROW + 1, raster.getRow(line + 7));
            assertEquals(LAST_ROW, raster.getRow(Game.HEIGHT - 1));
            assertTrue(raster.getRow(line - 1) < WATER_ROW);
        }
        assertEquals(SURFACE - 2 - BOTTOM, lowest);
        assertEquals(SURFACE + 2 - BOTTOM, highest);

        raster.resolve(BOTTOM, 0.0);
        assertEquals(SURFACE - BOTTOM, raster.getWaterLine());
        raster.resolve(BOTTOM, TIDE_SECONDS / 4.0);
        assertEquals(SURFACE + 2 - BOTTOM, raster.getWaterLine());
        assertEquals(WATER_ROW - 1, raster.getRow(raster.getWaterLine() - 1));
        assertEquals(EARTH_ROW, raster.getRow(EARTH - BOTTOM));
        raster.resolve(BOTTOM, TIDE_SECONDS / 2.0);
        assertEquals(SURFACE - BOTTOM, raster.getWaterLine());
        raster.resolve(BOTTOM, 3.0 * TIDE_SECONDS / 4.0);
        assertEquals(SURFACE - 2 - BOTTOM, raster.getWaterLine());
    }

    /**
     * The frame of a game: the tiles carry the raster of the map, the fox and the monsters that of their sheet, no
     * other entry any; the light blue
     * of the water and the line of its surface are the last two entries of the layer of the effects, from the surface
     * down and across the frame; one line scroll runs after that layer and shifts the lines under the surface only,
     * as a wave of two lines per shift that travels twenty lines per second; the display, at the layers above, has no
     * raster.
     */
    @Test
    void testWater()
    {
        final PlayScene scene = play();
        final Raster raster = game.getRaster();

        frames(1);

        final List<RecordedCommand> frame = renderer.getLastFrame();
        final int line = raster.getWaterLine();
        int above = 0;
        int last = -1;
        for (int i = 0; i < frame.size(); i++)
        {
            above += frame.get(i).getLayer() > Raster.LAYER ? 1 : 0;
            last = frame.get(i).getLayer() == Raster.LAYER ? i : last;
        }
        final int tiles = checkRaster(frame);
        final RecordedCommand tint = frame.get(last - 1);
        final RecordedCommand top = frame.get(last);
        assertEquals(0, view(scene).getPixelY());
        assertEquals(surface(game.getBackdrop().getTime()) - BOTTOM, line);
        assertEquals(View.EFFECT_LAYER, Raster.LAYER);
        assertTrue(tiles > 40, "Tiles: " + tiles);
        assertTrue(above > 5, "Entries of the display: " + above);
        assertTrue(isWater(tint));
        assertEquals(Raster.LAYER, tint.getLayer());
        assertEquals(0.0F, tint.getX());
        assertEquals((float) line, tint.getY());
        assertEquals((float) Game.WIDTH, tint.getScaleX() * tint.getSourceWidth());
        assertEquals((float) (Game.HEIGHT - line), tint.getScaleY() * tint.getSourceHeight());
        assertEquals(TINT, tint.getTint());
        assertEquals(0.15F, tint.getAlpha());
        assertTrue(isWater(top));
        assertEquals(0.0F, top.getX());
        assertEquals((float) line, top.getY());
        assertEquals((float) Game.WIDTH, top.getScaleX() * top.getSourceWidth());
        assertEquals(1.0F, top.getScaleY() * top.getSourceHeight());
        assertEquals(LINE, top.getTint());
        assertEquals(0.75F, top.getAlpha());
        checkWave(line);
    }

    /**
     * Checks the line scroll of the last frame: one stage after the layer of the water, each line showing itself,
     * shifted under the surface only by the wave of the time of the background.
     *
     * @param line The frame line of the surface.
     */
    private void checkWave(int line)
    {
        final Raster raster = game.getRaster();
        final List<RecordedStage> stages = renderer.getStages(renderer.getFrameCount() - 1);
        assertEquals(1, stages.size());
        assertEquals(StageKind.LINE_SCROLL, stages.get(0).kind());
        assertEquals(Raster.LAYER, stages.get(0).layer());
        assertEquals(Game.HEIGHT, stages.get(0).lineTable().getLineCount());
        final int phase = (int) Math.floor(game.getBackdrop().getTime() * 20.0);
        int shifted = 0;
        for (int y = 0; y < Game.HEIGHT; y++)
        {
            final int depth = y - line;
            final int expected = depth < 0 ? 0 : WAVE[(depth - depth % 2 + phase) % WAVE.length];
            assertEquals(expected, raster.getShift(y), "Line " + y);
            assertEquals(y, stages.get(0).lineTable().getSourceRow(y));
            shifted += expected == 0 ? 0 : 1;
        }
        assertTrue(shifted > 20, "Lines shifted: " + shifted);
    }

    /**
     * Every entry drawn from the sheet of the fox carries the palette and the index map of the fox and no other, and
     * every entry drawn from the sheet of the monsters those of the monsters, the items and the den none: with the
     * camera on a monster, the frame holds the fox, a monster and the tiles, each with its own palette; the three
     * palettes and the three index maps are different.
     */
    @Test
    void testSheets()
    {
        final PlayScene scene = play();
        final Actors actors = scene.getStage().getActors();
        final Raster raster = game.getRaster();
        final Transformable monster = actors.getTransformables().get(actors.getMonsterQuery().getId(0));
        final Transformable fox = actors.getTransformables().get(actors.getHero());
        final int foxTexture = game.getAssets().getFox().getImage().getTexture();
        final int monsterTexture = game.getAssets().getMonsters().getImage().getTexture();
        fox.setPosition(monster.getX(), monster.getY());
        fox.setPreviousPosition(monster.getX(), monster.getY());

        final List<RecordedCommand> frame = frame(scene, monster.getX(), monster.getY());

        assertTrue(checkRaster(frame) > 40);
        assertEquals(1L, frame.stream().filter(command -> command.getTexture() == foxTexture).count());
        assertTrue(frame.stream().anyMatch(command -> command.getTexture() == monsterTexture));
        assertNotEquals(raster.getFox().getPalette().getHandle(), raster.getMonsters().getPalette().getHandle());
        assertNotEquals(raster.getFox().getPalette().getHandle(), raster.getPalette().getHandle());
        assertNotEquals(raster.getFox().getIndexMap().getHandle(), raster.getMonsters().getIndexMap().getHandle());
        assertNotEquals(raster.getFox().getIndexMap().getHandle(), raster.getIndexMap().getHandle());
    }

    /**
     * The palette of each sheet of actors, whatever the tide: the lines above the surface keep the colors of the art,
     * the line of the surface takes the first row of the water, then one row per band of seven lines, the sixth kept
     * down to the bottom of the frame; the camera moving does not move the surface of the world. The rows of the
     * water are those the tiles take for the same color: the actor and the tiles beside it change together, and the
     * rows are darker band after band.
     */
    @Test
    void testSheetRows()
    {
        final Raster raster = game.getRaster();
        for (final SheetRaster sheet : new SheetRaster[]
        {
            raster.getFox(), raster.getMonsters()
        })
        {
            for (int i = 0; i <= 12; i++)
            {
                final double time = i * TIDE_SECONDS / 12.0;
                for (final int camera : new int[]
                {
                    0, 100, BOTTOM
                })
                {
                    raster.resolve(camera, time);
                    final int line = surface(time) - camera;
                    for (int y = 0; y < Game.HEIGHT; y++)
                    {
                        final int expected = y < line ? LineProgram.NO_ROW : Math.min(1 + (y - line) / 7, 6);
                        assertEquals(expected, sheet.getRow(y), "Line " + y + " at " + camera + " tide " + i);
                    }
                }
            }
            final RasterPalette colors = sheet.getPalette().getPalette();
            final RasterPalette tiles = raster.getPalette().getPalette();
            assertTrue(colors.getColorCount() <= 255);
            int shared = 0;
            for (int color = 0; color < colors.getColorCount(); color++)
            {
                for (int tile = 0; tile < tiles.getColorCount(); tile++)
                {
                    if (colors.getSource(color) == tiles.getSource(tile))
                    {
                        shared++;
                        for (int band = 0; band < 6; band++)
                        {
                            assertEquals(tiles.getColor(WATER_ROW + band, tile), colors.getColor(1 + band, color));
                        }
                    }
                }
                for (int row = 1; row <= 6; row++)
                {
                    final int above = row == 1 ? colors.getSource(color) : colors.getColor(row - 1, color);
                    assertTrue(red(colors.getColor(row, color)) <= red(above), "Row " + row);
                }
            }
            assertTrue(shared > 0, "Colors shared with the tiles: " + shared);
        }
    }

    /**
     * The fox crossing the surface of the water downward starts one splash and one event, where it crossed: none
     * while it stays above or under, none going up; a monster doing the same starts its own. The splash is drawn from
     * the fourth row of the items, its base on the surface of the frame, tide included, in the layer of the effects
     * and before the blue, so that the water covers it; it ends after 0.4 second.
     */
    @Test
    void testSplash()
    {
        final PlayScene scene = play();
        final Stage stage = scene.getStage();
        final Actors actors = stage.getActors();
        final Transformable fox = actors.getTransformables().get(actors.getHero());
        final Effects effects = stage.getEffects();
        final double feet = Tuning.HERO_HEIGHT / 2.0;
        final long before = count(effects);
        final Level level = stage.getLevel();
        double pit = -1.0;
        for (int x = 1; x < level.getWidth() && pit < 0.0; x++)
        {
            pit = !level.isSolid(x, 0) && !level.isSolid(x, 1) ? x + 0.5 : pit;
        }
        assertTrue(pit > 0.0, "A pit in the level");
        final Movable movable = actors.getMovables().get(actors.getHero());

        // Above the water and staying above, then under it and going up: no splash.
        place(fox, movable, pit, Tuning.WATER_HEIGHT + feet + 2.0, 0.0);
        stage.update(0, false, STEP);
        place(fox, movable, pit, Tuning.WATER_HEIGHT + feet - 0.5, 10.0);
        stage.update(0, false, STEP);
        assertEquals(before, count(effects));
        assertEquals(0, stage.getEvents() & Stage.EVENT_SPLASH);

        // The feet cross the surface downward during the step: one splash and one event.
        place(fox, movable, pit, Tuning.WATER_HEIGHT + feet + 0.05, -10.0);
        stage.update(0, false, STEP);
        assertNotEquals(0, stage.getEvents() & Stage.EVENT_SPLASH);
        assertEquals(before + 1L, count(effects));
        assertTrue(fox.getY() - feet < Tuning.WATER_HEIGHT);
        stage.update(0, false, STEP);
        assertEquals(0, stage.getEvents() & Stage.EVENT_SPLASH);
        assertEquals(before + 1L, count(effects));

        final List<RecordedCommand> frame = frame(scene, pit, 5.625);
        final int items = game.getAssets().getItems().getImage().getTexture();
        final List<RecordedCommand> drawn = frame.stream()
                                                 .filter(command -> command.getTexture() == items
                                                                    && command.getSourceY() == 3 * Assets.CELL)
                                                 .toList();
        assertEquals(1, drawn.size());
        assertEquals(Raster.LAYER, drawn.get(0).getLayer());
        assertEquals((float) (game.getRaster().getWaterLine() - Assets.CELL), drawn.get(0).getY());
        assertTrue(frame.indexOf(drawn.get(0)) < frame.size() - 2);
        assertEquals(CommandBuffer.NO_RASTER, drawn.get(0).getLinePalette());

        for (int i = 0; i < 25; i++)
        {
            stage.update(0, false, STEP);
        }
        assertEquals(before, count(effects));
    }

    /**
     * Puts the fox somewhere with a vertical velocity, at rest horizontally.
     *
     * @param fox The position of the fox.
     * @param movable The movement of the fox.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param velocity The vertical velocity, in meters per second.
     */
    private static void place(Transformable fox, Movable movable, double x, double y, double velocity)
    {
        fox.setPosition(x, y);
        fox.setPreviousPosition(x, y);
        movable.setVelocity(0.0, velocity);
    }

    /**
     * Counts the splashes playing.
     *
     * @param effects The effects.
     * @return The splashes.
     */
    private static long count(Effects effects)
    {
        long count = 0L;
        for (int i = 0; i < Effects.COUNT; i++)
        {
            count += effects.isActive(i) && effects.getType(i) == Effects.SPLASH ? 1L : 0L;
        }
        return count;
    }

    /**
     * The scene gives the effects the world line its camera shows at the top of the frame: wherever the camera is,
     * every line of the frame takes the row of its world line and the water is at its world line, the same lines as
     * the map drawn from the pixel rectangle of the camera.
     */
    @Test
    void testCamera()
    {
        final PlayScene scene = play();
        final Raster raster = game.getRaster();
        for (final double y : new double[]
        {
            5.625, 6.0, 7.3, 9.0, 9.375
        })
        {
            frame(scene, 40.0, y);

            final int camera = LEVEL - view(scene).getPixelY() - Game.HEIGHT;
            final int surface = surface(game.getBackdrop().getTime());
            final int bottom = (int) Math.floor(y * Assets.CELL - Game.HEIGHT / 2.0);
            assertEquals(LEVEL - bottom - Game.HEIGHT, camera);
            assertEquals(Math.min(surface - camera, Game.HEIGHT), raster.getWaterLine(), "Camera " + camera);
            for (int line = 0; line < Game.HEIGHT; line++)
            {
                assertEquals(row(camera + line, surface), raster.getRow(line), "Camera " + camera + ", line " + line);
            }
        }
    }

    /**
     * A block bumped from below is drawn raised, outside the map, with the colors of the tiles; the coin rising out of
     * it is an effect of the stage, drawn under the water of the frame.
     */
    @Test
    void testBump()
    {
        final PlayScene scene = play();
        final Stage stage = scene.getStage();
        final Actors actors = stage.getActors();
        final Transformable fox = actors.getTransformables().get(actors.getHero());
        final int tileset = game.getAssets().getTiles().getImage().getTexture();
        fox.setPosition(16.5, 2.0 + Tuning.HERO_HEIGHT / 2.0);
        fox.setPreviousPosition(16.5, 2.0 + Tuning.HERO_HEIGHT / 2.0);
        actors.getMovables().get(actors.getHero()).setVelocity(0.0, 0.0);
        game.getInput().press(Key.SPACE);
        int count = 0;
        while (stage.getBumpTile() < 0 && count < SECOND)
        {
            frames(1);
            count++;
        }
        game.getInput().release(Key.SPACE);

        assertTrue(stage.getBumpTile() >= 0, "No block bumped");
        int raised = 0;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            if (command.getLayer() == View.TILE_LAYER && command.getTexture() == tileset
                && command.getSourceX() == game.getAssets().getTiles().getCellX(stage.getBumpCell())
                && command.getSourceY() == game.getAssets().getTiles().getCellY(stage.getBumpCell())
                && command.getPivotX() > 0.0F)
            {
                raised++;
                assertEquals(game.getRaster().getPalette().getHandle(), command.getLinePalette());
                assertEquals(game.getRaster().getIndexMap().getHandle(), command.getIndexMap());
            }
        }
        assertEquals(1, raised);
        assertTrue(checkRaster(renderer.getLastFrame()) > 40);
        checkWaterLast();
    }

    /**
     * Tells whether a command is one of the two rectangles of the water: a white pixel in the layer of the water.
     *
     * @param command The command.
     * @return {@code true} for the blue or the line of the surface.
     */
    private boolean isWater(RecordedCommand command)
    {
        return command.getLayer() == Raster.LAYER
               && renderer.getTextureWidth(command.getTexture()) == 1
               && renderer.getTextureHeight(command.getTexture()) == 1;
    }

    /**
     * Checks that the water is drawn after the effects of the stage: in the last frame, the blue and the line of the
     * surface are the last two entries of their layer, after at least one effect.
     */
    private void checkWaterLast()
    {
        final List<RecordedCommand> frame = renderer.getLastFrame();
        int entries = 0;
        int last = -1;
        for (int i = 0; i < frame.size(); i++)
        {
            if (frame.get(i).getLayer() == Raster.LAYER)
            {
                entries++;
                last = i;
            }
        }
        assertTrue(entries > 2, "Entries of the layer of the effects: " + entries);
        assertTrue(isWater(frame.get(last)));
        assertTrue(isWater(frame.get(last - 1)));
        assertEquals(Raster.LAYER, frame.get(last - 2).getLayer());
        assertFalse(isWater(frame.get(last - 2)));
    }

    /**
     * A heart out of its block is drawn with its own colors, as the coins, the monsters and the fox: only the entries
     * of the tileset take the raster.
     */
    @Test
    void testHeart()
    {
        final PlayScene scene = play();
        final Actors actors = scene.getStage().getActors();
        final Transformable fox = actors.getTransformables().get(actors.getHero());
        final int items = game.getAssets().getItems().getImage().getTexture();
        final int before = actors.getItemQuery().getCount();
        fox.setPosition(128.5, 2.0 + Tuning.HERO_HEIGHT / 2.0);
        fox.setPreviousPosition(128.5, 2.0 + Tuning.HERO_HEIGHT / 2.0);
        actors.getMovables().get(actors.getHero()).setVelocity(0.0, 0.0);
        game.getInput().press(Key.SPACE);
        frames(SECOND / 2);
        game.getInput().release(Key.SPACE);

        final List<RecordedCommand> frame = renderer.getLastFrame();
        long hearts = 0L;
        for (final RecordedCommand command : frame)
        {
            hearts += command.getTexture() == items && command.getSourceY() == Assets.CELL ? 1L : 0L;
        }
        assertEquals(before + 1, actors.getItemQuery().getCount());
        assertEquals(1L, hearts);
        assertTrue(checkRaster(frame) > 20);
    }

    /**
     * While a game is paused the stage stands still and the water does not: the time of the background goes on, and
     * with it the tide and the wave, drawn in every frame.
     */
    @Test
    void testPaused()
    {
        final PlayScene scene = play();
        game.getInput().press(Key.P);
        frames(1);
        game.getInput().release(Key.P);
        frames(1);
        final double time = game.getBackdrop().getTime();
        final double played = scene.getStage().getTime();

        frames(SECOND / 2);

        assertTrue(scene.isPaused());
        assertEquals(played, scene.getStage().getTime());
        assertEquals(time + 0.5, game.getBackdrop().getTime(), 1.0E-3);
        assertEquals(surface(game.getBackdrop().getTime()) - BOTTOM, game.getRaster().getWaterLine());
        assertEquals(2L,
                     renderer.getLastFrame()
                             .stream()
                             .filter(this::isWater)
                             .count());
        checkWave(game.getRaster().getWaterLine());
    }

    /**
     * The scene scrolls the background by the pixel position of its camera: with the left edge of the view 1,000
     * pixels in the level, the mountains, the hills and the far trees are 60, 120 and 200 pixels to the left, and the
     * near row of the plain has moved from where it is at the start of the level.
     */
    @Test
    void testScroll()
    {
        final PlayScene scene = play();
        final Assets assets = game.getAssets();
        final int rows = BackdropTest.layer(assets, 5).getHeight();

        frame(scene, PlayScene.VIEW_WIDTH / 2.0, 5.625);
        final int start = game.getBackdrop().getBackground().getPerspective("plain").getRowStart(rows - 1);
        final List<RecordedCommand> frame = frame(scene, 41.25, 5.625);

        assertEquals(1000, view(scene).getPixelX());
        final float[] lefts =
        {
            -60.0F, -120.0F, -200.0F
        };
        for (int i = 1; i < 4; i++)
        {
            final int texture = BackdropTest.layer(assets, i).getTexture();
            final RecordedCommand first = frame.stream()
                                               .filter(command -> command.getTexture() == texture)
                                               .findFirst()
                                               .orElseThrow();
            assertEquals(lefts[i - 1], first.getX());
        }
        assertNotEquals(start, game.getBackdrop().getBackground().getPerspective("plain").getRowStart(rows - 1));
    }

    /**
     * The coins in view are read from the pixel position of the camera: wherever the camera is along the level, every
     * coin of a column the frame shows is drawn, and none of another column.
     */
    @Test
    void testCoins()
    {
        final PlayScene scene = play();
        final Stage stage = scene.getStage();
        final int items = game.getAssets().getItems().getImage().getTexture();
        final int places = (int) ((stage.getLevel().getWidth() - PlayScene.VIEW_WIDTH) / 0.7);
        int seen = 0;
        for (int place = 0; place < places; place++)
        {
            final List<RecordedCommand> frame = frame(scene, PlayScene.VIEW_WIDTH / 2.0 + place * 0.7, 7.5);
            final int left = view(scene).getPixelX();
            int expected = 0;
            for (int column = left / Assets.CELL; column <= (left + Game.WIDTH - 1) / Assets.CELL; column++)
            {
                for (int row = 0; row < stage.getLevel().getHeight(); row++)
                {
                    expected += stage.hasCoin(column, row) ? 1 : 0;
                }
            }
            int drawn = 0;
            for (final RecordedCommand command : frame)
            {
                final boolean coin = command.getTexture() == items && command.getLayer() == View.ITEM_LAYER
                                     && command.getSourceY() == 0;
                drawn += coin && command.getX() > -Assets.CELL / 2.0F
                         && command.getX() < Game.WIDTH + Assets.CELL / 2.0F ? 1 : 0;
            }
            assertEquals(expected, drawn, "Left edge " + left);
            seen += drawn;
        }
        assertTrue(seen > 500, "Coins seen: " + seen);
    }

    /**
     * A frame of a game allocates nothing: neither for the view of its camera nor for the columns in view, the
     * background, the colors of the lines or the water.
     */
    @Test
    void testFrameAllocation()
    {
        final PlayScene scene = play();
        final Runnable round = () ->
        {
            game.getCommands().clear();
            scene.render(1.0, STEP);
        };

        final long bytes = AllocationMeasure.steadyState(round, 1L);

        assertEquals(0L, bytes);
    }

    /**
     * The panel of the menu follows the page shown: on the options page it is as high as its eight options, and never
     * reaches the help line; it is drawn under the options and their text.
     */
    @Test
    void testPanel()
    {
        final int white = game.getAssets().getWhite().getTexture();
        game.getInput().press(Key.DOWN);
        frames(1);
        game.getInput().release(Key.DOWN);
        frames(1);
        game.getInput().press(Key.ENTER);
        frames(1);
        game.getInput().release(Key.ENTER);
        frames(2);

        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        final RecordedCommand panel = renderer.getLastFrame()
                                              .stream()
                                              .filter(command -> command.getTexture() == white)
                                              .findFirst()
                                              .orElseThrow();
        assertEquals(8, menu.size());
        assertEquals(10, panel.getLayer());
        assertTrue(panel.getLayer() < Assets.TEXT_LAYER - 1);
        assertEquals(136.0F, panel.getX());
        assertEquals(74.0F, panel.getY());
        assertEquals(368.0F, panel.getScaleX() * panel.getSourceWidth());
        assertEquals(235.0F, panel.getScaleY() * panel.getSourceHeight());
        assertTrue(panel.getY() + panel.getScaleY() * panel.getSourceHeight() < 340.0F);
    }

    /**
     * The menu draws nothing of the effects: no entry with a raster, no water and no line scroll; behind its heading
     * and its options a dark panel veils the background, as high as the options of the page shown; the ground of its
     * parade moves with the background, thirty pixels per second.
     */
    @Test
    void testMenu()
    {
        final int white = game.getAssets().getWhite().getTexture();
        final int tileset = game.getAssets().getTiles().getImage().getTexture();
        frames(1);

        final List<RecordedCommand> frame = renderer.getLastFrame();
        final double scroll = game.getBackdrop().getTime() * 30.0;
        RecordedCommand panel = null;
        RecordedCommand ground = null;
        for (final RecordedCommand command : frame)
        {
            assertEquals(CommandBuffer.NO_RASTER, command.getLinePalette());
            panel = command.getTexture() == white ? command : panel;
            ground = ground == null && command.getTexture() == tileset ? command : ground;
        }
        assertTrue(renderer.getStages(renderer.getFrameCount() - 1).isEmpty());
        assertEquals(10, panel.getLayer());
        assertEquals(136.0F, panel.getX());
        assertEquals(74.0F, panel.getY());
        assertEquals(368.0F, panel.getScaleX() * panel.getSourceWidth());
        assertEquals(235.0F, panel.getScaleY() * panel.getSourceHeight());
        assertEquals(0xFF1E3A14, panel.getTint());
        assertEquals(0.6F, panel.getAlpha());
        assertEquals(-(float) (Math.floor(scroll) % Assets.CELL), ground.getX());

        frames(SECOND);
        final List<RecordedCommand> later = renderer.getLastFrame();
        final double moved = game.getBackdrop().getTime() * 30.0;
        assertEquals(30.0, moved - scroll, 1.0E-6);
        for (final RecordedCommand command : later)
        {
            if (command.getTexture() == tileset)
            {
                assertEquals(-(float) (Math.floor(moved) % Assets.CELL), command.getX());
                break;
            }
        }
    }

    /**
     * When the camera is high enough for the surface to be under the frame, there is no water: no tint, no line and
     * no line scroll, and no line of the frame takes a row of the water.
     */
    @Test
    void testNoWater()
    {
        final PlayScene scene = play();

        final List<RecordedCommand> frame = frame(scene, PlayScene.VIEW_WIDTH / 2.0, 12.0);

        assertEquals(Game.HEIGHT, game.getRaster().getWaterLine());
        assertEquals(0L,
                     frame.stream()
                          .filter(this::isWater)
                          .count());
        assertTrue(renderer.getStages(renderer.getFrameCount() - 1).isEmpty());
        for (int line = 0; line < Game.HEIGHT; line++)
        {
            assertTrue(game.getRaster().getRow(line) < WATER_ROW);
            assertEquals(0, game.getRaster().getShift(line));
        }
    }

    /**
     * The cells of the tileset the view draws outside the map take the colors of the tiles: the planks, the lifts,
     * the crates and the rigid bodies of the level, each seen by the camera in turn.
     */
    @Test
    void testCells()
    {
        final PlayScene scene = play();
        final Actors actors = scene.getStage().getActors();
        final int tileset = game.getAssets().getTiles().getImage().getTexture();
        final Query props = actors.getPropQuery();
        final Query bodies = actors.getPhysics().getQuery();
        int drawn = 0;
        for (int i = 0; i < props.getCount() + bodies.getCount(); i++)
        {
            final long id = i < props.getCount() ? props.getId(i) : bodies.getId(i - props.getCount());
            final Transformable position = actors.getTransformables().get(id);
            final List<RecordedCommand> frame = frame(scene, position.getX(), position.getY());
            int cells = 0;
            for (final RecordedCommand command : frame)
            {
                cells += command.getLayer() == View.ITEM_LAYER && command.getTexture() == tileset ? 1 : 0;
            }
            assertTrue(checkRaster(frame) >= cells);
            assertTrue(cells > 0, "Object " + i);
            drawn += cells;
        }
        assertTrue(props.getCount() >= 3, "Props: " + props.getCount());
        assertTrue(bodies.getCount() >= 2, "Bodies: " + bodies.getCount());
        assertTrue(drawn > props.getCount() + bodies.getCount(), "Cells: " + drawn);
    }

    /**
     * Once warm, the background, the colors of the lines and the water of a frame allocate nothing, the time and the
     * camera moving on.
     */
    @Test
    void testAllocation()
    {
        final Raster raster = game.getRaster();
        final Backdrop backdrop = game.getBackdrop();
        final CommandBuffer commands = game.getCommands();
        final int[] count = new int[1];
        final Runnable round = () ->
        {
            count[0]++;
            commands.clear();
            backdrop.advance(STEP);
            backdrop.render(count[0] * 3.0);
            raster.resolve(BOTTOM - count[0] % 50, backdrop.getTime());
            raster.renderWater(commands);
        };

        assertEquals(0L, AllocationMeasure.steadyState(round, 1L));
        assertTrue(raster.getWaterLine() < Game.HEIGHT);
    }

    /**
     * Closing the effects takes the raster off the map, which is then drawn with the colors of its art, and releases
     * the line palette and the index map; the assets are released after it.
     */
    @Test
    void testCloseAlone()
    {
        final RecordingBackend backend = new RecordingBackend();
        final Resources resources = Assets.createResources();
        final Assets assets = new Assets(resources, backend.getTextureStore());
        final Raster raster = Raster.create(resources, assets, backend.getTextureStore());
        final int palette = raster.getPalette().getHandle();
        assertSame(raster.getPalette(), assets.getMap().getLinePalette());
        assertSame(raster.getIndexMap(), assets.getMap().getIndexMap());

        raster.close();

        assertNull(assets.getMap().getLinePalette());
        assertNull(assets.getMap().getIndexMap());
        assertNull(backend.getLinePalette(palette));
        assertTrue(raster.getIndexMap().isReleased());
        assertTrue(raster.getFox().getPalette().isClosed());
        assertTrue(raster.getFox().getIndexMap().isReleased());
        assertTrue(raster.getMonsters().getPalette().isClosed());
        assertTrue(raster.getMonsters().getIndexMap().isReleased());
        assets.release();
    }

    /**
     * Closing the game takes the raster off the map and releases the line palette and the index map.
     */
    @Test
    void testClose()
    {
        final Raster raster = game.getRaster();
        final int palette = raster.getPalette().getHandle();
        final int map = raster.getIndexMap().getHandle();
        assertSame(raster.getPalette(), game.getAssets().getMap().getLinePalette());

        game.close();
        game = null;

        assertTrue(raster.getPalette().isClosed());
        assertTrue(raster.getIndexMap().isReleased());
        assertNull(renderer.getLinePalette(palette));
        assertNull(renderer.getIndexMap(map));
        assertTrue(raster.getFox().getPalette().isClosed());
        assertTrue(raster.getFox().getIndexMap().isReleased());
        assertTrue(raster.getMonsters().getPalette().isClosed());
        assertTrue(raster.getMonsters().getIndexMap().isReleased());
    }

    /**
     * Samples the camera of a scene at the end of its last step.
     *
     * @param scene The scene.
     * @return The view of the camera.
     */
    private static CameraView view(PlayScene scene)
    {
        final CameraView view = new CameraView();
        view.sample(scene.getCamera(), 1.0);
        return view;
    }
}
