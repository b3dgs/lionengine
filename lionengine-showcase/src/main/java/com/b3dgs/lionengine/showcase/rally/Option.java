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

/**
 * The options of the menu, in their order on screen: the value of each one and what changing it does.
 */
enum Option
{
    /** Who plays. */
    MODE("MODE")
    {
        @Override
        String getValue(Context context)
        {
            return context.getSettings().getMode().getLabel();
        }

        @Override
        void change(Context context, int step)
        {
            context.getSettings().cycleMode(step);
        }
    },
    /** Skill of the computer, only against it. */
    DIFFICULTY("DIFFICULTY")
    {
        @Override
        String getValue(Context context)
        {
            return context.getSettings().getDifficulty().getLabel();
        }

        @Override
        void change(Context context, int step)
        {
            context.getSettings().cycleDifficulty(step);
        }

        @Override
        boolean isActive(Context context)
        {
            return context.getSettings().getMode() == Mode.CPU;
        }
    },
    /** Game speed. */
    SPEED("SPEED")
    {
        @Override
        String getValue(Context context)
        {
            return context.getSettings().getSpeed().getLabel();
        }

        @Override
        void change(Context context, int step)
        {
            context.getSettings().cycleSpeed(step);
        }
    },
    /** View of the court; the keys of the keyboard player follow it. */
    VIEW("VIEW")
    {
        @Override
        String getValue(Context context)
        {
            return context.getSettings().getView().getLabel();
        }

        @Override
        void change(Context context, int step)
        {
            context.getSettings().rotate();
            context.getControls().apply(context.getSettings());
        }
    },
    /** Window, full window or full screen. */
    DISPLAY("DISPLAY")
    {
        @Override
        String getValue(Context context)
        {
            return context.getDisplay().getScreenLabel();
        }

        @Override
        void change(Context context, int step)
        {
            context.getDisplay().cycleScreen(step);
        }
    },
    /** Window size, or display mode in full screen. */
    RESOLUTION("RESOLUTION")
    {
        @Override
        String getValue(Context context)
        {
            return context.getDisplay().getResolutionLabel();
        }

        @Override
        void change(Context context, int step)
        {
            context.getDisplay().cycleResolution(step);
        }

        @Override
        boolean isActive(Context context)
        {
            return context.getDisplay().hasResolution();
        }
    },
    /** Key moving the paddle up, in the horizontal view. */
    KEY_UP("KEY UP", Settings.KEY_UP),
    /** Key moving the paddle down, in the horizontal view. */
    KEY_DOWN("KEY DOWN", Settings.KEY_DOWN),
    /** Key moving the paddle left, in the vertical view. */
    KEY_LEFT("KEY LEFT", Settings.KEY_LEFT),
    /** Key moving the paddle right, in the vertical view. */
    KEY_RIGHT("KEY RIGHT", Settings.KEY_RIGHT),
    /** Key serving the ball. */
    KEY_SERVE("KEY SERVE", Settings.KEY_SERVE),
    /** Starts a match. */
    PLAY("PLAY"),
    /** Quits the game. */
    QUIT("QUIT");

    /** No key slot. */
    private static final int NO_SLOT = -1;
    /** Empty value, of the options that only act. */
    private static final String NO_VALUE = "";

    /** Label shown in the menu. */
    private final String label;
    /** Key slot, {@link #NO_SLOT} if the option is not a key. */
    private final int slot;

    /**
     * Creates an option that is not a key.
     *
     * @param label The label shown in the menu.
     */
    Option(String label)
    {
        this(label, NO_SLOT);
    }

    /**
     * Creates an option.
     *
     * @param label The label shown in the menu.
     * @param slot The key slot, {@link #NO_SLOT} if the option is not a key.
     */
    Option(String label, int slot)
    {
        this.label = label;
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
     * Returns the key slot of a key option.
     *
     * @return The slot, negative if the option is not a key.
     */
    int getSlot()
    {
        return slot;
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
     * Returns the value shown in the menu.
     *
     * @param context The context of the game.
     * @return The value, empty for an option that only acts.
     */
    String getValue(Context context)
    {
        final String value;
        if (isKey())
        {
            value = context.getSettings().getKeyLabel(slot);
        }
        else
        {
            value = NO_VALUE;
        }
        return value;
    }

    /**
     * Changes the value; options without value do nothing.
     *
     * @param context The context of the game.
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     */
    void change(Context context, int step)
    {
        // An option without value acts when activated instead.
    }

    /**
     * Tells whether the option can be chosen with the current settings.
     *
     * @param context The context of the game.
     * @return {@code true} if active.
     */
    boolean isActive(Context context)
    {
        return true;
    }
}
