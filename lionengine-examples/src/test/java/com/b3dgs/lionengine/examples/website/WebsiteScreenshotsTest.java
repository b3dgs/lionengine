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
package com.b3dgs.lionengine.examples.website;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.examples.graphics.AnimatedSpriteExample;
import com.b3dgs.lionengine.examples.graphics.ParticleExample;
import com.b3dgs.lionengine.examples.graphics.SpriteExample;
import com.b3dgs.lionengine.examples.tilemap.TileMapRenderExample;
import com.b3dgs.lionengine.examples.tutorial.platformer.Platformer;
import com.b3dgs.lionengine.examples.tutorial.tictactoe.BoardInput;
import com.b3dgs.lionengine.examples.tutorial.tictactoe.BoardView;
import com.b3dgs.lionengine.examples.tutorial.tictactoe.TicTacToeScene;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Makes the screenshots of the tutorial website (ADR-0350 decision 6, ADR-0199): runs chosen examples for a fixed
 * number of frames on the AWT renderer, captures the logical frame ({@link FrameSource#LOGICAL}), encodes it with
 * {@link PngEncoder} and writes {@code <name>.png} at the logical size into the folder given by the system property
 * {@value #FOLDER_PROPERTY}.
 *
 * <p>
 * Opt-in: the tag {@value #TAG} is left out of every build but the profile {@code website-screenshots}, which sets the
 * folder to {@code website/src/public/shots} ({@code xvfb-run -a mvn -B -pl lionengine-examples -am verify
 * -Pwebsite-screenshots}, {@code website/AGENTS.md}). Each example runs on its own simulated clock, a fixed number of
 * frames, so a screenshot is the same at each run. A later batch adds a line to {@link #SHOTS}. The test fails when
 * the folder is missing or an image cannot be written.
 * </p>
 */
@Tag(WebsiteScreenshotsTest.TAG)
final class WebsiteScreenshotsTest
{
    /** The tag of the class, run only by the profile {@code website-screenshots}. */
    static final String TAG = "website-screenshots";
    /** The system property holding the output folder. */
    static final String FOLDER_PROPERTY = "lionengine.website.shots";

    /** Frames of the sprite scene: four seconds at 60 Hz plus the first frame, the hero upright on the right. */
    private static final int SPRITE_FRAMES = 241;
    /** Width of the hero sheet in pixels: four frames of 16 pixels. */
    private static final int HERO_SHEET_WIDTH = 64;
    /** Height of the hero sheet in pixels: two rows of 16 pixels. */
    private static final int HERO_SHEET_HEIGHT = 32;
    /** Size of a hero frame in pixels. */
    private static final int HERO_CELL = 16;

    /** The hero of a frame, one character per pixel, from top to bottom. */
    private static final String[] HERO = {
        "......kkkk......",
        ".....khhhhk.....",
        "....khhhhhhk....",
        "....kssssssk....",
        "....kswsswsk....",
        "....kssssssk....",
        ".....kssssk.....",
        "....krrrrrrk....",
        "...krrrrrrrrk...",
        "...ksrrrrrrsk...",
        "...kskrrrrksk...",
        "....kbbbbbbk....",
        "....kbbkkbbk....",
        "....kbbkkbbk....",
        "....kkk..kkk....",
        "................"
    };
    /** The legs of the four frames of the walk, one block of rows per frame, drawn over the legs of {@link #HERO}. */
    private static final String[][] WALK_LEGS = {
        {
            "....kbbbbbbk....",
            "....kbbkkbbk....",
            "....kbbkkbbk....",
            "....kkk..kkk...."
        },
        {
            "....kbbbbbbk....",
            "....kbbkkbbk....",
            "...kbbk..kbbk...",
            "...kkk....kkk..."
        },
        {
            "....kbbbbbbk....",
            "....kbbkkbbk....",
            "....kbbkkbbk....",
            "....kkk..kkk...."
        },
        {
            "....kbbkkbbk....",
            "...kbbk..kbbk...",
            "..kbbk....kbbk..",
            "..kkk......kkk.."
        }
    };
    /** First row of the legs in {@link #HERO}. */
    private static final int LEGS_ROW = 11;
    /** Steps run by the particle scene: a quarter of a second, the sparks still bright and the smoke rising. */
    private static final int PARTICLE_STEPS = 15;
    /** Size of a tile of the tileset drawn for the tile map, in pixels. */
    private static final int TILE = 16;
    /** Rows of grass on top of the ground tile. */
    private static final int GRASS_ROWS = 4;
    /** Color of the grass. */
    private static final int GRASS = 0xFF4CA03C;
    /** Color of the earth. */
    private static final int EARTH = 0xFF8A5A2C;
    /** Color of the plank. */
    private static final int PLANK = 0xFFC89048;
    /** Color of the outline of a tile. */
    private static final int OUTLINE = 0xFF201810;
    /** The sign, one character per pixel, from top to bottom: a board with three lines of text. */
    private static final String[] SIGN = {
        "kkkkkkkkkkkkkkkk",
        "kyyyyyyyyyyyyyyk",
        "kyddyddddyddyyyk",
        "kyyyyyyyyyyyyyyk",
        "kyddddyddyddddyk",
        "kyyyyyyyyyyyyyyk",
        "kkkkkkkkkkkkkkkk",
        "......kk........"
    };
    /** Duration of a frame of the Tic Tac Toe game in nanoseconds: one step at 60 Hz. */
    private static final long TIC_TAC_TOE_FRAME_NANOS = 1_000_000_000L / 60L;
    /** Initial capacity of the command buffer of the Tic Tac Toe game. */
    private static final int TIC_TAC_TOE_COMMANDS = 64;
    /**
     * The keys of a round of Tic Tac Toe, one per frame: X takes the center, O the top left corner, X the top right
     * corner, O the bottom right corner, and X wins on the diagonal with the bottom left corner.
     */
    private static final int[] TIC_TAC_TOE_KEYS =
    {
        Key.ENTER, Key.UP, Key.LEFT, Key.ENTER, Key.RIGHT, Key.RIGHT, Key.ENTER, Key.DOWN, Key.DOWN, Key.ENTER,
        Key.LEFT, Key.LEFT, Key.ENTER
    };
    /** Frame of the platform game at which the run key is pressed: the fox is landing from its start. */
    private static final int PLATFORMER_RUN = 10;
    /** Frame of the platform game at which the jump key is pressed: the fox has taken the three first coins. */
    private static final int PLATFORMER_JUMP = 52;
    /** Frames of the platform game: the fox rising toward the plank and its coins, the coins seen from the front. */
    private static final int PLATFORMER_FRAMES = 65;
    /** The colors of the characters of {@link #HERO} and {@link #SIGN}; another character is transparent. */
    private static final Map<Character, Integer> COLORS = Map.of(Character.valueOf('k'),
                                                                 Integer.valueOf(0xFF201810),
                                                                 Character.valueOf('h'),
                                                                 Integer.valueOf(0xFF8A4A1C),
                                                                 Character.valueOf('s'),
                                                                 Integer.valueOf(0xFFF2C29A),
                                                                 Character.valueOf('w'),
                                                                 Integer.valueOf(0xFFFFFFFF),
                                                                 Character.valueOf('r'),
                                                                 Integer.valueOf(0xFFD8402C),
                                                                 Character.valueOf('b'),
                                                                 Integer.valueOf(0xFF2C5AD8),
                                                                 Character.valueOf('y'),
                                                                 Integer.valueOf(0xFFC89048),
                                                                 Character.valueOf('d'),
                                                                 Integer.valueOf(0xFF5A3418));

    /** The screenshots: one line per picture of the website. */
    private static final List<Shot> SHOTS = List.of(new Shot("sprite",
                                                             SpriteExample.WIDTH,
                                                             SpriteExample.HEIGHT,
                                                             SPRITE_FRAMES,
                                                             WebsiteScreenshotsTest::sprite),
                                                       new Shot("animation",
                                                                AnimatedSpriteExample.WIDTH,
                                                                AnimatedSpriteExample.HEIGHT,
                                                                1,
                                                                WebsiteScreenshotsTest::animation),
                                                       new Shot("tile-map",
                                                                TileMapRenderExample.VIEW_WIDTH,
                                                                TileMapRenderExample.VIEW_HEIGHT,
                                                                1,
                                                                WebsiteScreenshotsTest::tileMap),
                                                       new Shot("particles",
                                                                ParticleExample.WIDTH,
                                                                ParticleExample.HEIGHT,
                                                                1,
                                                                WebsiteScreenshotsTest::particles),
                                                       new Shot("tic-tac-toe",
                                                                BoardView.WIDTH,
                                                                BoardView.HEIGHT,
                                                                TIC_TAC_TOE_KEYS.length,
                                                                WebsiteScreenshotsTest::ticTacToe),
                                                       new Shot("platformer",
                                                                Platformer.WIDTH,
                                                                Platformer.HEIGHT,
                                                                PLATFORMER_FRAMES,
                                                                WebsiteScreenshotsTest::platformer));

    /**
     * Runs {@link SpriteExample} on a hero sheet and a sign drawn here: the example data holds no image of its own.
     *
     * @param backend The renderer.
     * @param frames The number of frames to run.
     * @throws IOException If an image cannot be written in memory.
     */
    private static void sprite(RenderBackend backend, int frames) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final PixelBuffer sheet = new PixelBuffer(HERO_SHEET_WIDTH, HERO_SHEET_HEIGHT);
        for (int y = 0; y < HERO_SHEET_HEIGHT; y += HERO_CELL)
        {
            for (int x = 0; x < HERO_SHEET_WIDTH; x += HERO_CELL)
            {
                draw(sheet, HERO, x, y);
            }
        }
        final PixelBuffer sign = new PixelBuffer(SIGN[0].length(), SIGN.length);
        draw(sign, SIGN, 0, 0);
        write(memory, SpriteExample.HERO_IMAGE, sheet);
        write(memory, SpriteExample.SIGN_IMAGE, sign);

        SpriteExample.run(new Resources(memory), backend, new Log(), frames);
    }

    /**
     * Runs {@link AnimatedSpriteExample} on a hero sheet drawn here, each frame of the walk with its own legs. The
     * example runs its own simulated second: the number of frames of the shot is not used.
     *
     * @param backend The renderer.
     * @param frames The number of frames, not used.
     * @throws IOException If an image cannot be written in memory.
     */
    private static void animation(RenderBackend backend, int frames) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final PixelBuffer sheet = new PixelBuffer(HERO_SHEET_WIDTH, HERO_CELL);
        for (int frame = 0; frame < WALK_LEGS.length; frame++)
        {
            final int left = frame * HERO_CELL;
            draw(sheet, HERO, left, 0);
            draw(sheet, WALK_LEGS[frame], left, LEGS_ROW);
        }
        write(memory, AnimatedSpriteExample.HERO, sheet);

        AnimatedSpriteExample.run(new Resources(memory), backend, new Log());
    }

    /**
     * Runs {@link TileMapRenderExample} on a tileset drawn here, a ground tile and a plank tile, and presents its
     * frame: the example data holds no image of its own.
     *
     * @param backend The renderer.
     * @param frames The number of frames, not used.
     * @throws IOException If an image cannot be written in memory.
     */
    private static void tileMap(RenderBackend backend, int frames) throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final PixelBuffer tiles = new PixelBuffer(2 * TILE, TILE);
        for (int y = 0; y < TILE; y++)
        {
            for (int x = 0; x < TILE; x++)
            {
                final boolean edge = x == 0 || y == 0 || x == TILE - 1 || y == TILE - 1;
                tiles.setPixel(x, y, edge ? OUTLINE : y < GRASS_ROWS ? GRASS : EARTH);
                tiles.setPixel(TILE + x, y, edge || y == TILE / 2 ? OUTLINE : PLANK);
            }
        }
        write(memory, TileMapRenderExample.TILES_IMAGE, tiles);

        TileMapRenderExample.run(new Resources(memory), backend.getTextureStore(), backend::present);
    }

    /**
     * Runs {@link ParticleExample} and presents its frame: the smoke of a fire and the sparks of a hit.
     *
     * @param backend The renderer.
     * @param frames The number of frames, not used.
     */
    private static void particles(RenderBackend backend, int frames)
    {
        ParticleExample.run(backend.getTextureStore(), PARTICLE_STEPS, backend::present);
    }

    /**
     * Runs the Tic Tac Toe scene of the tutorial and plays a round with the keys, one key per frame, until X wins: the
     * last frame shows the board, the winning line and the message of the end.
     *
     * @param backend The renderer.
     * @param frames The number of frames: one per key of {@link #TIC_TAC_TOE_KEYS}.
     */
    private static void ticTacToe(RenderBackend backend, int frames)
    {
        final long[] now = new long[1];
        final CommandBuffer commands = new CommandBuffer(BoardView.WIDTH, BoardView.HEIGHT, TIC_TAC_TOE_COMMANDS);
        final SceneManager scenes = new SceneManager();
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, () -> now[0], new Log(), scenes, (alpha, delta) ->
        {
            commands.clear();
            scenes.render(alpha, delta);
            backend.present(commands);
        });
        final InputState input = new InputState(BoardInput.bindings());
        final FakeAudioBackend audio = new FakeAudioBackend(loop.getInbox());
        scenes.switchTo(new TicTacToeScene(TicTacToeScene.createResources(),
                                           backend.getTextureStore(),
                                           commands,
                                           new Audio(audio),
                                           input));
        loop.iterate();
        for (int frame = 0; frame < frames; frame++)
        {
            // What the delivery of the input adapter's inbox events does before the steps of an iteration.
            input.press(TIC_TAC_TOE_KEYS[frame]);
            input.release(TIC_TAC_TOE_KEYS[frame]);
            now[0] += TIC_TAC_TOE_FRAME_NANOS;
            loop.iterate();
        }
        scenes.clear();
        audio.close();
    }

    /**
     * Runs the platform game of the tutorial on its own headless platform and the renderer of the shot: the fox lands
     * from its start, runs right through the three first coins and jumps toward the plank; the last frame shows it in
     * the air with the counter, the coins, the plank, the tiles and the two background layers.
     *
     * @param backend The renderer.
     * @param frames The number of frames: {@link #PLATFORMER_FRAMES}.
     */
    private static void platformer(RenderBackend backend, int frames)
    {
        final long[] now = new long[1];
        final HeadlessPlatform platform = new HeadlessPlatform(Platformer.WIDTH,
                                                               Platformer.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final Platformer game = Platformer.create(platform,
                                                  backend,
                                                  Platformer.createResources(),
                                                  LoopConfig.DEFAULT,
                                                  () -> now[0],
                                                  new Log());
        game.start();
        platform.iterate();
        for (int frame = 1; frame < frames; frame++)
        {
            // What the delivery of the input adapter's inbox events does before the steps of an iteration.
            if (frame == PLATFORMER_RUN)
            {
                game.getInput().press(Key.RIGHT);
            }
            else if (frame == PLATFORMER_JUMP)
            {
                game.getInput().press(Key.SPACE);
            }
            now[0] += LoopConfig.DEFAULT.stepNanos();
            platform.iterate();
        }
        game.stop();
        game.close();
    }

    /**
     * Draws a picture of characters into an image.
     *
     * @param image The image.
     * @param picture The picture, one character per pixel.
     * @param left The column of its left edge.
     * @param top The row of its top edge.
     */
    private static void draw(PixelBuffer image, String[] picture, int left, int top)
    {
        for (int y = 0; y < picture.length; y++)
        {
            for (int x = 0; x < picture[y].length(); x++)
            {
                final Integer color = COLORS.get(Character.valueOf(picture[y].charAt(x)));
                image.setPixel(left + x, top + y, color == null ? 0 : color.intValue());
            }
        }
    }

    /**
     * Writes an image as a PNG file in memory.
     *
     * @param memory The memory provider.
     * @param key The key of the image.
     * @param image The image.
     * @throws IOException If the image cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, PixelBuffer image) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            new PngEncoder().encode(image, output);
        }
    }

    /**
     * Runs the example of a screenshot on the AWT renderer, captures its logical frame and writes it.
     *
     * @param shot The screenshot.
     * @param folder The output folder.
     * @throws IOException If the image cannot be written or read back.
     */
    private static void shoot(Shot shot, Path folder) throws IOException
    {
        final HeadlessPlatform platform = new HeadlessPlatform(shot.width(),
                                                               shot.height(),
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.FIT,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);

        shot.runner().run(backend, shot.frames());

        final int[] pixels = new int[shot.width() * shot.height()];
        backend.capture(FrameSource.LOGICAL, pixels);
        final PixelBuffer image = new PixelBuffer(shot.width(), shot.height());
        image.setPixels(pixels);
        final Path file = folder.resolve(shot.name() + ".png");
        try (OutputStream output = Files.newOutputStream(file))
        {
            new PngEncoder().encode(image, output);
        }
        try (InputStream input = Files.newInputStream(file))
        {
            final PixelBuffer written = new PngDecoder().decode(input);
            assertEquals(shot.width(), written.getWidth(), file::toString);
            assertEquals(shot.height(), written.getHeight(), file::toString);
        }
    }

    /**
     * Creates the harness.
     */
    WebsiteScreenshotsTest()
    {
        // Created by JUnit.
    }

    /**
     * Writes each screenshot of {@link #SHOTS} into the folder of {@value #FOLDER_PROPERTY}.
     *
     * @return One test per screenshot.
     */
    @TestFactory
    Stream<DynamicTest> testScreenshots()
    {
        final String property = System.getProperty(FOLDER_PROPERTY);
        assertNotNull(property, () -> "Missing system property " + FOLDER_PROPERTY + ": run -Pwebsite-screenshots");
        final Path folder = Path.of(property);
        assertTrue(Files.isDirectory(folder), () -> "Missing folder " + folder);
        return SHOTS.stream().map(shot -> DynamicTest.dynamicTest(shot.name(), () -> shoot(shot, folder)));
    }

    /**
     * Runs an example on a renderer.
     */
    @FunctionalInterface
    private interface ShotRunner
    {
        /**
         * Runs the example during a number of frames, each presented on the renderer.
         *
         * @param backend The renderer.
         * @param frames The number of frames.
         * @throws IOException If the data of the example cannot be prepared.
         */
        void run(RenderBackend backend, int frames) throws IOException;
    }

    /**
     * A screenshot of the website.
     *
     * @param name The name of the file, without {@code .png}.
     * @param width The logical width of the example.
     * @param height The logical height of the example.
     * @param frames The number of frames run before the capture.
     * @param runner The example runner.
     */
    private record Shot(String name, int width, int height, int frames, ShotRunner runner)
    {
        // Line of the table.
    }
}
