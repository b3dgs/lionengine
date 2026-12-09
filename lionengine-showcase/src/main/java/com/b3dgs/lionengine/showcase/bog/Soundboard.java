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

import java.util.Arrays;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.LongSound;
import com.b3dgs.lionengine.audio.LongSoundLoader;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.ShortSound;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.VariantSet;
import com.b3dgs.lionengine.audio.VoicePolicy;
import com.b3dgs.lionengine.audio.codec.ogg.OggVorbisDecoder;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The sounds of the game (ADR-0272, "Sounds", "Music"): the effects of the interface (a move and a choice in the menu,
 * back, an order refused, the alarm of an attack and the stingers of a victory and a defeat), the voices of each
 * faction when its units are selected and when they take an order, two variants each, and the music, the menu theme,
 * the march of a match with its battle layer started with it and faded in and out by the fights seen ({@link Drums}),
 * and the victory and defeat themes played once after the march faded out (ADR-0286), streamed from OGG Vorbis in the
 * music group.
 *
 * <p>
 * The shared {@code GameSounds} plays one effect a step and one music: the game has its own board. An effect is not
 * started again within {@value #REPEAT} s, so it plays at most once a step. The sounds of the world (batch 2,
 * {@link Noises}) are positional, the listener at the middle of the view. The voices draw their variant from a
 * random source of the view, never from the rules. Without an audio backend the game plays silently: every call does
 * nothing.
 * </p>
 */
final class Soundboard
{
    /** The effect of a move in the menu. */
    static final int MENU_MOVE = 0;
    /** The effect of a choice in the menu. */
    static final int MENU_CHOICE = 1;
    /** The effect of going back in the menu. */
    static final int MENU_BACK = 2;
    /** The effect of an order refused. */
    static final int REFUSED = 3;
    /** The horn of an attack on the side of the player (ADR-0286). */
    static final int ALARM = 4;
    /** The stinger of a victory. */
    static final int STINGER_VICTORY = 5;
    /** The stinger of a defeat. */
    static final int STINGER_DEFEAT = 6;
    /** A line of the chat received (ADR-0288). */
    static final int CHAT = 7;
    /** A player joined the lobby (ADR-0288). */
    static final int JOINED = 8;
    /** A player left the lobby or the match (ADR-0288). */
    static final int LEFT = 9;
    /** The music index of the victory or the defeat theme. */
    static final int THEME = 3;
    /** Time the march and its battle layer fade out at the end of a match, in seconds. */
    static final double END_FADE = 1.0;
    /** Least time between two starts of one effect, in seconds. */
    static final double REPEAT = 0.1;
    /** Number of effects playing at once at most. */
    private static final int VOICE_COUNT = 12;
    /** Extension of the music files. */
    private static final String OGG = "ogg";
    /** Start of the key of a sound. */
    private static final String FOLDER = "sounds/";
    /** End of the key of an effect. */
    private static final String WAV = ".wav";
    /** The effects, in the order of their constants. */
    private static final String[] EFFECT_NAMES =
    {
        "menu_move", "menu_choice", "menu_back", "refused", "alarm", "stinger_victory", "stinger_defeat", "chat",
        "joined", "left"
    };
    /** The voices: the selection, then the order, of each faction in its order; each in two variants. */
    private static final String[] VOICE_NAMES =
    {
        "goblin_select", "goblin_order", "skeleton_select", "skeleton_order"
    };
    /** Seed of the variants of the voices, the random source of the view. */
    private static final long SEED = 0x5B06L;
    /** The menu theme. */
    private static final ResourceKey MENU_THEME = new ResourceKey("sounds/music_menu.ogg");
    /** The march of a match. */
    private static final ResourceKey MARCH_KEY = new ResourceKey("sounds/music_march.ogg");
    /** The battle layer of the march. */
    private static final ResourceKey BATTLE_KEY = new ResourceKey("sounds/music_battle.ogg");
    /** The victory theme. */
    private static final ResourceKey VICTORY_KEY = new ResourceKey("sounds/victory.ogg");
    /** The defeat theme. */
    private static final ResourceKey DEFEAT_KEY = new ResourceKey("sounds/defeat.ogg");

