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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.ui.Icon;
import com.b3dgs.lionengine.ui.NineSlice;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.WidgetState;

/**
 * The looks of the panel (real-time-strategy.md, "Display"; ADR-0285): the themes of its three screens, all with the
 * font of the game, and the icons of its commands, units, buildings, mine and resources, each one a constant so that
 * changing the panel allocates nothing.
 *
 * <p>
 * The <b>frame</b> theme draws the bands of the top bar and of the panel with the nine-slice frame of dark stone and
 * bone ({@link #FRAME}, borders of {@value #FRAME_BORDER} pixels). The <b>card</b> theme of the selection area and the
 * resources bar draws no image: texts in bone, a light fill under a widget hovered or pressed, the gauges on a dark
 * back. The <b>deck</b> theme of the commands draws the four looks of the buttons (normal, focused, pressed, disabled,
 * borders of {@value #BUTTON_BORDER}), the key hints in amber and the tooltips in the frame. Every image is one of the
 * packed images of the {@link Assets}.
 * </p>
 */
final class Looks
{
    /** The frame of the bands and of the tooltips. */
    static final ResourceKey FRAME = new ResourceKey("images/frame.png");
    /** The icons of the commands, the units, the buildings and the mine, {@value #ICON} pixels each. */
    static final ResourceKey COMMANDS = new ResourceKey("images/commands.png");
    /** The small icons of the units, {@value #BADGE} pixels each. */
    static final ResourceKey BADGES = new ResourceKey("images/badges.png");
    /** The icons of the resources, {@value #RESOURCE} pixels each. */
    static final ResourceKey RESOURCES = new ResourceKey("images/icons.png");
    /** The looks of the buttons: normal, focused, pressed, disabled. */
    static final ResourceKey[] BUTTONS =
    {
        new ResourceKey("images/button_normal.png"),
        new ResourceKey("images/button_focused.png"),
        new ResourceKey("images/button_pressed.png"),
        new ResourceKey("images/button_disabled.png")
    };
    /** Side of an icon of the commands, in pixels. */
    static final int ICON = 28;
    /** Side of a small icon of a unit, in pixels. */
    static final int BADGE = 16;
    /** Side of an icon of a resource, in pixels. */
    static final int RESOURCE = 10;
    /** Border of the frame, in pixels. */
    static final int FRAME_BORDER = 3;
    /** Border of the looks of the buttons, in pixels. */
    static final int BUTTON_BORDER = 4;
    /** Padding of the buttons: the key hint stands this far inside their bottom-right corner. */
    static final int DECK_PADDING = 3;
    /** Color of the texts. */
    static final int TEXT = 0xFFE6DDC4;
    /** Color of the texts of a widget hovered or pressed. */
    static final int BRIGHT = 0xFFFFFFFF;
    /** Color of the texts of a widget disabled. */
    static final int DIM = 0xFF8A8478;
    /** Color of the key hints. */
    static final int HINT = 0xFFF0C050;
    /** Fill under a widget of the card hovered. */
    static final int HOVER = 0x30FFFFFF;
    /** Fill under a widget of the card pressed. */
    static final int PRESS = 0x50FFFFFF;
    /** Back of the gauges. */
    static final int GAUGE_BACK = 0xFF101010;
    /** Fill of the gauge of a construction or a training: a dim amber under its text. */
    static final int PROGRESS = 0xFF9C7428;
    /** Fill of the tooltips of the card. */
    static final int TOOLTIP = 0xE8141218;
    /** Rank of the icon of the move. */
    static final int MOVE = 0;
    /** Rank of the icon of the stop. */
    static final int STOP = 1;
    /** Rank of the icon of the attack. */
    static final int ATTACK = 2;
    /** Rank of the icon of the attack-move. */
    static final int ATTACK_MOVE = 3;
    /** Rank of the icon of the gather. */
    static final int GATHER = 4;
    /** Rank of the icon of the return. */
    static final int RETURN = 5;
    /** Rank of the icon of the build page. */
    static final int BUILD = 6;
    /** Rank of the icon of the back. */
    static final int BACK = 7;
    /** Rank of the icon of the cancel. */
    static final int CANCEL = 8;
    /** Rank of the icon of the first kind, the others following in the order of {@link Kind}. */
    private static final int FIRST_KIND = 9;
    /** Rank of the icon of the mine. */
    private static final int MINE = FIRST_KIND + Kind.values().length;
    /** Resources with an icon: gold, wood, food. */
    private static final int RESOURCE_COUNT = 3;
    /** Icons a row of the image of the commands. */
    private static final int COLUMNS = 8;
    /** The icons of the commands, by rank. */
    private static final Icon[] ICONS = new Icon[MINE + 1];
    /** The small icons of the units, by the ordinal of their kind. */
    private static final Icon[] SMALL = new Icon[Kind.values().length];
    /** The icons of the resources: gold, wood, food. */
    private static final Icon[] RESOURCE_ICONS = new Icon[RESOURCE_COUNT];

