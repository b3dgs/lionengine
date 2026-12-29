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
package com.b3dgs.lionengine.showcase.ridge.app.audio;

import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.ridge.Events;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Seat;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The sounds of the game, as the scenes use them: the effect of each event of a match, heard from its place in the
 * view, the loops that follow the match ({@link Ambience}), the sound of the menu and the music, the same tune
 * everywhere.
 *
 * <p>
 * The sounds are read by the constructor and played once {@link #attach(AudioBackend)} gave the output of the
 * platform; without a sound device it is a silent one and the game plays in silence, on the same calls. Runtime thread
 * only; playing the events of a step allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Sounds
{
    /** Cutoff of the music during a pause, in hertz. */
    static final double MUFFLED = 700.0;
    /** Widths of the view from its center beyond which nothing is heard. */
    static final double FAR = 1.25;

    /** Radius from which a blast is a big one, in meters. */
    private static final double BIG = 2.5;
    /** Radius of the strongest blast that is not a big one, in meters. */
    private static final double WIDE = 1.75;
    /** Change of speed of the strongest bounce, in meters per second. */
    private static final double HARD = 12.0;
    /** Damage heard at full strength. */
    private static final double HARM = 60.0;
    /** Seconds told by a tick, the last one at full strength. */
    private static final double TICKS = 5.0;

    /** Effects. */
    private final Effects effects;
    /** Loops. */
    private final Ambience ambience;
    /** Music. */
    private final Music music;
    /** Audio system, silent until an output is attached. */
    private Audio audio = new Audio(new SilentAudioBackend());

    /**
     * Reads the sounds.
     *
     * @param resources The resources of the game, serving the sounds under {@code sounds/}.
     */
    public Sounds(Resources resources)
    {
        super();

        final ShortSoundCache cache = new ShortSoundCache(resources);
        effects = new Effects(cache);
        ambience = new Ambience(cache);
        music = new Music(resources);
    }

    /**
     * Plays through an output from now on and starts the music; called once, before the start.
     *
     * @param backend The audio output of the platform.
     */
    public void attach(AudioBackend backend)
    {
        audio = new Audio(backend);
        music.start(audio);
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
     * @param musicVolume The volume of the music, from {@code 0} to the largest one.
     * @param effectsVolume The volume of the effects, from {@code 0} to the largest one.
     * @param most The largest volume.
     */
    public void setVolumes(int musicVolume, int effectsVolume, int most)
    {
        audio.getGroup(MixerGroup.MUSIC).setGain((double) musicVolume / most);
        audio.getGroup(MixerGroup.EFFECTS).setGain((double) effectsVolume / most);
    }

    /**
     * Tells what the view shows: an event is heard from its place in it, and quieter out of it.
     *
     * @param x The horizontal center of the view, in meters.
     * @param y The vertical center of the view, in meters.
     * @param width The width of the view, in meters.
     */
    public void setView(double x, double y, double width)
    {
        audio.setListener(x, y);
        audio.setSpatialRange(width / 2.0, width * FAR);
    }

    /**
     * Plays the sound of an event.
     *
     * @param match The match.
     * @param index The rank of the event in {@link Match#getEvents()}.
     */
    public void play(Match match, int index)
    {
        final Events events = match.getEvents();
        final double value = events.getValue(index);
        switch (events.getKind(index))
        {
            case FIRE -> play(Cue.FIRE, value, events, index);
            case BLAST -> play(value >= BIG ? Cue.BLAST_BIG : Cue.BLAST, value / WIDE, events, index);
            case BOUNCE -> play(Cue.BOUNCE, value / HARD, events, index);
            case HURT, LAND -> play(Cue.HURT, value / HARM, events, index);
            case TICK -> play(Cue.TICK, 1.0 - (value - 1.0) / TICKS, events, index);
            case OVER -> play(getEnding(match), 1.0, events, index);
            default -> playOther(events, index);
        }
    }

    /**
     * Plays the sound of an event that has always the same strength; the boring of a carrot and what follows a match
     * are loops.
     *
     * @param events The events of the step.
     * @param index The rank of the event.
     */
    private void playOther(Events events, int index)
    {
        switch (events.getKind(index))
        {
            case TURN -> play(Cue.TURN, 1.0, events, index);
            case LEAP -> play(Cue.LEAP, 1.0, events, index);
            case SPLIT -> play(Cue.SPLIT, 1.0, events, index);
            case HEAP -> play(Cue.HEAP, 1.0, events, index);
            case SPLASH -> play(Cue.SPLASH, 1.0, events, index);
            case LOST -> play(Cue.LOST, 1.0, events, index);
            case SUNK -> play(Cue.SUNK, 1.0, events, index);
            default -> playSupply(events, index);
        }
    }

    /**
     * Plays the sound of an event that comes between two turns, or of a crate.
     *
     * @param events The events of the step.
     * @param index The rank of the event.
     */
    private void playSupply(Events events, int index)
    {
        switch (events.getKind(index))
        {
            case CRATE -> play(Cue.SUPPLY, 1.0, events, index);
            case CRATE_LANDED -> play(Cue.CRATE, 1.0, events, index);
            case CRATE_LOST -> play(Cue.CRATE_LOST, 1.0, events, index);
            case PICKUP -> play(Cue.PICKUP, 1.0, events, index);
            case TIDE -> play(Cue.TIDE, 1.0, events, index);
            default ->
            {
                // A carrot that starts to bore is heard by its loop
            }
        }
    }

    /**
     * Plays an effect at the place of an event.
     *
     * @param cue The effect.
     * @param strength The strength, brought into {@code [0, 1]}.
     * @param events The events of the step.
     * @param index The rank of the event.
     */
    private void play(Cue cue, double strength, Events events, int index)
    {
        effects.play(audio, cue, strength, events.getX(index), events.getY(index));
    }

    /**
     * Returns the fanfare of the end of a match.
     *
     * @param match The match, over.
     * @return The one of a draw also when the computer beat a person.
     */
    private static Cue getEnding(Match match)
    {
        final int winner = match.getWinner();
        final boolean beaten = winner != Match.NOBODY && match.getSeat(winner) == Seat.COMPUTER
                               && match.getSeat(Tuning.CREWS - 1 - winner) == Seat.PLAYER;
        return winner == Match.NOBODY || beaten ? Cue.DRAW : Cue.WIN;
    }

    /**
     * Follows a match for a step.
     *
     * @param match The match.
     * @param heard {@code false} to hear its wind only, behind the menu.
     * @param stepSeconds The step, in seconds.
     */
    public void update(Match match, boolean heard, double stepSeconds)
    {
        ambience.update(audio, match, heard, stepSeconds);
    }

    /**
     * Holds the loops and muffles the music during a pause, or lets them go on.
     *
     * @param paused {@code true} during a pause.
     */
    public void setPaused(boolean paused)
    {
        ambience.setPaused(audio, paused);
        audio.getGroup(MixerGroup.MUSIC).setLowPass(paused ? MUFFLED : Audio.NO_LOW_PASS);
    }

    /**
     * Ends the loops of a match that is left, and its pause.
     */
    public void stop()
    {
        setPaused(false);
        ambience.stop(audio);
    }

    /**
     * Plays the sound of the menu.
     *
     * @param strength {@code 0} for a move, {@code 1} for a choice.
     */
    public void playMenu(double strength)
    {
        effects.play(audio, Cue.MENU, strength, 0.0, 0.0);
    }

    /**
     * Releases the sounds; called once, when the game ends.
     */
    public void release()
    {
        music.release();
        ambience.release();
        effects.release();
    }
}
