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
import com.b3dgs.lionengine.ui.Gauge;
import com.b3dgs.lionengine.ui.Icon;
import com.b3dgs.lionengine.ui.ImageButton;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The selection area of the panel, widgets of the panel's screen (ADR-0272, "Panel"; ADR-0285), from {@code y}
 * {@value #TOP} to 243.
 *
 * <p>
 * <b>One unit or building</b>: its name, its icon ({@value Looks#ICON} by {@value Looks#ICON} pixels), its health
 * gauge with {@code health / max} (green above half, yellow above a quarter, red below), and what applies: the load a
 * worker carries, the construction gauge of a site, the training gauge of the head of the queue of an own building
 * with the small icons of its queue (a click on one cancels it), the gold left in a mine. <b>Several units</b>: up to
 * {@value #GRID} small icons in a grid of 6 by 2, each with a small health gauge, {@code +n} below for the units
 * beyond; a click on an icon selects that unit alone. A text is written again only when its value changed, so that a
 * step allocates nothing while the selection holds still.
 * </p>
 */
final class Card
{
    /** Top of the selection area, in pixels of the frame. */
    static final int TOP = 140;
    /** Small icons of the grid of several units. */
    static final int GRID = 12;
    /** Columns of the grid. */
    static final int COLUMNS = 6;
    /** Small icons of the queue. */
    static final int QUEUE = Building.QUEUE;
    /** Left of the area, inside the frame, in pixels. */
    static final int LEFT = 5;
    /** Side of a small icon button, in pixels. */
    static final int SMALL = 18;
    /** Space from a small icon to the next one, in pixels. */
    static final int PITCH = SMALL + 2;
    /** Space from a row of the grid to the next one, in pixels. */
    static final int ROW = 28;
    /** Top of the name and of the grid, in pixels. */
    static final int FIRST = TOP + 4;
    /** Top of the icon, in pixels. */
    static final int ICON_TOP = FIRST + 12;
    /** Top of the queue, in pixels. */
    static final int QUEUE_TOP = 213;
    /** Height of a text and of a gauge, in pixels. */
    private static final int LINE = 10;
    /** Height of a small gauge, in pixels. */
    private static final int SMALL_GAUGE = 3;
    /** Width of the area, in pixels. */
    private static final int WIDTH = 118;
    /** Left of the health, right of the icon, in pixels. */
    private static final int BESIDE = LEFT + Looks.ICON + 4;
    /** Width of the health, in pixels. */
    private static final int BESIDE_WIDTH = LEFT + WIDTH - BESIDE;
    /** Top of the health, in pixels. */
    private static final int HEALTH_TOP = ICON_TOP + 9;
    /** Top of the detail, in pixels. */
    private static final int DETAIL_TOP = ICON_TOP + Looks.ICON + 4;
    /** Top of the gauge of the progress, in pixels. */
    private static final int PROGRESS_TOP = DETAIL_TOP + 12;
    /** Top of {@code +n}, in pixels. */
    private static final int MORE_TOP = FIRST + 2 * ROW;
    /** A whole in hundredths. */
    private static final int PERCENT = 100;
    /** Health of a gauge shown green, in parts of the whole. */
    private static final double HEALTHY = 0.5;
    /** Health of a gauge shown yellow, in parts of the whole. */
    private static final double HURT = 0.25;
    /** The separator of the health. */
    private static final String OVER = " / ";
    /** Nothing written. */
    private static final int NOTHING = -1;
    /** Index of the value of the detail written. */
    private static final int WRITTEN_DETAIL = 0;
    /** Index of the percent of the progress written. */
    private static final int WRITTEN_PROGRESS = 1;
    /** Index of the count beyond the grid written. */
    private static final int WRITTEN_MORE = 2;

    /**
     * Returns the color of a health gauge.
     *
     * @param part The health left, in parts of the whole.
     * @return Green above half, yellow above a quarter, red below.
     */
    static int healthColor(double part)
    {
        final int color;
        if (part > HEALTHY)
        {
            color = View.GREEN;
        }
        else
        {
            color = part > HURT ? View.YELLOW : View.RED;
        }
        return color;
    }

    /** The texts of the game. */
    private final GameStrings strings;
    /** The icon of what is selected alone. */
    private final ImageButton portrait = new ImageButton("portrait", "");
    /** The name of what is selected alone. */
    private final Label name = new Label("name", "");
    /** The text of the health. */
    private final StringBuilder healthText = new StringBuilder();
    /** The health of what is selected alone. */
    private final Gauge health = new Gauge("health", healthText);
    /** The text of the detail. */
    private final StringBuilder detailText = new StringBuilder();
    /** The detail: a load, the gold left. */
    private final Label detail = new Label("detail", detailText);
    /** The text of the progress. */
    private final StringBuilder progressText = new StringBuilder();
    /** The progress of a site or of a training. */
    private final Gauge progress = new Gauge("progress", progressText);
    /** The icons of the queue. */
    private final ImageButton[] queueIcons = new ImageButton[QUEUE];
    /** The icons of the grid. */
    private final ImageButton[] icons = new ImageButton[GRID];
    /** The health gauges of the grid. */
    private final Gauge[] gauges = new Gauge[GRID];
    /** The units of the grid. */
    private final long[] units = new long[GRID];
    /** The text of the units beyond the grid. */
    private final StringBuilder moreText = new StringBuilder();
    /** The units beyond the grid. */
    private final Label more = new Label("more", moreText);
    /** The names of the kinds, by kind, then the name of a mine. */
    private final String[] names = new String[Kind.values().length + 1];
    /** The tooltips of the icons of the queue, by kind. */
    private final String[] queueTips = new String[Kind.values().length];
    /** The argument of a text. */
    private final StringBuilder number = new StringBuilder();
    /** The arguments of a text. */
    private final CharSequence[] arguments =
    {
        number
    };
    /** The building shown alone, {@link Selection#NONE} if none. */
    private long building = Selection.NONE;
    /** The health written. */
    private long healthWritten = NOTHING;
    /** The key of the detail written. */
    private String detailKey;
    /** The key of the progress written. */
    private String progressKey;
    /** The values written: of the detail, the percent of the progress, the count beyond the grid. */
    private final int[] written =
    {
        NOTHING, NOTHING, NOTHING
    };

    /**
     * Adds the widgets of the area to a page of the panel's screen.
     *
     * @param page The page.
     * @param strings The texts of the game.
     */
    Card(Page page, GameStrings strings)
    {
        this.strings = strings;
        portrait.setBounds(LEFT, ICON_TOP, Looks.ICON, Looks.ICON);
        name.setBounds(LEFT, FIRST, WIDTH, LINE);
        health.setBounds(BESIDE, HEALTH_TOP, BESIDE_WIDTH, LINE);
        detail.setBounds(LEFT, DETAIL_TOP, WIDTH, LINE);
        progress.setBounds(LEFT, PROGRESS_TOP, WIDTH, LINE);
        progress.setColor(Looks.PROGRESS);
        more.setBounds(LEFT, MORE_TOP, WIDTH, LINE);
        page.add(portrait);
        page.add(name);
        page.add(health);
        page.add(detail);
        page.add(progress);
        page.add(more);
        readNames();
        addIcons(page);
        hide();
    }

    /**
     * Reads the names of the kinds and the tooltips of the icons of the queue.
     */
    private void readNames()
    {
        names[Kind.values().length] = strings.get("building.gold_mine");
        final String cancel = strings.get("tip.queued");
        for (final Kind kind : Kind.values())
        {
            names[kind.ordinal()] = strings.get(kind.getKey());
            queueTips[kind.ordinal()] = names[kind.ordinal()] + '\n' + cancel;
        }
    }

    /**
     * Adds the icons of the queue, and the icons of the grid with their gauges.
     *
     * @param page The page.
     */
    private void addIcons(Page page)
    {
        for (int slot = 0; slot < QUEUE; slot++)
        {
            queueIcons[slot] = new ImageButton("queue" + slot, "");
            queueIcons[slot].setBounds(LEFT + slot * PITCH, QUEUE_TOP, SMALL, SMALL);
            page.add(queueIcons[slot]);
        }
        for (int i = 0; i < GRID; i++)
        {
            final int left = LEFT + i % COLUMNS * PITCH;
            final int top = FIRST + i / COLUMNS * ROW;
            icons[i] = new ImageButton("unit" + i, "");
            icons[i].setBounds(left, top, SMALL, SMALL);
            gauges[i] = new Gauge("gauge" + i, "");
            gauges[i].setBounds(left, top + SMALL + 1, SMALL, SMALL_GAUGE);
            page.add(icons[i]);
            page.add(gauges[i]);
        }
    }

    /**
     * Shows the selection.
     *
     * @param match The match.
     * @param selection The selection.
     * @param side The side of the player.
     */
    void show(Match match, Selection selection, int side)
    {
        hide();
        building = Selection.NONE;
        if (selection.size() == 1)
        {
            final long id = selection.get(0);
            final Board board = match.getBoard();
            if (board.isUnit(id))
            {
                showUnit(board.getUnit(id));
            }
            else if (board.isBuilding(id))
            {
                showBuilding(board.getBuilding(id), board.getBuilding(id).getSide() == side);
                building = id;
            }
            else
            {
                showMine(board.getMine(id));
            }
        }
        else if (selection.size() > 1)
        {
            showUnits(match.getBoard(), selection);
        }
    }

    /**
     * Hides every widget of the area.
     */
    private void hide()
    {
        portrait.setVisible(false);
        name.setVisible(false);
        health.setVisible(false);
        detail.setVisible(false);
        progress.setVisible(false);
        more.setVisible(false);
        for (final ImageButton icon : queueIcons)
        {
            icon.setVisible(false);
        }
        for (int i = 0; i < GRID; i++)
        {
            icons[i].setVisible(false);
            gauges[i].setVisible(false);
        }
    }

    /**
     * Shows a unit alone: its icon, name, health and load.
     *
     * @param unit The unit.
     */
    private void showUnit(Unit unit)
    {
        final Kind kind = unit.getKind();
        showOne(Looks.of(kind), names[kind.ordinal()]);
        showHealth(unit.getHealth(), kind.getHealth());
        final Chore chore = unit.getChore();
        if (chore.getAmount() > 0 && chore.getLoad() != Load.NONE)
        {
            showDetail(chore.getLoad() == Load.WOOD ? "hud.carry_wood" : "hud.carry_gold", chore.getAmount());
        }
    }

    /**
     * Shows a building alone: its icon, name, health, the progress of its site or of its training, and its queue.
     *
     * @param shown The building.
     * @param own {@code true} for a building of the player, whose queue is shown.
     */
    private void showBuilding(Building shown, boolean own)
    {
        final Kind kind = shown.getKind();
        showOne(Looks.of(kind), names[kind.ordinal()]);
        showHealth(shown.getHealth(), kind.getHealth());
        if (!shown.isComplete())
        {
            showProgress("hud.building", shown.getProgress());
        }
        else if (own && shown.getQueueSize() > 0)
        {
            showProgress("hud.training", shown.getTrainingProgress());
            for (int slot = 0; slot < shown.getQueueSize(); slot++)
            {
                final Kind unit = shown.getQueued(slot);
                queueIcons[slot].setIcon(Looks.small(unit));
                queueIcons[slot].setTooltip(queueTips[unit.ordinal()]);
                queueIcons[slot].setVisible(true);
            }
        }
    }

    /**
     * Shows a mine alone: its icon, name and the gold left.
     *
     * @param mine The mine.
     */
    private void showMine(Mine mine)
    {
        showOne(Looks.mine(), names[Kind.values().length]);
        if (mine.isCaved())
        {
            showDetail("hud.caved", 0);
        }
        else
        {
            showDetail("hud.gold_left", mine.getGold());
        }
    }

    /**
     * Shows the icon and the name of what is selected alone.
     *
     * @param icon The icon.
     * @param text The name.
     */
    private void showOne(Icon icon, String text)
    {
        portrait.setIcon(icon);
        portrait.setTooltip(text);
        portrait.setVisible(true);
        name.setLabel(text);
        name.setVisible(true);
    }

    /**
     * Shows the health of what is selected alone, its text written when it changed.
     *
     * @param value The health.
     * @param max The whole health.
     */
    private void showHealth(int value, int max)
    {
        final double part = value / (double) max;
        health.setFraction(part);
        health.setColor(healthColor(part));
        health.setVisible(true);
        final long packed = ((long) value << Integer.SIZE) | max;
        if (packed != healthWritten)
        {
            healthWritten = packed;
            healthText.setLength(0);
            healthText.append(value).append(OVER).append(max);
        }
    }

    /**
     * Shows the detail, its text written when it changed.
     *
     * @param key The key of its text, with the value as {@code {0}}.
     * @param value The value.
     */
    private void showDetail(String key, int value)
    {
        detail.setVisible(true);
        if (!key.equals(detailKey) || value != written[WRITTEN_DETAIL])
        {
            detailKey = key;
            written[WRITTEN_DETAIL] = value;
            write(detailText, key, value);
        }
    }

    /**
     * Shows the gauge of a progress, its text written when its percent changed.
     *
     * @param key The key of its text, with the percent as {@code {0}}.
     * @param part The progress, from {@code 0} to {@code 1}.
     */
    private void showProgress(String key, double part)
    {
        progress.setFraction(part);
        progress.setVisible(true);
        final int percent = (int) (part * PERCENT);
        if (!key.equals(progressKey) || percent != written[WRITTEN_PROGRESS])
        {
            progressKey = key;
            written[WRITTEN_PROGRESS] = percent;
            write(progressText, key, percent);
        }
    }

    /**
     * Shows several units: the icons of the first ones with their health, {@code +n} for the others.
     *
     * @param board The objects.
     * @param selection The selection.
     */
    private void showUnits(Board board, Selection selection)
    {
        final int count = selection.size();
        for (int i = 0; i < Math.min(count, GRID); i++)
        {
            final long id = selection.get(i);
            final Unit unit = board.getUnit(id);
            final Kind kind = unit.getKind();
            final double part = unit.getHealth() / (double) kind.getHealth();
            units[i] = id;
            icons[i].setIcon(Looks.small(kind));
            icons[i].setTooltip(names[kind.ordinal()]);
            icons[i].setVisible(true);
            gauges[i].setFraction(part);
            gauges[i].setColor(healthColor(part));
            gauges[i].setVisible(true);
        }
        if (count > GRID)
        {
            more.setVisible(true);
            if (count - GRID != written[WRITTEN_MORE])
            {
                written[WRITTEN_MORE] = count - GRID;
                write(moreText, "hud.more", written[WRITTEN_MORE]);
            }
        }
    }

    /**
     * Writes a text with a number in a builder.
     *
     * @param target The builder.
     * @param key The key of the text, with the number as {@code {0}}.
     * @param value The number.
     */
    private void write(StringBuilder target, String key, int value)
    {
        number.setLength(0);
        number.append(value);
        target.setLength(0);
        strings.append(target, key, arguments);
    }

    /**
     * Returns the unit of an icon of the grid.
     *
     * @param index The index of the icon.
     * @return The unit.
     */
    long getUnit(int index)
    {
        return units[index];
    }

    /**
     * Returns the index of an icon of the grid.
     *
     * @param widget A widget of the area.
     * @return The index of the icon, {@code -1} if the widget is not an icon of the grid.
     */
    int getUnitIndex(Widget widget)
    {
        return indexOf(icons, widget);
    }

    /**
     * Returns the slot of an icon of the queue.
     *
     * @param widget A widget of the area.
     * @return The slot, {@code -1} if the widget is not an icon of the queue.
     */
    int getQueueIndex(Widget widget)
    {
        return indexOf(queueIcons, widget);
    }

    /**
     * Returns the index of a widget among icons.
     *
     * @param among The icons.
     * @param widget The widget.
     * @return The index, {@code -1} if none.
     */
    private static int indexOf(ImageButton[] among, Widget widget)
    {
        int index = -1;
        for (int i = 0; i < among.length && index < 0; i++)
        {
            if (among[i] == widget)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Returns the building shown alone, whose queue is shown.
     *
     * @return The building, {@link Selection#NONE} if none.
     */
    long getBuilding()
    {
        return building;
    }

    /**
     * Returns the name shown.
     *
     * @return The name, empty if none.
     */
    CharSequence getName()
    {
        return name.isVisible() ? name.getLabel() : "";
    }

    /**
     * Returns the text of the health shown.
     *
     * @return The text, empty if none.
     */
    CharSequence getHealth()
    {
        return health.isVisible() ? healthText : "";
    }

    /**
     * Returns the detail shown.
     *
     * @return The text, empty if none.
     */
    CharSequence getDetail()
    {
        return detail.isVisible() ? detailText : "";
    }

    /**
     * Returns the text of the progress shown.
     *
     * @return The text, empty if none.
     */
    CharSequence getProgress()
    {
        return progress.isVisible() ? progressText : "";
    }

    /**
     * Returns the text of the units beyond the grid.
     *
     * @return The text, empty if none.
     */
    CharSequence getMore()
    {
        return more.isVisible() ? moreText : "";
    }

    /**
     * Returns the icons of the queue shown.
     *
     * @return The count of icons shown.
     */
    int getQueueShown()
    {
        int shown = 0;
        for (final ImageButton icon : queueIcons)
        {
            shown += icon.isVisible() ? 1 : 0;
        }
        return shown;
    }

    /**
     * Returns the icons of the grid shown.
     *
     * @return The count of icons shown.
     */
    int getUnitsShown()
    {
        int shown = 0;
        for (final ImageButton icon : icons)
        {
            shown += icon.isVisible() ? 1 : 0;
        }
        return shown;
    }

    /**
     * Returns an icon of the queue.
     *
     * @param slot The slot.
     * @return The icon.
     */
    ImageButton getQueue(int slot)
    {
        return queueIcons[slot];
    }

    /**
     * Returns an icon of the grid.
     *
     * @param index The index.
     * @return The icon.
     */
    ImageButton getIcon(int index)
    {
        return icons[index];
    }
}
