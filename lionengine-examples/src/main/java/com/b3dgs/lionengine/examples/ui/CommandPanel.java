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
import java.util.Locale;

import com.b3dgs.lionengine.ui.Icon;
import com.b3dgs.lionengine.ui.ImageButton;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The pages and the listener of the command panel of {@link CommandPanelExample}: a page of nine commands of a worker
 * in a grid of 3 by 3 image buttons, the return and repair commands disabled, the build command opening a page of
 * three buildings and a back button. Each command has its icon in the sheet {@link CommandPanelExample#ICONS}, its key
 * hint, its shortcut code (the character code of its key) and its tooltip. The listener writes down what a game would
 * do with each event, and closes the build page on its back button.
 */
final class CommandPanel implements UiListener
{
    /** Left edge of the grid, in pixels of the frame. */
    static final int LEFT = 200;
    /** Top edge of the grid, in pixels of the frame. */
    static final int TOP = 60;
    /** Size of a command button, in pixels. */
    static final int SIZE = 32;
    /** Space between two buttons, in pixels. */
    static final int SPACING = 6;
    /** Columns of the grid. */
    static final int COLUMNS = 3;
    /** Shortcut code of the back button: the code of the escape key. */
    static final int ESCAPE = 27;

    /** Icons in a row of the sheet. */
    private static final int SHEET_COLUMNS = 4;
    /** Key of the town hall and of the hold command, on two pages. */
    private static final String KEY_H = "H";
    /** Prefix of the event of a command. */
    private static final String COMMAND = "command ";

    /**
     * Returns the icon of a rank of the sheet.
     *
     * @param rank The rank of the icon, row by row from the top-left.
     * @return The icon.
     */
    private static Icon icon(int rank)
    {
        final int size = CommandPanelExample.ICON_SIZE;
        return new Icon(CommandPanelExample.ICONS,
                        rank % SHEET_COLUMNS * size,
                        rank / SHEET_COLUMNS * size,
                        size,
                        size);
    }

    /**
     * Places the widgets of a page in a grid of {@value #COLUMNS} columns, row by row.
     *
     * @param page The page.
     */
    private static void grid(Page page)
    {
        final List<Widget> widgets = page.getWidgets();
        final int count = widgets.size();
        final int cell = SIZE + SPACING;
        for (int i = 0; i < count; i++)
        {
            final int x = LEFT + i % COLUMNS * cell;
            final int y = TOP + i / COLUMNS * cell;
            widgets.get(i).setBounds(x, y, SIZE, SIZE);
        }
    }

    /** The screen of the panel. */
    private final UiScreen screen;
    /** What the game did, in order. */
    private final List<String> events = new ArrayList<>();
    /** The rank of the next icon of the sheet. */
    private int next;

    /**
     * Creates the listener of a screen.
     *
     * @param screen The screen of the panel.
     */
    CommandPanel(UiScreen screen)
    {
        super();

        this.screen = screen;
    }

    /**
     * Creates the build page, then the page of the commands of a worker whose build command opens it.
     *
     * @return The page of the commands, to open first.
     */
    Page createPages()
    {
        final Page build = new Page(screen);
        build.add(command(CommandPanelExample.HALL, KEY_H, "TOWN HALL\nGOLD 400 WOOD 200"));
        build.add(command(CommandPanelExample.FARM, "F", "FARM\nGOLD 80 WOOD 60"));
        final ImageButton barracks = command(CommandPanelExample.BARRACKS, "K", "BARRACKS\nNEEDS A FARM");
        barracks.setEnabled(false);
        build.add(barracks);
        final ImageButton back = command(CommandPanelExample.BACK, "ESC", "BACK");
        back.setShortcut(ESCAPE);
        build.add(back);
        grid(build);

        final Page commands = new Page(screen);
        commands.add(command(CommandPanelExample.MOVE, "M", "MOVE\nGO TO A PLACE"));
        commands.add(command(CommandPanelExample.STOP, "S", "STOP\nSTAND STILL"));
        commands.add(command(CommandPanelExample.ATTACK, "A", "ATTACK\nSTRIKE A TARGET"));
        commands.add(command(CommandPanelExample.GATHER, "G", "GATHER\nGOLD OR WOOD"));
        final ImageButton carry = command(CommandPanelExample.RETURN, "R", "RETURN\nNOTHING TO CARRY");
        carry.setEnabled(false);
        commands.add(carry);
        final ImageButton opener = new ImageButton(CommandPanelExample.BUILD, "BUILD", build);
        setUp(opener, "B", "BUILD\nRAISE A BUILDING");
        commands.add(opener);
        final ImageButton repair = command(CommandPanelExample.REPAIR, "E", "REPAIR\nNOTHING IS DAMAGED");
        repair.setEnabled(false);
        commands.add(repair);
        commands.add(command(CommandPanelExample.PATROL, "P", "PATROL\nWALK BACK AND FORTH"));
        commands.add(command(CommandPanelExample.HOLD, KEY_H, "HOLD\nKEEP THE GROUND"));
        grid(commands);
        return commands;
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

    /**
     * Creates a command that opens no page.
     *
     * @param id The id of the command.
     * @param key The key of the command, its hint; its first character is its shortcut code.
     * @param tooltip The tooltip.
     * @return The button.
     */
    private ImageButton command(String id, String key, String tooltip)
    {
        final ImageButton button = new ImageButton(id, id.toUpperCase(Locale.ROOT));
        setUp(button, key, tooltip);
        return button;
    }

    /**
     * Gives a command the next icon of the sheet, its key hint, its shortcut code and its tooltip.
     *
     * @param button The button.
     * @param key The key of the command, its hint; its first character is its shortcut code.
     * @param tooltip The tooltip.
     */
    private void setUp(ImageButton button, String key, String tooltip)
    {
        button.setIcon(icon(next));
        next++;
        button.setHint(key);
        button.setShortcut(key.charAt(0));
        button.setTooltip(tooltip);
    }

    @Override
    public void onFocused(Widget widget)
    {
        events.add("focus " + widget.getId());
    }

    @Override
    public void onActivated(Widget widget)
    {
        events.add(COMMAND + widget.getId());
        if (CommandPanelExample.BACK.equals(widget.getId()))
        {
            screen.closePage();
        }
    }
}
