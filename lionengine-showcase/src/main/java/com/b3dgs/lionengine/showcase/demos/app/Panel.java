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
package com.b3dgs.lionengine.showcase.demos.app;

import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.graphics.VerticalAlign;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * What is written over a demo: a bar with its name and the buttons that leave it, its live values, and a bar with its
 * explanation and its two actions. Every button answers a key, a click and a tap.
 */
final class Panel
{
    /** Width of the explanation, in pixels. */
    static final int TEXT_WIDTH = 436;
    /** Most lines of the explanation. */
    static final int TEXT_LINES = 3;
    /** Width of the buttons of the actions, in pixels. */
    static final int ACTION_WIDTH = 172;

    /** Margin of the panel, in pixels. */
    private static final int MARGIN = 8;
    /** Distance between two lines of the explanation, in pixels. */
    private static final int SPACING = 5;
    /** Width of the buttons of the title bar, in pixels. */
    private static final int STEP_WIDTH = 24;
    /** Width of the button to the menu, in pixels. */
    private static final int MENU_WIDTH = 74;
    /** Height of the buttons of the title bar, in pixels. */
    private static final int BAR_BUTTON = 18;
    /** Height of the buttons of the actions, in pixels. */
    private static final int ACTION_HEIGHT = 19;
    /** Distance between the two actions, in pixels. */
    private static final int ACTION_ROW = 22;
    /** Scale of the title. */
    private static final int TITLE_SCALE = 2;
    /** Top of the title, in pixels. */
    private static final int TITLE_Y = 4;
    /** Distance between two live values, in pixels. */
    private static final int VALUE_ROW = 12;
    /** Color of the bars. */
    private static final int BAR = 0xD80C1020;
    /** Color of a button. */
    private static final int BUTTON = 0xFF2C3860;
    /** Color of the button under the pointer. */
    private static final int POINTED = 0xFF46548A;
    /** Color of the texts. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Color behind the live values. */
    private static final int SHADE = 0xA00C1020;
    /** Left edge of the actions, in pixels. */
    private static final int ACTION_X = DemoKit.WIDTH - MARGIN - ACTION_WIDTH;
    /** Separator of the number of the demo and of their count. */
    private static final String OF = " / ";
    /** Height of the bar of the explanation, in pixels. */
    private static final int TEXT_HEIGHT = DemoKit.HEIGHT - DemoKit.BOTTOM;
    /** The bar of the title. */
    private static final Button TITLE_BAR = new Button(0, 0, DemoKit.WIDTH, DemoKit.TOP);
    /** The bar of the explanation. */
    private static final Button TEXT_BAR = new Button(0, DemoKit.BOTTOM, DemoKit.WIDTH, TEXT_HEIGHT);

    /** The buttons. */
    private final Button[] buttons =
    {
        new Button(ACTION_X, DemoKit.BOTTOM + 2 + 1, ACTION_WIDTH, ACTION_HEIGHT),
        new Button(ACTION_X, DemoKit.BOTTOM + 2 + 1 + ACTION_ROW, ACTION_WIDTH, ACTION_HEIGHT),
        new Button(DemoKit.WIDTH - MENU_WIDTH - STEP_WIDTH * 2 - MARGIN - 2 * 2, 2, STEP_WIDTH, BAR_BUTTON),
        new Button(DemoKit.WIDTH - MENU_WIDTH - STEP_WIDTH - MARGIN - 2, 2, STEP_WIDTH, BAR_BUTTON),
        new Button(DemoKit.WIDTH - MENU_WIDTH - MARGIN, 2, MENU_WIDTH, BAR_BUTTON)
    };
    /** The action of each button. */
    private final Action[] actions =
    {
        DemoControls.FIRST, DemoControls.SECOND, DemoControls.PREVIOUS, DemoControls.NEXT, DemoControls.QUIT
    };
    /** The texts of the buttons. */
    private final String[] labels = new String[actions.length];
    /** The program. */
    private final Game game;
    /** The explanation. */
    private final TextBox text;
    /** The demo of the texts, {@code null} at first. */
    private DemoEntry entry;
    /** The revision of the texts. */
    private int revision;
    /** The number of the demo and their count. */
    private String number = "";
    /** {@code true} if the bars are hidden. */
    private boolean hidden;

    /**
     * Creates the panel.
     *
     * @param game The program.
     */
    Panel(Game game)
    {
        this.game = game;
        text = new TextBox(game.getAssets().getFont(), TEXT_WIDTH, DemoKit.HEIGHT - DemoKit.BOTTOM, TEXT_LINES);
        text.setVerticalAlign(VerticalAlign.MIDDLE);
        text.setSpacing(SPACING);
        text.setLayer(DemoKit.LAYER_PANEL + 2);
        text.setTint(WHITE);
    }

    /**
     * Shows or hides the bars.
     */
    void toggle()
    {
        hidden = !hidden;
    }

