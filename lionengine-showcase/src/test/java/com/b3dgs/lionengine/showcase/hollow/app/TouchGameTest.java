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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Battle;
import com.b3dgs.lionengine.showcase.hollow.Fighter;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Phase;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Headless tests of the hunt played by touch, as on Android (ADR-0184): a tap in the menu, the stick walking along
 * the axes and the diagonals and running, a finger swinging while another walks, the pause button, a
 * pick up, a tap taking and putting a thing, a carry, a long press wearing a thing and drinking a flask, a thing thrown
 * on the world, the information button and the inspect mode, the back key and a tap after a hunt (REQ-DOC-001).
 */
final class TouchGameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the hunts. */
    private static final long SEED = 4L;
    /** Frames of a long press, a few more than its time. */
    private static final int LONG = (int) (TouchGesture.LONG_PRESS * SECOND) + 3;
    /** A display mode of the device. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);
    /** Pixels per meter. */
    private static final double SCALE = 32.0;
    /** Middle of the frame, in pixels. */
    private static final double CENTER_X = Game.WIDTH / 2.0;
    /** Middle of the frame, in pixels. */
    private static final double CENTER_Y = Game.HEIGHT / 2.0;
    /** Top of the first option of the menu, in pixels. */
    private static final double FIRST_Y = 104.0;
    /** Height of an option of the menu, in pixels. */
    private static final double ROW = 19.0;
    /** Middle of the first cell of the backpack, in pixels. */
    private static final double CELL_X = 438.0;
    /** Middle of the first cell of the backpack, in pixels. */
    private static final double CELL_Y = 176.0;
    /** Side of a cell, in pixels. */
    private static final double CELL = 24.0;
    /** Middle of the first cell of the belt, in pixels. */
    private static final double[] BELT =
    {
        284.0, 336.0
    };
    /** Middle of the button of the bag, in pixels. */
    private static final double[] BAG_BUTTON =
    {
        618.0, 340.0
    };
    /** Middle of the slot of the weapon, in pixels. */
    private static final double[] WEAPON_SLOT =
    {
        454.0, 98.0
    };
    /** Way of the thumb that walks, in pixels. */
    private static final double WAY = 26.0;
    /** Way of the thumb that runs, in pixels. */
    private static final double RUN_WAY = 50.0;
    /** Middle of the pause button, in pixels. */
    private static final double[] PAUSE =
    {
        28.0, 60.0
    };
    /** Middle of the information button, in pixels. */
    private static final double[] INFO =
    {
        386.0, 36.0
    };
    /** Middle of the split button, in pixels. */
    private static final double[] SPLIT =
    {
        386.0, 64.0
    };
    /** Id of the iron sword. */
    private static final String IRON_SWORD = "iron_sword";

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    TouchGameTest()
    {
        super();
    }

    /**
     * Creates and starts the game played by touch in a full window, the menu shown.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(ScreenMode.FULL_WINDOW, Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.setDisplayModes(List.of(MODE));
        renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        game.enableTouch();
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
     * Puts a finger on the frame, as the touch adapter posts it: the first finger is the left button too.
     *
     * @param pointer The pointer of the finger.
     * @param place The place, in pixels.
     */
    private void down(int pointer, double[] place)
    {
        final InputState input = game.getInput();
        input.setPointer(pointer, place[0], place[1], true);
        if (pointer == 0)
        {
            input.press(PointerButton.LEFT);
        }
    }

    /**
     * Lifts a finger.
     *
     * @param pointer The pointer of the finger.
     */
    private void up(int pointer)
    {
        final InputState input = game.getInput();
        input.setPointer(pointer, input.getPointerX(pointer), input.getPointerY(pointer), false);
        if (pointer == 0)
        {
            input.release(PointerButton.LEFT);
        }
    }

    /**
     * Taps a place with the first finger: down for two frames, then lifted for one.
     *
     * @param place The place, in pixels.
     */
    private void tap(double[] place)
    {
        down(0, place);
        frames(2);
        up(0);
        frames(1);
    }

    /**
     * Holds the first finger still on a place for a long press, then lifts it.
     *
     * @param place The place, in pixels.
     */
    private void longPress(double[] place)
    {
        down(0, place);
        frames(LONG);
        up(0);
        frames(1);
    }

    /**
     * Presses and releases a key.
     *
     * @param code The code.
     */
    private void key(int code)
    {
        game.getInput().press(code);
        frames(1);
        game.getInput().release(code);
        frames(1);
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
     * Returns a place of the world, relative to the middle of the frame.
     *
     * @param meters The horizontal distance from the middle, in meters.
     * @return The place, in pixels.
     */
    private static double[] world(double meters)
    {
        return new double[]
        {
            CENTER_X + meters * SCALE, CENTER_Y
        };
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
     * Returns the item held by the inventory screen.
     *
     * @return The item, {@code null} for none.
     */
    private Item held()
    {
        return scene().getScreen().getUi().getHeld();
    }

    /**
     * Starts a hunt with a tap on play, waits for the end of the ready pause and removes the monsters, so that the
     * soldier stands alone.
     *
     * @return The stage.
     */
    private Stage play()
    {
        tap(new double[]
        {
            CENTER_X, FIRST_Y + ROW * 3 + ROW / 2.0
        });
        frames(1);
        final Stage stage = stage();
        final Query query = stage.getRealm().getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            stage.getRealm().remove(query.getId(i));
        }
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(Phase.HUNTING, stage.getPhase());
        return stage;
    }

    /**
     * Puts an item in the backpack of the hunt.
     *
     * @param id The id of the item.
     * @return The item.
     */
    private Item give(String id)
    {
        final Item item = stage().getBag().create(id, 1);
        assertEquals(0, stage().getBag().store(item));
        frames(1);
        return item;
    }

    /**
     * Counts the rectangles of the virtual buttons in the last frame.
     *
     * @return The number of white images on their layer.
     */
    private long buttons()
    {
        final int white = game.getAssets().getWhite().getTexture();
        return renderer.getLastFrame()
                       .stream()
                       .filter(command -> command.getLayer() == TouchPad.LAYER && command.getTexture() == white)
                       .count();
    }

    /**
     * A tap on play starts the hunt in a full window; the pause button is drawn in the hunt.
     */
    @Test
    void testMenuTapAndButtons()
    {
        assertEquals(ScreenMode.FULL_WINDOW, platform.getEffectiveResult().effective().screenMode());

        play();

        assertTrue(scene().getScreen().getUi().getPanels().size() > 0);
        assertEquals(1L, buttons());
    }

    /**
     * Lands the left thumb beside the picture as the second finger, then slides it.
     *
     * @param wayX The horizontal way, in pixels.
     * @param wayY The vertical way, in pixels, positive up.
     */
    private void thumb(double wayX, double wayY)
    {
        game.getInput().setPointer(2, -60.0, CENTER_Y, false, true);
        frames(1);
        game.getInput().setPointer(2, -60.0 + wayX, CENTER_Y - wayY, false, true);
    }

    /**
     * The thumb beside the picture walks along the axes and the diagonals, from where it landed.
     */
    @Test
    void testStick()
    {
        play();
        double x = soldier().getX();
        double y = soldier().getY();

        thumb(WAY, 0.0);
        frames(SECOND / 4);
        assertTrue(soldier().getX() > x + 0.5);
        assertEquals(y, soldier().getY(), 0.05);
        assertFalse(stage().getSoldier().isRunning());
        up(2);
        frames(SECOND / 4);

        x = soldier().getX();
        thumb(0.0, WAY);
        frames(SECOND / 4);
        assertTrue(soldier().getY() > y + 0.5);
        assertEquals(x, soldier().getX(), 0.05);
        up(2);
        frames(SECOND / 4);

        x = soldier().getX();
        y = soldier().getY();
        thumb(WAY, WAY);
        frames(SECOND / 4);
        assertTrue(soldier().getX() > x + 0.3);
        assertTrue(soldier().getY() > y + 0.3);
        up(2);
        frames(1);
    }

    /**
     * The thumb pushed further runs.
     */
    @Test
    void testRun()
    {
        play();

        thumb(-RUN_WAY, 0.0);
        frames(SECOND / 4);
        assertTrue(stage().getSoldier().isRunning());
        assertTrue(stage().getSoldier().getEndurance() < Tuning.MAX_ENDURANCE);
        assertFalse(stage().getSoldier().isSwinging());
        up(2);
        frames(1);
        assertFalse(stage().getSoldier().isRunning());
    }

    /**
     * A finger kept in place swings the way the soldier walked, without a monster near; slid, it swings its way,
     * wherever it landed; the thumb that walks never swings.
     */
    @Test
    void testSwing()
    {
        play();
        final double x = soldier().getX();

        thumb(-WAY, 0.0);
        frames(SECOND / 4);
        assertFalse(stage().getSoldier().isSwinging());
        down(1, world(4.0));
        frames(2);
        assertTrue(stage().getSoldier().isSwinging());
        assertEquals(-1.0, stage().getSoldier().getAimX(), 1.0e-9);
        assertTrue(soldier().getX() < x - 0.1);
        up(1);
        up(2);
        frames(SECOND);

        down(1, world(4.0));
        frames(1);
        game.getInput().setPointer(1, world(4.0)[0], CENTER_Y - 2.0 * TouchAim.WAY, true);
        frames(SECOND);
        assertEquals(0.0, stage().getSoldier().getAimX(), 1.0e-9);
        up(1);
        frames(1);
    }

    /**
     * A finger kept in place swings at the nearest monster, or at the one under it, and no longer once it is dead.
     */
    @Test
    void testTarget()
    {
        play();
        final Realm realm = stage().getRealm();
        final double x = soldier().getX();
        final double y = soldier().getY();
        final Controls controls = game.getControls();
        final TouchAim aim = new TouchAim();
        realm.addMonster(Kind.values()[0], x, y + 2.0, 60.0);
        realm.addMonster(Kind.values()[0], x + 5.0, y, 60.0);
        frames(1);

        down(1, world(4.0));
        controls.advance();
        aim.update(realm, controls, x - 4.0, y);
        assertEquals(x, aim.getX(), 0.5);
        assertEquals(y + 2.0, aim.getY(), 0.5);

        aim.update(realm, controls, x + 5.0, y + Battle.CHEST);
        assertEquals(x + 5.0, aim.getX(), 0.5);
        up(1);
        frames(1);
    }

    /**
     * The pause button pauses and resumes the hunt.
     */
    @Test
    void testPause()
    {
        play();

        tap(PAUSE);
        assertTrue(scene().isPaused());
        tap(PAUSE);
        assertFalse(scene().isPaused());
        assertFalse(stage().getSoldier().isSwinging());
    }

    /**
     * Walking with the stick onto a thing picks it up: a helm is worn at once, a bone goes to the backpack.
     */
    @Test
    void testPickUp()
    {
        play();
        final Item helm = stage().getBag().create("iron_helm", 1);
        final Item bone = stage().getBag().create("bone", 1);
        stage().getRealm().addLoot(helm, soldier().getX() + 1.5, soldier().getY(), false);
        stage().getRealm().addLoot(bone, soldier().getX() + 2.5, soldier().getY(), false);

        thumb(WAY, 0.0);
        frames(SECOND);
        up(2);
        frames(1);

        assertSame(helm, stage().getBag().getEquipment().getItem(Bag.HEAD));
        assertSame(stage().getBag().getBackpack(), bone.getInventory());
        assertEquals(0, stage().getRealm().getLootQuery().getCount());
    }

    /**
     * A tap on the button of the bag opens the backpack; a tap takes a thing and another one puts it down; a finger
     * moved carries a thing and puts it where it is lifted; nothing swings.
     */
    @Test
    void testTapAndCarry()
    {
        play();
        final Item sword = give(IRON_SWORD);

        tap(BAG_BUTTON);
        assertTrue(scene().getScreen().isOpen());
        assertEquals(3L, buttons());

        tap(cell(0, 0));
        assertSame(sword, held());
        tap(cell(4, 1));
        assertNull(held());
        assertEquals(4, sword.getColumn());
        assertEquals(0, sword.getRow());

        down(0, cell(4, 1));
        frames(2);
        game.getInput().setPointer(0, cell(2, 3)[0], cell(2, 3)[1], true);
        frames(3);
        assertSame(sword, held());
        up(0);
        frames(1);

        assertNull(held());
        assertEquals(2, sword.getColumn());
        assertEquals(2, sword.getRow());
        assertFalse(stage().getSoldier().isSwinging());
        assertEquals(Tuning.MAX_ENDURANCE, stage().getSoldier().getEndurance(), 1.0e-9);
    }

    /**
     * A long press wears a thing of the backpack, takes off a thing worn, and drinks a flask of the belt.
     */
    @Test
    void testLongPress()
    {
        play();
        final Item rusty = stage().getBag().getEquipment().getItem(Bag.WEAPON);
        final Item sword = give(IRON_SWORD);
        tap(BAG_BUTTON);

        longPress(cell(0, 0));

        assertSame(sword, stage().getBag().getEquipment().getItem(Bag.WEAPON));
        assertSame(stage().getBag().getBackpack(), rusty.getInventory());
        assertNull(held());

        longPress(WEAPON_SLOT);
        assertNull(stage().getBag().getEquipment().getItem(Bag.WEAPON));

        final Fighter fighter = stage().getRealm().getFighter(stage().getRealm().getSoldier());
        fighter.strike(50, 0.0, 0.0);
        frames(SECOND);
        final Item flasks = stage().getBag().getBeltItem(0);
        longPress(BELT);
        assertEquals(1, flasks.getCount());
        assertEquals(Tuning.MAX_HEALTH - 50 + 40, fighter.getHealth());
        assertFalse(stage().getSoldier().isSwinging());
    }

    /**
     * A thing held is thrown on the ground by a tap on the world, which does not swing.
     */
    @Test
    void testThrow()
    {
        play();
        final Item sword = give(IRON_SWORD);
        tap(BAG_BUTTON);
        tap(cell(0, 0));
        assertSame(sword, held());
        assertTrue(renderer.getLastFrame()
                           .stream()
                           .anyMatch(command -> command.getLayer() == BagScreen.LAYER + 3));

        tap(world(-3.0));

        assertNull(held());
        final Query loot = stage().getRealm().getLootQuery();
        assertEquals(1, loot.getCount());
        assertSame(sword, stage().getRealm().getLoot(loot.getId(0)).getItem());
        assertTrue(stage().getRealm().getPosition(loot.getId(0)).getX() < soldier().getX());
        assertFalse(stage().getSoldier().isSwinging());
        assertEquals(Tuning.MAX_ENDURANCE, stage().getSoldier().getEndurance(), 1.0e-9);
    }

    /**
     * The information button, shown while the backpack is open, switches the inspect mode: a tap then shows the
     * description of a thing instead of taking it; closing the backpack ends the mode.
     */
    @Test
    void testInfo()
    {
        play();
        final Item sword = give(IRON_SWORD);
        tap(INFO);
        assertFalse(scene().getScreen().getUi().isInspect());
        tap(BAG_BUTTON);

        tap(INFO);
        assertTrue(scene().getScreen().getUi().isInspect());
        assertEquals(4L, buttons());
        tap(cell(0, 0));
        assertNull(held());
        assertSame(sword, scene().getScreen().getUi().getTooltipItem());

        tap(INFO);
        assertFalse(scene().getScreen().getUi().isInspect());
        tap(INFO);
        tap(BAG_BUTTON);
        assertFalse(scene().getScreen().isOpen());
        assertFalse(scene().getScreen().getUi().isInspect());
        assertEquals(1L, buttons());
    }

    /**
     * The split button, shown while the backpack is open, switches the split: a tap then takes half of a stack of
     * bones, rounded up, and the rest stays; closing the backpack ends the mode.
     */
    @Test
    void testSplit()
    {
        play();
        final Item bones = stage().getBag().create("bone", 6);
        assertEquals(0, stage().getBag().store(bones));
        frames(1);
        tap(SPLIT);
        tap(BAG_BUTTON);

        tap(cell(0, 0));
        assertSame(bones, held());
        assertEquals(6, bones.getCount());
        tap(cell(0, 0));
        assertNull(held());

        tap(SPLIT);
        assertTrue(scene().getScreen().isSplit());
        assertEquals(4L, buttons());
        tap(cell(0, 0));
        assertEquals(3, held().getCount());
        assertEquals(3, bones.getCount());
        tap(cell(3, 3));
        assertNull(held());

        tap(SPLIT);
        assertFalse(scene().getScreen().isSplit());
        tap(SPLIT);
        tap(BAG_BUTTON);
        assertFalse(scene().getScreen().isOpen());
        assertFalse(scene().getScreen().isSplit());
    }

    /**
     * The back key of Android closes the backpack, then goes back to the menu, then quits.
     */
    @Test
    void testBackKey()
    {
        play();
        tap(BAG_BUTTON);

        key(Key.BACK);
        assertFalse(scene().getScreen().isOpen());
        key(Key.BACK);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());

        game.getInput().press(Key.BACK);
        frames(1);
        assertThrows(IllegalStateException.class, platform::iterate);
    }

    /**
     * Once the hunt is over, a tap goes back to the menu.
     */
    @Test
    void testTapAfterHunt()
    {
        play();
        stage().getRealm().getFighter(stage().getRealm().getSoldier()).strike(Tuning.MAX_HEALTH, 0.0, 0.0);
        frames(SECOND * 2 + (int) (Tuning.OVER_TIME * SECOND));
        assertEquals(Phase.FALLEN, stage().getPhase());

        tap(world(1.0));

        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }
}
