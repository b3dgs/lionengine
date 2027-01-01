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
package com.b3dgs.lionengine.showcase.launcher.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs the launcher on the headless platform: the keys, the pointer and a gamepad choose a game, and the loop ends with
 * it (REQ-DOC-001).
 */
final class GameTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Frames for the strip and the pictures to stand still. */
    private static final int STILL = 60;
    /** The games. */
    private static final List<CatalogGame> GAMES = List.of(CatalogGame.values());
    /** Middle of the strip, in pixels. */
    private static final double STRIP = ShelfScene.STRIP_Y + Assets.THUMB_HEIGHT / 2.0;
    /** Distance between two thumbnails, in pixels. */
    private static final int PITCH = Assets.THUMB_WIDTH + ShelfScene.GAP;
    /** Middle of the last line, in pixels. */
    private static final double FOOTER = 340.0;

    /** The saves, which stay between the starts of a test. */
    private final SettingsFixture saves = new SettingsFixture();
    /** Time of the clock of the loop. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The launcher. */
    private Game game;

    /**
     * Creates the test.
     */
    GameTest()
    {
        super();
    }

    /**
     * Starts the launcher in English.
     */
    @BeforeEach
    void start()
    {
        open();
        game.getStrings().setLanguage(Language.ENGLISH);
    }

    /**
     * Opens the launcher over the saves.
     */
    private void open()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        renderer = new RecordingBackend();
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()), GAMES);
        game.keepSettings(saves.getStore());
        game.attach(new SilentAudioBackend());
        game.start();
        frames(2);
    }

    /**
     * Releases the launcher.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Runs frames, one update step each.
     *
     * @param count The number of frames.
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
     * Presses and releases a key or a button within one step, as a quick finger does.
     *
     * @param code The input code.
     */
    private void tap(int code)
    {
        game.getInput().press(code);
        game.getInput().release(code);
        frames(1);
    }

    /**
     * Clicks a point.
     *
     * @param x The horizontal position in the layout, in pixels.
     * @param y The vertical position in the layout, in pixels.
     */
    private void click(double x, double y)
    {
        final int scale = game.getScale().get();
        game.getInput().setPointer(0, x * scale, y * scale, true);
        tap(PointerButton.LEFT);
    }

    /**
     * Tells whether the loop still runs, by running one more frame: a loop that ended refuses it.
     *
     * @return {@code true} if it runs.
     */
    private boolean isRunning()
    {
        boolean running = true;
        try
        {
            frames(1);
        }
        catch (final IllegalStateException exception)
        {
            running = false;
        }
        return running;
    }

    /**
     * Returns the place of the chosen game.
     *
     * @return The place.
     */
    private int getPlace()
    {
        return game.getShelf().getIndex();
    }

    /**
     * The arrows choose, {@code ENTER} ends the launcher with the game.
     */
    @Test
    void testKeys()
    {
        tap(Key.RIGHT);
        tap(Key.RIGHT);
        tap(Key.LEFT);
        assertEquals(1, getPlace());
        assertNull(game.getChosen());
        tap(Key.ENTER);
        assertEquals(GAMES.get(1), game.getChosen());
        assertFalse(isRunning());
    }

    /**
     * An arrow held goes on from game to game after a moment.
     */
    @Test
    void testHeld()
    {
        game.getInput().press(Key.RIGHT);
        frames(20);
        assertEquals(1, getPlace());
        frames(25);
        assertTrue(getPlace() >= 3, () -> "Place " + getPlace());
        game.getInput().release(Key.RIGHT);
        frames(1);
        final int place = getPlace();
        frames(STILL);
        assertEquals(place, getPlace());
    }

    /**
     * A notch of the wheel toward the player chooses the next game, the other way the previous one.
     */
    @Test
    void testWheel()
    {
        tap(PointerButton.WHEEL_DOWN);
        tap(PointerButton.WHEEL_DOWN);
        assertEquals(2, getPlace());
        tap(PointerButton.WHEEL_UP);
        assertEquals(1, getPlace());
        assertNull(game.getChosen());
    }

    /**
     * The frame has as many pixels as the surface holds whole times, and the thumbnails are made for them.
     */
    @Test
    void testScale()
    {
        assertEquals(2, game.getScale().get());
        assertEquals(2 * Assets.THUMB_WIDTH, game.getAssets().getThumb(0).getWidth());
        platform.resize(2_000, 1_200);
        frames(2);
        assertEquals(3, game.getScale().get());
        assertEquals(3 * Game.WIDTH, platform.getLogicalWidth());
        assertEquals(3 * Assets.THUMB_WIDTH, game.getAssets().getThumb(0).getWidth());
        platform.resize(500, 300);
        frames(2);
        assertEquals(1, game.getScale().get());
        assertEquals(Assets.MARK_SIZE, game.getAssets().getMark().getWidth());
    }

    /**
     * {@code ESCAPE} ends the launcher without a game.
     */
    @Test
    void testQuit()
    {
        tap(Key.ESCAPE);
        assertNull(game.getChosen());
        assertFalse(isRunning());
    }

    /**
     * A click on a thumbnail chooses its game, a second one plays it.
     */
    @Test
    void testClickThumb()
    {
        final double x = ShelfScene.MARGIN + 2.0 * PITCH + 10.0;
        click(x, STRIP);
        assertEquals(2, getPlace());
        assertNull(game.getChosen());
        frames(STILL);
        click(x, STRIP);
        assertEquals(GAMES.get(2), game.getChosen());
    }

    /**
     * Moves the pointer held down, one step after the other.
     *
     * @param from The horizontal position of the start in the layout, in pixels.
     * @param to The horizontal position of the end in the layout, in pixels.
     * @param y The vertical position in the layout, in pixels.
     */
    private void drag(double from, double to, double y)
    {
        final int scale = game.getScale().get();
        final int steps = 10;
        for (int step = 0; step <= steps; step++)
        {
            game.getInput().setPointer(0, (from + (to - from) * step / steps) * scale, y * scale, true);
            if (step == 0)
            {
                game.getInput().press(PointerButton.LEFT);
            }
            frames(1);
        }
        game.getInput().release(PointerButton.LEFT);
        frames(1);
    }

    /**
     * The strip dragged to the left shows the last games, without choosing or playing one; the game under the pointer
     * is then chosen by a click. A drag that starts elsewhere moves nothing.
     */
    @Test
    void testDrag()
    {
        drag(500.0, 100.0, 150.0);
        frames(STILL);
        assertEquals(0.0, game.getShelf().getLeft(0));

        drag(ShelfScene.MARGIN + 600.0, ShelfScene.MARGIN + 10.0, STRIP);
        assertTrue(game.getShelf().getLeft(0) <= -400.0, () -> "Left " + game.getShelf().getLeft(0));
        frames(STILL);
        final int last = GAMES.size() - 1;
        assertEquals((double) Game.WIDTH - 2 * ShelfScene.MARGIN - Assets.THUMB_WIDTH, game.getShelf().getLeft(last));
        assertEquals(0, getPlace());
        assertNull(game.getChosen());

        click(Game.WIDTH - ShelfScene.MARGIN - 10.0, STRIP);
        assertEquals(last, getPlace());
    }

    /**
     * A click on the mark of the header opens the page of the project, and the launcher goes on.
     */
    @Test
    void testPage()
    {
        final List<String> pages = new ArrayList<>();
        click(ShelfScene.MARGIN + 10.0, 30.0);
        game.setBrowser(pages::add);
        click(ShelfScene.MARGIN + 10.0, 30.0);
        assertEquals(List.of("https://github.com/b3dgs/lionengine"), pages);
        assertTrue(isRunning());
    }

    /**
     * A click between two thumbnails or on the picture does nothing, one on the play button plays.
     */
    @Test
    void testClickPlay()
    {
        click(ShelfScene.MARGIN + PITCH - 5.0, STRIP);
        click(500.0, 100.0);
        assertEquals(0, getPlace());
        assertTrue(isRunning());
        click(ShelfScene.MARGIN + 10.0, 226.0);
        assertEquals(GAMES.get(0), game.getChosen());
    }

    /**
     * The last line changes the language and the screen mode, and leaves.
     */
    @Test
    void testFooter()
    {
        tap(Key.L);
        assertEquals(Language.FRENCH, game.getStrings().getLanguage());
        final ScreenMode mode = platform.getDisplayRequest().screenMode();
        tap(Key.F);
        assertNotEquals(mode, platform.getDisplayRequest().screenMode());
        click(Game.WIDTH - ShelfScene.MARGIN - 10.0, FOOTER);
        assertFalse(isRunning());
        assertNull(game.getChosen());
    }

    /**
     * A gamepad chooses with its stick and its directional pad, and plays with {@code A}.
     */
    @Test
    void testGamepad()
    {
        game.getInput().setAxis(GamepadAxis.LEFT_X, 1.0);
        frames(2);
        game.getInput().setAxis(GamepadAxis.LEFT_X, 0.0);
        frames(1);
        assertEquals(1, getPlace());
        tap(GamepadButton.DPAD_RIGHT);
        assertEquals(2, getPlace());
        tap(GamepadButton.A);
        assertEquals(GAMES.get(2), game.getChosen());
    }

    /**
     * The launcher opens on the game last played, in the language last chosen.
     */
    @Test
    void testSettings()
    {
        game.getShelf().choose(GAMES.size() - 1);
        game.getStrings().setLanguage(Language.ITALIAN);
        tap(Key.ENTER);
        game.close();

        open();
        assertEquals(GAMES.get(GAMES.size() - 1), game.getShelf().getGame());
        assertEquals(Language.ITALIAN, game.getStrings().getLanguage());
    }

    /**
     * The picture of the chosen game replaces the one before little by little, then is the only one drawn.
     */
    @Test
    void testFade()
    {
        final long drawn = countCovers();
        tap(Key.RIGHT);
        assertEquals(drawn + 1, countCovers());
        frames(STILL);
        assertEquals(drawn, countCovers());
    }

    /**
     * Counts the pictures of the last frame, the size of the frame, the veil among them.
     *
     * @return The number of pictures.
     */
    private long countCovers()
    {
        return renderer.getLastFrame().stream().filter(command -> command.getSourceWidth() == Game.WIDTH).count();
    }

    /**
     * Returns the width of the line of help.
     *
     * @return The width, in pixels.
     */
    private int measureHelp()
    {
        return game.getText().width(game.getStrings().get(game.getHelpKey()), 1);
    }

    /**
     * A touch screen gets a line of help without the keys.
     */
    @Test
    void testTouch()
    {
        final String keys = game.getHelpKey();
        game.enableTouch();
        assertNotEquals(keys, game.getHelpKey());
    }

    /**
     * Every description fits its place above the play button, and the texts of the last line stay apart.
     *
     * @param language The language.
     */
    @ParameterizedTest
    @EnumSource(names =
    {
        "ENGLISH", "FRENCH", "SPANISH", "GERMAN", "PORTUGUESE", "ITALIAN"
    })
    void testTextsFit(Language language)
    {
        game.getStrings().setLanguage(language);
        final TextBox box = new TextBox(game.getAssets().getFont(),
                                        ShelfScene.DESCRIPTION_WIDTH,
                                        Game.HEIGHT,
                                        ShelfScene.DESCRIPTION_LINES + 1);
        for (final CatalogGame entry : GAMES)
        {
            box.measure(game.getStrings().get(entry.getDescriptionKey()), 0);
            assertTrue(box.getLineCount() <= ShelfScene.DESCRIPTION_LINES, () -> language + " " + entry);
        }
        final int keys = measureHelp();
        game.enableTouch();
        final int help = Math.max(keys, measureHelp());
        for (int mode = 0; mode < ScreenMode.values().length; mode++)
        {
            tap(Key.F);
            final ShelfScene scene = (ShelfScene) game.getScenes().getActive();
            assertNotNull(scene);
            assertTrue(ShelfScene.MARGIN + help < scene.getFooterLeft(), () -> language + " " + scene.getFooterLeft());
        }
    }
}
