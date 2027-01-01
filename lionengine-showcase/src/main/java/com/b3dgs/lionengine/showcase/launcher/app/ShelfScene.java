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
package com.b3dgs.lionengine.showcase.launcher.app;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;
import com.b3dgs.lionengine.showcase.launcher.Shelf;

/**
 * The screen of the launcher: the picture of the chosen game fills the frame, its title, its description and the play
 * button over it, and the strip of the games at the bottom, above the language, the screen mode and the way out.
 *
 * <p>
 * The arrows and the wheel of the mouse choose and {@code ENTER} plays. A click on a
 * thumbnail chooses its game, and plays it if it was chosen; the strip slides under the pointer that drags it. The
 * mark opens the page of the project.
 * </p>
 */
final class ShelfScene implements Scene
{
    /** Margin left and right of the frame, in pixels. */
    static final int MARGIN = 32;
    /** Gap between two thumbnails, in pixels. */
    static final int GAP = 10;
    /** Top of the strip, in pixels. */
    static final int STRIP_Y = 258;
    /** Layer of the texts. */
    static final int LAYER_TEXT = 4;

    /** Layer of the pictures. */
    private static final int LAYER_COVER = 0;
    /** Layer of the veil. */
    private static final int LAYER_VEIL = 1;
    /** Layer of the frame of the chosen thumbnail and of the buttons. */
    private static final int LAYER_FRAME = 2;
    /** Layer of the thumbnails. */
    private static final int LAYER_THUMB = 3;
    /** Time a picture takes to replace another, in seconds. */
    private static final double FADE = 0.25;
    /** Top of the mark of the header, in pixels. */
    private static final int HEADER_Y = 12;
    /** Gap between the mark and the header, in pixels. */
    private static final int HEADER_GAP = 8;
    /** Top of the letters of the header, in pixels. */
    private static final int HEADER_TEXT_Y = 25;
    /** Top of the title, in pixels. */
    private static final int TITLE_Y = 108;
    /** Scale of the title. */
    private static final int TITLE_SCALE = 4;
    /** Offset of the shadow of the title, in pixels. */
    private static final int SHADOW = 2;
    /** Top of the kind of the game, in pixels. */
    private static final int KIND_Y = 149;
    /** Top of the description, in pixels. */
    private static final int DESCRIPTION_Y = 165;
    /** Width of the description, in pixels. */
    static final int DESCRIPTION_WIDTH = 276;
    /** Height of the description, in pixels. */
    private static final int DESCRIPTION_HEIGHT = 50;
    /** Most lines of the description. */
    static final int DESCRIPTION_LINES = 4;
    /** Gap between two lines of the description, in pixels. */
    private static final int DESCRIPTION_SPACING = 5;
    /** Top of the play button, in pixels. */
    private static final int PLAY_Y = 216;
    /** Height of the play button, in pixels. */
    private static final int PLAY_HEIGHT = 22;
    /** Top of the buttons of the last line, in pixels. */
    private static final int FOOTER_Y = 328;
    /** Height of the buttons of the last line, in pixels. */
    private static final int FOOTER_HEIGHT = 24;
    /** Width of the frame around the chosen thumbnail, in pixels. */
    private static final int BORDER = 2;
    /** Opacity of a thumbnail that is not chosen. */
    private static final float DIMMED = 0.55F;
    /** Opacity of a thumbnail under the pointer. */
    private static final float POINTED = 0.85F;
    /** Main text. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Secondary text. */
    private static final int PALE = 0xFFC9D1E6;
    /** Orange of the logo: the play button and the frame of the chosen game. */
    private static final int ORANGE = 0xFFFF9A2E;
    /** Play button under the pointer. */
    private static final int BRIGHT = 0xFFFFB866;
    /** Shadow of the title. */
    private static final int SHADE = 0xC0080A14;
    /** Text of the play button. */
    private static final int DARK = 0xFF14110F;
    /** Width of the header that opens the page of the project, from the mark to the end of its text, in pixels. */
    private static final int HEADER_WIDTH = 180;
    /** Header. */
    private static final String HEADER = "LIONENGINE SHOWCASE";
    /** Header under the pointer: the address it opens, without its protocol. */
    private static final String HEADER_PAGE = "GITHUB.COM/B3DGS/LIONENGINE";
    /** Separator of the place of the game and the number of games. */
    private static final String OF = " / ";

