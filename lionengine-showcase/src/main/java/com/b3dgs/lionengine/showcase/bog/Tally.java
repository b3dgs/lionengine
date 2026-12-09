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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.ui.ImageButton;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;

/**
 * The resources bar on the top bar, widgets of the panel's screen (ADR-0272, "Panel"; ADR-0284 decision 1, ADR-0285):
 * the gold, wood and food icons of a side with its gold, its wood and its food used over provided, and the time of
 * the match on the right; in a demo, a second group for the other side (batch 5). Each icon has its tooltip. A text is
 * written again only when its value changed, in a builder kept by the bar, so that a step allocates nothing.
 */
final class Tally
{
    /** The gold. */
    static final int GOLD = 0;
    /** The wood. */
    static final int WOOD = 1;
    /** The food. */
    static final int FOOD = 2;
    /** Groups of the bar: the side of the player, the other side in a demo. */
    static final int GROUPS = 2;
    /** Left of the first icon, in pixels of the frame. */
    static final int LEFT = Lens.X + 4;
    /** Space from an icon to the next one, in pixels. */
    static final int STEP = 64;
    /** Space from a group to the next one, in pixels. */
    static final int GROUP = 208;
    /** Top of the icons and the texts, in pixels. */
    static final int TOP = 1;
    /** Space from an icon to its text, in pixels. */
    private static final int GAP = 13;
    /** Width of a text, in pixels. */
    private static final int TEXT_WIDTH = STEP - GAP - 2;
    /** Width of the time, in pixels. */
    private static final int TIME_WIDTH = 80;
    /** Right of the time, in pixels. */
    private static final int TIME_RIGHT = Game.WIDTH - 4;
    /** Height of a text, in pixels. */
    private static final int HEIGHT = 10;
    /** Seconds in a minute. */
    private static final int MINUTE = 60;
    /** Below ten. */
    private static final int TEN = 10;
    /** The separator of the food. */
    private static final String OVER = " / ";
    /** The keys of the tooltips of the icons, by resource. */
    private static final String[] TIPS =
    {
        "hud.gold", "hud.wood", "hud.food"
    };

    /** The icons, by group and resource. */
    private final ImageButton[] icons = new ImageButton[GROUPS * TIPS.length];
    /** The texts, by group and resource. */
    private final Label[] texts = new Label[GROUPS * TIPS.length];
    /** The lines of the texts, by group and resource. */
    private final StringBuilder[] lines = new StringBuilder[GROUPS * TIPS.length];
    /** The values written, by group and resource: gold, wood, food used and provided packed. */
    private final long[] written = new long[GROUPS * TIPS.length];
    /** The time. */
    private final Label time;
    /** The line of the time. */
    private final StringBuilder clock = new StringBuilder();
    /** The seconds written. */
    private int seconds = -1;

    /**
     * Adds the widgets of the bar to a page of the panel's screen.
     *
     * @param page The page.
     * @param strings The texts of the game.
     */
    Tally(Page page, GameStrings strings)
    {
        for (int group = 0; group < GROUPS; group++)
        {
            for (int resource = 0; resource < TIPS.length; resource++)
            {
                final int index = group * TIPS.length + resource;
                final int left = LEFT + group * GROUP + resource * STEP;
                icons[index] = new ImageButton("tally" + index, "");
                icons[index].setIcon(Looks.resourceIcon(resource));
                icons[index].setTooltip(strings.get(TIPS[resource]));
                icons[index].setBounds(left, TOP, Looks.RESOURCE, Looks.RESOURCE);
                page.add(icons[index]);
                lines[index] = new StringBuilder();
                texts[index] = new Label("count" + index, lines[index]);
                texts[index].setBounds(left + GAP, TOP, TEXT_WIDTH, HEIGHT);
                page.add(texts[index]);
                written[index] = -1L;
            }
        }
        time = new Label("time", "");
        time.setValueText(clock);
        time.setTooltip(strings.get("hud.time"));
        time.setBounds(TIME_RIGHT - TIME_WIDTH, TOP, TIME_WIDTH, HEIGHT);
        page.add(time);
    }

    /**
     * Shows the resources of the sides and the time of the match.
     *
     * @param first The side of the player.
     * @param second The other side in a demo, {@code null} for none: its group is hidden.
     * @param match The time of the match, in seconds.
     */
    void show(Side first, Side second, double match)
    {
        write(0, first);
        for (int resource = 0; resource < TIPS.length; resource++)
        {
            icons[TIPS.length + resource].setVisible(second != null);
            texts[TIPS.length + resource].setVisible(second != null);
        }
        if (second != null)
        {
            write(1, second);
        }
        final int now = (int) match;
        if (now != seconds)
        {
            seconds = now;
            clock.setLength(0);
            clock.append(now / MINUTE).append(':');
            if (now % MINUTE < TEN)
            {
                clock.append('0');
            }
            clock.append(now % MINUTE);
        }
    }

    /**
     * Writes the texts of a group, those whose value changed.
     *
     * @param group The group.
     * @param side The side shown.
     */
    private void write(int group, Side side)
    {
        final int first = group * TIPS.length;
        if (written[first + GOLD] != side.getGold())
        {
            written[first + GOLD] = side.getGold();
            lines[first + GOLD].setLength(0);
            lines[first + GOLD].append(side.getGold());
        }
        if (written[first + WOOD] != side.getWood())
        {
            written[first + WOOD] = side.getWood();
            lines[first + WOOD].setLength(0);
            lines[first + WOOD].append(side.getWood());
        }
        final long food = ((long) side.getFoodUsed() << Integer.SIZE) | side.getFoodProvided();
        if (written[first + FOOD] != food)
        {
            written[first + FOOD] = food;
            lines[first + FOOD].setLength(0);
            lines[first + FOOD].append(side.getFoodUsed()).append(OVER).append(side.getFoodProvided());
        }
    }

    /**
     * Returns a text of the bar.
     *
     * @param group The group: {@code 0} for the side of the player.
     * @param resource {@link #GOLD}, {@link #WOOD} or {@link #FOOD}.
     * @return The text.
     */
    CharSequence getText(int group, int resource)
    {
        return lines[group * TIPS.length + resource];
    }

    /**
     * Tells whether a group is shown.
     *
     * @param group The group.
     * @return {@code true} if shown.
     */
    boolean isShown(int group)
    {
        return texts[group * TIPS.length].isVisible();
    }

    /**
     * Returns the time shown.
     *
     * @return The time, minutes and seconds.
     */
    CharSequence getTime()
    {
        return clock;
    }
}
