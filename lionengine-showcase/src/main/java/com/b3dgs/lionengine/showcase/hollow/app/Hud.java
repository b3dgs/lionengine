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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Fighter;
import com.b3dgs.lionengine.showcase.hollow.Phase;
import com.b3dgs.lionengine.showcase.hollow.Soldier;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tuning;

/**
 * The display of a hunt: the health and the endurance of the soldier as gauges, the time hunted, the gold carried, the
 * monsters slain out of those asked for, the keys of the belt, the notices and the messages of the phases.
 *
 * <p>
 * The endurance gauge turns red and blinks while the soldier is out of breath, with a mark where it will have rested
 * enough to run and swing again. While a bow or a crossbow is worn, its ammunition is counted under the gauges, red
 * when none is left, over a thin bar that fills as the weapon is loaded again (ADR-0188).
 * </p>
 */
final class Hud
{
    /** Layer of the display, under the inventory screen. */
    private static final int LAYER = Assets.TEXT_LAYER;
    /** Cell of the heart icon. */
    private static final int HEART = 0;
    /** Cell of the bolt icon. */
    private static final int BOLT = 1;
    /** Cell of the clock icon. */
    private static final int CLOCK = 2;
    /** Cell of the skull icon. */
    private static final int SKULL = 3;
    /** Cell of the coin icon. */
    private static final int COIN = 4;
    /** Left edge of the gauge icons, in pixels. */
    private static final int ICON_X = 8;
    /** Left edge of the gauges, in pixels. */
    private static final int GAUGE_X = 28;
    /** Top edge of the health gauge, in pixels. */
    private static final int HEALTH_Y = 8;
    /** Top edge of the endurance gauge, in pixels. */
    private static final int ENDURANCE_Y = 26;
    /** Top edge of the ammunition, in pixels. */
    private static final int AMMO_Y = 46;
    /** Top edge of the bar of the reload, in pixels. */
    private static final int RELOAD_Y = 57;
    /** Height of the bar of the reload, in pixels. */
    private static final int RELOAD_HEIGHT = 2;
    /** Border of a gauge, in pixels. */
    private static final int BORDER = 2;
    /** Left edge of the inside of a gauge, in pixels. */
    private static final int INSIDE_X = GAUGE_X + BORDER;
    /** Top edge of the inside of the health gauge, in pixels. */
    private static final int HEALTH_INSIDE_Y = HEALTH_Y + BORDER;
    /** Top edge of the inside of the endurance gauge, in pixels. */
    private static final int ENDURANCE_INSIDE_Y = ENDURANCE_Y + BORDER;
    /** Width of the inside of a gauge, in pixels. */
    private static final int GAUGE_WIDTH = 100;
    /** Height of the inside of a gauge, in pixels. */
    private static final int GAUGE_HEIGHT = 8;
    /** Left edge of the value beside a gauge, in pixels. */
    private static final int VALUE_X = 138;
    /** Left edge of the clock icon, in pixels. */
    private static final int CLOCK_X = 292;
    /** Middle of the time, in pixels. */
    private static final int TIME_X = 330;
    /** Left edge of the coin icon, in pixels. */
    private static final int COIN_X = 480;
    /** Left edge of the gold, in pixels. */
    private static final int GOLD_X = 500;
    /** Left edge of the skull icon, in pixels. */
    private static final int SKULL_X = 556;
    /** Left edge of the monsters slain, in pixels. */
    private static final int KILLS_X = 576;
    /** Top edge of the icons of the top row, in pixels. */
    private static final int TOP_Y = 5;
    /** Top edge of the texts of the top row, in pixels. */
    private static final int TEXT_Y = 9;
    /** Middle of the first belt key, in pixels. */
    private static final int BELT_X = 284;
    /** Width of a belt cell, in pixels. */
    private static final int BELT_CELL = 24;
    /** Top edge of the belt keys, in pixels. */
    private static final int BELT_Y = 306;
    /** Top edge of the notice, in pixels. */
    private static final int NOTICE_Y = 288;
    /** Top edge of the message, in pixels. */
    private static final int MESSAGE_Y = 78;
    /** Top edge of the line under the message, in pixels. */
    private static final int DETAIL_Y = 126;
    /** Top edge of the prompt, in pixels. */
    private static final int PROMPT_Y = 144;
    /** Blinks of the gauge of a soldier out of breath, per second. */
    private static final double BLINK = 6.0;
    /** Color of the endurance. */
    private static final int VIGOR = 0xFF6CB04C;
    /** Color of the endurance of a soldier out of breath. */
    private static final int SPENT = 0xFF803028;
    /** Color of the mark of the endurance to regain. */
    private static final int MARK = 0xFFE4DCC4;
    /** Key of the text of a soldier out of breath. */
    private static final String BREATH = "hud.breath";
    /** Key of the message of the start. */
    private static final String READY = "hud.ready";
    /** Key of the plural line under the message of the start: the monsters to slay are {@code {n}}. */
    private static final String SLAY = "hud.slay";
    /** Key of the message of a pause. */
    private static final String PAUSED = "hud.paused";
    /** Key of the message of a hunt won. */
    private static final String CLEANSED = "hud.cleansed";
    /** Key of the message of a hunt lost. */
    private static final String FALLEN = "hud.fallen";
    /** Key of the label of the monsters slain, under the message of a hunt over. */
    private static final String SLAIN = "hud.slain";
    /** Key of the label of the gold, under the message of a hunt over. */
    private static final String GOLD = "hud.gold";
    /** Key of the prompt of a hunt over. */
    private static final String PROMPT = "hud.prompt";
    /** Separator of a label and its number. */
    private static final char SPACE = ' ';
    /** Separator of the monsters slain and the gold. */
    private static final String GAP = "   ";
    /** Capacity of the text buffer. */
    private static final int CAPACITY = 32;

