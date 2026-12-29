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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Pouch;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.showcase.ridge.app.hud.Hud;

/**
 * Gives the display the numbers of a match and its texts in the language of the player.
 */
final class Board
{
    /** Time a banner stays, in seconds. */
    private static final double BANNER_TIME = 1.8;
    /** Health of a whole crew. */
    private static final double HEALTH = (double) Tuning.HEALTH * Tuning.CREW_CARTS;
    /** Keys of the names of the crews. */
    static final String[] CREWS =
    {
        "crew.russets", "crew.damsons"
    };

    /** The game. */
    private final Game game;
    /** Which crews are held from this machine. */
    private final Hands hands;
    /** The crop whose name is shown, {@code null} for none. */
    private Crop named;
    /** The banner of a turn, by crew, written once so that a turn allocates nothing. */
    private final String[] turns = new String[Tuning.CREWS];
    /** Power a finger holds, {@code 0} without. */
    private double pull;

    /**
     * Creates the board.
     *
     * @param game The game.
     * @param hands Which crews are held from this machine.
     */
    Board(Game game, Hands hands)
    {
        super();

        this.game = game;
        this.hands = hands;
    }

    /**
     * Shows a match that starts.
     */
    void start()
    {
        final GameStrings strings = game.getStrings();
        game.getHud().start(getCrew(0), getCrew(1), strings.get("hud.power"));
        named = null;
        for (int crew = 0; crew < Tuning.CREWS; crew++)
        {
            turns[crew] = write("banner.turn", crew);
        }
    }

    /**
     * Returns the name of a crew.
     *
     * @param crew The crew.
     * @return The name.
     */
    private String getCrew(int crew)
    {
        return game.getStrings().get(CREWS[crew]);
    }

    /**
     * Sets the power a finger holds.
     *
     * @param held The power, {@code 0} without.
     */
    void setPull(double held)
    {
        pull = held;
    }

    /**
     * Gives the numbers of a step.
     *
     * @param match The match.
     * @param stepSeconds The step, in seconds.
     */
    void update(Match match, double stepSeconds)
    {
        final Hud hud = game.getHud();
        final Phase phase = match.getPhase();
        final boolean playing = phase == Phase.READY || phase == Phase.AIM;
        for (int crew = 0; crew < Tuning.CREWS; crew++)
        {
            hud.setHealth(crew, getHealth(match, crew));
        }
        hud.setClock(playing ? (int) Math.ceil(match.getClock()) : Hud.NO_CLOCK);
        hud.setWind(match.getWind());
        final double power = match.isCharging() ? match.getPower() : pull;
        hud.setGauges(power, match.getCart(match.getPlayer()).getFuel() / Tuning.FUEL);
        hud.setActive(playing && hands.hold(match.getCrew()));
        updateCrops(match);
        hud.update(stepSeconds);
    }

    /**
     * Gives the crops of the crew that plays.
     *
     * @param match The match.
     */
    private void updateCrops(Match match)
    {
        final Hud hud = game.getHud();
        final Pouch pouch = match.getPouch(match.getCrew());
        for (int i = 0; i < Crop.COUNT; i++)
        {
            final int count = pouch.getCount(Crop.get(i));
            hud.setCount(i, count == Pouch.UNLIMITED ? Hud.ENDLESS : count);
        }
        final Crop crop = match.getCrop();
        if (crop != named)
        {
            named = crop;
            hud.setChosen(crop.ordinal(), game.getStrings().getChoice(crop));
        }
    }

    /**
     * Returns the health of a crew.
     *
     * @param match The match.
     * @param crew The crew.
     * @return The part left, from {@code 0} to {@code 1}.
     */
    private static double getHealth(Match match, int crew)
    {
        int health = 0;
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            if (cart.getCrew() == crew && cart.isAlive())
            {
                health += cart.getHealth();
            }
        }
        return health / HEALTH;
    }

    /**
     * Tells which crew plays.
     *
     * @param crew The crew.
     */
    void showTurn(int crew)
    {
        game.getHud().announce(turns[crew], Hud.STYLE_GOLD + 1 + crew, BANNER_TIME);
    }

    /**
     * Tells that crates fall.
     */
    void showSupply()
    {
        game.getHud().announce(game.getStrings().get("banner.supply"), Hud.STYLE_GOLD, BANNER_TIME);
    }

    /**
     * Tells that the water rises.
     */
    void showTide()
    {
        game.getHud().announce(game.getStrings().get("banner.tide"), Hud.STYLE_GOLD, BANNER_TIME);
    }

    /**
     * Tells the result.
     *
     * @param winner The crew that won, {@link Match#NOBODY} for none.
     */
    void showResult(int winner)
    {
        if (winner == Match.NOBODY)
        {
            game.getHud().announce(game.getStrings().get("banner.draw"), Hud.STYLE_GOLD, Hud.FOREVER);
        }
        else
        {
            game.getHud().announce(write("banner.win", winner), Hud.STYLE_GOLD + 1 + winner, Hud.FOREVER);
        }
    }

    /**
     * Writes a banner with the name of a crew.
     *
     * @param key The key of the text.
     * @param crew The crew.
     * @return The text.
     */
    private String write(String key, int crew)
    {
        return game.getStrings().append(new StringBuilder(), key, getCrew(crew)).toString();
    }
}
