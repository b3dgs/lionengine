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
package com.b3dgs.lionengine.showcase.rally;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * The menu: the title, the options and a help line.
 *
 * <p>
 * The arrows choose an option and change its value, {@code ENTER} activates it, {@code ESCAPE} quits; the mouse
 * chooses the option under the pointer and a click activates it, or changes its value to the next one. A key option
 * waits for the next key pressed ({@code ESCAPE} cancels). An option that does not apply to the current settings is
 * dimmed and skipped. Display changes are requested at once, so the window changes while the menu is open.
 * </p>
 */
final class MenuScene implements Scene
{
    /**
     * The options of the menu, in their order on screen: the value of each one, what changing it does, and when it
     * applies. The label of an option is its name, with spaces for the underscores.
     */
    enum Option
    {
        /** Who plays. */
        MODE(c -> Settings.label(c.getSettings().getMode()), (c, s) -> c.getSettings().cycleMode(s)),
        /** Skill of the computer, only against it. */
        DIFFICULTY(c -> Settings.label(c.getSettings().getDifficulty()),
                   (c, s) -> c.getSettings().cycleDifficulty(s),
                   c -> c.getSettings().getMode() == Settings.Mode.VS_CPU),
        /** Game speed. */
        SPEED(c -> Settings.label(c.getSettings().getSpeed()), (c, s) -> c.getSettings().cycleSpeed(s)),
        /** Motion of the paddles of the players. */
        PADDLE(c -> Settings.label(c.getSettings().getMotion()), (c, s) -> c.getSettings().cycleMotion(s)),
        /** Paddle length, or the shrink mode. */
        LENGTH(c -> Settings.label(c.getSettings().getLength()), (c, s) -> c.getSettings().cycleLength(s)),
        /** View of the court; the keys of the keyboard player follow it. */
        VIEW(c -> Settings.label(c.getSettings().getView()), (c, s) ->
        {
            c.getSettings().rotate();
            c.getControls().apply(c.getSettings());
        }),
        /** Window, full window or full screen. */
        DISPLAY(c -> c.getDisplay().getScreenLabel(), (c, s) -> c.getDisplay().cycleScreen(s)),
        /** Window size, or display mode in full screen. */
        RESOLUTION(c -> c.getDisplay().getResolutionLabel(),
                   (c, s) -> c.getDisplay().cycleResolution(s),
                   c -> c.getDisplay().hasResolution()),
        /** Key moving the paddle up, in the horizontal view. */
        KEY_UP(Settings.KEY_UP),
        /** Key moving the paddle down, in the horizontal view. */
        KEY_DOWN(Settings.KEY_DOWN),
        /** Key moving the paddle left, in the vertical view. */
        KEY_LEFT(Settings.KEY_LEFT),
        /** Key moving the paddle right, in the vertical view. */
        KEY_RIGHT(Settings.KEY_RIGHT),
        /** Key serving the ball. */
        KEY_SERVE(Settings.KEY_SERVE),
        /** Starts a match. */
        PLAY(NO_SLOT),
        /** Quits the game. */
        QUIT(NO_SLOT);

        /** Label shown in the menu. */
        private final String label = name().replace('_', ' ');
        /** Value shown in the menu. */
        private final Function<Context, String> value;
        /** Change of the value by a step. */
        private final BiConsumer<Context, Integer> change;
        /** Whether the option applies with the current settings. */
        private final Predicate<Context> active;
        /** Key slot, {@link #NO_SLOT} if the option is not a key. */
        private final int slot;

        /**
         * Creates an option that always applies.
         *
         * @param value The value shown in the menu.
         * @param change The change of the value by a step.
         */
        Option(Function<Context, String> value, BiConsumer<Context, Integer> change)
        {
            this(value, change, c -> true);
        }

        /**
         * Creates an option with a value.
         *
         * @param value The value shown in the menu.
         * @param change The change of the value by a step.
         * @param active Whether the option applies with the current settings.
         */
        Option(Function<Context, String> value, BiConsumer<Context, Integer> change, Predicate<Context> active)
        {
            this.value = value;
            this.change = change;
            this.active = active;
            slot = NO_SLOT;
        }

        /**
         * Creates a key option, or an option that only acts.
         *
         * @param slot The key slot, {@link #NO_SLOT} for an option that only acts.
         */
        Option(int slot)
        {
            value = NO_VALUE;
            change = NO_CHANGE;
            active = c -> true;
            this.slot = slot;
        }

        /**
         * Returns the label shown in the menu.
         *
         * @return The label.
         */
        String getLabel()
        {
            return label;
        }

        /**
         * Returns the value shown in the menu.
         *
         * @param context The context of the game.
         * @return The value, empty for an option that only acts.
         */
        String getValue(Context context)
        {
            return isKey() ? context.getSettings().getKeyLabel(slot) : value.apply(context);
        }

