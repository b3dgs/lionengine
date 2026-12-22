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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.ListBox;
import com.b3dgs.lionengine.ui.ListRows;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The load page, the save slots and the listener of {@link ListExample}: a title, a {@link ListBox} of the save slots
 * of the game, four rows visible, and a return button. The slots are the rows of the list ({@link ListRows}): each
 * writes {@code SLOT <n> LEVEL <level>}, or {@code SLOT <n> EMPTY}, into the builder of the list without allocation.
 * The texts come from the game; here they are constants. The listener writes down what a game would do: a sound for a
 * selection moved, the loading of the slot activated (read from {@link ListBox#getSelected()}), or a refusal for an
 * empty slot.
 */
final class SaveSlotsMenu implements UiListener, ListRows
{
    /** Left edge of the widgets, in pixels of the frame. */
    static final int LEFT = 60;
    /** Top edge of the title, in pixels of the frame. */
    static final int TOP = 40;
    /** Width of the widgets, in pixels. */
    static final int WIDTH = 200;
    /** Height of the title, of a row of the list and of the button, in pixels. */
    static final int HEIGHT = 14;
    /** Space between two widgets, in pixels. */
    static final int SPACING = 4;
    /** Rows of the list visible at once. */
    static final int VISIBLE = 4;
    /** Top edge of the list, in pixels of the frame. */
    static final int LIST_TOP = TOP + HEIGHT + SPACING;
    /** Top edge of the return button, in pixels of the frame. */
    static final int RETURN_TOP = LIST_TOP + VISIBLE * HEIGHT + SPACING;
    /** Level reached in each save slot, {@code 0} for an empty slot. */
    private static final int[] LEVELS =
    {
        3, 0, 7, 1, 12, 0, 0, 2
    };
    /** Text before the number of a slot. */
    private static final String SLOT = "SLOT ";
    /** Text before the level of a slot. */
    private static final String LEVEL = "  LEVEL ";
    /** Text of an empty slot. */
    private static final String EMPTY = "  EMPTY";

    /** What the game did, in order. */
    private final List<String> events = new ArrayList<>();
    /** The list of the save slots. */
    private final ListBox slots = new ListBox(ListExample.SLOTS, this, HEIGHT);

    /**
     * Creates the listener and the source of the save slots.
     */
    SaveSlotsMenu()
    {
        super();
    }

    /**
     * Creates the load page: the title, the list of the save slots, focused when the page opens, and the return button.
     *
     * @param screen The screen of the page.
     * @return The page, to open.
     */
    Page createPage(UiScreen screen)
    {
        final Page page = new Page(screen);
        final Label title = new Label(ListExample.TITLE, "LOAD GAME");
        page.add(title);
        page.add(slots);
        final Button back = new Button(ListExample.RETURN, "RETURN");
        page.add(back);
        page.setWrap(false);
        slots.setScrollBar(true);
        title.setBounds(LEFT, TOP, WIDTH, HEIGHT);
        slots.setBounds(LEFT, LIST_TOP, WIDTH, VISIBLE * HEIGHT);
        back.setBounds(LEFT, RETURN_TOP, WIDTH, HEIGHT);
        return page;
    }

    /**
     * Returns what the game did.
     *
     * @return The events, in order.
     */
    List<String> getEvents()
    {
        return List.copyOf(events);
    }

    @Override
    public int size()
    {
        return LEVELS.length;
    }

    @Override
    public void get(int index, StringBuilder builder)
    {
        builder.append(SLOT).append(index + 1);
        final int level = getLevel(index);
        if (level > 0)
        {
            builder.append(LEVEL).append(level);
        }
        else
        {
            builder.append(EMPTY);
        }
    }

    @Override
    public void onFocused(Widget widget)
    {
        events.add("move " + widget.getId());
    }

    @Override
    public void onChanged(Widget widget)
    {
        events.add("select " + slots.getSelected());
    }

    @Override
    public void onActivated(Widget widget)
    {
        if (widget == slots)
        {
            final int slot = slots.getSelected();
            final int level = getLevel(slot);
            if (level > 0)
            {
                events.add("load slot " + (slot + 1) + " level " + level);
            }
            else
            {
                events.add("empty slot " + (slot + 1));
            }
        }
        else
        {
            events.add("activate " + widget.getId());
        }
    }

    @Override
    public void onBack(Page page)
    {
        events.add("back");
    }

    /**
     * Returns the level reached in a save slot.
     *
     * @param slot The index of the slot.
     * @return The level, {@code 0} for an empty slot or an index out of the slots.
     */
    private static int getLevel(int slot)
    {
        int level = 0;
        if (slot >= 0 && slot < LEVELS.length)
        {
            level = LEVELS[slot];
        }
        return level;
    }
}
