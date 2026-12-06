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

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.Toggle;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The options page and the listener of {@link ValueWidgetsExample}: a fullscreen toggle, a difficulty choice, a music
 * volume slider from 0 to 100 by steps of 5 and a return button, in a column. The texts come from the game; here they
 * are constants. The listener applies each value the player changes, as a game does with its settings: the volume to
 * the music group of the {@link Audio} ({@link MixerGroup#setGain(double)}, the slider of {@code MixerGroupExample}),
 * and writes down what it did.
 */
final class OptionsMenu implements UiListener
{
    /** Left edge of the widgets, in pixels of the frame. */
    static final int LEFT = 60;
    /** Top edge of the first widget, in pixels of the frame. */
    static final int TOP = 40;
    /** Width of a widget, in pixels. */
    static final int WIDTH = 200;
    /** Height of a widget, in pixels. */
    static final int HEIGHT = 14;
    /** Space between two widgets, in pixels. */
    static final int SPACING = 4;
    /** Highest volume of the slider, the gain {@code 1}. */
    static final int MAX_VOLUME = 100;
    /** Step of the volume slider. */
    private static final int VOLUME_STEP = 5;

    /** The audio system whose music group the slider sets. */
    private final Audio audio;
    /** What the game did, in order. */
    private final List<String> events = new ArrayList<>();
    /** The fullscreen toggle. */
    private final Toggle fullscreen = new Toggle(ValueWidgetsExample.FULLSCREEN, "FULLSCREEN", "OFF", "ON");
    /** The difficulty choice. */
    private final Choice difficulty = new Choice(ValueWidgetsExample.DIFFICULTY,
                                                 "DIFFICULTY",
                                                 "EASY",
                                                 "NORMAL",
                                                 "HARD");
    /** The music volume slider. */
    private final Slider music = new Slider(ValueWidgetsExample.MUSIC, "MUSIC", 0, MAX_VOLUME, VOLUME_STEP);

    /**
     * Creates the listener.
     *
     * @param audio The audio system whose music group the slider sets.
     */
    OptionsMenu(Audio audio)
    {
        super();

        this.audio = audio;
    }

    /**
     * Creates the options page with the values of the settings of the game, and sets the music volume from them.
     *
     * @param screen The screen of the page.
     * @param volume The music volume of the settings, from 0 to {@link #MAX_VOLUME}.
     * @return The page, to open.
     */
    Page createPage(UiScreen screen, int volume)
    {
        final Page page = new Page(screen);
        page.add(fullscreen);
        page.add(difficulty);
        music.setValue(volume);
        applyVolume();
        page.add(music);
        page.add(new Button(ValueWidgetsExample.RETURN, "RETURN"));
        page.setWrap(false);
        page.column(LEFT, TOP, WIDTH, HEIGHT, SPACING);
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
    public void onFocused(Widget widget)
    {
        events.add("move " + widget.getId());
    }

    @Override
    public void onChanged(Widget widget)
    {
        if (widget == music)
        {
            applyVolume();
        }
        events.add(widget.getId() + " " + widget.getValueText());
    }

    @Override
    public void onActivated(Widget widget)
    {
        events.add("activate " + widget.getId());
    }

    @Override
    public void onBack(Page page)
    {
        events.add("back");
    }

    /**
     * Sets the gain of the music group from the value of the slider.
     */
    private void applyVolume()
    {
        final double gain = music.getValue() / (double) MAX_VOLUME;
        audio.getGroup(MixerGroup.MUSIC).setGain(gain);
    }
}