    /** The style of the message. */
    private final TextStyle style = new TextStyle().align(TextAlign.CENTER).layer(LAYER);
    /** The assets. */
    private final Assets assets;
    /** The command buffer. */
    private final CommandBuffer commands;
    /** The text. */
    private final GameText text;
    /** The texts of the game, in the language of the player. */
    private final GameStrings strings;
    /** The names of the items, in the language of the player. */
    private final ItemStrings items;
    /** The text buffer. */
    private final StringBuilder buffer = new StringBuilder(CAPACITY);
    /** The text of the last notice shown. */
    private final StringBuilder notice = new StringBuilder(CAPACITY);
    /** The key of the last notice written. */
    private String noticeKey = "";
    /** The item named by the last notice written, {@code null} for none. */
    private ItemDefinition noticeItem;
    /** The revision of the texts the last notice was written with. */
    private int noticeRevision;

    /**
     * Creates the display.
     *
     * @param game The game.
     */
    Hud(Game game)
    {
        assets = game.getAssets();
        commands = game.getCommands();
        text = game.getText();
        strings = game.getStrings();
        items = game.getItems();
    }

    /**
     * Draws the display.
     *
     * @param stage The rules.
     * @param paused {@code true} while paused.
     */
    void render(Stage stage, boolean paused)
    {
        final Fighter fighter = stage.getRealm().getFighter(stage.getRealm().getSoldier());
        final Soldier soldier = stage.getSoldier();
        icon(HEART, ICON_X, HEALTH_Y - BORDER);
        gauge(HEALTH_Y, (double) fighter.getHealth() / fighter.getMaxHealth(), Palette.BLOOD);
        text.draw(number(fighter.getHealth()), VALUE_X, HEALTH_INSIDE_Y, 1, Palette.BONE);
        icon(BOLT, ICON_X, ENDURANCE_Y - BORDER);
        final boolean spent = soldier.isExhausted();
        final boolean lit = (int) (stage.getPhaseTime() * BLINK) % 2 == 0;
        final int color = spent ? SPENT : VIGOR;
        gauge(ENDURANCE_Y, soldier.getEndurance() / Tuning.MAX_ENDURANCE, color);
        if (spent)
        {
            final double mark = INSIDE_X + GAUGE_WIDTH * Tuning.RECOVERED / Tuning.MAX_ENDURANCE;
            bar(mark, ENDURANCE_INSIDE_Y, 1.0, GAUGE_HEIGHT, MARK);
            text.draw(strings.get(BREATH), VALUE_X, ENDURANCE_INSIDE_Y, 1, lit ? Palette.BLOOD : Palette.ASH);
        }
        icon(CLOCK, CLOCK_X, TOP_Y);
        text.drawTime(stage.getTime(), TIME_X, TEXT_Y, 1, Palette.BONE);
        icon(COIN, COIN_X, TOP_Y);
        text.draw(number(stage.getBag().getGold()), GOLD_X, TEXT_Y, 1, Palette.EMBER);
        icon(SKULL, SKULL_X, TOP_Y);
        buffer.setLength(0);
        buffer.append(stage.getKills()).append('/').append(stage.getTarget());
        text.draw(buffer, KILLS_X, TEXT_Y, 1, Palette.BONE);
        for (int i = 0; i < Tuning.BELT_CELLS; i++)
        {
            text.drawNumber(i + 1, BELT_X + (double) i * BELT_CELL, BELT_Y, 1, Palette.ASH);
        }
        text.drawCentered(getNotice(stage), Game.WIDTH / 2.0, NOTICE_Y, 1, Palette.EMBER);
        renderAmmo(stage.getBag(), soldier);
        renderMessage(stage, paused);
    }