    /** The short sounds. */
    private final ShortSoundCache cache;
    /** The loader of the music. */
    private final LongSoundLoader loader;
    /** The time of each effect and voice last started, in seconds of the board. */
    private final double[] played = new double[EFFECT_NAMES.length + VOICE_NAMES.length];
    /** Player of the sounds, {@code null} without backend. */
    private Audio audio;
    /** The effects, once attached. */
    private ShortSound[] effects;
    /** The sounds of the voices, two by voice, once attached. */
    private ShortSound[] voiceSounds;
    /** The voices, once attached. */
    private VariantSet[] voices;
    /** The menu theme, once attached. */
    private LongSound menu;
    /** The march, once attached. */
    private LongSound march;
    /** The battle layer of the march. */
    private LongSound battle;
    /** The victory theme, once. */
    private LongSound victory;
    /** The defeat theme, once. */
    private LongSound defeat;
    /** The voice of the battle layer, {@link AudioBackend#NO_VOICE} if none. */
    private int battleVoice = AudioBackend.NO_VOICE;
    /** The theme to play once the march faded out, {@code null} if none. */
    private LongSound pending;
    /** Time before the theme plays, in seconds. */
    private double delay;
    /** When the battle layer sounds. */
    private final Drums drums = Drums.create();
    /** The music playing, {@code null} for none. */
    private LongSound music;
    /** The voice of the music playing. */
    private int musicVoice;
    /** The sounds of the world, once attached. */
    private Noises noises;
    /** Time of the board, in seconds. */
    private double time;

    /**
     * Creates the sounds, silent until a backend is attached.
     *
     * @param resources The resources of the game.
     */
    Soundboard(Resources resources)
    {
        cache = new ShortSoundCache(resources);
        loader = new LongSoundLoader(resources);
        loader.setDecoder(OGG, new OggVorbisDecoder());
        Arrays.fill(played, Double.NEGATIVE_INFINITY);
    }

    /**
     * Attaches the audio backend and loads the effects and the voices; called once, before the start, on the thread
     * that wires the game. The music is streamed at its first play, on the runtime thread, which then owns its loader:
     * on Android the game is wired on the main thread and runs on the GL thread (ADR-0018, ADR-0290).
     *
     * @param backend The audio backend, {@code null} to stay silent.
     */
    void attach(AudioBackend backend)
    {
        if (backend != null)
        {
            audio = new Audio(backend, VOICE_COUNT, VoicePolicy.STEAL);
            effects = new ShortSound[EFFECT_NAMES.length];
            for (int i = 0; i < EFFECT_NAMES.length; i++)
            {
                effects[i] = cache.load(new ResourceKey(FOLDER + EFFECT_NAMES[i] + WAV));
            }
            voiceSounds = new ShortSound[VOICE_NAMES.length * 2];
            voices = new VariantSet[VOICE_NAMES.length];
            for (int i = 0; i < VOICE_NAMES.length; i++)
            {
                voiceSounds[i * 2] = cache.load(new ResourceKey(FOLDER + VOICE_NAMES[i] + "_1" + WAV));
                voiceSounds[i * 2 + 1] = cache.load(new ResourceKey(FOLDER + VOICE_NAMES[i] + "_2" + WAV));
                voices[i] = VariantSet.random(SEED + i, voiceSounds[i * 2], voiceSounds[i * 2 + 1]);
            }
            noises = Noises.load(cache, audio);
        }
    }

