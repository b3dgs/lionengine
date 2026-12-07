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

import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.ListBox;
import com.b3dgs.lionengine.ui.ListRows;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.Toggle;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The pages and the listener of the menus of {@link MenuDemoScene}: a title page (play, load, options, quit), an
 * options page with every kind of widget (a heading label, a fullscreen toggle, a difficulty choice, music and sound
 * volume sliders, a disabled key button, a return button) and a load page (a list of six save slots and a return
 * button), in columns of framed widgets (REQ-UI-001 to REQ-UI-006, ADR-0222).
 *
 * <p>
 * The listener turns the events into the requests the scene reads: play (the play button or a slot of the list) and
 * quit; the return buttons close their page. The settings stay in the widgets, which a game would save.
 * </p>
 */
final class MenuDemoPages implements UiListener, ListRows
{
    /** Id of the heading of the title page. */
    static final String TITLE_ID = "title";
    /** Id of the play button. */
    static final String PLAY_ID = "play";
    /** Id of the load button. */
    static final String LOAD_ID = "load";
    /** Id of the options button. */
    static final String OPTIONS_ID = "options";
    /** Id of the quit button. */
    static final String QUIT_ID = "quit";
    /** Id of the fullscreen toggle. */
    static final String FULLSCREEN_ID = "fullscreen";
    /** Id of the difficulty choice. */
    static final String DIFFICULTY_ID = "difficulty";
    /** Id of the music volume slider. */
    static final String MUSIC_ID = "music";
    /** Id of the sound volume slider. */
    static final String SOUND_ID = "sound";
    /** Id of the disabled key button. */
    static final String KEYS_ID = "keys";
    /** Id of the list of save slots. */
    static final String SLOTS_ID = "slots";
    /** Left edge of the columns, in pixels of the frame. */
    static final int LEFT = 70;
    /** Width of the columns, in pixels. */
    static final int WIDTH = 180;
    /** Height of a widget, in pixels. */
    static final int HEIGHT = 16;
    /** Space between two widgets, in pixels. */
    static final int SPACING = 2;
    /** Top edge of the title page. */
    static final int TITLE_TOP = 50;
    /** Top edge of the options and load pages. */
    static final int PAGE_TOP = 22;
    /** Number of save slots. */
    static final int SLOT_COUNT = 6;
    /** Height of a row of the list. */
    static final int ROW_HEIGHT = 14;

    /** Id of the heading of the options page. */
    private static final String OPTIONS_TITLE = "options-title";
    /** Id of the return button of the options page. */
    private static final String OPTIONS_RETURN = "options-return";
    /** Id of the heading of the load page. */
    private static final String LOAD_TITLE = "load-title";
    /** Id of the return button of the load page. */
    private static final String LOAD_RETURN = "load-return";
    /** Text of the options button and heading. */
    private static final String OPTIONS_TEXT = "Options";
    /** Text of a return button. */
    private static final String RETURN_TEXT = "Return";
    /** Highest volume. */
    private static final int MAX_VOLUME = 100;
    /** Step of a volume. */
    private static final int VOLUME_STEP = 10;
    /** Initial music volume. */
    private static final int MUSIC_VOLUME = 70;
    /** Initial sound volume. */
    private static final int SOUND_VOLUME = 80;
    /** Text of a slot, before its number. */
    private static final String SLOT = "Slot ";
    /** Text of a used slot, after its number. */
    private static final String SAVED = "   Forest, level ";
    /** Text of an empty slot, after its number. */
    private static final String EMPTY = "   Empty";
    /** Number of slots holding a save. */
    private static final int SAVED_SLOTS = 3;

    /** The screen of the menus. */
    private final UiScreen screen;
    /** The fullscreen toggle. */
    private final Toggle fullscreen = new Toggle(FULLSCREEN_ID, "Fullscreen", "Off", "On");
    /** The difficulty choice. */
    private final Choice difficulty = new Choice(DIFFICULTY_ID, "Difficulty", "Easy", "Normal", "Hard");
    /** The music volume slider. */
    private final Slider music = new Slider(MUSIC_ID, "Music", 0, MAX_VOLUME, VOLUME_STEP);
    /** The sound volume slider. */
    private final Slider sound = new Slider(SOUND_ID, "Sound", 0, MAX_VOLUME, VOLUME_STEP);
    /** The list of save slots. */
    private final ListBox slots = new ListBox(SLOTS_ID, this, ROW_HEIGHT);
    /** {@code true} once the player asked to play, until the scene takes the request. */
    private boolean play;
    /** {@code true} once the player asked to quit. */
    private boolean quit;

