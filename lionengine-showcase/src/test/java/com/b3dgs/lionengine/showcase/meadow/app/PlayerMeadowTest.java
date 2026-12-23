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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.edit.live.PlayerPatches;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the meadow of the player of Fox Hop (player-editor.md, "Fox Hop", REQ-EDIT-005): a crate placed in
 * the editor of a player, saved when it closes and read by a new game; a change out of the scope refused; the reset;
 * a change that no longer applies counted and shown; the three entries of the menu; the meadow of the player offered
 * only with a writable storage.
 */
final class PlayerMeadowTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Largest level read, in bytes. */
    private static final int LIMIT = 1 << 20;
    /** Where the crate is placed, in meters. */
    private static final double CRATE_X = 12.5;
    /** Where the crate is placed, in meters. */
    private static final double CRATE_Y = 3.0;
    /** The middle of the row of "Edit my meadow" in the menu, in pixels of the frame: the seventh row. */
    static final double EDIT_ROW_Y = 104.0 + 22.0 * 6 + 5.0;
    /** A point of the ground of the start of the meadow, in pixels of the frame, right of the panel. */
    static final double GROUND_X = 420.0;
    /** A point of the ground of the start of the meadow, in pixels of the frame. */
    static final double GROUND_Y = 265.0;
    /** Distance between two rows of a touch page, in pixels of the frame. */
    static final double PITCH = LiveEditor.TOUCH_ROW + LiveEditor.SPACING;
    /** Top of the page of the level, in pixels of the frame: under the controls bar and its status line. */
    static final double PAGE_TOP = 2.0 * PITCH;
    /** The middle of a button of the page, in pixels of the frame. */
    static final double BUTTON_X = LiveEditor.PANEL_WIDTH / 2.0;
    /** The middle of the button of the next rows of the level page, in pixels: after the header and six rows. */
    static final double MORE_Y = PAGE_TOP + 7.0 * PITCH + LiveEditor.TOUCH_ROW / 2.0;
    /** The middle of the button of the crate in the second rows of the level page: after the header, bat and post. */
    static final double CRATE_ROW_Y = PAGE_TOP + 3.0 * PITCH + LiveEditor.TOUCH_ROW / 2.0;
    /** The file of the light crates. */
    private static final ResourceKey CRATE = new ResourceKey("levels/light-crate.json");

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The saves, the writable storage of the game, kept between two games. */
    private final SettingsFixture saves = new SettingsFixture();
    /** The platform. */
    private HeadlessPlatform platform;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    PlayerMeadowTest()
    {
        super();
    }

    /**
     * Closes the game, once.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
            game = null;
        }
    }

    /**
     * Creates a release game and shows its menu.
     *
     * @param storage {@code true} to give the game its writable storage.
     */
    private void start(boolean storage)
    {
        close();
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        game = FoxHop.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()), false, false);
        if (storage)
        {
            game.keepSettings(saves.getStore());
        }
        game.start();
        frames(2);
    }

    /**
     * Runs frames.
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
     * Starts the play scene with a meadow.
     *
     * @param mode What the scene starts with.
     */
    private void play(MyMeadow.Mode mode)
    {
        game.getMyMeadow().start(mode);
        frames(2);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Presses and releases a key.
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
     * Returns the index of the object layer of the level of the game.
     *
     * @return The index of its last object layer.
     */
    private int objectLayer()
    {
        final List<LevelLayer> layers = game.getAssets().getLevel().getModel().layers();
        int found = -1;
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof ObjectLayer)
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Counts the light crates of the level the game plays.
     *
     * @return The light crates.
     */
    private int crates()
    {
        return PlayerBuild.count(game, CRATE);
    }

    /**
     * Returns the editor of the player.
     *
     * @return The editor, open.
     */
    private LiveEditor editor()
    {
        assertInstanceOf(PlayerEditing.class, game.getSceneEditing());
        final LiveEditor editor = PlayerBuild.getEditor(game);
        assertNotNull(editor);
        assertTrue(editor.isInterfaceOpen());
        return editor;
    }

    /**
     * A crate placed by the player is saved when the editor closes, read by a new game, and the reset brings the shipped
     * meadow back; the shipped meadow is never changed.
     */
    @Test
    void testPlacedSavedReset()
    {
        start(true);
        final int shipped = crates();
        play(MyMeadow.Mode.EDIT);
        final LiveEditor editor = editor();
        assertTrue(editor.isPaused());
        final PlayerEditing editing = (PlayerEditing) game.getSceneEditing();
        assertTrue(editing.getObjects().getCount() > 0);
        assertEquals(MyMeadow.KEY, editing.getObjects().getLevel());

        final EditDocument document = editor.getDocument(MyMeadow.KEY);
        final LevelObject crate = new LevelObject(CRATE, null, null, CRATE_X, CRATE_Y, null);
        editor.post(MyMeadow.KEY, new LevelEdits(document.getRoot()).addObject(objectLayer(), crate));
        frames(1);
        assertNull(editor.getLastRefusal());
        assertEquals(shipped + 1, crates());

        editor.post(MyMeadow.KEY, new LevelEdits(document.getRoot()).resize(1, 1));
        frames(1);
        assertNotNull(editor.getLastRefusal());

        tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertTrue(saves.getStore().list("edit/player/levels").contains(PlayerPatches.getPatchKey(MyMeadow.KEY)));

        start(true);
        assertEquals(shipped, crates());
        play(MyMeadow.Mode.PLAY);
        assertNull(game.getSceneEditing());
        assertEquals(shipped + 1, crates());
        assertEquals(0, game.getMyMeadow().getLost());
        tap(Key.ESCAPE);

        play(MyMeadow.Mode.SHIPPED);
        assertEquals(shipped, crates());
        tap(Key.ESCAPE);

        game.getMyMeadow().reset();
        play(MyMeadow.Mode.PLAY);
        assertEquals(shipped, crates());
    }

    /**
     * The close button of the controls bar ends the edit and goes back to the menu.
     */
    @Test
    void testCloseButton()
    {
        start(true);
        play(MyMeadow.Mode.EDIT);
        editor().closeInterface();
        frames(2);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertFalse(game.getMyMeadow().getPatches().hasPatch(MyMeadow.KEY));
    }

    /**
     * A change made on a meadow that the game moved since no longer applies: it is counted when the meadow loads, and
     * the shipped objects are kept.
     */
    @Test
    void testLost()
    {
        start(true);
        final MyMeadow meadow = game.getMyMeadow();
        final EditDocument changed = EditDocument.open(game.getResources().readBytes(Level.MEADOW, LIMIT),
                                                       MyMeadow.KEY,
                                                       meadow.getFormat(),
                                                       game.getResources());
        final String x = "/layers/" + objectLayer() + "/objects/0/x";
        final ObjectLayer layer = (ObjectLayer) game.getAssets().getLevel().getModel().layers().get(objectLayer());
        final double shippedX = layer.objects().get(0).x();
        changed.apply(new OperationGroup(List.of(Operation.replace(x, shippedX + 1.0)), "moved by an update"));
        final Journal journal = new Journal();
        journal.apply(changed,
                      new OperationGroup(List.of(Operation.test(x, shippedX + 1.0), Operation.replace(x, shippedX + 2.0)),
                                         "moved by the player"));
        saves.getStore().write(PlayerPatches.getPatchKey(MyMeadow.KEY), journal.toBytes());

        play(MyMeadow.Mode.PLAY);
        assertEquals(1, meadow.getLost());
        final ObjectLayer played = (ObjectLayer) game.getAssets().getLevel().getModel().layers().get(objectLayer());
        assertEquals(shippedX, played.objects().get(0).x(), 1.0e-9);
        frames(2);
        tap(Key.ESCAPE);
        play(MyMeadow.Mode.SHIPPED);
        assertEquals(0, meadow.getLost());
    }

    /**
     * Taps the frame with the first finger, as the touch adapter posts it.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void tapAt(double x, double y)
    {
        final InputState input = game.getInput();
        input.setPointer(0, x, y, true);
        input.press(PointerButton.LEFT);
        frames(2);
        input.setPointer(0, x, y, false);
        input.release(PointerButton.LEFT);
        frames(1);
    }

    /**
     * On a touch screen, a tap on "Edit my meadow" opens the editor of a player sized for a finger, a tap on the ground
     * then on the crate of the second rows of the level page places a crate, and the back key saves it.
     */
    @Test
    void testTouch()
    {
        start(true);
        game.enableTouch();
        final int shipped = crates();
        tapAt(Game.WIDTH / 2.0, EDIT_ROW_Y);
        frames(2);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        assertEquals(MyMeadow.Mode.EDIT, game.getMyMeadow().getMode());
        editor();

        tapAt(GROUND_X, GROUND_Y);
        tapAt(BUTTON_X, MORE_Y);
        tapAt(BUTTON_X, CRATE_ROW_Y);
        frames(1);
        assertEquals(shipped + 1, crates());

        tap(Key.BACK);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertNull(PlayerBuild.getEditor(game));
        start(true);
        PlayerBuild.play(game);
        frames(2);
        assertEquals(shipped + 1, crates());

        PlayerBuild.reset(game);
        start(true);
        play(MyMeadow.Mode.PLAY);
        assertEquals(shipped, crates());
    }

    /**
     * Without a writable storage, the three entries of the meadow of the player are dimmed, and the play scene starts
     * with the shipped meadow.
     */
    @Test
    void testNoStorage()
    {
        start(false);
        assertFalse(game.getMyMeadow().isAvailable());
        final int shipped = crates();
        play(MyMeadow.Mode.SHIPPED);
        assertNull(game.getSceneEditing());
        assertEquals(shipped, crates());
    }
}