        /**
         * Changes the value.
         *
         * @param context The context of the game.
         * @param step {@code 1} for the next value, {@code -1} for the previous one.
         */
        void change(Context context, int step)
        {
            change.accept(context, Integer.valueOf(step));
        }

        /**
         * Tells whether the option applies with the current settings.
         *
         * @param context The context of the game.
         * @return {@code true} if active.
         */
        boolean isActive(Context context)
        {
            return active.test(context);
        }

        /**
         * Tells whether the option is a key, bound by pressing it.
         *
         * @return {@code true} for a key.
         */
        boolean isKey()
        {
            return slot != NO_SLOT;
        }

        /**
         * Returns the key slot of a key option.
         *
         * @return The slot.
         */
        int getSlot()
        {
            return slot;
        }
    }

    /** No key slot. */
    private static final int NO_SLOT = -1;
    /** Value of an option that only acts, or of a key option before its key is read. */
    private static final Function<Context, String> NO_VALUE = c -> "";
    /** Change of an option without value. */
    private static final BiConsumer<Context, Integer> NO_CHANGE = (c, s) ->
    {
        // An option without value acts when activated instead.
    };
    /** Options, in their order on screen. */
    private static final Option[] OPTIONS = Option.values();
    /** Title, first part. */
    private static final String TITLE_START = "NEON ";
    /** Title, second part. */
    private static final String TITLE_END = "RALLY";
    /** Subtitle. */
    private static final String SUBTITLE = "A LIONENGINE SHOWCASE";
    /** Help line. */
    private static final String HELP = "ARROWS OR MOUSE: CHOOSE   ENTER OR CLICK: SELECT   ESC: QUIT";
    /** Start of the help line while a key is captured. */
    private static final String CAPTURE_START = "PRESS THE NEW KEY FOR ";
    /** End of the help line while a key is captured. */
    private static final String CAPTURE_END = "  -  ESC: CANCEL";
    /** Value shown while a key is captured. */
    private static final String WAITING = "...";
    /** Marker before the value of the chosen option. */
    private static final String BEFORE = "<";
    /** Marker after the value of the chosen option. */
    private static final String AFTER = ">";
    /** Scale of the title. */
    private static final int TITLE_SCALE = 5;
    /** Top of the title. */
    private static final int TITLE_Y = 14;
    /** Top of the subtitle. */
    private static final int SUBTITLE_Y = 60;
    /** Top of the first option. */
    private static final int FIRST_Y = 76;
    /** Height of an option row. */
    private static final int ROW = 17;
    /** Left edge of the labels. */
    private static final int LABEL_X = 136;
    /** Right edge of the values. */
    private static final int VALUE_X = 504;
    /** Distance from a value to its markers. */
    private static final int MARKER_GAP = 10;
    /** Top of the help line. */
    private static final int HELP_Y = 344;
    /** Color of player 1, the first part of the title and the markers. */
    private static final int CYAN = 0xFF2DE2E6;
    /** Color of player 2, the second part of the title. */
    private static final int MAGENTA = 0xFFFF3F9E;
    /** Color of the chosen option. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Color of the other options. */
    private static final int LAVENDER = 0xFFB4AADC;
    /** Color of an option that does not apply. */
    private static final int DIM = 0xFF5A5478;

    /** Context of the game. */
    private final Context context;
    /** Index of the chosen option. */
    private int selected = Option.PLAY.ordinal();
    /** Help line while a key is captured. */
    private String capturePrompt = HELP;

    /**
     * Creates the menu.
     *
     * @param context The context of the game.
     */
    MenuScene(Context context)
    {
        this.context = context;
    }

    @Override
    public void enter()
    {
        context.getCourt().setView(context.getSettings().getView());
    }

    @Override
    public void update(double stepSeconds)
    {
        final Controls controls = context.getControls();
        if (controls.isCapturing())
        {
            capture(controls);
        }
        else
        {
            hover(controls);
            navigate(controls);
        }
    }

    /**
     * Binds the key pressed at this step, if any, to the chosen key option.
     *
     * @param controls The input.
     */
    private void capture(Controls controls)
    {
        final int code = controls.pollCapture();
        if (code != Controls.NONE)
        {
            if (code != Key.ESCAPE)
            {
                context.getSettings().setKey(OPTIONS[selected].getSlot(), code);
            }
            controls.stopCapture(context.getSettings());
            context.getSounds().playMenu();
        }
    }

    /**
     * Chooses the option under the mouse pointer when the pointer moves.
     *
     * @param controls The input.
     */
    private void hover(Controls controls)
    {
        final int row = getRow(controls);
        if (controls.hasPointerMoved() && row != selected && row >= 0 && OPTIONS[row].isActive(context))
        {
            selected = row;
            context.getSounds().playMenu();
        }
    }