    /**
     * Creates the pages of a screen.
     *
     * @param screen The screen of the menus.
     */
    MenuDemoPages(UiScreen screen)
    {
        super();

        this.screen = screen;
        music.setValue(MUSIC_VOLUME);
        sound.setValue(SOUND_VOLUME);
    }

    /**
     * Creates the options and load pages, then the title page whose buttons open them.
     *
     * @return The title page, to open first.
     */
    Page createPages()
    {
        final Page title = new Page(screen);
        title.add(new Label(TITLE_ID, "Menu demo"));
        title.add(new Button(PLAY_ID, "Play"));
        title.add(new Button(LOAD_ID, "Load", createLoad()));
        title.add(new Button(OPTIONS_ID, OPTIONS_TEXT, createOptions()));
        title.add(new Button(QUIT_ID, "Quit"));
        title.column(LEFT, TITLE_TOP, WIDTH, HEIGHT, SPACING);
        return title;
    }

    /**
     * Creates the options page: a heading, the settings, a disabled button and a return button.
     *
     * @return The page.
     */
    private Page createOptions()
    {
        final Page options = new Page(screen);
        options.add(new Label(OPTIONS_TITLE, OPTIONS_TEXT));
        options.add(fullscreen);
        options.add(difficulty);
        options.add(music);
        options.add(sound);
        final Button keys = new Button(KEYS_ID, "Keys");
        keys.setValueText("Arrows");
        keys.setEnabled(false);
        options.add(keys);
        options.add(new Button(OPTIONS_RETURN, RETURN_TEXT));
        options.setWrap(false);
        options.column(LEFT, PAGE_TOP, WIDTH, HEIGHT, SPACING);
        return options;
    }

    /**
     * Creates the load page: a heading, the list of save slots and a return button.
     *
     * @return The page.
     */
    private Page createLoad()
    {
        final Page load = new Page(screen);
        load.add(new Label(LOAD_TITLE, "Load game"));
        load.add(slots);
        final Button back = new Button(LOAD_RETURN, RETURN_TEXT);
        load.add(back);
        load.column(LEFT, PAGE_TOP, WIDTH, HEIGHT, SPACING);
        final int listTop = PAGE_TOP + HEIGHT + SPACING;
        final int listHeight = SLOT_COUNT * ROW_HEIGHT;
        slots.setBounds(LEFT, listTop, WIDTH, listHeight);
        back.setBounds(LEFT, listTop + listHeight + SPACING, WIDTH, HEIGHT);
        return load;
    }

    /**
     * Takes the request to play.
     *
     * @return {@code true} once after the player asked to play.
     */
    boolean takePlay()
    {
        final boolean taken = play;
        play = false;
        return taken;
    }

    /**
     * Tells whether the player asked to quit.
     *
     * @return {@code true} once the quit button was activated.
     */
    boolean isQuit()
    {
        return quit;
    }

    /**
     * Returns the fullscreen toggle.
     *
     * @return The toggle.
     */
    Toggle getFullscreen()
    {
        return fullscreen;
    }

    /**
     * Returns the difficulty choice.
     *
     * @return The choice.
     */
    Choice getDifficulty()
    {
        return difficulty;
    }

    /**
     * Returns the music volume slider.
     *
     * @return The slider.
     */
    Slider getMusic()
    {
        return music;
    }

    /**
     * Returns the list of save slots.
     *
     * @return The list.
     */
    ListBox getSlots()
    {
        return slots;
    }

    @Override
    public int size()
    {
        return SLOT_COUNT;
    }

    @Override
    public void get(int index, StringBuilder builder)
    {
        builder.append(SLOT).append(index + 1);
        if (index < SAVED_SLOTS)
        {
            builder.append(SAVED).append(index + 2);
        }
        else
        {
            builder.append(EMPTY);
        }
    }

    @Override
    public void onActivated(Widget widget)
    {
        final String id = widget.getId();
        if (PLAY_ID.equals(id) || widget == slots)
        {
            play = true;
        }
        else if (QUIT_ID.equals(id))
        {
            quit = true;
        }
        else if (OPTIONS_RETURN.equals(id) || LOAD_RETURN.equals(id))
        {
            screen.closePage();
        }
    }
}
