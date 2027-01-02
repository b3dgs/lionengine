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

import java.util.List;

import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.graphics.VerticalAlign;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The menu of the demos: one column by family, a cell by demo, and the explanation of the demo chosen.
 */
final class MenuScene implements Scene
{
    /** Width of a cell, in pixels. */
    static final int CELL_WIDTH = 98;
    /** Height of a cell, in pixels. */
    static final int CELL_HEIGHT = 29;
    /** Margin of the text in a cell, in pixels. */
    static final int CELL_MARGIN = 6;
    /** Width of the explanation, in pixels. */
    static final int TEXT_WIDTH = 600;
    /** Most lines of the explanation. */
    static final int TEXT_LINES = 3;

    /** Left edge of the first column, in pixels. */
    private static final int LEFT = 16;
    /** Distance between the left edges of two columns, in pixels. */
    private static final int COLUMN = 102;
    /** Top of the title, in pixels. */
    private static final int TITLE_Y = 14;
    /** Scale of the title. */
    private static final int TITLE_SCALE = 3;
    /** Top of the names of the families, in pixels. */
    private static final int FAMILY_Y = 48;
    /** Top of the first row, in pixels. */
    private static final int ROWS_Y = 62;
    /** Distance between the top edges of two rows, in pixels. */
    private static final int ROW = 33;
    /** Top of the explanation, in pixels. */
    private static final int TEXT_Y = 280;
    /** Distance between two lines of the explanation, in pixels. */
    private static final int SPACING = 5;
    /** Top of the line of help, in pixels. */
    private static final int HELP_Y = 340;
    /** Height of the letters and their margin over and under, in pixels. */
    private static final int FOOTER_HEIGHT = 20;
    /** Width of a button of the footer, in pixels. */
    private static final int FOOTER_WIDTH = 92;
    /** Width of the mark of the family on a cell, in pixels. */
    private static final int MARK = 3;
    /** Layer of the background. */
    private static final int LAYER_BACK = 0;
    /** Layer of the cells. */
    private static final int LAYER_CELL = 1;
    /** Layer of the marks. */
    private static final int LAYER_MARK = 2;
    /** Color of a cell. */
    private static final int CELL_COLOR = 0xFF1C2440;
    /** Color of the cell under the pointer. */
    private static final int POINTED = 0xFF2C3860;
    /** Color of a text over the cell chosen. */
    private static final int DARK = 0xFF10131F;
    /** Color of the texts. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Color of the help. */
    private static final int PALE = 0xFFB4BED8;
    /** Color of the title. */
    private static final int ORANGE = 0xFFFF9A2E;
    /** First word of the title. */
    private static final String TITLE_FIRST = "LIONENGINE ";
    /** Second word of the title. */
    private static final String TITLE_SECOND = "TECH DEMOS";

    /**
     * Creates a button at the right of the last line.
     *
     * @param rank Its rank from the right edge, from {@code 1}.
     * @return The button.
     */
    private static Button createFooter(int rank)
    {
        return new Button(DemoKit.WIDTH - LEFT - FOOTER_WIDTH * rank, HELP_Y - 2, FOOTER_WIDTH, FOOTER_HEIGHT);
    }

    /** The button of the language. */
    private final Button language = createFooter(2);
    /** The button out of the program. */
    private final Button leave = createFooter(1);
    /** The program. */
    private final Game game;
    /** The choice. */
    private final Choice choice;
    /** The cells of each family. */
    private final List<List<DemoEntry>> columns;
    /** The text of a cell. */
    private final TextBox cell;
    /** The explanation. */
    private final TextBox text;
    /** The direction to the right. */
    private final Repeater right = new Repeater();
    /** The direction down. */
    private final Repeater down = new Repeater();

    /**
     * Creates the menu.
     *
     * @param game The program.
     */
    MenuScene(Game game)
    {
        this.game = game;
        choice = game.getChoice();
        columns = List.of(DemoFamily.values()).stream().map(Choice::list).toList();
        cell = new TextBox(game.getAssets().getFont(), CELL_WIDTH - 2 * CELL_MARGIN, CELL_HEIGHT, 2);
        cell.setVerticalAlign(VerticalAlign.MIDDLE);
        cell.setLayer(DemoKit.LAYER_PANEL);
        cell.setSpacing(2);
        text = new TextBox(game.getAssets().getFont(), TEXT_WIDTH, HELP_Y - TEXT_Y, TEXT_LINES);
        text.setSpacing(SPACING);
        text.setLayer(DemoKit.LAYER_PANEL);
        text.setAlign(TextAlign.LEFT);
        text.setTint(WHITE);
    }

    /**
     * Returns the left edge of a column.
     *
     * @param column The column.
     * @return The edge, in pixels.
     */
    static int getCellX(int column)
    {
        return LEFT + column * COLUMN;
    }

    /**
     * Returns the top edge of a row.
     *
     * @param row The row.
     * @return The edge, in pixels.
     */
    static int getCellY(int row)
    {
        return ROWS_Y + row * ROW;
    }