    /** The launcher. */
    private final Game game;
    /** The games. */
    private final Shelf shelf;
    /** The description. */
    private final TextBox description;
    /** Plays the chosen game. */
    private final Button play = new Button(PLAY_Y, PLAY_HEIGHT);
    /** Changes the language. */
    private final Button language = new Button(FOOTER_Y, FOOTER_HEIGHT);
    /** Changes the screen mode. */
    private final Button display = new Button(FOOTER_Y, FOOTER_HEIGHT);
    /** Leaves the launcher. */
    private final Button leave = new Button(FOOTER_Y, FOOTER_HEIGHT);
    /** What presses the screen. */
    private final Grip grip = new Grip();
    /** {@code true} while the strip follows what presses it. */
    private boolean sliding;
    /** The view of the layout over the frame, {@code null} before the first render. */
    private Viewport view;
    /** Place of the game among the games, as shown. */
    private String rank = "";
    /** Place of the picture under the one of the chosen game. */
    private int before;
    /** Place of the picture drawn for the chosen game. */
    private int shown;
    /** How far the picture of the chosen game covers the one before, from {@code 0} to {@code 1}. */
    private double opacity = 1.0;

    /**
     * Creates the scene.
     *
     * @param game The launcher.
     */
    ShelfScene(Game game)
    {
        super();

        this.game = game;
        shelf = game.getShelf();
        description = new TextBox(game.getAssets().getFont(), DESCRIPTION_WIDTH, DESCRIPTION_HEIGHT, DESCRIPTION_LINES);
        description.setSpacing(DESCRIPTION_SPACING);
        description.setTint(PALE);
        description.setLayer(LAYER_TEXT);
    }

    /**
     * Returns the left edge of the buttons of the last line.
     *
     * @return The edge, in pixels.
     */
    int getFooterLeft()
    {
        return language.getLeft();
    }

    /**
     * Writes the texts of the buttons again, after a change of language, of screen mode or of game.
     */
    private void refresh()
    {
        final GameStrings strings = game.getStrings();
        put(play, strings.get("option.play"), MARGIN);
        put(leave, strings.get("launcher.quit"), 0);
        put(display, format("launcher.display", game.getDisplay().getScreenLabel(strings)), 0);
        put(language, format("launcher.language", strings.getLanguage().getLabel()), 0);
        leave.alignRight(Game.WIDTH - MARGIN + Button.SIDE);
        display.alignRight(leave.getLeft());
        language.alignRight(display.getLeft());
        rank = shelf.getIndex() + 1 + OF + shelf.getGames().size();
    }

    /**
     * Returns a text that holds a value.
     *
     * @param key The key of the text.
     * @param value The value.
     * @return The text.
     */
    private String format(String key, String value)
    {
        return game.getStrings().append(new StringBuilder(), key, value).toString();
    }

    /**
     * Writes the text of a button.
     *
     * @param button The button.
     * @param label The text.
     * @param left The left edge, in pixels.
     */
    private void put(Button button, String label, int left)
    {
        button.set(label, game.getText().width(label, 1), left);
    }

    /**
     * Finds the thumbnail under a point.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @return The place of its game, {@code -1} if none.
     */
    private int findThumb(double x, double y)
    {
        int found = -1;
        for (int place = 0; place < shelf.getGames().size(); place++)
        {
            final double left = MARGIN + shelf.getLeft(place);
            if (y >= STRIP_Y && y < STRIP_Y + Assets.THUMB_HEIGHT && x >= left && x < left + Assets.THUMB_WIDTH)
            {
                found = place;
            }
        }
        return found;
    }

    /**
     * Changes to the next language.
     */
    private void changeLanguage()
    {
        game.getStrings().cycle(1);
        refresh();
    }

    /**
     * Changes to the next screen mode.
     */
    private void changeDisplay()
    {
        game.getDisplay().cycleScreen(1);
        refresh();
    }