    /**
     * Returns the button under the pointer.
     *
     * @param controls The controls.
     * @return The button, -1 for none.
     */
    private int find(DemoControls controls)
    {
        int found = -1;
        for (int i = 0; i < buttons.length; i++)
        {
            if (labels[i] != null && buttons[i].contains(controls.getPointerX(), controls.getPointerY()))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Takes the pointer pressed on a bar.
     *
     * @param controls The controls.
     */
    void point(DemoControls controls)
    {
        final double y = controls.getPointerY();
        if (!hidden && (y < DemoKit.TOP || y >= DemoKit.BOTTOM))
        {
            final int button = find(controls);
            controls.take(button < 0 ? null : actions[button]);
        }
        else if (hidden && y < DemoKit.TOP)
        {
            controls.take(DemoControls.PANEL);
        }
    }

    /**
     * Writes the texts of the buttons again when the demo or the language changes.
     */
    private void refresh()
    {
        final GameStrings strings = game.getStrings();
        final DemoEntry current = game.getChoice().get();
        if (current != entry || revision != strings.getRevision())
        {
            entry = current;
            revision = strings.getRevision();
            number = game.getChoice().getNumber() + OF + Choice.getCount();
            labels[0] = getActionLabel("panel.first", current.getFirstKey());
            labels[1] = getActionLabel("panel.second", current.getSecondKey());
            labels[2] = "<";
            labels[2 + 1] = ">";
            labels[2 + 2] = strings.get("panel.menu");
        }
    }

    /**
     * Returns the text of an action: its key and what it does.
     *
     * @param pattern The key of the pattern in the strings files.
     * @param action The key of what it does.
     * @return The text, {@code null} if the demo does not use the action.
     */
    private String getActionLabel(String pattern, String action)
    {
        final GameStrings strings = game.getStrings();
        String label = null;
        if (strings.getTable().has(action))
        {
            label = game.isTouch() ? strings.get(action)
                                   : strings.append(new StringBuilder(), pattern, strings.get(action)).toString();
        }
        return label;
    }

    /**
     * Returns the text of a button.
     *
     * @param button The button.
     * @return The text, {@code null} if it is not shown.
     */
    String getLabel(int button)
    {
        refresh();
        return labels[button];
    }

    /**
     * Draws a bar.
     *
     * @param commands The frame.
     * @param place Its place.
     * @param color Its color.
     * @param layer Its layer.
     */
    private void renderBar(CommandBuffer commands, Button place, int color, int layer)
    {
        Draw.bar(commands, game.getAssets().getWhite(), place.x(), place.y(), place.width(), place.height())
            .tint(color)
            .layer(layer);
    }

    /**
     * Draws the live values.
     *
     * @param commands The commands of the frame.
     * @param report The values.
     */
    private void renderValues(CommandBuffer commands, Report report)
    {
        for (int row = 0; row < Report.LINE_COUNT; row++)
        {
            if (report.isTold(row))
            {
                final CharSequence line = report.get(row);
                final int y = DemoKit.TOP + MARGIN + row * VALUE_ROW;
                final int width = game.getText().width(line, 1) + MARGIN;
                Draw.bar(commands, game.getAssets().getWhite(), MARGIN / 2.0, y - 2.0, width, VALUE_ROW)
                    .tint(SHADE)
                    .layer(DemoKit.LAYER_PANEL);
                game.getText().draw(line, MARGIN, y, 1, WHITE);
            }
        }
    }

    /**
     * Draws the panel.
     *
     * @param commands The frame.
     * @param report The live values.
     */
    void render(CommandBuffer commands, Report report)
    {
        refresh();
        if (!hidden)
        {
            renderBar(commands, TITLE_BAR, BAR, DemoKit.LAYER_PANEL);
            renderBar(commands, TEXT_BAR, BAR, DemoKit.LAYER_PANEL);
            final int pointed = find(game.getControls());
            final GameText font = game.getText();
            for (int i = 0; i < buttons.length; i++)
            {
                if (labels[i] != null)
                {
                    final Button button = buttons[i];
                    renderBar(commands, button, i == pointed ? POINTED : BUTTON, DemoKit.LAYER_PANEL + 1);
                    font.drawCentered(labels[i], button.x() + button.width() / 2.0, button.getTextY(), 1, WHITE);
                }
            }
            final GameStrings strings = game.getStrings();
            font.draw(strings.get(entry.getKey()), MARGIN, TITLE_Y, TITLE_SCALE, entry.getFamily().getColor());
            font.drawRight(number, (double) buttons[2].x() - MARGIN, buttons[2].getTextY(), 1, WHITE);
            text.draw(commands, strings.get(entry.getTextKey()), 0, MARGIN, DemoKit.BOTTOM);
            renderValues(commands, report);
        }
    }
}
