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
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuUi;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.TextField;
import com.b3dgs.lionengine.ui.UiActions;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.WidgetState;

/**
 * The line of the chat the player types, in the lobby and in play (real-time-strategy.md, "Network play"; ADR-0619):
 * a {@link TextField} on its own screen, so that the caret moves, a part of the line is selected, copied and pasted,
 * and the line scrolls when it is longer than its room. The keyboard of a phone and the clipboard are those of the
 * platform. {@code ENTER} sends the line, {@code ESC} drops it, and a click elsewhere leaves it open.
 *
 * <p>
 * The line takes the characters of the font, in capitals, at most {@value #LENGTH}. Its screen is created each time it
 * opens, on the runtime thread, and closed with the line.
 * </p>
 */
final class ChatLine implements UiListener
{
    /** The most characters of the line. */
    static final int LENGTH = 60;
    /** The key of the mark before the line. */
    private static final String PROMPT = "chat.prompt";
    /** The room between the mark and the line, in pixels. */
    private static final int SPACE = 6;
    /** The room of the line, in pixels: a longer one scrolls. */
    private static final int ROOM = 490;
    /** Color of the part selected. */
    private static final int SELECTED = 0x80E8A040;
    /** Layer of the fills of the line, under its text. */
    private static final int LINE_LAYER = Paint.TEXT_LAYER - 1;

    /** The game. */
    private final Game game;
    /** The platform: its text entry and its clipboard. */
    private final Platform platform;
    /** The actions of the line: the arrows are those of the text. */
    private final UiActions actions = new UiActions(Controls.UP,
                                                    Controls.DOWN,
                                                    Controls.LEFT,
                                                    Controls.RIGHT,
                                                    Controls.CONFIRM,
                                                    Controls.BACK,
                                                    Controls.CLICK);
    /** The input of the screen, filled at each step. */
    private final UiInput ui = new UiInput();
    /** The screen, {@code null} while the line is closed. */
    private UiScreen screen;
    /** The line typed, {@code null} while it is closed. */
    private TextField field;

    /**
     * Tells whether the line takes a character: one whose capital is in the font.
     *
     * @param codePoint The character.
     * @return {@code true} to take it.
     */
    private static boolean isTyped(int codePoint)
    {
        return GameText.CHARACTERS.indexOf(Character.toUpperCase(codePoint)) >= 0;
    }

    /**
     * Returns a text in capitals, character by character, so that no caret moves.
     *
     * @param text The text.
     * @return The text in capitals, as long as the text.
     */
    private static String capitals(String text)
    {
        final StringBuilder builder = new StringBuilder(text.length());
        text.codePoints().map(Character::toUpperCase).forEach(builder::appendCodePoint);
        return builder.toString();
    }

    /**
     * Creates the line of a game, closed.
     *
     * @param game The game.
     * @param platform The platform.
     * @return The line.
     */
    static ChatLine create(Game game, Platform platform)
    {
        return new ChatLine(game, platform);
    }

    /**
     * Creates the line, closed.
     *
     * @param game The game.
     * @param platform The platform.
     */
    private ChatLine(Game game, Platform platform)
    {
        super();

        this.game = game;
        this.platform = platform;
    }

    /**
     * Tells whether the line is open.
     *
     * @return {@code true} while open.
     */
    boolean isOpen()
    {
        return screen != null;
    }

    /**
     * Returns the line.
     *
     * @return The text typed, without the spaces at its ends, empty while the line is closed.
     */
    String getText()
    {
        return field == null ? "" : field.getText().trim();
    }

    /**
     * Opens the line, empty; an open one starts again.
     */
    void open()
    {
        close();
        final BitmapFont font = game.getAssets().getFont();
        final UiTheme theme = MenuUi.theme(font, 1, Paint.EMBER, Paint.DIM, Paint.EMBER)
                                    .withTextColor(WidgetState.FOCUSED, Paint.EMBER)
                                    .withSliderColors(Paint.DIM, Paint.BONE)
                                    .withSelectionColor(SELECTED);
        screen = new UiScreen(theme, game.getAssets().getCache(), game.getTextures());
        screen.setPlatform(platform);
        field = new TextField("chat", "", LENGTH);
        field.setFilter(ChatLine::isTyped);
        final Page page = new Page(screen);
        page.add(field);
        place(0, 0);
        screen.open(page);
        screen.edit(field);
        screen.setListener(this);
    }