    /**
     * Streams the music at its first play, on the runtime thread.
     */
    private void openMusic()
    {
        if (audio != null && menu == null)
        {
            menu = stream(MENU_THEME, true);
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
     * Sets the volumes.
     *
     * @param musicVolume The music volume, from {@code 0} to the largest volume.
     * @param effectsVolume The effects volume, from {@code 0} to the largest volume.
     * @param maxVolume The largest volume, at a gain of {@code 1}.
     */
    void setVolumes(int musicVolume, int effectsVolume, int maxVolume)
    {
        if (audio != null)
        {
            audio.getGroup(MixerGroup.MUSIC).setGain(musicVolume / (double) maxVolume);
            audio.getGroup(MixerGroup.EFFECTS).setGain(effectsVolume / (double) maxVolume);
        }
    }

    /**
     * Advances the time of the board by a step.
     *
     * @param seconds The step, in seconds.
     */
    void update(double seconds)
    {
        time += seconds;
        if (pending != null)
        {
            delay -= seconds;
            if (delay <= 0.0)
            {
                final LongSound theme = pending;
                stopMusic();
                music = theme;
                musicVoice = audio.play(theme);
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
        if (audio != null && music == march && change != Drums.NONE)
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
     * Ends a match: its stinger at once, the march and its battle layer fading out in {@value #END_FADE} s, then the
     * victory or the defeat theme once.
     *
     * @param won Whether the player won.
     */
    void end(boolean won)
    {
        play(won ? STINGER_VICTORY : STINGER_DEFEAT);
        if (audio != null && music == march)
        {
            march.fade(Audio.MIN_GAIN, END_FADE);
            battle.fade(Audio.MIN_GAIN, END_FADE);
            pending = won ? victory : defeat;
            delay = END_FADE;
        }
    }

    /**
     * Plays an effect of the interface, unless it started less than {@value #REPEAT} s ago.
     *
     * @param effect The effect, such as {@link #MENU_MOVE}.
     */
    void play(int effect)
    {
        if (audio != null && isFree(effect))
        {
            audio.play(effects[effect]);
        }
    }

    /**
     * Plays the voice of a faction, unless it started less than {@value #REPEAT} s ago.
     *
     * @param faction The faction.
     * @param order {@code true} for the voice of an order taken, {@code false} for a selection.
     */
    void playVoice(Faction faction, boolean order)
    {
        final int voice = faction.ordinal() * 2 + (order ? 1 : 0);
        if (audio != null && isFree(EFFECT_NAMES.length + voice))
        {
            audio.play(voices[voice]);
        }
    }

    /**
     * Tells whether a sound may start: it did not start within {@value #REPEAT} s, and takes the time if so.
     *
     * @param index The index of the sound.
     * @return {@code true} if it may start.
     */
    private boolean isFree(int index)
    {
        final boolean free = time - played[index] >= REPEAT;
        if (free)
        {
            played[index] = time;
        }
        return free;
    }

    /**
     * Asks for the sound of an event of the world at its place, started by {@link #playWorld()}.
     *
     * @param kind The kind of the event; an event without a sound is left.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    void ask(int kind, double x, double y)
    {
        final int sound = Noises.of(kind);
        if (noises != null && sound >= 0)
        {
            noises.ask(sound, x, y);
        }
    }

    /**
     * Starts the sounds of the world asked at the step.
     */
    void playWorld()
    {
        if (noises != null)
        {
            noises.play(time);
        }
    }

    /**
     * Places the listener of the sounds of the world.
     *
     * @param x The horizontal coordinate of the middle of the view, in meters.
     * @param y The vertical coordinate of the middle of the view, in meters.
     */
    void setListener(double x, double y)
    {
        if (audio != null)
        {
            audio.setListener(x, y);
        }
    }

    /**
     * Plays the menu theme, the march stopped.
     */
    void playMenuMusic()
    {
        openMusic();
        playMusic(menu);
    }

    /**
     * Plays the march of a match with its battle layer, silent, started in the same step; the menu theme stopped.
     */
    void playMarch()
    {
        openMusic();
        if (audio != null && music != march)
        {
            stopMusic();
            music = march;
            march.setGain(Audio.MAX_GAIN);
            battle.setGain(Audio.MIN_GAIN);
            drums.reset();
            musicVoice = audio.play(march);
            battleVoice = audio.play(battle);
        }
    }

    /**
     * Plays a music in a loop, the other one stopped; nothing if it already plays.
     *
     * @param next The music.
     */
    private void playMusic(LongSound next)
    {
        if (audio != null && music != next)
        {
            stopMusic();
            music = next;
            musicVoice = audio.play(next);
        }
    }

    /**
     * Stops the music that plays, the battle layer and the theme waiting.
     */
    private void stopMusic()
    {
        if (music != null)
        {
            audio.stop(musicVoice);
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
    int getMusic()
    {
        final int index;
        if (music == null)
        {
            index = 0;
        }
        else if (music == menu || music == march)
        {
            index = music == menu ? 1 : 2;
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
        return music == march ? musicVoice : AudioBackend.NO_VOICE;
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
     * Returns the audio system, which the game attaches to its wiring so that it pauses in the background.
     *
     * @return The audio system, {@code null} without an audio backend.
     */
    Audio getAudio()
    {
        return audio;
    }

    /**
     * Releases the sounds; called once, when the game ends.
     */
    void release()
    {
        if (audio != null)
        {
            noises.release();
            releaseMusic();
            for (final ShortSound effect : effects)
            {
                effect.release();
            }
            for (final ShortSound sound : voiceSounds)
            {
                sound.release();
            }
        }
    }

    /**
     * Releases the music, if it was streamed.
     */
    private void releaseMusic()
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
