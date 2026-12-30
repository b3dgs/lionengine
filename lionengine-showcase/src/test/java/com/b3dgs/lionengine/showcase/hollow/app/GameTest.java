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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Battle;
import com.b3dgs.lionengine.showcase.hollow.Facing;
import com.b3dgs.lionengine.showcase.hollow.Field;
import com.b3dgs.lionengine.showcase.hollow.Fighter;
import com.b3dgs.lionengine.showcase.hollow.Fixtures;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Phase;
import com.b3dgs.lionengine.showcase.hollow.Pose;
import com.b3dgs.lionengine.showcase.hollow.PropKind;
import com.b3dgs.lionengine.showcase.hollow.Splashes;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tiles;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.showcase.hollow.Wilds;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.DrawnShaders;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Transformable;
import com.b3dgs.lionengine.Log;

/**
 * Headless tests of the whole game, through the platform, the loop, the scenes, the input state and the fake audio
 * backend: the menu and its options, the mouse, a hunt walked, run and swung with the keys and the pointer, the pause,
 * the backpack opened with the keys and the buttons, the items taken, put, worn, drunk and thrown, the belt keys, the
 * hunt won and lost, the display and the sounds (REQ-DOC-001, ADR-0183).
 */
final class GameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the hunts. */
    private static final long SEED = 4L;
    /** Height of the first row of the menu, in pixels. */
    private static final double FIRST_Y = 104.0;
    /** Height of a row of the menu, in pixels. */
    private static final double ROW = 19.0;
    /** A display mode of the monitor. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);
    /** Pixels of a meter. */
    private static final double SCALE = 32.0;
    /** Middle of the frame, horizontally, in pixels. */
    private static final double CENTER_X = Game.WIDTH / 2.0;
    /** Middle of the frame, vertically, in pixels. */
    private static final double CENTER_Y = Game.HEIGHT / 2.0;
    /** Position of the cell of the backpack at the left, in pixels. */
    private static final double CELL_X = 438.0;
    /** Position of the cell of the backpack at the top, in pixels. */
    private static final double CELL_Y = 176.0;
    /** Size of a cell, in pixels. */
    private static final double CELL = 24.0;
    /** Middle of the first cell of the belt, horizontally, in pixels. */
    private static final double BELT_X = 284.0;
    /** Middle of the cells of the belt, vertically, in pixels. */
    private static final double BELT_Y = 336.0;
    /** Middle of the button of the bag, in pixels. */
    private static final double[] BAG_BUTTON =
    {
        618.0, 340.0
    };
    /** Middle of the button that sorts the backpack, in pixels. */
    private static final double[] SORT_BUTTON =
    {
        456.0, 298.0
    };
    /** Middle of the button that closes the backpack, in pixels. */
    private static final double[] CLOSE_BUTTON =
    {
        588.0, 298.0
    };
    /** Middle of the slot of the weapon, in pixels. */
    private static final double[] WEAPON_SLOT =
    {
        454.0, 98.0
    };
    /** A place of the world, in pixels, outside the panels. */
    private static final double[] OUTSIDE =
    {
        200.0, 120.0
    };
    /** Id of the iron sword. */
    private static final String IRON_SWORD = "iron_sword";
    /** Label of the option that starts a hunt. */
    private static final String PLAY = "PLAY";
    /** Label of the option that opens the options. */
    private static final String OPTIONS = "OPTIONS";
    /** Label of the option that quits. */
    private static final String QUIT = "QUIT";
    /** Id of the old bone. */
    private static final String BONE = "bone";

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer, which implements the CRT and keeps the last frame only. */
    private RecordingBackend renderer;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    GameTest()
    {
        super();
    }

    /**
     * Creates a platform with its renderer attached.
     *
     * @param backend The renderer.
     * @return The platform.
     */
    private static HeadlessPlatform platform(RecordingBackend backend)
    {
        final HeadlessPlatform created = new HeadlessPlatform(Game.WIDTH,
                                                              Game.HEIGHT,
                                                              DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                              new Log().getSink());
        created.setDisplayModes(List.of(MODE));
        created.attach(backend);
        return created;
    }

    /**
     * Creates and starts the game on the headless platform, the menu shown, with the CRT offered.
     */
    @BeforeEach
    void start()
    {
        renderer = new RecordingBackend(OutputFilter.CRT);
        // A test plays up to twenty minutes of the game: every frame kept is over a gigabyte (ADR-0394, ADR-0396).
        renderer.keepLastFrames(1);
        platform = platform(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        game.enableCrt();
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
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
            audio.advance(FakeAudioBackend.PULL_FRAMES);
        }
    }

    /**
     * Presses and releases a key or a button.
     *
     * @param code The code.
     */
    private void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(1);
        input.release(code);
        frames(1);
    }

    /**
     * Presses and releases a key several times.
     *
     * @param code The code.
     * @param times The times.
     */
    private void tap(int code, int times)
    {
        for (int i = 0; i < times; i++)
        {
            tap(code);
        }
    }

    /**
     * Moves the pointer to a place of the frame.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void point(double x, double y)
    {
        game.getInput().setPointer(0, x, y, true);
        frames(1);
    }

    /**
     * Moves the pointer to a place and presses and releases a button there.
     *
     * @param button The button.
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void click(int button, double x, double y)
    {
        point(x, y);
        tap(button);
    }

    /**
     * Clicks the left button at a place.
     *
     * @param place The place, in pixels.
     */
    private void click(double[] place)
    {
        click(PointerButton.LEFT, place[0], place[1]);
    }

    /**
     * Returns the middle of a cell of the backpack.
     *
     * @param column The column.
     * @param row The row.
     * @return The place, in pixels.
     */
    private static double[] cell(int column, int row)
    {
        return new double[]
        {
            CELL_X + column * CELL, CELL_Y + row * CELL
        };
    }

    /**
     * Opens the options page from the main page of the menu.
     */
    private void openOptions()
    {
        tap(Key.DOWN);
        tap(Key.ENTER);
        assertEquals(MenuScene.OPTIONS, menu().getPage());
    }

    /**
     * Returns the menu shown.
     *
     * @return The menu.
     */
    private MenuScene menu()
    {
        return assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * Returns the hunt shown.
     *
     * @return The scene of the hunt.
     */
    private PlayScene scene()
    {
        return assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Returns the rules of the hunt shown.
     *
     * @return The stage.
     */
    private Stage stage()
    {
        return scene().getStage();
    }

    /**
     * Returns the position of the soldier.
     *
     * @return The position.
     */
    private Transformable soldier()
    {
        return stage().getRealm().getPosition(stage().getRealm().getSoldier());
    }

    /**
     * Returns the fighter of the soldier.
     *
     * @return The fighter.
     */
    private Fighter fighter()
    {
        return stage().getRealm().getFighter(stage().getRealm().getSoldier());
    }

    /**
     * Starts a hunt from the menu, waits for the end of the ready pause and removes the monsters of the level, so that
     * the soldier stands alone.
     *
     * @return The stage.
     */
    private Stage play()
    {
        tap(Key.ENTER);
        final Stage stage = stage();
        frames(1);
        final Query query = stage.getRealm().getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            stage.getRealm().remove(query.getId(i));
        }
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(Phase.HUNTING, stage.getPhase());
        assertEquals(0, query.getCount());
        return stage;
    }

    /**
     * Puts an item in the backpack of the hunt.
     *
     * @param id The id of the item.
     * @param count Its count.
     * @return The item.
     */
    private Item give(String id, int count)
    {
        final Item item = stage().getBag().create(id, count);
        assertEquals(0, stage().getBag().store(item));
        frames(1);
        return item;
    }

    /**
     * Counts the commands of the last frame on a layer.
     *
     * @param layer The layer.
     * @return The count.
     */
    private int drawn(int layer)
    {
        int count = 0;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            count += command.getLayer() == layer ? 1 : 0;
        }
        return count;
    }

    /**
     * Counts the commands of the last frame on the layers of the inventory screen.
     *
     * @return The count.
     */
    private int drawnByScreen()
    {
        int count = 0;
        for (int layer = BagScreen.LAYER; layer < BagScreen.LAYER + 4; layer++)
        {
            count += drawn(layer);
        }
        return count;
    }

    /**
     * Counts the sounds played.
     *
     * @return The count.
     */
    private int played()
    {
        return audio.getPlayed().size();
    }

    /**
     * The menu is shown at the start, in a window twice the frame, with the music streaming; a choice plays its sound
     * and the choice wraps around.
     */
    @Test
    void testMenu()
    {
        assertEquals(PLAY, menu().getChosen());
        assertEquals(MenuScene.MAIN, menu().getPage());
        assertEquals(5, menu().size());
        assertEquals(Game.WIDTH * 2, platform.getSurfaceWidth());
        assertFalse(renderer.getLastFrame().isEmpty());
        assertEquals(1, audio.getStreams().size());
        final int sounds = played();

        tap(Key.DOWN);

        assertEquals(OPTIONS, menu().getChosen());
        assertEquals(sounds + 1, played());

        tap(Key.DOWN);
        assertEquals(QUIT, menu().getChosen());
        tap(Key.DOWN);
        assertEquals("MONSTERS", menu().getChosen());
        tap(Key.UP);
        assertEquals(QUIT, menu().getChosen());
    }

    /**
     * A mouse left at the middle of the frame, where the pointer of a desktop rests, is over the hunt: Enter starts it.
     */
    @Test
    void testRestingPointer()
    {
        point(Game.WIDTH / 2.0, Game.HEIGHT / 2.0);

        assertEquals(PLAY, menu().getChosen());

        tap(Key.ENTER);

        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * The main page changes the monsters to slay and the hollow, the options page the share of the loot, each shown as
     * its value; play has no value to change, and Enter changes the value of an option.
     */
    @Test
    void testOptions()
    {
        final MenuScene menu = menu();
        final Settings settings = game.getSettings();
        tap(Key.RIGHT);
        assertEquals("", menu.getValue(2));
        assertEquals(PLAY, menu.getLabel(2));

        tap(Key.UP, 2);
        assertEquals("MONSTERS", menu.getChosen());
        assertEquals("30", menu.getValue(0));
        tap(Key.RIGHT);
        assertEquals(40, settings.getFoes());
        assertEquals("40", menu.getValue(0));
        tap(Key.ENTER);
        assertEquals(50, settings.getFoes());
        tap(Key.LEFT, 2);
        assertEquals(30, settings.getFoes());

        tap(Key.DOWN);
        assertEquals("MAP", menu.getChosen());
        assertEquals("HOLLOW", menu.getValue(1));
        tap(Key.RIGHT);
        assertTrue(settings.isRandom());
        assertEquals("RANDOM", menu.getValue(1));
        tap(Key.LEFT);
        assertFalse(settings.isRandom());

        tap(Key.DOWN);
        openOptions();
        assertEquals("LOOT", menu.getChosen());
        assertEquals("NORMAL", menu.getValue(0));
        tap(Key.RIGHT);
        assertEquals(150, settings.getLoot());
        assertEquals("HIGH", menu.getValue(0));
        tap(Key.RIGHT);
        assertEquals("PLENTY", menu.getValue(0));
        tap(Key.RIGHT);
        assertEquals(50, settings.getLoot());
        assertEquals("LOW", menu.getValue(0));
        tap(Key.LEFT);
        assertEquals(Tuning.MAX_LOOT, settings.getLoot());
    }

    /**
     * The options page turns the weather on and off and changes the volumes, each shown as its value.
     */
    @Test
    void testWeatherAndVolumes()
    {
        final MenuScene menu = menu();
        final Settings settings = game.getSettings();
        openOptions();

        tap(Key.DOWN);
        assertEquals("WEATHER", menu.getChosen());
        assertEquals("ON", menu.getValue(1));
        tap(Key.ENTER);
        assertFalse(settings.isWeather());
        assertEquals("OFF", menu.getValue(1));
        tap(Key.LEFT);
        assertTrue(settings.isWeather());

        tap(Key.DOWN);
        assertEquals("TIME OF DAY", menu.getChosen());
        assertEquals("NIGHT", menu.getValue(2));
        tap(Key.ENTER);
        assertFalse(settings.isNight());
        assertEquals("DAY", menu.getValue(2));
        tap(Key.LEFT);
        assertTrue(settings.isNight());

        tap(Key.DOWN, 3);
        assertEquals("MUSIC", menu.getChosen());
        tap(Key.LEFT);
        assertEquals(5, settings.getMusic());
        assertEquals("5", menu.getValue(5));
        tap(Key.DOWN);
        tap(Key.RIGHT, 3);
        assertEquals(0, settings.getEffects());
        assertEquals("0", menu.getValue(6));
    }

    /**
     * The CRT page turns the filter on and changes its parameters, which do not apply while it is off; Escape or
     * {@code BACK} leads back to the option the page was opened from.
     */
    @Test
    void testCrtPage()
    {
        final MenuScene menu = menu();
        openOptions();
        tap(Key.DOWN, 7);
        assertEquals("CRT", menu.getChosen());
        tap(Key.ENTER);
        assertEquals(MenuScene.CRT, menu.getPage());
        assertEquals("ENABLED", menu.getChosen());
        assertEquals("OFF", menu.getValue(0));
        assertFalse(menu.isActive(1));

        tap(Key.RIGHT);
        assertTrue(game.getDisplay().isCrtOn());
        assertEquals("ON", menu.getValue(0));
        assertTrue(menu.isActive(1));
        tap(Key.DOWN);
        final String before = menu.getValue(1);
        tap(Key.RIGHT);
        assertNotEquals(before, menu.getValue(1));
        tap(Key.UP);
        tap(Key.ENTER);
        assertFalse(game.getDisplay().isCrtOn());

        tap(Key.ESCAPE);
        assertEquals(MenuScene.OPTIONS, menu.getPage());
        assertEquals("CRT", menu.getChosen());
        tap(Key.DOWN, 3);
        assertEquals("BACK", menu.getChosen());
        tap(Key.ENTER);
        assertEquals(MenuScene.MAIN, menu.getPage());
        assertEquals(OPTIONS, menu.getChosen());
    }

    /**
     * The keys page binds the key pressed to the chosen action of the hunt: the soldier then walks with it, and no
     * longer with the key it replaces; Escape cancels a capture.
     */
    @Test
    void testKeysPage()
    {
        final MenuScene menu = menu();
        final MenuInput input = game.getControls().getInput();
        openOptions();
        tap(Key.DOWN, 9);
        assertEquals("KEYS", menu.getChosen());
        tap(Key.ENTER);
        assertEquals(MenuScene.KEYS, menu.getPage());
        assertEquals(Settings.KEY_COUNT + 1, menu.size());
        assertEquals("WALK UP", menu.getChosen());
        assertEquals("W", menu.getValue(Settings.UP));

        tap(Key.ENTER);
        assertTrue(input.isCapturing());
        assertEquals("...", menu.getValue(Settings.UP));
        tap(Key.ESCAPE);
        assertFalse(input.isCapturing());
        assertEquals(Key.W, game.getSettings().getKeys().get(Settings.UP));

        tap(Key.DOWN, 3);
        assertEquals("WALK RIGHT", menu.getChosen());
        tap(Key.ENTER);
        tap(Key.RIGHT);
        assertFalse(input.isCapturing());
        assertEquals(Key.RIGHT, game.getSettings().getKeys().get(Settings.RIGHT));
        assertEquals("RIGHT", menu.getValue(Settings.RIGHT));
        tap(Key.ENTER);
        tap(Key.L);
        assertEquals(Key.L, game.getSettings().getKeys().get(Settings.RIGHT));

        tap(Key.ESCAPE);
        assertEquals("KEYS", menu.getChosen());
        tap(Key.ESCAPE);
        assertEquals(MenuScene.MAIN, menu.getPage());
        tap(Key.UP);
        play();
        final double start = soldier().getX();
        game.getInput().press(Key.D);
        frames(20);
        game.getInput().release(Key.D);
        assertEquals(start, soldier().getX(), 1.0e-9);
        game.getInput().press(Key.L);
        frames(20);
        assertTrue(soldier().getX() > start + 0.5);
    }

    /**
     * The display option switches to full screen in the display mode of the monitor; in a full window the resolution
     * does not apply and is skipped.
     */
    @Test
    void testDisplay()
    {
        final MenuScene menu = menu();
        openOptions();
        tap(Key.DOWN, 3);
        assertEquals("DISPLAY", menu.getChosen());
        assertEquals(game.getDisplay().getScreenLabel(game.getStrings()), menu.getValue(3));
        assertEquals(game.getDisplay().getResolutionLabel(game.getStrings()), menu.getValue(4));

        tap(Key.RIGHT);
        assertFalse(menu.isActive(4));
        tap(Key.DOWN);
        assertEquals("MUSIC", menu.getChosen());

        tap(Key.UP);
        tap(Key.RIGHT);
        assertEquals(ScreenMode.FULL_SCREEN, platform.getEffectiveResult().effective().screenMode());
        tap(Key.DOWN);
        assertEquals("RESOLUTION", menu.getChosen());
        tap(Key.RIGHT);
        assertTrue(menu.isActive(4));
    }

    /**
     * The mouse chooses the option under the pointer, a click activates it, and a click on play starts the hunt.
     */
    @Test
    void testMouse()
    {
        point(CENTER_X, FIRST_Y + ROW / 2.0);
        assertEquals("MONSTERS", menu().getChosen());
        tap(PointerButton.LEFT);
        assertEquals(Tuning.DEFAULT_FOES + Tuning.FOES_STEP, game.getSettings().getFoes());

        point(CENTER_X, FIRST_Y + ROW * 4 + ROW / 2.0);
        assertEquals(OPTIONS, menu().getChosen());
        final int sounds = played();

        tap(PointerButton.LEFT);

        assertEquals(MenuScene.OPTIONS, menu().getPage());
        assertTrue(played() > sounds);
        point(CENTER_X, FIRST_Y + ROW / 2.0);
        assertEquals("LOOT", menu().getChosen());
        tap(PointerButton.LEFT);
        assertEquals(Tuning.DEFAULT_LOOT + Tuning.LOOT_STEP, game.getSettings().getLoot());

        point(CENTER_X, FIRST_Y + ROW * 11 + ROW / 2.0);
        assertEquals("BACK", menu().getChosen());
        tap(PointerButton.LEFT);
        assertEquals(MenuScene.MAIN, menu().getPage());
        point(CENTER_X, FIRST_Y + ROW * 5 + ROW / 2.0);
        assertEquals(QUIT, menu().getChosen());
        point(CENTER_X, FIRST_Y + ROW * 3 + ROW / 2.0);
        assertEquals(PLAY, menu().getChosen());
        tap(PointerButton.LEFT);
        frames(1);

        assertEquals(Tuning.DEFAULT_FOES + Tuning.FOES_STEP, stage().getTarget());
    }

    /**
     * Without CRT on the platform, the options list no CRT page.
     */
    @Test
    void testNoCrt()
    {
        final RecordingBackend backend = new RecordingBackend();
        final HeadlessPlatform other = platform(backend);
        final Game plain = Game.create(GameContexts.create(other, backend, () -> now[0], new Log()));
        plain.start();
        other.iterate();
        final MenuScene menu = assertInstanceOf(MenuScene.class, plain.getScenes().getActive());
        for (final int code : new int[]
        {
            Key.DOWN, Key.ENTER
        })
        {
            plain.getInput().press(code);
            now[0] += FRAME;
            other.iterate();
            plain.getInput().release(code);
            now[0] += FRAME;
            other.iterate();
        }

        assertEquals(MenuScene.OPTIONS, menu.getPage());
        assertEquals(10, menu.size());
        for (int i = 0; i < menu.size(); i++)
        {
            assertNotEquals("CRT", menu.getLabel(i));
        }
        plain.close();
    }

    /**
     * A hunt starts with the monsters of the settings, the soldier ready then hunting, and the arrows and the keys W,
     * A, S and D walk it; a hunt that starts again starts afresh.
     */
    @Test
    void testPlay()
    {
        game.getSettings().changeFoes(-1);
        final int sounds = played();
        tap(Key.ENTER);
        final Stage stage = stage();

        assertEquals(20, stage.getTarget());
        assertEquals(Phase.READY, stage.getPhase());
        assertTrue(played() > sounds);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(Phase.HUNTING, stage.getPhase());
        final double x = soldier().getX();
        final double y = soldier().getY();

        game.getInput().press(Key.D);
        frames(SECOND / 4);
        game.getInput().release(Key.D);
        assertTrue(soldier().getX() > x + 0.5);
        game.getInput().press(Key.W);
        frames(SECOND / 4);
        game.getInput().release(Key.W);
        assertTrue(soldier().getY() > y + 0.5);
        game.getInput().press(Key.LEFT);
        game.getInput().press(Key.DOWN);
        frames(SECOND / 2);
        game.getInput().release(Key.LEFT);
        game.getInput().release(Key.DOWN);

        assertTrue(soldier().getX() < x + 0.5);
        assertTrue(soldier().getY() < y + 0.5);
        assertEquals(Tuning.MAX_ENDURANCE, stage.getSoldier().getEndurance(), 1.0e-9);
        assertEquals(Tuning.MAX_HEALTH, fighter().getHealth());
    }

    /**
     * Shift runs: faster, spending endurance.
     */
    @Test
    void testRun()
    {
        play();
        final double x = soldier().getX();
        game.getInput().press(Key.LEFT);
        frames(SECOND / 2);
        final double walked = x - soldier().getX();
        game.getInput().press(Key.SHIFT_LEFT);
        final double from = soldier().getX();
        frames(SECOND / 2);

        assertTrue(stage().getSoldier().isRunning());
        assertTrue(stage().getSoldier().getEndurance() < Tuning.MAX_ENDURANCE - 5.0);
        assertTrue(from - soldier().getX() > walked * 1.5);
        game.getInput().release(Key.SHIFT_LEFT);
        frames(1);
        assertFalse(stage().getSoldier().isRunning());
    }

    /**
     * The left button swings the weapon toward the pointer, aimed from the chest of the soldier, and so does the space
     * bar, each with its sound.
     */
    @Test
    void testSwing()
    {
        play();
        final int sounds = played();
        final double chest = CENTER_Y - Battle.CHEST * SCALE;
        point(CENTER_X + 2.0 * SCALE, chest);
        game.getInput().press(PointerButton.LEFT);
        frames(2);

        assertTrue(stage().getSoldier().isSwinging());
        assertEquals(Facing.RIGHT, fighter().getFacing());
        assertEquals(Pose.ATTACK, fighter().getPose());
        assertEquals(Tuning.MAX_ENDURANCE - 10.0, stage().getSoldier().getEndurance(), 0.5);
        assertTrue(played() > sounds);
        assertTrue(stage().getSoldier().getAimX() > 0.99);

        game.getInput().release(PointerButton.LEFT);
        frames(SECOND);
        assertFalse(stage().getSoldier().isSwinging());
        point(CENTER_X - 2.0 * SCALE, chest);
        game.getInput().press(Key.SPACE);
        frames(2);

        assertTrue(stage().getSoldier().isSwinging());
        assertEquals(Facing.LEFT, fighter().getFacing());
        assertTrue(stage().getSoldier().getAimX() < -0.99);
        game.getInput().release(Key.SPACE);
    }

    /**
     * A blow that lands throws the blood of the wound as particles, drawn on the layer of the effects.
     */
    @Test
    void testBlood()
    {
        final Stage stage = play();
        final Particles particles = game.getParticles();
        assertEquals(0, particles.getCount(Splashes.BLOOD));
        final Transformable place = soldier();
        stage.getRealm().addMonster(Kind.GOBLIN, place.getX() + 1.0, place.getY(), 0.0);
        game.getInput().press(Key.SPACE);
        point(CENTER_X + 2.0 * SCALE, CENTER_Y - Battle.CHEST * SCALE);

        boolean shown = false;
        for (int i = 0; i < SECOND && !shown; i++)
        {
            frames(1);
            shown = particles.getCount(Splashes.BLOOD) > 0 && drawn(View.EFFECT_LAYER) > 0;
        }
        game.getInput().release(Key.SPACE);

        assertTrue(shown);
    }

    /**
     * {@code P} pauses and resumes: a paused hunt does not move, whatever the keys ask, and is drawn where it stopped.
     */
    @Test
    void testPause()
    {
        play();
        game.getInput().press(Key.RIGHT);
        frames(SECOND / 4);
        tap(Key.P);
        assertTrue(scene().isPaused());
        final double x = soldier().getX();
        final double time = stage().getTime();

        frames(SECOND);

        assertEquals(x, soldier().getX());
        assertEquals(time, stage().getTime());
        assertFalse(renderer.getLastFrame().isEmpty());
        now[0] += FRAME / 2;
        platform.iterate();
        assertEquals(x, soldier().getX());

        tap(Key.P);
        frames(SECOND / 4);
        assertFalse(scene().isPaused());
        assertTrue(soldier().getX() > x);
        game.getInput().release(Key.RIGHT);
    }

    /**
     * The water shimmers with the steps of the hunt (ADR-0268): a paused hunt keeps the frame of its water, which moves
     * on once the hunt resumes.
     */
    @Test
    void testShimmerPaused()
    {
        final TileMap things = play().getLevel().getThings();
        final int[] cell = Fixtures.find(things, Tiles.WATER);
        tap(Key.P);
        assertTrue(scene().isPaused());
        final int paused = Fixtures.drawn(things, cell[0], cell[1]);

        frames(SECOND);
        assertEquals(paused, Fixtures.drawn(things, cell[0], cell[1]));

        tap(Key.P);
        frames(SECOND / 2);
        assertFalse(scene().isPaused());
        assertNotEquals(paused, Fixtures.drawn(things, cell[0], cell[1]));
    }

    /**
     * Escape closes the backpack first, then leaves the hunt for the menu, which starts at play again.
     */
    @Test
    void testEscape()
    {
        play();
        tap(Key.I);
        assertTrue(scene().getScreen().isOpen());

        tap(Key.ESCAPE);
        assertFalse(scene().getScreen().isOpen());
        assertSame(scene(), game.getScenes().getActive());

        tap(Key.ESCAPE);
        assertEquals(PLAY, menu().getChosen());
        tap(Key.DOWN);
        tap(Key.ENTER);
        assertEquals(MenuScene.OPTIONS, menu().getPage());
        tap(Key.ESCAPE);
        assertEquals(OPTIONS, menu().getChosen());
        tap(Key.UP);
        tap(Key.ENTER);
        assertEquals(Phase.READY, stage().getPhase());
    }

    /**
     * Escape in the menu quits, {@code QUIT} too; the loop stops and the game is released.
     */
    @Test
    void testQuit()
    {
        final int texture = game.getAssets().getWhite().getTexture();
        tap(Key.DOWN, 2);
        assertEquals(QUIT, menu().getChosen());
        game.getInput().press(Key.ENTER);
        frames(1);
        assertThrows(IllegalStateException.class, platform::iterate);

        game.close();
        game = null;
        assertFalse(renderer.isAlive(texture));

        final RecordingBackend backend = new RecordingBackend();
        final HeadlessPlatform other = platform(backend);
        final Game second = Game.create(GameContexts.create(other, backend, () -> now[0], new Log()));
        second.start();
        other.iterate();
        second.getInput().press(Key.ESCAPE);
        now[0] += FRAME;
        other.iterate();
        assertThrows(IllegalStateException.class, other::iterate);
        second.close();
    }

    /**
     * Running a game on the headless platform starts it and releases it at once.
     */
    @Test
    void testRunGame()
    {
        final RecordingBackend backend = new RecordingBackend();
        final Game second = Game.create(GameContexts.create(platform(backend), backend, () -> now[0], new Log()));
        final int texture = second.getAssets().getWhite().getTexture();

        second.run();

        assertNull(second.getScenes().getActive());
        assertFalse(backend.isAlive(texture));
    }

    /**
     * The bag key, I or the tabulation, opens and closes the backpack, each with its sound; the belt and the button
     * of the bag stay shown, the backpack is drawn only when open.
     */
    @Test
    void testBagKeys()
    {
        play();
        final int closed = drawnByScreen();
        assertFalse(scene().getScreen().isOpen());
        final int sounds = played();

        tap(Key.I);

        assertTrue(scene().getScreen().isOpen());
        assertEquals(sounds + 1, played());
        assertTrue(drawnByScreen() > closed);

        tap(Key.TAB);
        assertFalse(scene().getScreen().isOpen());
        assertEquals(sounds + 2, played());
        assertEquals(closed, drawnByScreen());
        tap(Key.TAB);
        assertTrue(scene().getScreen().isOpen());
        tap(Key.I);
        assertFalse(scene().getScreen().isOpen());
    }

    /**
     * The button of the bag opens the backpack and its close button closes it, with the pointer; neither swings the
     * weapon.
     */
    @Test
    void testBagButtons()
    {
        play();

        click(BAG_BUTTON);
        assertTrue(scene().getScreen().isOpen());
        assertFalse(stage().getSoldier().isSwinging());

        click(CLOSE_BUTTON);
        assertFalse(scene().getScreen().isOpen());
        assertEquals(Tuning.MAX_ENDURANCE, stage().getSoldier().getEndurance(), 1.0e-9);

        click(BAG_BUTTON);
        click(BAG_BUTTON);
        assertFalse(scene().getScreen().isOpen());
        assertEquals(Tuning.MAX_ENDURANCE, stage().getSoldier().getEndurance(), 1.0e-9);
    }

    /**
     * A click takes an item of the backpack and another one puts it down, its middle at the pointer, in another cell; a
     * click on an empty cell does nothing; closing the backpack puts back what the pointer holds.
     */
    @Test
    void testMoveItem()
    {
        play();
        final Item sword = give(IRON_SWORD, 1);
        tap(Key.I);
        assertEquals(0, sword.getColumn());

        click(cell(5, 3));
        assertNull(scene().getScreen().getUi().getHeld());
        click(cell(0, 0));
        assertSame(sword, scene().getScreen().getUi().getHeld());

        click(PointerButton.LEFT, cell(4, 1)[0], cell(4, 1)[1]);

        assertNull(scene().getScreen().getUi().getHeld());
        assertSame(stage().getBag().getBackpack(), sword.getInventory());
        assertEquals(4, sword.getColumn());
        assertEquals(0, sword.getRow());
        assertFalse(stage().getSoldier().isSwinging());

        click(PointerButton.LEFT, cell(4, 1)[0], cell(4, 1)[1]);
        assertSame(sword, scene().getScreen().getUi().getHeld());
        tap(Key.I);
        assertNull(scene().getScreen().getUi().getHeld());
        assertSame(stage().getBag().getBackpack(), sword.getInventory());
        assertEquals(4, sword.getColumn());
    }

    /**
     * Holding control takes half of a stack.
     */
    @Test
    void testSplitStack()
    {
        play();
        final Item bones = give(BONE, 4);
        tap(Key.I);

        game.getInput().press(Key.CONTROL_LEFT);
        click(PointerButton.LEFT, cell(0, 0)[0], cell(0, 0)[1]);
        game.getInput().release(Key.CONTROL_LEFT);

        assertNotNull(scene().getScreen().getUi().getHeld());
        assertEquals(2, scene().getScreen().getUi().getHeld().getCount());
        assertEquals(2, bones.getCount());
    }

    /**
     * The right button wears a thing of the backpack, takes off a thing worn and drinks a flask of the belt, each with
     * the sound of what was done.
     */
    @Test
    void testUseItems()
    {
        play();
        final Item rusty = stage().getBag().getEquipment().getItem(Bag.WEAPON);
        final Item sword = give(IRON_SWORD, 1);
        tap(Key.I);
        final int sounds = played();

        click(PointerButton.RIGHT, cell(0, 0)[0], cell(0, 0)[1]);

        assertSame(sword, stage().getBag().getEquipment().getItem(Bag.WEAPON));
        assertSame(stage().getBag().getBackpack(), rusty.getInventory());
        assertEquals(sounds + 1, played());
        assertFalse(stage().getSoldier().isSwinging());

        click(PointerButton.RIGHT, WEAPON_SLOT[0], WEAPON_SLOT[1]);

        assertNull(stage().getBag().getEquipment().getItem(Bag.WEAPON));
        assertSame(stage().getBag().getBackpack(), sword.getInventory());
        assertEquals(sounds + 2, played());

        fighter().strike(50, 0.0, 0.0);
        frames(SECOND);
        final Item flasks = stage().getBag().getBeltItem(0);
        click(PointerButton.RIGHT, BELT_X, BELT_Y);

        assertEquals(1, flasks.getCount());
        assertEquals(Tuning.MAX_HEALTH - 50 + 40, fighter().getHealth());
        assertEquals(sounds + 3, played());
    }

    /**
     * An item put on a slot that accepts it is worn and the thing worn is held in its place, a slot refuses what it
     * does not accept.
     */
    @Test
    void testSlots()
    {
        play();
        final Item rusty = stage().getBag().getEquipment().getItem(Bag.WEAPON);
        final Item sword = give(IRON_SWORD, 1);
        tap(Key.I);

        click(cell(0, 0));
        click(WEAPON_SLOT);

        assertSame(sword, stage().getBag().getEquipment().getItem(Bag.WEAPON));
        assertEquals(18, stage().getBag().getDamage());
        assertSame(rusty, scene().getScreen().getUi().getHeld());

        click(cell(3, 1));

        assertNull(scene().getScreen().getUi().getHeld());
        assertSame(stage().getBag().getBackpack(), rusty.getInventory());
        assertEquals(3, rusty.getColumn());

        final Item bone = give(BONE, 1);
        click(cell(0, 0));
        assertSame(bone, scene().getScreen().getUi().getHeld());
        click(WEAPON_SLOT);

        assertSame(bone, scene().getScreen().getUi().getHeld());
        assertSame(sword, stage().getBag().getEquipment().getItem(Bag.WEAPON));
        assertFalse(stage().getSoldier().isSwinging());
    }

    /**
     * An item put down outside the panels is thrown on the ground toward the pointer, and the click is not a swing.
     */
    @Test
    void testThrow()
    {
        play();
        final Item sword = give(IRON_SWORD, 1);
        tap(Key.I);
        click(PointerButton.LEFT, cell(0, 0)[0], cell(0, 0)[1]);
        assertSame(sword, scene().getScreen().getUi().getHeld());
        final int sounds = played();
        final Query loot = stage().getRealm().getLootQuery();
        assertEquals(0, loot.getCount());
        point(CENTER_X - 3.0 * SCALE, CENTER_Y);

        game.getInput().press(PointerButton.LEFT);
        frames(2);

        assertEquals(1, loot.getCount());
        assertNull(scene().getScreen().getUi().getHeld());
        assertFalse(sword.hasInventory());
        assertSame(sword, stage().getRealm().getLoot(loot.getId(0)).getItem());
        assertTrue(stage().getRealm().getLoot(loot.getId(0)).isLeft());
        final Transformable place = stage().getRealm().getPosition(loot.getId(0));
        assertEquals(soldier().getX() - Tuning.TOSS, place.getX(), 0.05);
        assertEquals(soldier().getY(), place.getY(), 0.05);
        assertTrue(played() > sounds);
        assertFalse(stage().getSoldier().isSwinging());
        assertEquals(Tuning.MAX_ENDURANCE, stage().getSoldier().getEndurance(), 1.0e-9);
        game.getInput().release(PointerButton.LEFT);
    }

    /**
     * The button that threw an item, held afterwards, does not swing until it was released.
     */
    @Test
    void testThrowThenHold()
    {
        play();
        give(IRON_SWORD, 1);
        tap(Key.I);
        click(PointerButton.LEFT, cell(0, 0)[0], cell(0, 0)[1]);
        point(CENTER_X - 3.0 * SCALE, CENTER_Y);
        game.getInput().press(PointerButton.LEFT);
        frames(2);
        assertEquals(1, stage().getRealm().getLootQuery().getCount());

        point(OUTSIDE[0], OUTSIDE[1]);
        frames(SECOND / 2);
        assertFalse(stage().getSoldier().isSwinging());
        game.getInput().release(PointerButton.LEFT);
        frames(2);
        game.getInput().press(PointerButton.LEFT);
        frames(2);
        assertTrue(stage().getSoldier().isSwinging());
        game.getInput().release(PointerButton.LEFT);
    }

    /**
     * A click on a panel is not a swing, whether the backpack is open or not, and a click in the world swings.
     */
    @Test
    void testPanelClickDoesNotSwing()
    {
        play();
        tap(Key.I);

        click(cell(2, 2));
        assertFalse(stage().getSoldier().isSwinging());
        click(PointerButton.LEFT, BELT_X + 3.0 * CELL, BELT_Y);
        assertFalse(stage().getSoldier().isSwinging());
        assertEquals(Tuning.MAX_ENDURANCE, stage().getSoldier().getEndurance(), 1.0e-9);

        tap(Key.I);
        click(PointerButton.LEFT, BELT_X + 3.0 * CELL, BELT_Y);
        assertFalse(stage().getSoldier().isSwinging());
        assertEquals(Tuning.MAX_ENDURANCE, stage().getSoldier().getEndurance(), 1.0e-9);

        point(OUTSIDE[0], OUTSIDE[1]);
        game.getInput().press(PointerButton.LEFT);
        frames(2);

        assertTrue(stage().getSoldier().isSwinging());
        game.getInput().release(PointerButton.LEFT);
        game.getInput().setPointer(0, CENTER_X, CENTER_Y, false);
        frames(1);
    }

    /**
     * The sort button puts the items of the backpack in order from its corner.
     */
    @Test
    void testSort()
    {
        play();
        final Item bone = stage().getBag().create(BONE, 1);
        assertTrue(stage().getBag().getBackpack().place(bone, Tuning.BACKPACK_COLUMNS - 1, Tuning.BACKPACK_ROWS - 1));
        tap(Key.I);

        click(SORT_BUTTON);

        assertEquals(0, bone.getColumn());
        assertEquals(0, bone.getRow());
        assertTrue(scene().getScreen().isOpen());
    }

    /**
     * The keys 1 to 4 drink the flask of their cell: a flask heals, one at full health is refused, an empty cell does
     * nothing.
     */
    @Test
    void testBeltKeys()
    {
        play();
        final Item flasks = stage().getBag().getBeltItem(0);
        final int sounds = played();

        tap(Key.DIGIT_1);
        assertEquals(2, flasks.getCount());
        assertEquals(sounds + 1, played());
        assertSame(flasks, stage().getBag().getBeltItem(0));

        fighter().strike(70, 0.0, 0.0);
        frames(SECOND);
        tap(Key.DIGIT_1);
        assertEquals(1, flasks.getCount());
        assertEquals(Tuning.MAX_HEALTH - 70 + 40, fighter().getHealth());
        assertEquals(sounds + 2, played());

        tap(Key.DIGIT_2);
        tap(Key.DIGIT_4);
        assertEquals(sounds + 2, played());
        tap(Key.DIGIT_1);
        assertNull(stage().getBag().getBeltItem(0));
        assertEquals(sounds + 3, played());
        assertEquals(Tuning.MAX_HEALTH, fighter().getHealth());
    }

    /**
     * Walking on an item picks it up with the sound of the pickup, of the gold or of the refusal.
     */
    @Test
    void testPickupSounds()
    {
        play();
        final int sounds = played();
        final double x = soldier().getX();
        final double y = soldier().getY();

        stage().getRealm().addLoot(stage().getBag().create(BONE, 1), x, y, false);
        frames(3);
        assertEquals(sounds + 1, played());
        stage().getRealm().addLoot(stage().getBag().create("gold", 5), x, y, false);
        frames(3);
        assertEquals(sounds + 2, played());
        assertEquals(5, stage().getBag().getGold());
        final Hud hud = new Hud(game);
        assertEquals("+ GOLD", hud.getNotice(stage()).toString());
        assertNotEquals(0, drawn(Assets.TEXT_LAYER));

        while (stage().getBag().store(stage().getBag().create(BONE, 1)) == 0)
        {
            assertTrue(stage().getBag().getBackpack().getItems().size() <= Tuning.BACKPACK_COLUMNS * Tuning.BACKPACK_ROWS);
        }
        stage().getRealm().addLoot(stage().getBag().create(BONE, 1), x, y, false);
        frames(3);
        assertEquals("NO ROOM", hud.getNotice(stage()).toString());
    }

    /**
     * A monster that wounds the soldier shakes the camera, flashes the screen and lights the soldier; one slain by the
     * soldier plays its sound, and its corpse is eaten grain by grain at the end of its time.
     */
    @Test
    void testHurtAndSlain()
    {
        final Stage stage = play();
        stage.getRealm().addMonster(Kind.GOBLIN, soldier().getX() - 0.8, soldier().getY(), 1.0);
        boolean lit = false;
        for (int i = 0; i < SECOND / 2; i++)
        {
            frames(1);
            lit |= !DrawnShaders.of(renderer.getLastFrame(), GameShader.FLASH).isEmpty();
        }

        assertTrue(lit);
        assertTrue(fighter().getHealth() < Tuning.MAX_HEALTH);
        assertTrue(scene().getCamera().getShake().isRunning());
        assertTrue(game.getAssets().getFlash().isActive());

        point(CENTER_X - SCALE, CENTER_Y);
        game.getInput().press(Key.SPACE);
        final int sounds = played();
        frames(SECOND);
        game.getInput().release(Key.SPACE);

        assertTrue(played() > sounds);
        assertEquals(1, stage.getKills());
        assertTrue(DrawnShaders.of(renderer.getLastFrame(), GameShader.DISSOLVE).isEmpty());

        float eaten = 0.0F;
        for (int i = 0; i < Tuning.CORPSE_TIME * SECOND; i++)
        {
            frames(1);
            for (final RecordedCommand corpse : DrawnShaders.of(renderer.getLastFrame(), GameShader.DISSOLVE))
            {
                assertTrue(DrawnShaders.amount(corpse) > eaten);
                eaten = DrawnShaders.amount(corpse);
            }
        }
        assertTrue(eaten > 0.9F, "Eaten " + eaten);
    }

    /**
     * The soldier that dies ends the hunt as fallen: the backpack closes, the press that confirms leaves it only once
     * the pause is over, and the menu shows again.
     */
    @Test
    void testLost()
    {
        final Stage stage = play();
        tap(Key.I);
        assertTrue(scene().getScreen().isOpen());
        fighter().strike(Tuning.MAX_HEALTH - 1, 0.0, 0.0);
        stage.getRealm().addMonster(Kind.BRUTE, soldier().getX() + 0.6, soldier().getY(), 1.0);
        frames(SECOND);

        assertEquals(Phase.FALLEN, stage.getPhase());
        assertTrue(stage.isOver());
        assertFalse(scene().getScreen().isOpen());
        assertFalse(renderer.getLastFrame().isEmpty());
        tap(Key.ENTER);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        tap(Key.P);
        assertFalse(scene().isPaused());

        frames((int) (Tuning.OVER_TIME * SECOND));
        tap(Key.ENTER);

        menu();
    }

    /**
     * The hunt won once the monsters asked for are slain: the others crumble, and a click leaves the hunt once the
     * pause is over.
     */
    @Test
    void testWon()
    {
        game.getSettings().changeFoes(-2);
        final Stage stage = play();
        final Item axe = give("battle_axe", 1);
        stage.use(axe);
        point(CENTER_X + SCALE, CENTER_Y);
        game.getInput().press(Key.SPACE);
        for (int i = 0; i < SECOND && !stage.isOver(); i++)
        {
            stage.getSoldier().refresh(Tuning.MAX_ENDURANCE);
            fighter().heal(Tuning.MAX_HEALTH);
            stage.getRealm().addMonster(Kind.SKELETON, soldier().getX() + 1.0, soldier().getY(), 1.0);
            frames(SECOND / 2);
        }
        game.getInput().release(Key.SPACE);
        frames(2);

        assertEquals(Phase.CLEANSED, stage.getPhase());
        assertEquals(10, stage.getKills());
        assertFalse(renderer.getLastFrame().isEmpty());
        tap(PointerButton.LEFT);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());

        frames((int) (Tuning.OVER_TIME * SECOND));
        click(OUTSIDE);

        menu();
    }

    /**
     * Every phase of the hunt is drawn: the loot, the effects, the notices and the messages, the bag and the tooltip.
     */
    @Test
    void testRender()
    {
        tap(Key.ENTER);
        final Stage stage = stage();
        frames(2);
        assertTrue(renderer.getLastFrame().size() > Tuning.VIEW_WIDTH);
        final int ready = renderer.getLastFrame().size();
        frames((int) (Tuning.READY_TIME * SECOND));
        stage.getRealm().addLoot(stage.getBag().create(BONE, 1), soldier().getX() + 2.0, soldier().getY(), false);
        stage.getRealm().addLoot(stage.getBag().create("gold", 1), soldier().getX() - 2.0, soldier().getY(), false);
        frames(SECOND / 2);
        assertTrue(renderer.getLastFrame().size() > 0);
        assertTrue(drawn(View.ACTOR_LAYER) >= 3);
        assertTrue(drawn(View.GROUND_LAYER) > 0);
        assertTrue(drawn(View.THING_LAYER) > 0);
        assertTrue(ready > 0);

        point(CENTER_X + SCALE, CENTER_Y);
        game.getInput().press(Key.SPACE);
        frames(SECOND / 6);
        assertTrue(drawn(View.EFFECT_LAYER) > 0);
        game.getInput().release(Key.SPACE);
        tap(Key.I);
        point(cell(0, 0)[0], cell(0, 0)[1]);
        frames(SECOND);
        assertTrue(drawnByScreen() > 0);

        tap(Key.I);
        tap(Key.P);
        assertTrue(scene().isPaused());
        assertTrue(drawn(Assets.TEXT_LAYER) > 0);
        tap(Key.P);
        stage.getSoldier().getEndurance();
        fighter().strike(Tuning.MAX_HEALTH, 0.0, 0.0);
        frames(SECOND * 2);
        assertEquals(Phase.FALLEN, stage.getPhase());
        assertTrue(drawn(Assets.TEXT_LAYER) > 0);
    }

    /**
     * The soldier that is out of breath is drawn with its gauge turned red and its mark.
     */
    @Test
    void testOutOfBreath()
    {
        play();
        game.getInput().press(Key.LEFT);
        game.getInput().press(Key.SHIFT_LEFT);
        frames(SECOND * 3);
        assertFalse(stage().getSoldier().isExhausted());
        game.getInput().release(Key.LEFT);
        game.getInput().press(Key.RIGHT);
        frames(SECOND * 3);
        assertTrue(stage().getSoldier().isExhausted());
        final int sounds = played();

        frames(2);

        assertTrue(drawn(Assets.TEXT_LAYER) > 0);
        assertEquals(sounds, played());
        game.getInput().release(Key.RIGHT);
        game.getInput().release(Key.SHIFT_LEFT);
    }

    /**
     * The application going to the background pauses the output of the audio backend, coming back resumes it
     * (ADR-0147, ADR-0153); each frame is measured.
     */
    @Test
    void testAudioPausedAndFrameTimes()
    {
        platform.post(PlatformEvent.Kind.BACKGROUND);
        frames(1);
        assertTrue(audio.isOutputPaused());
        platform.post(PlatformEvent.Kind.FOREGROUND);
        frames(1);
        assertFalse(audio.isOutputPaused());
        final long count = game.getFrameTimes().getCount();

        frames(3);

        assertEquals(count + 3, game.getFrameTimes().getCount());
    }

    /**
     * The volumes of the menu reach the mixer groups of the sounds, each as a part of the largest volume.
     */
    @Test
    void testVolumes()
    {
        final Audio sounds = game.getSounds().getAudio();
        assertEquals(0.6, sounds.getGroup(MixerGroup.MUSIC).getGain(), 1.0e-9);
        assertEquals(0.8, sounds.getGroup(MixerGroup.EFFECTS).getGain(), 1.0e-9);

        openOptions();
        tap(Key.DOWN, 5);
        assertEquals("MUSIC", menu().getChosen());
        tap(Key.LEFT);
        assertEquals(0.5, sounds.getGroup(MixerGroup.MUSIC).getGain(), 1.0e-9);
        tap(Key.DOWN);
        tap(Key.RIGHT, 3);

        assertEquals(0, game.getSettings().getEffects());
        assertEquals(0.0, sounds.getGroup(MixerGroup.EFFECTS).getGain(), 1.0e-9);
        assertEquals(1, audio.getStreams().size());
    }

    /**
     * Tells whether a command draws from an image: from its texture, inside its place in the texture, the images of the
     * game sharing one packed page (ADR-0228).
     *
     * @param command The command.
     * @param image The image.
     * @return {@code true} if the command reads the image.
     */
    private static boolean reads(RecordedCommand command, Image image)
    {
        final int left = command.getSourceX() - image.getTextureX();
        final int top = command.getSourceY() - image.getTextureY();
        final boolean across = left >= 0 && left + command.getSourceWidth() <= image.getWidth();
        final boolean down = top >= 0 && top + command.getSourceHeight() <= image.getHeight();
        return command.getTexture() == image.getTexture() && across && down;
    }

    /**
     * Counts the commands of the last frame on a layer that draw from an image.
     *
     * @param layer The layer.
     * @param image The image.
     * @return The count.
     */
    private int drawn(int layer, Image image)
    {
        int count = 0;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            count += command.getLayer() == layer && reads(command, image) ? 1 : 0;
        }
        return count;
    }

    /**
     * Counts the commands of the last frame on a layer that draw from an image clear: with half of their opacity.
     *
     * @param layer The layer.
     * @param image The image.
     * @return The count.
     */
    private int drawnClear(int layer, Image image)
    {
        int count = 0;
        for (final RecordedCommand command : renderer.getLastFrame())
        {
            count += command.getLayer() == layer && reads(command, image)
                     && Math.abs(command.getAlpha() - 0.5F) < 1.0e-3F ? 1 : 0;
        }
        return count;
    }

    /**
     * Puts the soldier somewhere, still, and lets the camera and the frame follow.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    private void teleport(double x, double y)
    {
        soldier().setPosition(x, y);
        soldier().setPreviousPosition(x, y);
        scene().getCamera().snap();
        frames(3);
    }

    /**
     * Finds the first prop of a kind of the level of the hunt.
     *
     * @param kind The kind.
     * @return The index of the prop.
     */
    private int prop(PropKind kind)
    {
        final Field field = stage().getRealm().getField();
        int found = -1;
        for (int i = 0; i < field.getCount() && found < 0; i++)
        {
            found = field.getKind(i) == kind ? i : -1;
        }
        assertTrue(found >= 0);
        return found;
    }

    /**
     * Lists what makes a level: its start and its monsters.
     *
     * @param level The level.
     * @return The list.
     */
    private static List<Object> places(Level level)
    {
        return List.of(level.getStartX(), level.getStartY(), List.copyOf(level.getMonsters()));
    }

    /**
     * A hunt in the random map plays in a level made by the generator, which is not the hollow of the game, with the
     * soldier at its start; another hunt plays in another level, and the hollow comes back with the option.
     */
    @Test
    void testRandomMap()
    {
        game.getSettings().toggleMap();
        assertTrue(game.getSettings().isRandom());
        play();
        final Level first = stage().getLevel();
        final List<Object> firstPlaces = places(first);

        assertNotSame(game.getAssets().getLevel(), first);
        assertEquals(Wilds.WIDTH, first.getWidth());
        assertEquals(first.getStartX(), soldier().getX(), 1.0e-6);
        assertEquals(first.getStartY(), soldier().getY(), 1.0e-6);
        assertTrue(drawn(View.GROUND_LAYER) > 0);

        tap(Key.ESCAPE);
        menu();
        tap(Key.ENTER);

        assertNotSame(game.getAssets().getLevel(), stage().getLevel());
        assertNotEquals(firstPlaces, places(stage().getLevel()));
        assertEquals(Phase.READY, stage().getPhase());

        tap(Key.ESCAPE);
        game.getSettings().toggleMap();
        tap(Key.ENTER);

        assertSame(game.getAssets().getLevel(), stage().getLevel());
    }

    /**
     * With the weather on, the leaves are drawn on the sky layer from the start, and when it rains the sky adds its
     * gloom and the drops of its rain; the storm adds the light of its lightning.
     */
    @Test
    void testSky()
    {
        play();
        final Weather weather = scene().getWeather();
        final ParticleEmitter drops = game.getParticles().getRain().getEmitter();
        boolean rained = false;
        boolean flashed = false;
        for (int i = 0; i < SECOND * 60 * 20 && !(rained && flashed); i++)
        {
            frames(1);
            final int expected = (weather.getRain() > 0.0 ? 1 : 0) + drops.getCount() + weather.getLeafCount()
                                 + (weather.getFlash() > 0.0 ? 1 : 0);
            assertEquals(expected, drawn(View.SKY_LAYER), "Frame " + i);
            rained |= drops.getCount() > 10;
            flashed |= weather.getFlash() > 0.0;
        }

        assertTrue(rained);
        assertTrue(flashed);
    }

    /**
     * With the weather off, the sky stays clear: nothing is drawn on its layer, and the weather does not move.
     */
    @Test
    void testSkyClear()
    {
        game.getSettings().toggleWeather();
        play();

        frames(SECOND * 60);

        assertEquals(0, drawn(View.SKY_LAYER));
        assertEquals(0, game.getParticles().getRain().getEmitter().getCount());
        assertEquals(0.0, scene().getWeather().getRain(), 1.0e-9);
        assertEquals(0, scene().getWeather().getLeafCount());
    }

    /**
     * The weather is heard: a sound is played at the frame when the rain asks for enough drops to be heard.
     */
    @Test
    void testWeatherSounds()
    {
        play();
        final Weather weather = scene().getWeather();
        boolean heard = false;
        for (int i = 0; i < SECOND * 180 && !heard; i++)
        {
            final int drops = weather.getDropCount();
            final int sounds = played();
            frames(1);
            if (drops < Weather.HEARD_DROPS && weather.getDropCount() >= Weather.HEARD_DROPS)
            {
                heard = true;
                assertTrue(played() > sounds);
            }
        }

        assertTrue(heard);
    }

    /**
     * A bow shows its ammunition and its reload on the display, shoots an arrow from the pointer that is drawn while it
     * flies, takes the arrow from the backpack and plays its sound.
     */
    @Test
    void testBowShot()
    {
        game.getSettings().toggleWeather();
        final Stage stage = play();
        frames(2);
        final Image arrows = game.getAssets().getEffects().getImage();
        final int sword = drawn(Assets.TEXT_LAYER);
        stage.use(give("short_bow", 1));
        give(Bag.ARROW, 5);
        frames(2);
        final int idle = drawn(Assets.TEXT_LAYER);
        assertTrue(idle > sword);
        assertEquals(0, drawn(View.EFFECT_LAYER, arrows));

        final int sounds = played();
        point(CENTER_X - 3.0 * SCALE, CENTER_Y - Battle.CHEST * SCALE);
        game.getInput().press(Key.SPACE);
        frames(8);
        game.getInput().release(Key.SPACE);

        assertEquals(4, stage.getBag().getAmmoCount());
        assertTrue(stage.getShots().isActive(0));
        assertTrue(stage.getShots().getX(0) < soldier().getX() - 0.5);
        assertTrue(drawn(View.EFFECT_LAYER, arrows) >= 1);
        assertTrue(played() > sounds);
        frames(SECOND / 5);
        assertTrue(stage.getSoldier().getLoading() < 1.0);
        assertTrue(drawn(Assets.TEXT_LAYER) > idle);
        frames(SECOND * 2);
        assertEquals(1.0, stage.getSoldier().getLoading(), 1.0e-9);
        assertFalse(stage.getShots().isActive(0));
        assertEquals(0, drawn(View.EFFECT_LAYER, arrows));
    }

    /**
     * A bow without arrows tells it with a notice and plays the refusal.
     */
    @Test
    void testBowDry()
    {
        game.getSettings().toggleWeather();
        final Stage stage = play();
        stage.use(give("short_bow", 1));
        point(CENTER_X - 3.0 * SCALE, CENTER_Y - Battle.CHEST * SCALE);
        final int sounds = played();

        game.getInput().press(Key.SPACE);
        frames(4);
        game.getInput().release(Key.SPACE);

        final String notice = new Hud(game).getNotice(stage).toString();
        assertTrue(notice.startsWith("NO "));
        assertTrue(notice.contains(game.getItems().getName(stage.getBag().getAmmo())));
        assertTrue(played() > sounds);
        assertFalse(stage.getShots().isActive(0));
    }

    /**
     * A barrel is drawn standing, and once broken its sprite is gone from the actors and what is left of it is drawn
     * on the ground.
     */
    @Test
    void testBarrelDrawn()
    {
        game.getSettings().toggleWeather();
        final Stage stage = play();
        final Field field = stage.getRealm().getField();
        final int barrel = prop(PropKind.BARREL);
        teleport(field.getX(barrel) - 1.5, field.getY(barrel) + 1.0);
        final Image props = game.getAssets().getProps().getImage();
        final int standing = drawn(View.ACTOR_LAYER, props);
        final int ground = drawn(View.THING_LAYER, props);
        assertTrue(standing >= 1);

        assertTrue(field.strike(barrel, Tuning.BARREL_HEALTH));
        frames(2);

        assertEquals(standing - 1, drawn(View.ACTOR_LAYER, props));
        assertEquals(ground + 1, drawn(View.THING_LAYER, props));
    }

    /**
     * A fire near the soldier smokes and throws embers, drawn on the layer of the effects, until the fumes are reset.
     */
    @Test
    void testFumes()
    {
        game.getSettings().toggleWeather();
        final Stage stage = play();
        final Field field = stage.getRealm().getField();
        final int fire = prop(PropKind.FIRE);
        final Particles particles = game.getParticles();
        particles.reset();
        teleport(field.getX(fire) + 2.5, field.getY(fire) + 2.5);
        frames(SECOND);

        assertTrue(particles.getCount(Particles.SMOKE) > 0);
        assertTrue(particles.getCount(Particles.EMBERS) > 0);
        assertTrue(drawn(View.EFFECT_LAYER) > 0);

        particles.reset();
        assertEquals(0, particles.getCount(Particles.SMOKE));
        assertEquals(0, particles.getCount(Particles.EMBERS));
    }

    /**
     * The rain splashes on the ground in view: no splash without rain, droplets alive and drawn under a heavy rain, and
     * none left once they are reset.
     */
    @Test
    void testRainSplashes()
    {
        game.getSettings().toggleWeather();
        play();
        final Particles particles = game.getParticles();
        particles.reset();
        final double x = soldier().getX();
        final double y = soldier().getY();
        particles.update(stage(), 0.0, x, y, 1.0);
        assertEquals(0, particles.getCount(Particles.RAIN));

        particles.update(stage(), 1.0, x, y, 0.1);
        assertTrue(particles.getCount(Particles.RAIN) > 0);
        frames(1);
        assertTrue(drawn(View.EFFECT_LAYER) > 0);

        particles.reset();
        assertEquals(0, particles.getCount(Particles.RAIN));
    }

    /**
     * A soldier that walks kicks up dust at its feet, drawn on the layer of the things, and one that stands kicks up
     * none.
     */
    @Test
    void testDust()
    {
        game.getSettings().toggleWeather();
        play();
        final Particles particles = game.getParticles();
        particles.reset();
        frames(SECOND / 2);
        assertEquals(0, particles.getCount(Particles.DUST));

        game.getInput().press(Key.D);
        boolean raised = false;
        for (int i = 0; i < SECOND && !raised; i++)
        {
            frames(1);
            raised = particles.getCount(Particles.DUST) > 0;
        }
        game.getInput().release(Key.D);

        assertTrue(raised);
    }

    /**
     * A fire is drawn when it is near the frame and not when it is far from it.
     */
    @Test
    void testFireDrawn()
    {
        game.getSettings().toggleWeather();
        final Stage stage = play();
        final Field field = stage.getRealm().getField();
        final int fire = prop(PropKind.FIRE);
        final Image flames = game.getAssets().getFire().getImage();
        teleport(field.getX(fire) + 2.5, field.getY(fire) + 2.5);
        assertTrue(drawn(View.ACTOR_LAYER, flames) >= 1);

        final Level level = stage.getLevel();
        double farX = -1.0;
        double farY = -1.0;
        for (int y = 1; y < level.getHeight() - 1 && farX < 0.0; y++)
        {
            for (int x = 1; x < level.getWidth() - 1 && farX < 0.0; x++)
            {
                boolean far = level.isFree(x, y);
                for (int i = 0; i < field.getCount(); i++)
                {
                    far &= field.getKind(i) != PropKind.FIRE
                           || Math.abs(field.getX(i) - x) > 20.0 || Math.abs(field.getY(i) - y) > 14.0;
                }
                if (far)
                {
                    farX = x + 0.5;
                    farY = y + 0.5;
                }
            }
        }
        assertTrue(farX > 0.0);

        teleport(farX, farY);

        assertEquals(0, drawn(View.ACTOR_LAYER, flames));
    }

    /**
     * A tree in leaf fades to half clear while the soldier stands behind it, and back to whole while the soldier is
     * before it.
     */
    @Test
    void testTreeClear()
    {
        game.getSettings().toggleWeather();
        final Stage stage = play();
        final Field field = stage.getRealm().getField();
        final Image trees = game.getAssets().getTrees().getImage();
        int alone = -1;
        for (int i = 0; i < field.getCount() && alone < 0; i++)
        {
            boolean isolated = field.getKind(i) == PropKind.TREE;
            for (int other = 0; other < field.getCount() && isolated; other++)
            {
                isolated = other == i || field.getKind(other) == PropKind.FIRE
                           || Math.hypot(field.getX(other) - field.getX(i), field.getY(other) - field.getY(i)) > 6.0;
            }
            alone = isolated ? i : -1;
        }
        assertTrue(alone >= 0);

        teleport(field.getX(alone), field.getY(alone) - 1.0);
        final int before = drawnClear(View.ACTOR_LAYER, trees);
        teleport(field.getX(alone), field.getY(alone) + 1.0);
        final int fading = drawnClear(View.ACTOR_LAYER, trees);
        frames((int) (Scenery.FADE * SECOND) + 2);
        final int behind = drawnClear(View.ACTOR_LAYER, trees);
        teleport(field.getX(alone) + 3.0, field.getY(alone) + 1.0);
        final int leaving = drawnClear(View.ACTOR_LAYER, trees);
        frames((int) (Scenery.FADE * SECOND) + 2);
        final int aside = drawnClear(View.ACTOR_LAYER, trees);

        assertEquals(0, before);
        assertEquals(0, fading);
        assertEquals(1, behind);
        assertEquals(0, leaving);
        assertEquals(0, aside);
    }

    /**
     * The main page leaves one empty row between the gameplay settings and the main choices, the options page one
     * before back, neither page reaches the help line at the default resolution, and the frame holds the rows and
     * stops above the help line.
     */
    @Test
    void testMenuLayout()
    {
        final MenuScene menu = menu();
        assertEquals(38, menu.getBounds(2)[0] - menu.getBounds(1)[0]);
        assertEquals(19, menu.getBounds(1)[0] - menu.getBounds(0)[0]);
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 338);
        assertTrue(menu.getFrame()[3] >= menu.getBounds(menu.size() - 1)[1]);
        assertTrue(menu.getFrame()[1] <= menu.getBounds(0)[0]);

        openOptions();
        assertTrue(menu.getBounds(menu.size() - 1)[1] < 338);
        final int[] frame = menu.getFrame();
        final int last = menu.size() - 1;
        assertEquals(19 * 2, menu.getBounds(last)[0] - menu.getBounds(last - 1)[0], "One empty row before back");
        assertTrue(frame[1] <= menu.getBounds(0)[0]);
        assertTrue(frame[3] >= menu.getBounds(last)[1]);
        assertTrue(frame[3] < 338);
        tap(Key.ESCAPE);
    }
}