    /**
     * Answers a click or a tap.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    private void click(double x, double y)
    {
        final int place = findThumb(x, y);
        if (play.contains(x, y) || place == shelf.getIndex())
        {
            game.play();
        }
        else if (place >= 0)
        {
            shelf.choose(place);
        }
        else if (language.contains(x, y))
        {
            changeLanguage();
        }
        else if (display.contains(x, y))
        {
            changeDisplay();
        }
        else if (leave.contains(x, y))
        {
            game.leave();
        }
        else if (isHeader(x, y))
        {
            game.openPage();
        }
    }

    /**
     * Tells whether a point is on the mark or on the text of the header.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @return {@code true} if it is.
     */
    private static boolean isHeader(double x, double y)
    {
        return x >= MARGIN && x < MARGIN + HEADER_WIDTH && y >= HEADER_Y && y < HEADER_Y + Assets.MARK_SIZE;
    }

    /**
     * Answers the mouse button or the finger: a click, or the strip that slides.
     *
     * @param input The input.
     * @param seconds The duration of the step, in seconds.
     */
    private void point(MenuInput input, double seconds)
    {
        final boolean pressed = input.wasPressed(Controls.CLICK);
        grip.update(pressed, input.getState().isDown(Controls.CLICK), getPointerX(), getPointerY(), seconds);
        if (pressed)
        {
            sliding = grip.getStartY() >= STRIP_Y && grip.getStartY() < STRIP_Y + Assets.THUMB_HEIGHT;
        }
        if (grip.isClick())
        {
            click(grip.getStartX(), grip.getStartY());
        }
        else if (sliding)
        {
            if (grip.getDistance() != 0.0)
            {
                shelf.drag(grip.getDistance());
            }
            if (grip.isDropped())
            {
                shelf.release(grip.getSpeed());
            }
        }
    }

    /**
     * Answers the keys and the buttons of a gamepad.
     *
     * @param input The input.
     */
    private void press(MenuInput input)
    {
        if (input.wasPressed(Controls.PLAY))
        {
            game.play();
        }
        else if (input.wasPressed(Controls.QUIT))
        {
            game.leave();
        }
        else if (input.wasPressed(Controls.LANGUAGE))
        {
            changeLanguage();
        }
        else if (input.wasPressed(Controls.DISPLAY))
        {
            changeDisplay();
        }
    }

    /**
     * Draws the pictures and the veil.
     *
     * @param commands The render commands.
     */
    private void renderCover(CommandBuffer commands)
    {
        final Assets assets = game.getAssets();
        if (opacity < 1.0)
        {
            assets.getCover(before).draw(commands).layer(LAYER_COVER);
        }
        assets.getCover(shown).draw(commands).alpha((float) opacity).layer(LAYER_COVER);
        assets.getVeil().draw(commands).layer(LAYER_VEIL);
    }

    /**
     * Draws the strip of the games.
     *
     * @param commands The render commands.
     */
    private void renderStrip(CommandBuffer commands)
    {
        final Assets assets = game.getAssets();
        final int pointed = findThumb(getPointerX(), getPointerY());
        final float reduced = game.getScale().getReduction();
        for (int place = 0; place < shelf.getGames().size(); place++)
        {
            final double left = MARGIN + shelf.getLeft(place);
            if (left < Game.WIDTH && left + Assets.THUMB_WIDTH > 0)
            {
                float alpha = place == pointed ? POINTED : DIMMED;
                if (place == shelf.getIndex())
                {
                    alpha = 1.0F;
                    Draw.bar(commands,
                             assets.getWhite(),
                             left - BORDER,
                             (double) STRIP_Y - BORDER,
                             Assets.THUMB_WIDTH + 2.0 * BORDER,
                             Assets.THUMB_HEIGHT + 2.0 * BORDER)
                        .tint(ORANGE)
                        .layer(LAYER_FRAME);
                }
                assets.getThumb(place)
                      .draw(commands)
                      .position((float) left, STRIP_Y)
                      .scale(reduced, reduced)
                      .alpha(alpha)
                      .layer(LAYER_THUMB);
            }
        }
    }

    /**
     * Draws the text of a button.
     *
     * @param button The button.
     * @param color The color, white instead under the pointer.
     */
    private void renderFooter(Button button, int color)
    {
        final int tint = isPointed(button) ? WHITE : color;
        game.getText().draw(button.getLabel(), button.getTextX(), button.getTextY(), 1, tint);
    }

    /**
     * Tells whether the pointer is on a button.
     *
     * @param button The button.
     * @return {@code true} if it is.
     */
    private boolean isPointed(Button button)
    {
        return button.contains(getPointerX(), getPointerY());
    }

