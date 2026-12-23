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
package com.b3dgs.lionengine.showcase.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.meadow.app.Game;
import com.b3dgs.lionengine.showcase.meadow.app.PlayerBuild;

/**
 * The meadow of the player of Fox Hop on a device, in the standard build (player-editor.md, "Fox Hop", REQ-EDIT-005,
 * ADR-0412): a tap on "Edit my meadow" opens the editor of a player sized for a finger, a tap on the ground then on the
 * crate of the second rows of the level page places a crate, the back key saves it into the application storage, and
 * after the activity is created again "Play my meadow" plays the meadow with the crate. The meadow is reset first and
 * last, so that the test runs again on the same device.
 */
@RunWith(AndroidJUnit4.class)
public final class PlayerDeviceTest
{
    /** Frames of the menu before the first tap. */
    private static final int MENU_FRAMES = 30;
    /** Frames of the play scene before the editor is used. */
    private static final int PLAY_FRAMES = 30;
    /** The middle of the row of "Edit my meadow" in the menu, in pixels of the frame: the seventh row. */
    private static final double EDIT_ROW_Y = 104.0 + 22.0 * 6 + 5.0;
    /** A point of the ground of the start of the meadow, in pixels of the frame, right of the panel. */
    private static final double GROUND_X = 420.0;
    /** A point of the ground of the start of the meadow, in pixels of the frame. */
    private static final double GROUND_Y = 265.0;
    /** Distance between two rows of a touch page, in pixels of the frame. */
    private static final double PITCH = LiveEditor.TOUCH_ROW + LiveEditor.SPACING;
    /** Top of the page of the level, in pixels of the frame: under the controls bar and its status line. */
    private static final double PAGE_TOP = 2.0 * PITCH;
    /** The middle of a button of the page, in pixels of the frame. */
    private static final double BUTTON_X = LiveEditor.PANEL_WIDTH / 2.0;
    /** The middle of the button of the next rows of the level page: after the header and six rows. */
    private static final double MORE_Y = PAGE_TOP + 7.0 * PITCH + LiveEditor.TOUCH_ROW / 2.0;
    /** The middle of the button of the crate in the second rows of the level page: after the header, bat and post. */
    private static final double CRATE_Y = PAGE_TOP + 3.0 * PITCH + LiveEditor.TOUCH_ROW / 2.0;
    /** The file of the light crates. */
    private static final ResourceKey CRATE = new ResourceKey("levels/light-crate.json");

    /**
     * Creates the test.
     */
    public PlayerDeviceTest()
    {
        super();
    }

    /**
     * Presses and releases the back key of the device.
     *
     * @param game The game.
     * @throws InterruptedException If interrupted.
     */
    private static void back(Game game) throws InterruptedException
    {
        ShowcaseActivityTest.onRuntime(game, () -> game.getInput().press(Key.BACK));
        ShowcaseActivityTest.waitFrames(game, 2);
        ShowcaseActivityTest.onRuntime(game, () -> game.getInput().release(Key.BACK));
        ShowcaseActivityTest.waitFrames(game, 2);
    }

    /**
     * A crate placed by a tap in the editor of a player is there after the activity is created again.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    public void testCratePlaced() throws InterruptedException
    {
        try (ActivityScenario<FoxHopAndroid> scenario = ActivityScenario.launch(FoxHopAndroid.class))
        {
            final Game shown = (Game) ShowcaseActivityTest.game(scenario);
            ShowcaseActivityTest.waitFrames(shown, MENU_FRAMES);
            ShowcaseActivityTest.onRuntime(shown, () -> PlayerBuild.reset(shown));
            final int shipped = ShowcaseActivityTest.read(shown, () -> PlayerBuild.count(shown, CRATE));

            ShowcaseActivityTest.touch(shown, Game.WIDTH / 2.0, EDIT_ROW_Y, 2);
            ShowcaseActivityTest.waitFrames(shown, PLAY_FRAMES);
            final LiveEditor editor = ShowcaseActivityTest.read(shown, () -> PlayerBuild.getEditor(shown));
            assertNotNull("Edit my meadow opens the editor of a player", editor);
            assertTrue(ShowcaseActivityTest.read(shown, editor::isInterfaceOpen));

            ShowcaseActivityTest.touch(shown, GROUND_X, GROUND_Y, 2);
            ShowcaseActivityTest.touch(shown, BUTTON_X, MORE_Y, 2);
            ShowcaseActivityTest.touch(shown, BUTTON_X, CRATE_Y, 2);
            ShowcaseActivityTest.waitFrames(shown, 2);
            assertEquals(shipped + 1, (int) ShowcaseActivityTest.read(shown, () -> PlayerBuild.count(shown, CRATE)));
            back(shown);
            assertNull(ShowcaseActivityTest.read(shown, () -> PlayerBuild.getEditor(shown)));

            scenario.recreate();
            final Game again = (Game) ShowcaseActivityTest.game(scenario);
            ShowcaseActivityTest.waitFrames(again, MENU_FRAMES);
            ShowcaseActivityTest.onRuntime(again, () -> PlayerBuild.play(again));
            ShowcaseActivityTest.waitFrames(again, PLAY_FRAMES);
            assertEquals(shipped + 1, (int) ShowcaseActivityTest.read(again, () -> PlayerBuild.count(again, CRATE)));

            ShowcaseActivityTest.onRuntime(again, again::showMenu);
            ShowcaseActivityTest.waitFrames(again, 2);
            ShowcaseActivityTest.onRuntime(again, () -> PlayerBuild.reset(again));
        }
    }
}
