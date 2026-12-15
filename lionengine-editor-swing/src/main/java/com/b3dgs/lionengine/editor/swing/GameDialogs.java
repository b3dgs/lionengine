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

import java.awt.Component;
import java.awt.GridLayout;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.network.ServerInfo;

/**
 * The dialogs of the attachment to a game (editor-attachment.md decisions 8 and 11, ADR-0404): the attach dialog and
 * the dialog of the different documents.
 */
final class GameDialogs
{
    /** The title of the dialogs. */
    static final String TITLE = "Attach to a game";
    /** The line of the USB way. */
    static final String USB = "USB: adb forward tcp:19890 tcp:19890, then TCP to 127.0.0.1";
    /** The question of the different documents. */
    static final String DIFFERENT = "These documents differ from the game's. Send the project's version of those "
                                    + "selected?";
    /** The line before the keys of the game with no file. */
    static final String LEFT_OUT = "Not in the project, left out: ";
    /** The options of the dialog of the different documents. */
    private static final String[] SEND_OPTIONS =
    {
        "Send", "Leave"
    };
    /** The rows of the attach dialog. */
    private static final int ROWS = 4;
    /** The columns of the attach dialog. */
    private static final int COLUMNS = 2;

    /**
     * Returns the line of a game found.
     *
     * @param server The game.
     * @return Its server name and address.
     */
    static String describe(ServerInfo server)
    {
        return server.getServerName() + " (" + server.getAddress() + ")";
    }

    /**
     * Returns the list of the different documents, all selected.
     *
     * @param different The files that differ.
     * @return The list.
     */
    static JList<File> listDifferent(List<File> different)
    {
        final DefaultListModel<File> model = new DefaultListModel<>();
        different.forEach(model::addElement);
        final JList<File> files = new JList<>(model);
        files.setName("different");
        files.setSelectionInterval(0, different.size() - 1);
        return files;
    }

    /**
     * Returns the content of the dialog of the different documents.
     *
     * @param files The list of the different documents.
     * @param leftOut The keys left out.
     * @return The question, the list and the line of the keys left out.
     */
    static Object[] getDifferentContent(JList<File> files, List<String> leftOut)
    {
        return new Object[]
        {
            DIFFERENT, new JScrollPane(files), leftOut.isEmpty() ? "" : LEFT_OUT + String.join(", ", leftOut)
        };
    }

    /**
     * Returns the content of the attach dialog: the fields, the games found, the line of the USB way.
     *
     * @param fields The fields.
     * @param found The games found; selecting one fills the address over UDP.
     * @return The content.
     */
    static Object[] getAttachContent(Fields fields, List<ServerInfo> found)
    {
        final DefaultListModel<String> names = new DefaultListModel<>();
        found.forEach(server -> names.addElement(describe(server)));
        final JList<String> games = fields.getGames();
        games.setModel(names);
        games.addListSelectionListener(event ->
        {
            final int index = games.getSelectedIndex();
            if (index >= 0)
            {
                fields.select(found.get(index));
            }
        });
        return new Object[]
        {
            fields.getPanel(), new JLabel("Games found"), new JScrollPane(games), new JLabel(USB)
        };
    }

    /**
     * Asks where to attach.
     *
     * @param parent The parent of the dialog.
     * @param offered The address offered.
     * @param found The games found.
     * @return The address, {@code null} when cancelled or invalid.
     */
    static GameAddress askAttach(Component parent, GameAddress offered, List<ServerInfo> found)
    {
        final Fields fields = new Fields(offered);
        final int option = JOptionPane.showConfirmDialog(parent,
                                                         getAttachContent(fields, found),
                                                         TITLE,
                                                         JOptionPane.OK_CANCEL_OPTION,
                                                         JOptionPane.PLAIN_MESSAGE);
        GameAddress chosen = null;
        if (option == JOptionPane.OK_OPTION)
        {
            try
            {
                chosen = fields.get();
            }
            catch (final IllegalArgumentException exception)
            {
                JOptionPane.showMessageDialog(parent, exception.getMessage(), TITLE, JOptionPane.ERROR_MESSAGE);
            }
        }
        return chosen;
    }

    /**
     * Asks which different documents get the project's version.
     *
     * @param parent The parent of the dialog.
     * @param different The files that differ.
     * @param leftOut The keys left out.
     * @return The files to send.
     */
    static List<File> chooseDifferent(Component parent, List<File> different, List<String> leftOut)
    {
        final JList<File> files = listDifferent(different);
        final int option = JOptionPane.showOptionDialog(parent,
                                                        getDifferentContent(files, leftOut),
                                                        TITLE,
                                                        JOptionPane.YES_NO_OPTION,
                                                        JOptionPane.QUESTION_MESSAGE,
                                                        null,
                                                        SEND_OPTIONS,
                                                        SEND_OPTIONS[0]);
        return option == JOptionPane.YES_OPTION ? files.getSelectedValuesList() : new ArrayList<>();
    }

    /**
     * Private constructor.
     */
    private GameDialogs()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The fields of the attach dialog.
     */
    static final class Fields
    {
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
        Fields(GameAddress offered)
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
}