    static
    {
        for (int rank = 0; rank < ICONS.length; rank++)
        {
            ICONS[rank] = new Icon(COMMANDS, rank % COLUMNS * ICON, rank / COLUMNS * ICON, ICON, ICON);
        }
        for (final Kind kind : Kind.values())
        {
            if (kind.isUnit())
            {
                SMALL[kind.ordinal()] = new Icon(BADGES, kind.ordinal() * BADGE, 0, BADGE, BADGE);
            }
        }
        for (int index = 0; index < RESOURCE_ICONS.length; index++)
        {
            RESOURCE_ICONS[index] = new Icon(RESOURCES, index * RESOURCE, 0, RESOURCE, RESOURCE);
        }
    }

    /**
     * Returns the icon of a command.
     *
     * @param rank The rank of the command: {@link #MOVE} to {@link #CANCEL}.
     * @return The icon.
     */
    static Icon command(int rank)
    {
        return ICONS[rank];
    }

    /**
     * Returns the icon of a unit or a building.
     *
     * @param kind The kind.
     * @return The icon.
     */
    static Icon of(Kind kind)
    {
        return ICONS[FIRST_KIND + kind.ordinal()];
    }

    /**
     * Returns the icon of a mine.
     *
     * @return The icon.
     */
    static Icon mine()
    {
        return ICONS[MINE];
    }

    /**
     * Returns the small icon of a unit.
     *
     * @param kind The unit.
     * @return The icon.
     */
    static Icon small(Kind kind)
    {
        return SMALL[kind.ordinal()];
    }

    /**
     * Returns the icon of a resource.
     *
     * @param index {@link Tally#GOLD}, {@link Tally#WOOD} or {@link Tally#FOOD}.
     * @return The icon.
     */
    static Icon resourceIcon(int index)
    {
        return RESOURCE_ICONS[index];
    }

    /**
     * Creates the theme of the frame.
     *
     * @param font The font of the game.
     * @return The theme.
     */
    static UiTheme frameTheme(BitmapFont font)
    {
        return new UiTheme(font).withPadding(0).withImage(WidgetState.NORMAL, slice());
    }

    /**
     * Creates the theme of the selection area and the resources bar.
     *
     * @param font The font of the game.
     * @return The theme.
     */
    static UiTheme cardTheme(BitmapFont font)
    {
        return texts(new UiTheme(font)).withPadding(0)
                                        .withFillColor(WidgetState.FOCUSED, HOVER)
                                        .withFillColor(WidgetState.PRESSED, PRESS)
                                        .withGaugeColors(GAUGE_BACK, Paint.GREEN)
                                        .withTooltipColor(TOOLTIP);
    }

    /**
     * Creates the theme of the commands.
     *
     * @param font The font of the game.
     * @return The theme.
     */
    static UiTheme deckTheme(BitmapFont font)
    {
        final WidgetState[] states =
        {
            WidgetState.NORMAL, WidgetState.FOCUSED, WidgetState.PRESSED, WidgetState.DISABLED
        };
        UiTheme theme = texts(new UiTheme(font)).withPadding(DECK_PADDING)
                                                 .withHintColor(HINT)
                                                 .withTooltipImage(slice());
        for (int i = 0; i < states.length; i++)
        {
            final int border = BUTTON_BORDER;
            final NineSlice look = new NineSlice(BUTTONS[i], border, border, border, border);
            theme = theme.withImage(states[i], look);
        }
        return theme;
    }

    /**
     * Sets the colors of the texts of a theme.
     *
     * @param theme The theme.
     * @return The theme with the colors.
     */
    private static UiTheme texts(UiTheme theme)
    {
        return theme.withTextColor(WidgetState.NORMAL, TEXT)
                    .withTextColor(WidgetState.FOCUSED, BRIGHT)
                    .withTextColor(WidgetState.PRESSED, BRIGHT)
                    .withTextColor(WidgetState.DISABLED, DIM);
    }

    /**
     * Returns the nine-slice of the frame.
     *
     * @return The nine-slice.
     */
    private static NineSlice slice()
    {
        return new NineSlice(FRAME, FRAME_BORDER, FRAME_BORDER, FRAME_BORDER, FRAME_BORDER);
    }

    /**
     * Private constructor.
     */
    private Looks()
    {
        throw new UnsupportedOperationException();
    }
}