    /**
     * Returns the text of the notice shown, written again only when the notice or the language changes.
     *
     * @param stage The rules.
     * @return The text, empty for no notice.
     */
    CharSequence getNotice(Stage stage)
    {
        final String key = stage.getNoticeKey();
        if (key.isEmpty())
        {
            return "";
        }
        final ItemDefinition item = stage.getNoticeItem();
        final int revision = strings.getRevision();
        if (!key.equals(noticeKey) || item != noticeItem || revision != noticeRevision)
        {
            noticeKey = key;
            noticeItem = item;
            noticeRevision = revision;
            notice.setLength(0);
            strings.append(notice, key, item == null ? "" : items.getName(item));
        }
        return notice;
    }

    /**
     * Draws the ammunition of a bow or a crossbow, and how far its reload is.
     *
     * @param bag The bag of the soldier.
     * @param soldier The soldier.
     */
    private void renderAmmo(Bag bag, Soldier soldier)
    {
        final ItemDefinition ammo = bag.getAmmo();
        if (ammo != null)
        {
            final int left = bag.getAmmoCount();
            buffer.setLength(0);
            buffer.append(items.getName(ammo)).append(SPACE).append(left);
            text.draw(buffer, GAUGE_X, AMMO_Y, 1, left > 0 ? Palette.BONE : Palette.BLOOD);
            final double loading = soldier.getLoading();
            if (loading < 1.0)
            {
                bar(INSIDE_X, RELOAD_Y, GAUGE_WIDTH * loading, RELOAD_HEIGHT, Palette.EMBER);
            }
        }
    }

    /**
     * Draws the message of the phase.
     *
     * @param stage The rules.
     * @param paused {@code true} while paused.
     */
    private void renderMessage(Stage stage, boolean paused)
    {
        final double center = Game.WIDTH / 2.0;
        final Phase phase = stage.getPhase();
        if (stage.isOver())
        {
            final boolean won = phase == Phase.CLEANSED;
            message(won ? CLEANSED : FALLEN, won ? Palette.EMBER : Palette.BLOOD);
            buffer.setLength(0);
            buffer.append(strings.get(SLAIN)).append(SPACE).append(stage.getKills()).append(GAP);
            buffer.append(strings.get(GOLD)).append(SPACE).append(stage.getBag().getGold());
            text.drawCentered(buffer, center, DETAIL_Y, 1, Palette.BONE);
            if (stage.getPhaseTime() >= Tuning.OVER_TIME)
            {
                text.drawCentered(strings.get(PROMPT), center, PROMPT_Y, 1, Palette.ASH);
            }
        }
        else if (paused)
        {
            message(PAUSED, Palette.BONE);
        }
        else if (phase == Phase.READY)
        {
            message(READY, Palette.EMBER);
            buffer.setLength(0);
            strings.getTable().appendPlural(buffer, SLAY, stage.getTarget());
            text.drawCentered(buffer, center, DETAIL_Y, 1, Palette.BONE);
        }
    }

    /**
     * Draws the message of the phase, in the font of the large messages.
     *
     * @param key The key of its text.
     * @param color Its color, packed {@code 0xAARRGGBB}.
     */
    private void message(String key, int color)
    {
        assets.getMessageFont().draw(commands, strings.get(key), Game.WIDTH / 2.0, MESSAGE_Y, style.tint(color));
    }

    /**
     * Draws an icon of the display.
     *
     * @param cell The cell of the icon.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     */
    private void icon(int cell, int x, int y)
    {
        assets.getIcons().draw(commands, cell).position((float) x, (float) y).layer(LAYER);
    }

    /**
     * Draws a gauge: its frame and its filled part.
     *
     * @param y The top edge, in pixels.
     * @param part The part filled, from {@code 0} to {@code 1}.
     * @param color The color of the filled part, packed {@code 0xAARRGGBB}.
     */
    private void gauge(int y, double part, int color)
    {
        assets.getGauge().draw(commands).position(GAUGE_X, (float) y).layer(LAYER);
        bar(INSIDE_X, y + BORDER, GAUGE_WIDTH * Math.clamp(part, 0.0, 1.0), GAUGE_HEIGHT, color);
    }

    /**
     * Draws a bar.
     *
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @param color The color, packed {@code 0xAARRGGBB}.
     */
    private void bar(double x, int y, double width, int height, int color)
    {
        Draw.bar(commands, assets.getWhite(), x, y, width, height).tint(color).layer(LAYER);
    }

    /**
     * Writes a number in the text buffer.
     *
     * @param value The number.
     * @return The buffer.
     */
    private StringBuilder number(int value)
    {
        buffer.setLength(0);
        return buffer.append(value);
    }
}
