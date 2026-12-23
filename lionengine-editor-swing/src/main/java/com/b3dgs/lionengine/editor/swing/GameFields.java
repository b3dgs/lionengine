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
package com.b3dgs.lionengine.editor.swing;

import java.awt.GridLayout;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;

import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.network.ServerInfo;

/**
 * The fields of the attach dialog of {@link GameDialogs}: the address, the port, the way, the pairing code and the
 * games found (editor-attachment.md, "In the window", ADR-0404).
 */
final class GameFields
{
    /** The rows of the attach dialog. */
    private static final int ROWS = 4;
    /** The columns of the attach dialog. */
    private static final int COLUMNS = 2;

    /** The address. */
    private final JTextField host;
    /** The port. */
    private final JTextField port;
    /** The way. */
    private final JComboBox<SessionWay> way = new JComboBox<>(SessionWay.values());
    /** The code. */
    private final JTextField code;
    /** The panel. */
    private final JPanel panel = new JPanel(new GridLayout(ROWS, COLUMNS));
    /** The games found. */
    private final JList<String> games = new JList<>();

    /**
     * Creates the fields.
     *
     * @param offered The address offered.
     */
    GameFields(GameAddress offered)
    {
        host = new JTextField(offered.host());
        port = new JTextField(Integer.toString(offered.port()));
        code = new JTextField(offered.code());
        way.setSelectedItem(offered.way());
        games.setName("games");
        host.setName("host");
        port.setName("port");
        code.setName("code");
        panel.add(new JLabel("Address"));
        panel.add(host);
        panel.add(new JLabel("Port"));
        panel.add(port);
        panel.add(new JLabel("Way"));
        panel.add(way);
        panel.add(new JLabel("Pairing code"));
        panel.add(code);
    }

    /**
     * Returns the panel of the fields.
     *
     * @return The panel.
     */
    JPanel getPanel()
    {
        return panel;
    }

    /**
     * Returns the list of the games found.
     *
     * @return The list.
     */
    JList<String> getGames()
    {
        return games;
    }

    /**
     * Fills the address of a game found, over UDP.
     *
     * @param server The game.
     */
    void select(ServerInfo server)
    {
        host.setText(server.getAddress().getHost());
        port.setText(Integer.toString(server.getAddress().getPort()));
        way.setSelectedItem(SessionWay.UDP);
    }

    /**
     * Returns the address typed.
     *
     * @return The address.
     * @throws IllegalArgumentException If the port is not a number or out of range.
     */
    GameAddress get()
    {
        return new GameAddress(host.getText().trim(),
                               Integer.parseInt(port.getText().trim()),
                               (SessionWay) way.getSelectedItem(),
                               code.getText().trim());
    }
}