    /**
     * Puts the line at a place.
     *
     * @param x The left of the mark, in pixels.
     * @param y The top of the text, in pixels.
     */
    private void place(int x, int y)
    {
        final BitmapFont font = game.getAssets().getFont();
        final int left = x + game.getText().width(game.getStrings().get(PROMPT), 1) + SPACE;
        final int top = y - MenuUi.textOffset(font, 1, Chat.ROW);
        if (field.getX() != left || field.getY() != top)
        {
            field.setBounds(left, top, ROOM, Chat.ROW);
        }
    }

    /**
     * Types the line when it is open: sent with {@code ENTER}, dropped with {@code ESC}.
     *
     * @param x The left of the line, in pixels.
     * @param y The top of its text, in pixels.
     * @param seconds The step, in seconds.
     * @return {@code true} if the line was open.
     */
    boolean edit(int x, int y, double seconds)
    {
        final boolean typing = isOpen();
        if (typing)
        {
            place(x, y);
            actions.fill(game.getInput(), ui, true);
            if (ui.isPrimaryPressed() && !isOver(ui.getPointerX(), ui.getPointerY()))
            {
                ui.setPrimary(false, false, false);
            }
            screen.update(ui, seconds);
            if (isOpen() && screen.getEditedField() == null)
            {
                close();
            }
        }
        return typing;
    }

    /**
     * Tells whether a point is over the line.
     *
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     * @return {@code true} if the line holds it.
     */
    private boolean isOver(double x, double y)
    {
        return x >= field.getX()
               && x < field.getX() + field.getWidth()
               && y >= field.getY()
               && y < field.getY() + field.getHeight();
    }

    /**
     * Types the line in play: {@code ENTER} opens it, then {@link #edit(int, int, double)}; while it is open, the keys
     * give no order (ADR-0288). It does not open while the platform tells that no hardware keyboard is attached; a line
     * already open is typed and left as before (ADR-0291 decision 5, ADR-0296).
     *
     * @param x The left of the line, in pixels.
     * @param y The top of its text, in pixels.
     * @param seconds The step, in seconds.
     * @return {@code true} while the line is open, and at the step it closes.
     */
    boolean type(int x, int y, double seconds)
    {
        final Controls controls = game.getControls();
        boolean typing = edit(x, y, seconds);
        if (!typing && controls.wasPressed(Controls.CONFIRM) && controls.canType())
        {
            open();
            place(x, y);
            typing = true;
        }
        return typing;
    }

    /**
     * Draws the lines received and, while it is open, this one under them.
     *
     * @param chat The chat of the session.
     * @param x The left of the lines, in pixels.
     * @param bottom The top of the last line, in pixels.
     */
    void render(Chat chat, int x, int bottom)
    {
        int last = bottom;
        if (isOpen())
        {
            place(x, bottom);
            game.getText().draw(game.getStrings().get(PROMPT), x, bottom, 1, Paint.EMBER);
            screen.render(game.getCommands(), LINE_LAYER);
            last -= Chat.ROW;
        }
        chat.render(game.getText(), game.getStrings(), x, last);
    }

    /**
     * Closes the line, what it holds dropped, on the runtime thread.
     */
    void close()
    {
        if (screen != null)
        {
            screen.close();
            screen = null;
            field = null;
        }
    }

    @Override
    public void onChanged(Widget widget)
    {
        final String typed = field.getText();
        final String capitals = capitals(typed);
        if (!capitals.equals(typed))
        {
            final int caret = field.getCaret();
            field.setText(capitals);
            field.select(caret, caret);
        }
    }

    @Override
    public void onActivated(Widget widget)
    {
        final Session session = game.getSession();
        if (session != null && !getText().isEmpty())
        {
            session.say(getText());
        }
    }
}
