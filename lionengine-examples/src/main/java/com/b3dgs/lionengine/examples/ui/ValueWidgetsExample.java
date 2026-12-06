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
package com.b3dgs.lionengine.examples.ui;

import java.util.List;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * Plays an options page of value widgets with the keys, then the mouse: a fullscreen
 * {@link com.b3dgs.lionengine.ui.Toggle}, a difficulty {@link com.b3dgs.lionengine.ui.Choice} and a music volume
 * {@link com.b3dgs.lionengine.ui.Slider} that sets the gain of the music group of the {@link Audio}, driven by a
 * script (REQ-UI-005, ADR-0198, ADR-0205).
 *
 * <p>
 * The game builds the page from its settings (the music volume at {@value #START_VOLUME}) and fills one {@link UiInput}
 * per update step from its actions, as in {@link MenuExample}. On a vertical page, up and down move the focus and left
 * and right change the focused value: {@code confirm} flips the toggle on, right goes through the choice and wraps from
 * the last value to the first, and left held half a second lowers the slider three steps of 5 (on its press, at 0.4 s
 * and at 0.5 s), to 65. A frame is drawn then, with the value markers of the theme around the number of the focused
 * slider. The mouse then presses the left end of the track, which sets the volume to 0, and drags to its middle, 50,
 * before it releases: one change told per value, whatever the moves in between. The game's
 * {@link com.b3dgs.lionengine.ui.UiListener} applies each value as it changes ({@code onChanged}), so that the player
 * hears the volume while dragging, and {@code back} on the page asks the game to close the options.
 * </p>
 *
 * @since 11.0.0
 */
public final class ValueWidgetsExample
{
    /** Layer of the fills, the track and the knob; the texts are drawn on the layer above. */
    public static final int LAYER = 10;
    /** Music volume of the settings at the start. */
    public static final int START_VOLUME = 80;
    /** Color of the value markers: light blue. */
    public static final int MARKER = 0xFF80C0FF;
    /** Id of the fullscreen toggle. */
    public static final String FULLSCREEN = "fullscreen";
    /** Id of the difficulty choice. */
    public static final String DIFFICULTY = "difficulty";
    /** Id of the music volume slider. */
    public static final String MUSIC = "music";
    /** Id of the return button. */
    public static final String RETURN = "return";

    /** Duration of an update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps a direction stays held after its press: half a second. */
    private static final int HOLD_STEPS = 30;
    /** Steps of the drag of the mouse, after its press. */
    private static final int DRAG_STEPS = 4;
    /** Presses of right on the choice: through its three values, back to the first. */
    private static final int CHOICE_PRESSES = 3;
    /** Horizontal position of the left end of the track: the middle of the slider. */
    private static final double TRACK_LEFT = OptionsMenu.LEFT + OptionsMenu.WIDTH / 2.0;
    /** Horizontal position of the middle of the track, 80 pixels wide. */
    private static final double TRACK_MIDDLE = TRACK_LEFT + 40.0;
    /** Vertical position of the mouse over the slider, the third row. */
    private static final double SLIDER_Y = OptionsMenu.TOP + 2.0 * (OptionsMenu.HEIGHT + OptionsMenu.SPACING) + 7.0;

    /**
     * Private constructor.
     */
    private ValueWidgetsExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Holds a direction for some steps after its press, then releases it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param direction The direction.
     * @param steps The steps after the step of the press.
     */
    private static void hold(UiScreen screen, UiInput input, Direction direction, int steps)
    {
        input.setHeld(direction, true);
        for (int i = 0; i <= steps; i++)
        {
            screen.update(input, STEP);
        }
        input.setHeld(direction, false);
        screen.update(input, STEP);
    }

    /**
     * Plays one step with {@code confirm} pressed.
     *
     * @param screen The screen.
     * @param input The input of the game.
     */
    private static void confirm(UiScreen screen, UiInput input)
    {
        input.setConfirmPressed(true);
        screen.update(input, STEP);
        input.setConfirmPressed(false);
    }

    /**
     * Presses the mouse at the left end of the track, drags it to the middle in {@value #DRAG_STEPS} steps, then
     * releases it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     */
    private static void drag(UiScreen screen, UiInput input)
    {
        input.setPointer(TRACK_LEFT, SLIDER_Y, true, true);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        input.setPrimary(false, true, false);
        for (int i = 1; i <= DRAG_STEPS; i++)
        {
            final double x = TRACK_LEFT + (TRACK_MIDDLE - TRACK_LEFT) * i / DRAG_STEPS;
            input.setPointer(x, SLIDER_Y, true, true);
            screen.update(input, STEP);
        }
        input.setPrimary(false, false, true);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
    }

    /**
     * Plays the script on the options page, draws one frame with the slider focused, then closes the screen and
     * releases the font: every image and texture acquired is released.
     *
     * @param cache The image cache of the game, whose resources hold {@link MenuExample#FONT_IMAGE}.
     * @param textures The texture store of the render backend of the cache, for the shapes of the screen.
     * @param commands The command buffer of the frame.
     * @param audio The audio system whose music group the slider sets.
     * @return What the game did, in order: {@code <id> <value text>} for a value changed, {@code move <id>} for a move
     *         sound, {@code back} for back on the page.
     */
    public static List<String> run(ImageCache cache, TextureStore textures, CommandBuffer commands, Audio audio)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final List<String> events;
        final UiTheme theme = TitleMenu.createTheme(sheets).withMarkers(true, MARKER);
        try (UiScreen screen = new UiScreen(theme, cache, textures))
        {
            final OptionsMenu menu = new OptionsMenu(audio);
            screen.setListener(menu);
            screen.open(menu.createPage(screen, START_VOLUME));
            final UiInput input = new UiInput();

            confirm(screen, input);
            hold(screen, input, Direction.DOWN, 0);
            for (int i = 0; i < CHOICE_PRESSES; i++)
            {
                hold(screen, input, Direction.RIGHT, 0);
            }
            hold(screen, input, Direction.DOWN, 0);
            hold(screen, input, Direction.LEFT, HOLD_STEPS);
            screen.render(commands, LAYER);
            drag(screen, input);
            input.setBackPressed(true);
            screen.update(input, STEP);
            input.setBackPressed(false);
            events = menu.getEvents();
        }
        sheets.release();
        return events;
    }
}