    /**
     * Returns the option row under the mouse pointer.
     *
     * @param controls The input.
     * @return The row, {@code -1} if none.
     */
    private static int getRow(Controls controls)
    {
        final int row = (int) Math.floor((controls.getPointerY() - FIRST_Y) / ROW);
        final boolean inside = controls.getPointerX() >= LABEL_X && controls.getPointerX() <= VALUE_X;
        return inside && row >= 0 && row < OPTIONS.length ? row : -1;
    }

    /**
     * Applies the menu actions of this step.
     *
     * @param controls The input.
     */
    private void navigate(Controls controls)
    {
        if (controls.wasPressed(Controls.UP))
        {
            move(-1);
        }
        else if (controls.wasPressed(Controls.DOWN))
        {
            move(1);
        }
        else if (controls.wasPressed(Controls.LEFT))
        {
            change(-1);
        }
        else if (controls.wasPressed(Controls.RIGHT))
        {
            change(1);
        }
        else if (controls.wasPressed(Controls.CONFIRM) || isClicked(controls))
        {
            activate();
        }
        else if (controls.wasPressed(Controls.BACK))
        {
            context.quit();
        }
    }

    /**
     * Tells whether the chosen option was clicked.
     *
     * @param controls The input.
     * @return {@code true} on a click on the chosen option.
     */
    private boolean isClicked(Controls controls)
    {
        return controls.wasPressed(Controls.CLICK) && getRow(controls) == selected;
    }

    /**
     * Chooses the next active option in a direction.
     *
     * @param step {@code 1} for the next option, {@code -1} for the previous one.
     */
    private void move(int step)
    {
        do
        {
            selected = Math.floorMod(selected + step, OPTIONS.length);
        }
        while (!OPTIONS[selected].isActive(context));
        context.getSounds().playMenu();
    }

    /**
     * Changes the value of the chosen option.
     *
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     */
    private void change(int step)
    {
        OPTIONS[selected].change(context, step);
        context.getSounds().playMenu();
    }

    /**
     * Activates the chosen option: starts a match, quits, waits for a key, or changes the value to the next one.
     */
    private void activate()
    {
        final Option option = OPTIONS[selected];
        if (option == Option.PLAY)
        {
            context.showMatch();
        }
        else if (option == Option.QUIT)
        {
            context.quit();
        }
        else if (option.isKey())
        {
            capturePrompt = CAPTURE_START + option.getLabel() + CAPTURE_END;
            context.getControls().startCapture();
        }
        else
        {
            option.change(context, 1);
        }
        context.getSounds().playMenu();
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        context.getCourt().drawBackground(alpha);
        final Text text = context.getText();
        final int titleWidth = Text.width(TITLE_START + TITLE_END, TITLE_SCALE);
        final double titleX = (Game.WIDTH - titleWidth) / 2.0;
        text.draw(TITLE_START, titleX, TITLE_Y, TITLE_SCALE, CYAN);
        text.draw(TITLE_END, titleX + TITLE_START.length() * Text.ADVANCE * TITLE_SCALE, TITLE_Y, TITLE_SCALE, MAGENTA);
        text.drawCentered(SUBTITLE, Game.WIDTH / 2.0, SUBTITLE_Y, 1, LAVENDER);
        for (int i = 0; i < OPTIONS.length; i++)
        {
            renderOption(text, i);
        }
        final boolean capturing = context.getControls().isCapturing();
        text.drawCentered(capturing ? capturePrompt : HELP, Game.WIDTH / 2.0, HELP_Y, 1, capturing ? CYAN : LAVENDER);
    }

    /**
     * Draws an option row: its label on the left, its value on the right, with markers when chosen.
     *
     * @param text The text drawer.
     * @param index The option index.
     */
    private void renderOption(Text text, int index)
    {
        final Option option = OPTIONS[index];
        final boolean chosen = index == selected;
        final int color = getColor(option, chosen);
        final int y = FIRST_Y + index * ROW;
        text.draw(option.getLabel(), LABEL_X, y, 2, color);
        String value = option.getValue(context);
        if (chosen && option.isKey() && context.getControls().isCapturing())
        {
            value = WAITING;
        }
        text.drawRight(value, VALUE_X, y, 2, color);
        if (chosen)
        {
            final int left = VALUE_X - Text.width(value, 2) - MARKER_GAP - Text.width(BEFORE, 2);
            text.draw(BEFORE, left, y, 2, CYAN);
            text.draw(AFTER, (double) VALUE_X + MARKER_GAP, y, 2, CYAN);
        }
    }

    /**
     * Returns the color of an option.
     *
     * @param option The option.
     * @param chosen {@code true} if it is the chosen one.
     * @return The color.
     */
    private int getColor(Option option, boolean chosen)
    {
        final int color;
        if (!option.isActive(context))
        {
            color = DIM;
        }
        else if (chosen)
        {
            color = WHITE;
        }
        else
        {
            color = LAVENDER;
        }
        return color;
    }

    @Override
    public void exit()
    {
        // The menu holds nothing of its own: the images belong to the context.
    }

    @Override
    public void dispose()
    {
        // Nothing to release.
    }
}