    /**
     * Returns the demo under the pointer.
     *
     * @return The demo, {@code null} for none.
     */
    private DemoEntry findPointed()
    {
        final double x = game.getControls().getPointerX() - LEFT;
        final double y = game.getControls().getPointerY() - ROWS_Y;
        final int column = (int) Math.floor(x / COLUMN);
        final int row = (int) Math.floor(y / ROW);
        final boolean inside = x - (double) column * COLUMN < CELL_WIDTH && y - (double) row * ROW < CELL_HEIGHT;
        final List<DemoEntry> demos = column >= 0 && column < columns.size() ? columns.get(column) : List.of();
        return inside && row >= 0 && row < demos.size() ? demos.get(row) : null;
    }

    /**
     * Answers a click or a tap.
     */
    private void click()
    {
        final double x = game.getControls().getPointerX();
        final double y = game.getControls().getPointerY();
        final DemoEntry pointed = findPointed();
        if (pointed != null)
        {
            choice.set(pointed);
            game.openDemo();
        }
        else if (language.contains(x, y))
        {
            game.getStrings().cycle(1);
        }
        else if (leave.contains(x, y))
        {
            game.leave();
        }
    }

    /**
     * Draws the cell of a demo.
     *
     * @param commands The frame.
     * @param demo The demo.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param pointed {@code true} if the pointer is on it.
     */
    private void renderCell(CommandBuffer commands, DemoEntry demo, int x, int y, boolean pointed)
    {
        final boolean chosen = demo == choice.get();
        final int family = demo.getFamily().getColor();
        int color = CELL_COLOR;
        if (chosen)
        {
            color = family;
        }
        else if (pointed)
        {
            color = POINTED;
        }
        Draw.bar(commands, game.getAssets().getWhite(), x, y, CELL_WIDTH, CELL_HEIGHT).tint(color).layer(LAYER_CELL);
        Draw.bar(commands, game.getAssets().getWhite(), x, y, MARK, CELL_HEIGHT).tint(family).layer(LAYER_MARK);
        cell.setTint(chosen ? DARK : WHITE);
        cell.draw(commands, game.getStrings().get(demo.getKey()), 0, (double) x + CELL_MARGIN, y);
    }

    /**
     * Draws the title, the help and the buttons of the footer.
     */
    private void renderTexts()
    {
        final GameText font = game.getText();
        final GameStrings strings = game.getStrings();
        font.draw(TITLE_FIRST, LEFT, TITLE_Y, TITLE_SCALE, WHITE);
        font.draw(TITLE_SECOND, (double) LEFT + font.width(TITLE_FIRST, TITLE_SCALE), TITLE_Y, TITLE_SCALE, ORANGE);
        font.draw(strings.get(game.isTouch() ? "menu.help.touch" : "menu.help"), LEFT, HELP_Y, 1, PALE);
        font.drawRight(strings.get("menu.language"), (double) language.x() + FOOTER_WIDTH, HELP_Y, 1, PALE);
        font.drawRight(strings.get("menu.quit"), (double) leave.x() + FOOTER_WIDTH, HELP_Y, 1, PALE);
    }

    @Override
    public void enter()
    {
        game.setCursorVisible(true);
    }

    @Override
    public void update(double stepSeconds)
    {
        final DemoControls controls = game.getControls();
        final int columnMove = right.poll(controls.getMoveX(), stepSeconds);
        final int rowMove = down.poll(-controls.getMoveY(), stepSeconds);
        if (columnMove != 0 || rowMove != 0)
        {
            choice.move(columnMove, rowMove);
        }
        final DemoEntry pointed = findPointed();
        if (pointed != null && controls.getInput().hasPointerMoved())
        {
            choice.set(pointed);
        }
        if (controls.wasPressed(DemoControls.QUIT))
        {
            game.leave();
        }
        else if (controls.wasPressed(DemoControls.FIRST))
        {
            game.openDemo();
        }
        else if (controls.wasPressed(DemoControls.LANGUAGE))
        {
            game.getStrings().cycle(1);
        }
        else if (controls.wasPressed(DemoControls.DISPLAY))
        {
            game.getDisplay().cycleScreen(1);
        }
        else if (controls.wasPointed())
        {
            click();
        }
        controls.endStep();
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final CommandBuffer commands = game.getCommands();
        final GameStrings strings = game.getStrings();
        game.getAssets().getMenu().draw(commands).layer(LAYER_BACK);
        final DemoEntry pointed = findPointed();
        for (int column = 0; column < columns.size(); column++)
        {
            final DemoFamily family = DemoFamily.values()[column];
            game.getText().draw(strings.get(family.getKey()), getCellX(column), FAMILY_Y, 1, family.getColor());
            final List<DemoEntry> demos = columns.get(column);
            for (int row = 0; row < demos.size(); row++)
            {
                final DemoEntry demo = demos.get(row);
                renderCell(commands, demo, getCellX(column), getCellY(row), demo == pointed);
            }
        }
        text.draw(commands, strings.get(choice.get().getTextKey()), 0, LEFT, TEXT_Y);
        renderTexts();
    }

    @Override
    public void exit()
    {
        // Nothing to stop: the menu has no sound.
    }
}