    /**
     * Returns the horizontal position of the pointer in the layout.
     *
     * @return The position, in pixels.
     */
    private double getPointerX()
    {
        return game.getControls().getInput().getPointerX() / game.getScale().get();
    }

    /**
     * Returns the vertical position of the pointer in the layout.
     *
     * @return The position, in pixels.
     */
    private double getPointerY()
    {
        return game.getControls().getInput().getPointerY() / game.getScale().get();
    }

    /**
     * Draws the title of the chosen game as its menu does: its words in their colors.
     *
     * @param commands The render commands.
     */
    private void renderTitle(CommandBuffer commands)
    {
        final GameText text = game.getText();
        final CatalogGame chosen = shelf.getGame();
        text.draw(chosen.getLabel(), (double) MARGIN + SHADOW, (double) TITLE_Y + SHADOW, TITLE_SCALE, SHADE);
        double left = MARGIN;
        for (final CatalogGame.TitleWord word : chosen.getTitleWords())
        {
            text.draw(word.text(), left, TITLE_Y, TITLE_SCALE, word.color());
            left += text.width(word.text(), TITLE_SCALE);
        }
    }

    /**
     * Draws the layout at the scale of the frame, the reduced images made for it.
     *
     * @param commands The render commands.
     */
    private void applyScale(CommandBuffer commands)
    {
        final int scale = game.getScale().get();
        game.getAssets().fit(scale);
        if (view == null || view.width() != Game.WIDTH * scale)
        {
            view = new Viewport(0, 0, Game.WIDTH * scale, Game.HEIGHT * scale, scale);
        }
        commands.setViewport(view);
    }

    @Override
    public void enter()
    {
        shown = shelf.getIndex();
        before = shown;
        game.getScale().update();
        refresh();
    }

    @Override
    public void update(double stepSeconds)
    {
        game.getScale().update();
        final Controls controls = game.getControls();
        final int move = controls.pollMove(stepSeconds);
        if (move != 0)
        {
            shelf.move(move);
        }
        press(controls.getInput());
        point(controls.getInput(), stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        if (shown != shelf.getIndex())
        {
            before = shown;
            shown = shelf.getIndex();
            opacity = 0.0;
            refresh();
        }
        opacity = Math.min(1.0, opacity + unscaledDeltaSeconds / FADE);
        shelf.update(unscaledDeltaSeconds);

        final CommandBuffer commands = game.getCommands();
        final GameText text = game.getText();
        final GameStrings strings = game.getStrings();
        final CatalogGame chosen = shelf.getGame();
        applyScale(commands);
        renderCover(commands);
        renderStrip(commands);

        final Image mark = game.getAssets().getMark();
        final float reduced = game.getScale().getReduction();
        mark.draw(commands).position(MARGIN, HEADER_Y).scale(reduced, reduced).layer(LAYER_TEXT);
        final boolean page = isHeader(getPointerX(), getPointerY());
        text.draw(page ? HEADER_PAGE : HEADER,
                  (double) MARGIN + Assets.MARK_SIZE + HEADER_GAP,
                  HEADER_TEXT_Y,
                  1,
                  page ? BRIGHT : WHITE);
        text.drawRight(rank, (double) Game.WIDTH - MARGIN, HEADER_TEXT_Y, 1, WHITE);
        renderTitle(commands);
        text.draw(strings.get(chosen.getKind().getKey()), MARGIN, KIND_Y, 1, ORANGE);
        description.draw(commands, strings.get(chosen.getDescriptionKey()), 0, MARGIN, DESCRIPTION_Y);

        Draw.bar(commands,
                 game.getAssets().getWhite(),
                 play.getLeft(),
                 play.getTop(),
                 play.getWidth(),
                 play.getHeight())
            .tint(isPointed(play) ? BRIGHT : ORANGE)
            .layer(LAYER_FRAME);
        text.draw(play.getLabel(), play.getTextX(), play.getTextY(), 1, DARK);
        text.draw(strings.get(game.getHelpKey()), MARGIN, leave.getTextY(), 1, PALE);
        renderFooter(language, PALE);
        renderFooter(display, PALE);
        renderFooter(leave, PALE);
    }

    @Override
    public void exit()
    {
        // Nothing to stop: the launcher has no sound, and releases the images once it ends.
    }
}
