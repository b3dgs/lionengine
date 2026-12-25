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
package com.b3dgs.lionengine.showcase.fell.app.audio;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.DuelEvent;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Feat;
import com.b3dgs.lionengine.showcase.fell.FeatKind;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Weapon;

/**
 * The sounds of the game, as the scenes use them: the music, the wind, the sound of each event of the rules heard from
 * its place, and the sounds of the menu (REQ-DOC-001, ADR-0504).
 *
 * <p>
 * The sounds are read by the constructor and played once {@link #attach(AudioBackend)} gave the output of the
 * platform; without it the game plays in silence, and a file missing or broken is a sound that is not heard. Runtime
 * thread only; playing the events of a step allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Sounds
{
    /** Cutoff of the music during a pause, in hertz. */
    static final double MUFFLED = 700.0;
    /** Steps from a cut to its blood, which the sound of the cut holds the first of. */
    static final int CUT_DELAY = 18;
    /** Steps from a deadly blow without a cut to its blood. */
    static final int BLOW_DELAY = 6;
    /** Steps from the last blow of a match to its fanfare, so that the blow and the bell are heard. */
    static final int VICTORY_DELAY = 24;
    /** Strength from which a thunder is near by. */
    static final double THUNDER_NEAR = 0.7;
    /** Strength from which a thunder is over the hills, and not far away. */
    static final double THUNDER_MIDDLE = 0.35;

    /** Places of the sky a thunder comes from. */
    private static final int CLAP_PLACES = 5;
    /** Place of a clap in the middle of the sky. */
    private static final int MIDDLE_PLACE = CLAP_PLACES / 2;
    /** Order these places are taken in. */
    private static final int CLAP_STRIDE = 3;
    /** Pan between two of these places. */
    private static final double CLAP_PAN = 0.25;

    /** Pan of the cheer of an army, on its side. */
    private static final double CHEER_PAN = 0.45;
    /** Time left above which a second told is the first one, in seconds. */
    private static final double FIRST_WARNING = Tuning.WARNING_SECONDS - 0.5;
    /** Effects of the events that always play the same one, by kind, {@code null} for another event. */
    private static final Cue[] CUES = createCues();

    /** Effects. */
    private final Effects effects;
    /** Music, wind, weather and distant battle. */
    private final Ambience ambience;
    /** Gain of the music, of the wind, of the weather and of the distant battle. */
    private double musicGain = 1.0;
    /** Gain of the effects. */
    private double effectsGain = 1.0;
    /** {@code true} while the music is muffled. */
    private boolean pauseMuffled;
    /** Steps left before the blood of the last death, {@code 0} for none. */
    private int spurt;
    /** Place of the last thunder. */
    private int claps;
    /** Pan of that blood. */
    private double spurtPan;
    /** Steps left before the fanfare, {@code 0} for none. */
    private int victory;
    /** {@code true} once the bell rang in the step. */
    private boolean rung;
    /** Voice of the last short breath. */
    private int breath = AudioBackend.NO_VOICE;
    /** {@code true} once released. */
    private boolean released;
    /** Audio system, silent until an output is attached. */
    private Audio audio = new Audio(new SilentAudioBackend());

    /**
     * Creates the sounds and reads their files.
     *
     * @param resources The resources of the game, serving the sounds under {@code sounds/}.
     */
    public Sounds(Resources resources)
    {
        effects = new Effects(resources);
        ambience = new Ambience(resources);
    }

    /**
     * Plays through an output from now on.
     *
     * @param backend The audio output of the platform.
     */
    public void attach(AudioBackend backend)
    {
        audio = new Audio(backend);
        applyVolumes();
        setMuffled(pauseMuffled);
        ambience.move(audio);
    }

    /**
     * Returns the audio system the sounds play through, which the game pauses in the background.
     *
     * @return The audio system.
     */
    public Audio getAudio()
    {
        return audio;
    }

    /**
     * Sets the volumes.
     *
     * @param music The volume of the music, of the wind, of the rain and of the distant battle, from {@code 0} to
     *            {@code max}.
     * @param sounds The volume of the effects, from {@code 0} to {@code max}.
     * @param max The highest volume of the settings, positive.
     */
    public void setVolumes(int music, int sounds, int max)
    {
        musicGain = music / (double) max;
        effectsGain = sounds / (double) max;
        applyVolumes();
    }

    /**
     * Starts the music, the wind, the loops of the weather and that of the distant battle if they do not play, from the
     * scene that needs them.
     */
    public void startMusic()
    {
        if (!released)
        {
            ambience.start(audio);
        }
    }

    /**
     * Muffles the music, the wind, the rain and the distant battle during a pause, or plays them clear again.
     *
     * @param paused {@code true} during a pause.
     */
    public void setMuffled(boolean paused)
    {
        pauseMuffled = paused;
        audio.getGroup(MixerGroup.MUSIC).setLowPass(paused ? MUFFLED : Audio.NO_LOW_PASS);
    }

    /**
     * Plays the sounds of the events and of the feats of the last step of a duel, each heard from its place. Called
     * once for each step of the rules, never for a step skipped, which would play the last events again.
     *
     * @param duel The duel, its step done.
     * @param centerX The place along the arena the frame is centered on, in meters.
     * @param halfWidth Half the width of the arena the frame shows, in meters, positive: an event at
     *            {@code centerX + halfWidth} is heard fully on the right.
     * @param gore {@code true} to play the sounds of blood and cuts.
     */
    public void play(Duel duel, double centerX, double halfWidth, boolean gore)
    {
        play(duel, centerX, halfWidth, gore, gore);
    }

    /**
     * Plays the sounds of the events and of the feats of the last step of a duel, as
     * {@link #play(Duel, double, double, boolean)}, the blood apart from the cuts.
     *
     * @param duel The duel, its step done.
     * @param centerX The place along the arena the frame is centered on, in meters.
     * @param halfWidth Half the width of the arena the frame shows, in meters, positive.
     * @param blood {@code true} to play the sounds of blood.
     * @param cuts {@code true} to play the sound of a limb or a head cut off by the blow that kills.
     */
    public void play(Duel duel, double centerX, double halfWidth, boolean blood, boolean cuts)
    {
        playLate();
        rung = false;
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            final DuelEvent event = duel.getEvent(i);
            final double pan = (event.getX() - centerX) / halfWidth;
            if (event.getKind() == EventKind.DEATH)
            {
                playDeath(event, pan, blood, cuts);
            }
            else
            {
                playEvent(duel, event, pan);
            }
        }
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            final Feat feat = duel.getFeat(i);
            if (feat.getKind() != FeatKind.SPECIAL_END)
            {
                play(getCue(feat), feat.getStrength(), (feat.getX() - centerX) / halfWidth);
            }
        }
    }

    /**
     * Plays a cut head that meets the ground.
     *
     * @param pan The place it is heard from, from {@code -1} on the left to {@code 1} on the right.
     * @param gain The strength of the shock, from {@code 0} to {@code 1}.
     */
    public void playHeadBounce(double pan, double gain)
    {
        play(Cue.HEAD, gain, pan);
    }

    /**
     * Sets how loud the rain and the wind are heard, at each step: their loops follow the weather of the stage,
     * a moment behind it, so that no change is heard as a jump. Not called, they hold, as during a pause, which muffles
     * them with the music; a scene without a weather gives {@code 0} at each step until they fade.
     *
     * @param rain The strength of the rain, {@code 0} without rain, {@code 1} in the heaviest.
     * @param wind The strength of the wind, {@code 0} in still air, {@code 1} in the gusts of a storm.
     */
    public void setWeather(double rain, double wind)
    {
        if (!released)
        {
            ambience.setWeather(rain, wind);
        }
    }

    /**
     * Sets how loud the battle behind the duel is heard, at each step: its murmur follows that of the stage, a moment
     * behind it, so that no change is heard as a jump, and a storm covers a part of it. Not called, it holds, as during
     * a pause, which muffles it with the music; a scene without a battle gives {@code 0} at each step until it fades.
     *
     * @param strength The strength, {@code 0} without a battle, {@code 1} at the height of a clash.
     */
    public void setBattle(double strength)
    {
        if (!released)
        {
            ambience.setBattle(strength);
        }
    }

    /**
     * Plays the cheer of an army far behind the duel, at once, a little on its side.
     *
     * @param side The army, {@code 0} for the crimson one, on the left, any other number for the azure one, on the
     *            right: the ordinal of its {@link Side}.
     * @param strength The strength, from {@code 0} to {@code 1}.
     */
    public void playCheer(int side, double strength)
    {
        play(Cue.CHEER, strength, side == Side.LEFT.ordinal() ? -CHEER_PAN : CHEER_PAN);
    }

    /**
     * Plays the horn of a charge far behind the duel, at once, in the middle.
     *
     * @param strength The strength, from {@code 0} to {@code 1}.
     */
    public void playHorn(double strength)
    {
        play(Cue.FAR_HORN, strength, Audio.CENTER_PAN);
    }

    /**
     * Plays a clap of thunder at once: near by from a strength of {@value #THUNDER_NEAR}, over the hills from
     * {@value #THUNDER_MIDDLE}, far away below. Each one comes from another side of the sky.
     *
     * @param strength The strength of the clap in {@code (0, 1]}: a near one is the strongest.
     */
    public void playThunder(double strength)
    {
        claps = (claps + CLAP_STRIDE) % CLAP_PLACES;
        final double pan = (claps - MIDDLE_PLACE) * CLAP_PAN;
        final Cue far = strength >= THUNDER_MIDDLE ? Cue.THUNDER_MIDDLE : Cue.THUNDER_FAR;
        play(strength >= THUNDER_NEAR ? Cue.THUNDER_NEAR : far, strength, pan);
    }

    /**
     * Plays the cry of a crow.
     *
     * @param pan The place it is heard from, from {@code -1} on the left to {@code 1} on the right.
     * @param gain How near it is, from {@code 0} to {@code 1}.
     */
    public void playCrow(double pan, double gain)
    {
        play(Cue.CROW, gain, pan);
    }

    /**
     * Plays the sound of a move in a menu.
     */
    public void playMenu()
    {
        play(Cue.MENU, 1.0, Audio.CENTER_PAN);
    }

    /**
     * Plays the sound of a choice in a menu.
     */
    public void playSelect()
    {
        play(Cue.SELECT, 1.0, Audio.CENTER_PAN);
    }

    /**
     * Releases the sounds; calling it again does nothing.
     */
    public void release()
    {
        if (!released)
        {
            released = true;
            audio.stopAll();
            effects.release();
            ambience.release();
        }
    }

    /**
     * Gives the volumes to the groups of the audio system.
     */
    private void applyVolumes()
    {
        audio.getGroup(MixerGroup.MUSIC).setGain(musicGain);
        audio.getGroup(MixerGroup.EFFECTS).setGain(effectsGain);
    }

    /**
     * Plays an effect, unless the sounds are released.
     *
     * @param cue The effect.
     * @param strength The strength.
     * @param pan The pan.
     * @return The voice, {@link AudioBackend#NO_VOICE} if nothing plays it.
     */
    private int play(Cue cue, double strength, double pan)
    {
        return released ? AudioBackend.NO_VOICE : effects.play(audio, cue, strength, pan);
    }

    /**
     * Plays what a step before put off, once its time has come.
     */
    private void playLate()
    {
        if (spurt > 0)
        {
            spurt--;
            if (spurt == 0)
            {
                play(Cue.SPURT, 1.0, spurtPan);
            }
        }
        if (victory > 0)
        {
            victory--;
            if (victory == 0)
            {
                play(Cue.VICTORY, 1.0, Audio.CENTER_PAN);
            }
        }
    }

    /**
     * Plays the sound of an event other than a death.
     *
     * @param duel The duel.
     * @param event The event.
     * @param pan The pan.
     */
    private void playEvent(Duel duel, DuelEvent event, double pan)
    {
        final double strength = event.getStrength();
        switch (event.getKind())
        {
            case SWING -> play(getWeapon(duel, event.getSide()).isTwoHanded() ? Cue.SWING_HEAVY : Cue.SWING_LIGHT,
                               strength,
                               pan);
            case BLOCK_SHIELD -> play(getWeapon(duel, event.getSide().getOther()).isAxe() ? Cue.CHOP : Cue.SHIELD,
                                      strength,
                                      pan);
            case TIRED -> breathe(pan);
            case TIME_WARNING -> play(duel.getTimeLeft() > FIRST_WARNING ? Cue.WARNING : Cue.DRUM,
                                      strength,
                                      pan);
            case TIME_UP, ROUND_WON, ROUND_DRAWN -> ring();
            case MATCH_WON -> victory = VICTORY_DELAY;
            default -> playPlain(event.getKind(), strength, pan);
        }
    }

    /**
     * Plays the sound of an event that always has the same one. A round that opens forgets what was put off.
     *
     * @param kind The kind.
     * @param strength The strength.
     * @param pan The pan.
     */
    private void playPlain(EventKind kind, double strength, double pan)
    {
        if (kind == EventKind.ROUND_START)
        {
            spurt = 0;
            victory = 0;
        }
        play(CUES[kind.ordinal()], strength, pan);
    }

    /**
     * Plays the blow that kills: the cut if it is shown, a hit on flesh otherwise, then the blood.
     *
     * @param event The death.
     * @param pan The pan.
     * @param blood {@code true} to play the blood.
     * @param cuts {@code true} to play the cut.
     */
    private void playDeath(DuelEvent event, double pan, boolean blood, boolean cuts)
    {
        play(cuts ? Cue.SEVER : Cue.FLESH, event.getStrength(), pan);
        if (blood)
        {
            spurt = cuts ? CUT_DELAY : BLOW_DELAY;
            spurtPan = pan;
        }
    }

    /**
     * Rings the bell, once for a step: a clock at zero also ends the round.
     */
    private void ring()
    {
        if (!rung)
        {
            rung = true;
            play(Cue.BELL, 1.0, Audio.CENTER_PAN);
        }
    }

    /**
     * Plays the breath of a soldier too tired to attack, unless the last one is still heard: a key pressed again and
     * again does not pile them up.
     *
     * @param pan The pan.
     */
    private void breathe(double pan)
    {
        if (!audio.isPlaying(breath))
        {
            breath = play(Cue.TIRED, 1.0, pan);
        }
    }

    /**
     * Returns the effect of a feat, over those of the blow it belongs to.
     *
     * @param feat The feat, other than the end of a special attack, which is not heard.
     * @return The effect.
     */
    private static Cue getCue(Feat feat)
    {
        return switch (feat.getKind())
        {
            case COMBO_READY -> Cue.COMBO_READY;
            case SPECIAL_START -> Cue.SPECIAL_START;
            case COUNTER_START -> Cue.COUNTER_START;
            case COUNTER_LANDED -> Cue.COUNTER_HIT;
            default -> getCue(feat.getCombo());
        };
    }

    /**
     * Returns the effect of a special attack that lands.
     *
     * @param combo The combination.
     * @return The effect.
     */
    private static Cue getCue(Combo combo)
    {
        return switch (combo)
        {
            case SCYTHE -> Cue.SCYTHE;
            case SPLITTER -> Cue.SPLITTER;
            case LUNGE -> Cue.LUNGE;
            default -> Cue.CRUSHER;
        };
    }

    /**
     * Returns the weapon of a soldier.
     *
     * @param duel The duel.
     * @param side The side.
     * @return The weapon.
     */
    private static Weapon getWeapon(Duel duel, Side side)
    {
        return duel.getSoldier(side).getLoadout().weapon();
    }

    /**
     * Lists the effects of the events that always play the same one.
     *
     * @return The effects, by kind of event.
     */
    private static Cue[] createCues()
    {
        final Cue[] cues = new Cue[EventKind.values().length];
        cues[EventKind.HIT_FLESH.ordinal()] = Cue.FLESH;
        cues[EventKind.HIT_LEATHER.ordinal()] = Cue.LEATHER;
        cues[EventKind.HIT_PLATE.ordinal()] = Cue.PLATE;
        cues[EventKind.BLOCK_WEAPON.ordinal()] = Cue.CLANG;
        cues[EventKind.PARRY.ordinal()] = Cue.PARRY;
        cues[EventKind.CLASH.ordinal()] = Cue.CLASH;
        cues[EventKind.SHIELD_BROKEN.ordinal()] = Cue.SHIELD_BREAK;
        cues[EventKind.GUARD_BROKEN.ordinal()] = Cue.GASP;
        cues[EventKind.JUMP.ordinal()] = Cue.JUMP;
        cues[EventKind.LAND.ordinal()] = Cue.LAND;
        cues[EventKind.STEP.ordinal()] = Cue.STEP;
        cues[EventKind.FALL.ordinal()] = Cue.BODY;
        cues[EventKind.ROUND_START.ordinal()] = Cue.HORN;
        cues[EventKind.FIGHT_START.ordinal()] = Cue.FIGHT;
        return cues;
    }
}
