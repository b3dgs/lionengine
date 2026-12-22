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

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.codec.ogg.OggVorbisDecoder;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The music of the game (ADR-0272, "Music"): the menu theme, the march of a match with its battle layer started with it
 * and faded in and out by the fights seen ({@link Drums}), and the victory and defeat themes played once after the
 * march faded out (ADR-0286), streamed from OGG Vorbis in the music group. Without an audio backend every call does
 * nothing.
 */
final class Music
{
    /** The index of the victory or the defeat theme. */
    static final int THEME = 3;
    /** Time the march and its battle layer fade out at the end of a match, in seconds. */
    static final double END_FADE = 1.0;
    /** Extension of the music files. */
    private static final String OGG = "ogg";
    /** The menu theme. */
    private static final ResourceKey MENU_KEY = new ResourceKey("sounds/music_menu.ogg");
    /** The march of a match. */
    private static final ResourceKey MARCH_KEY = new ResourceKey("sounds/music_march.ogg");
    /** The battle layer of the march. */
    private static final ResourceKey BATTLE_KEY = new ResourceKey("sounds/music_battle.ogg");
    /** The victory theme. */
    private static final ResourceKey VICTORY_KEY = new ResourceKey("sounds/victory.ogg");
    /** The defeat theme. */
    private static final ResourceKey DEFEAT_KEY = new ResourceKey("sounds/defeat.ogg");

    /** The loader of the music. */
    private final LongSoundLoader loader;
    /** When the battle layer sounds. */
    private final Drums drums = new Drums();
    /** Player of the music, {@code null} without backend. */
    private Audio audio;
    /** The menu theme, once streamed. */
    private LongSound menu;
    /** The march, once streamed. */
    private LongSound march;
    /** The battle layer of the march, once streamed. */
    private LongSound battle;
    /** The victory theme, once streamed. */
    private LongSound victory;
    /** The defeat theme, once streamed. */
    private LongSound defeat;
    /** The music playing, {@code null} for none. */
    private LongSound playing;
    /** The voice of the music playing. */
    private int voice;
    /** The voice of the battle layer, {@link AudioBackend#NO_VOICE} if none. */
    private int battleVoice = AudioBackend.NO_VOICE;
    /** The theme to play once the march faded out, {@code null} if none. */
    private LongSound pending;
    /** Time before the theme plays, in seconds. */
    private double delay;

    /**
     * Creates the music, silent until attached.
     *
     * @param resources The resources of the game.
     */
    Music(Resources resources)
    {
        loader = new LongSoundLoader(resources);
        loader.setDecoder(OGG, new OggVorbisDecoder());
    }

    /**
     * Attaches the player of the music. Nothing is streamed yet: the first play does it, on the runtime thread.
     *
     * @param player The player.
     */
    void attach(Audio player)
    {
        audio = player;
    }

    /**
     * Streams the music at its first play, on the runtime thread.
     */
    private void open()
    {
        if (audio != null && menu == null)
        {
            menu = stream(MENU_KEY, true);
            march = stream(MARCH_KEY, true);
            battle = stream(BATTLE_KEY, true);
            victory = stream(VICTORY_KEY, false);
            defeat = stream(DEFEAT_KEY, false);
        }
    }

    /**
     * Streams a music, prepared to start at once.
     *
     * @param key The key of its OGG Vorbis file.
     * @param looping Whether it loops.
     * @return The music.
     */
    private LongSound stream(ResourceKey key, boolean looping)
    {
        final LongSound sound = loader.stream(key);
        sound.setLooping(looping);
        sound.prepare();
        return sound;
    }

    /**
     * Starts the theme of the end of a match once the march faded out.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        if (pending != null)
        {
            delay -= seconds;
            if (delay <= 0.0)
            {
                play(pending);
            }
        }
    }

    /**
     * Follows the fights seen in the view: the battle layer fades in while one is seen, out after a calm.
     *
     * @param seconds The step, in seconds.
     * @param fight Whether a fight was seen at this step.
     */
    void hearFight(double seconds, boolean fight)
    {
        final int change = drums.update(seconds, fight);
        if (audio != null && playing == march && change != Drums.NONE)
        {
            if (change == Drums.RISE)
            {
                battle.fade(Audio.MAX_GAIN, Drums.FADE_IN);
            }
            else
            {
                battle.fade(Audio.MIN_GAIN, Drums.FADE_OUT);
            }
        }
    }

    /**
     * Ends a match: the march and its battle layer fade out in {@value #END_FADE} s, then the victory or the defeat
     * theme plays once.
     *
     * @param won Whether the player won.
     */
    void end(boolean won)
    {
        if (audio != null && playing == march)
        {
            march.fade(Audio.MIN_GAIN, END_FADE);
            battle.fade(Audio.MIN_GAIN, END_FADE);
            pending = won ? victory : defeat;
            delay = END_FADE;
        }
    }

    /**
     * Plays the menu theme, the march stopped.
     */
    void playMenu()
    {
        open();
        play(menu);
    }

    /**
     * Plays the march of a match with its battle layer, silent, started in the same step; the menu theme stopped.
     */
    void playMarch()
    {
        open();
        if (audio != null && playing != march)
        {
            stop();
            playing = march;
            march.setGain(Audio.MAX_GAIN);
            battle.setGain(Audio.MIN_GAIN);
            drums.reset();
            voice = audio.play(march);
            battleVoice = audio.play(battle);
        }
    }

    /**
     * Plays a music, the other one stopped; nothing if it already plays.
     *
     * @param next The music.
     */
    private void play(LongSound next)
    {
        if (audio != null && playing != next)
        {
            stop();
            playing = next;
            voice = audio.play(next);
        }
    }

    /**
     * Stops the music that plays, the battle layer and the theme waiting.
     */
    private void stop()
    {
        if (playing != null)
        {
            audio.stop(voice);
        }
        if (battleVoice != AudioBackend.NO_VOICE)
        {
            audio.stop(battleVoice);
            battleVoice = AudioBackend.NO_VOICE;
        }
        pending = null;
    }

    /**
     * Returns the music playing.
     *
     * @return {@code 1} for the menu theme, {@code 2} for the march, {@link #THEME} for the victory or the defeat
     *         theme, {@code 0} for none or without a backend.
     */
    int getPlaying()
    {
        final int index;
        if (playing == null)
        {
            index = 0;
        }
        else if (playing == menu || playing == march)
        {
            index = playing == menu ? 1 : 2;
        }
        else
        {
            index = THEME;
        }
        return index;
    }

    /**
     * Returns the voice of the march.
     *
     * @return The voice, {@link AudioBackend#NO_VOICE} while the march does not play.
     */
    int getMarchVoice()
    {
        return playing == march ? voice : AudioBackend.NO_VOICE;
    }

    /**
     * Returns the voice of the battle layer.
     *
     * @return The voice, {@link AudioBackend#NO_VOICE} if none.
     */
    int getBattleVoice()
    {
        return battleVoice;
    }

    /**
     * Returns the gain of the battle layer, the target of its fade.
     *
     * @return The gain, from {@code 0} to {@code 1}.
     */
    double getBattleGain()
    {
        return battle == null ? Audio.MIN_GAIN : battle.getGain();
    }

    /**
     * Releases the music, if it was streamed.
     */
    void release()
    {
        if (menu != null)
        {
            menu.release();
            march.release();
            battle.release();
            victory.release();
            defeat.release();
        }
    }
}
