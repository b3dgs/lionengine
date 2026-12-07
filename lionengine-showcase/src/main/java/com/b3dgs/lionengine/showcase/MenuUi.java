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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.WidgetState;

/**
 * The menus of a showcase game over the {@code ui} module: the theme that gives them the look of the games, and the
 * filling of the input of a step from the actions of the game (REQ-UI-001 to REQ-UI-003, ADR-0198, ADR-0225).
 *
 * <p>
 * The look: the options in the color of the game, the chosen option in white, an option that does not apply dimmed,
 * the value of the chosen option between {@code <} and {@code >} in the color of the markers, no frame and no fill. The
 * input: the four directions held (or pressed in this step, so that a tap shorter than a step moves once), the
 * confirmation and the way back pressed in this step, and the pointer with the edges of its button. While a key is
 * captured ({@link MenuInput#isCapturing()}) the menus read nothing. The pointer always hovers: on a touch screen the
 * finger is seen only while it touches, and the option it touched stays chosen, as in the menus before {@code ui}; the
 * step where the button is released counts the pointer inside, where a finger that lifts leaves the frame, so that a
 * tap activates the option it touched. Shared by the games of the showcase; runtime thread only, allocates nothing per
 * step.
 * </p>
 *
 * @since 11.0.0
 */
public final class MenuUi
{
    /** Color of the chosen option. */
    public static final int WHITE = 0xFFFFFFFF;

    /** The mouse pointer, or the first finger. */
    private static final int POINTER = 0;

    /**
     * Creates the theme of the menus of a game.
     *
     * @param font The font of the game, with the layer of its text.
     * @param scale The scale of the text, a whole factor.
     * @param normal The color of the options not chosen.
     * @param dim The color of the options that do not apply.
     * @param marker The color of the markers around the value of the chosen option.
     * @return The theme.
     */
    public static UiTheme theme(BitmapFont font, int scale, int normal, int dim, int marker)
    {
        return new UiTheme(font).withScale(scale)
                                .withPadding(0)
                                .withTextColor(WidgetState.NORMAL, normal)
                                .withTextColor(WidgetState.FOCUSED, WHITE)
                                .withTextColor(WidgetState.PRESSED, WHITE)
                                .withTextColor(WidgetState.DISABLED, dim)
                                .withFillColor(WidgetState.FOCUSED, UiTheme.NO_FILL)
                                .withFillColor(WidgetState.PRESSED, UiTheme.NO_FILL)
                                .withMarkers(true, marker);
    }

    /**
     * Returns the distance from the top of a row of the menu to the top of its text, which the screen centers in the
     * row: the first row is placed this much above where the text of the menus before {@code ui} began, to keep their
     * lines where they were.
     *
     * @param font The font of the menu.
     * @param scale The scale of the text.
     * @param row The height of a row, in pixels.
     * @return The distance, in pixels.
     */
    public static int textOffset(BitmapFont font, int scale, int row)
    {
        return Math.floorDiv(row - font.getLineHeight() * scale, 2);
    }

    /** The input of the game. */
    private final MenuInput input;
    /** The actions of the menus. */
    private final MenuActions actions;
    /** The input of the screen, filled at each step. */
    private final UiInput ui = new UiInput();

    /**
     * Creates the filling of the input of the menus.
     *
     * @param input The input of the game, advanced at each step before the scene.
     * @param actions The actions of the menus.
     */
    public MenuUi(MenuInput input, MenuActions actions)
    {
        super();

        this.input = input;
        this.actions = actions;
    }

    /**
     * Fills the input of the step from the actions and updates a screen with it.
     *
     * @param screen The screen of the menus.
     * @param seconds The simulated time of the step, in seconds.
     * @return {@code true} if the pointer is over a widget of the screen or holds one, as {@link UiScreen#update}.
     */
    public boolean update(UiScreen screen, double seconds)
    {
        fill();
        return screen.update(ui, seconds);
    }

    /**
     * Fills the input of the step from the actions: nothing is read while a key is captured.
     */
    void fill()
    {
        final InputState state = input.getState();
        final boolean live = !input.isCapturing();
        fillKeys(state, live);
        final boolean lifted = state.wasReleased(actions.click());
        ui.setPointer(state.getPointerX(POINTER),
                      state.getPointerY(POINTER),
                      live && (state.isPointerInside(POINTER) || lifted),
                      true);
        ui.setPrimary(live && state.wasPressed(actions.click()),
                      live && state.isDown(actions.click()),
                      live && state.wasReleased(actions.click()));
    }

    /**
     * Fills the directions, the confirmation and the way back.
     *
     * @param state The input state, advanced.
     * @param live {@code false} while a key is captured.
     */
    private void fillKeys(InputState state, boolean live)
    {
        ui.setHeld(Direction.UP, live && isHeld(state, actions.up()));
        ui.setHeld(Direction.DOWN, live && isHeld(state, actions.down()));
        ui.setHeld(Direction.LEFT, live && isHeld(state, actions.left()));
        ui.setHeld(Direction.RIGHT, live && isHeld(state, actions.right()));
        ui.setConfirmPressed(live && state.wasPressed(actions.confirm()));
        ui.setBackPressed(live && state.wasPressed(actions.back()));
    }

    /**
     * Tells whether a direction is held, or was pressed in this step: a tap shorter than a step still moves once.
     *
     * @param state The input state, advanced.
     * @param action The action of the direction.
     * @return {@code true} if down or pressed.
     */
    private static boolean isHeld(InputState state, Action action)
    {
        return state.isDown(action) || state.wasPressed(action);
    }

    /**
     * Tells whether the last step asked to activate the option chosen: {@code confirm} pressed, or the button of the
     * pointer released. A game that reads the side of the press of a stepped option ({@link MenuSteps}) tells the
     * confirmation and the click, which act, from the arrows, which change the value.
     *
     * @return {@code true} if the step confirmed or clicked.
     */
    public boolean isActivation()
    {
        return ui.isConfirmPressed() || ui.isPrimaryReleased();
    }

    /**
     * Returns the input of the screen, to read what the last step was given.
     *
     * @return The input.
     */
    UiInput getInput()
    {
        return ui;
    }
}
