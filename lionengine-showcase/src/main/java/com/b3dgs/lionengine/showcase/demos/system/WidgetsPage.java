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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.TextField;
import com.b3dgs.lionengine.ui.Toggle;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The page of the demo of the widgets: the widgets hold the values, the demo reads them.
 *
 * @since 11.0.0
 */
final class WidgetsPage implements UiListener
{
    /** The left of the page, in pixels. */
    private static final int LEFT = 24;
    /** The top of the page, in pixels. */
    private static final int TOP = 60;
    /** The width of the widgets, in pixels. */
    private static final int WIDTH = 340;
    /** The height of a widget, in pixels. */
    private static final int ROW = 26;
    /** The space between two widgets, in pixels. */
    private static final int SPACING = 10;
    /** The most characters of the name. */
    private static final int LENGTH = 12;
    /** The first name. */
    private static final String FIRST_NAME = "Robot";
    /** The first character that the font draws and a name takes. */
    private static final int FIRST_CHARACTER = ' ';
    /** The last one. */
    private static final int LAST_CHARACTER = '~';
    /** The smallest size, in tenths. */
    private static final int SMALLEST = 5;
    /** The largest size, in tenths. */
    private static final int LARGEST = 30;
    /** The first size, in tenths. */
    private static final int FIRST_SIZE = 15;
    /** The tenths of a size. */
    private static final double TENTHS = 10.0;
    /** The names of the colors. */
    private static final String[] WORDS =
    {
        "word.white", "word.red", "word.green", "word.blue"
    };
    /** The colors, a tint of the robot. */
    private static final int[] COLORS =
    {
        0xFFFFFFFF, 0xFFFF7060, 0xFF70E890, 0xFF70A8FF
    };

    /** The page. */
    private final Page page;
    /** What the button does. */
    private final Runnable jump;
    /** The name of the robot. */
    private TextField name;
    /** The name typed, read only when the player changes it: each reading makes a new text. */
    private String text = FIRST_NAME;
    /** The size of the robot. */
    private Slider size;
    /** The color of the robot. */
    private Choice color;
    /** The turn of the robot. */
    private Toggle turn;
    /** The change of the texts shown. */
    private int revision;

    /**
     * Opens the page.
     *
     * @param screen The screen that shows it.
     * @param strings The texts.
     * @param jump What the button does.
     */
    WidgetsPage(UiScreen screen, GameStrings strings, Runnable jump)
    {
        super();

        page = new Page(screen);
        this.jump = jump;
        build(strings);
        name.setText(text);
        size.setValue(FIRST_SIZE);
    }

    /**
     * Creates the widgets with the texts of the language.
     *
     * @param strings The texts.
     */
    private void build(GameStrings strings)
    {
        revision = strings.getRevision();
        final String[] words = new String[WORDS.length];
        for (int i = 0; i < words.length; i++)
        {
            words[i] = strings.get(WORDS[i]);
        }
        name = new TextField("name", strings.get("widgets.name"), LENGTH);
        name.setFilter(character -> character >= FIRST_CHARACTER && character <= LAST_CHARACTER);
        name.setTooltip(strings.get("widgets.tip"));
        size = new Slider("size", strings.get("widgets.size"), SMALLEST, LARGEST);
        color = new Choice("color", strings.get("widgets.color"), words);
        turn = new Toggle("turn", strings.get("widgets.turn"), strings.get("word.no"), strings.get("word.yes"));
        final UiScreen screen = page.getScreen();
        if (screen.getPage() != null)
        {
            screen.closePage();
        }
        page.clear();
        page.add(name);
        page.add(size);
        page.add(color);
        page.add(turn);
        page.add(new Button("jump", strings.get("widgets.jump")));
        page.column(LEFT, TOP, WIDTH, ROW, SPACING);
        screen.open(page);
    }

    /**
     * Creates the widgets again when the language changed, with the same values.
     *
     * @param strings The texts.
     */
    void refresh(GameStrings strings)
    {
        if (revision != strings.getRevision())
        {
            final Slider oldSize = size;
            final Choice oldColor = color;
            final Toggle oldTurn = turn;
            build(strings);
            name.setText(text);
            size.setValue(oldSize.getValue());
            color.setIndex(oldColor.getIndex());
            turn.setOn(oldTurn.isOn());
        }
    }

    /**
     * Returns the name of the robot.
     *
     * @return The name, as typed.
     */
    String getName()
    {
        return text;
    }

    /**
     * Returns the scale of the robot.
     *
     * @return The scale.
     */
    double getScale()
    {
        return size.getValue() / TENTHS;
    }

    /**
     * Returns the color of the robot.
     *
     * @return The tint.
     */
    int getColor()
    {
        return COLORS[color.getIndex()];
    }

    /**
     * Tells whether the robot turns.
     *
     * @return {@code true} if it turns.
     */
    boolean isTurning()
    {
        return turn.isOn();
    }

    @Override
    public void onChanged(Widget widget)
    {
        if (widget instanceof final TextField field)
        {
            text = field.getText();
        }
    }

    @Override
    public void onActivated(Widget widget)
    {
        if (widget instanceof Button)
        {
            jump.run();
        }
    }
}
