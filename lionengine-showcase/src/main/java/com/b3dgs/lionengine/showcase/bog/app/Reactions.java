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

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.bog.Events;
import com.b3dgs.lionengine.showcase.bog.Match;

/**
 * What the player hears, sees and reads of the events of a match: their sounds, the alerts of the minimap, the
 * particles and the messages.
 */
final class Reactions
{
    /** The view, with its lens, its minimap and its particles. */
    private final View view;
    /** The sounds. */
    private final Soundboard sounds;
    /** The texts of the game. */
    private final GameStrings strings;
    /** The messages of the player. */
    private final Hud hud = new Hud();

    /**
     * Returns the reactions of a scene, no message shown.
     *
     * @param view The view.
     * @param sounds The sounds.
     * @param strings The texts of the game.
     * @return The reactions.
     */
    static Reactions create(View view, Soundboard sounds, GameStrings strings)
    {
        return new Reactions(view, sounds, strings);
    }

    /**
     * Creates the reactions, no message shown.
     *
     * @param view The view.
     * @param sounds The sounds.
     * @param strings The texts of the game.
     */
    private Reactions(View view, Soundboard sounds, GameStrings strings)
    {
        this.view = view;
        this.sounds = sounds;
        this.strings = strings;
    }

    /**
     * Forgets the particles and the message: a new match.
     */
    void clear()
    {
        hud.clear();
        view.getEffects().clear();
    }

    /**
     * Reacts to the events of a step of the match.
     *
     * @param match The match.
     * @param demo {@code true} in a demo: no event is the player's own.
     * @param seconds The step, in seconds.
     */
    void update(Match match, boolean demo, double seconds)
    {
        final Events events = match.getEvents();
        final int player = demo ? 0 : match.getPlayer();
        hear(events, player, seconds);
        final Effects effects = view.getEffects();
        effects.hear(events);
        effects.burn(match, seconds);
        effects.update(seconds);
        hud.hear(events, player, strings);
        hud.update(seconds);
    }

    /**
     * Plays the sounds of the events of the step: the refusals of the player, the alarm of an attack on the player with
     * its alert on the minimap, the sounds of the world around the view, the battle layer of the music while a fight is
     * seen.
     *
     * @param events The events.
     * @param player The side of the player, {@code 0} for none.
     * @param seconds The step, in seconds.
     */
    private void hear(Events events, int player, double seconds)
    {
        final Lens lens = view.getLens();
        final double half = Lens.VIEW / 2.0;
        sounds.setListener(lens.getPixelX() / (double) Lens.SCALE + half,
                           lens.getPixelY() / (double) Lens.SCALE + Lens.HEIGHT / 2.0 / Lens.SCALE);
        boolean fight = false;
        for (int i = 0; i < events.getCount(); i++)
        {
            final int kind = events.getKind(i);
            final double x = events.getX(i);
            final double y = events.getY(i);
            final boolean own = events.getSide(i) == player;
            if (kind == Events.REFUSED && own)
            {
                sounds.play(Soundboard.REFUSED);
            }
            else if (kind == Events.UNDER_ATTACK && own)
            {
                sounds.play(Soundboard.ALARM);
                view.getMinimap().alert(x, y);
            }
            fight = fight || Events.isFight(kind) && lens.isInView(x, y);
            sounds.ask(kind, x, y);
        }
        sounds.getMusic().hearFight(seconds, fight);
        sounds.playWorld();
    }

    /**
     * Returns the messages of the player.
     *
     * @return The messages.
     */
    Hud getHud()
    {
        return hud;
    }
}
