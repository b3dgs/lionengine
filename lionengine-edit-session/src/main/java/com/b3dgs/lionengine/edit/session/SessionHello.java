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
package com.b3dgs.lionengine.edit.session;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;

/**
 * What the game tells the editor once it is attached (ADR-0402): the game, the formats its
 * in-game editor follows (those with a reloader), the documents it has opened and the state of its simulation. It
 * travels as a JSON object of the format {@value #FORMAT}.
 *
 * @param gameId The id of the game (never {@code null}).
 * @param gameVersion The version of the game.
 * @param formats The formats the game follows, sorted (never {@code null}, copied).
 * @param documents The documents the game has opened (never {@code null}, copied).
 * @param paused {@code true} if the world of the game is paused.
 * @param slowdown The slowdown of the world: 1, 2 or 4.
 * @since 11.0.0
 */
public record SessionHello(String gameId,
                           int gameVersion,
                           List<String> formats,
                           List<SessionDocument> documents,
                           boolean paused,
                           int slowdown)
{
    /** The format of the text of a hello. */
    public static final String FORMAT = "lionengine.session-hello";

    /** Source of the text, in the messages of its refusal. */
    private static final String SOURCE = "session hello";
    /** Member of the game. */
    private static final String MEMBER_GAME = "game";
    /** Member of the version of the game. */
    private static final String MEMBER_VERSION = "gameVersion";
    /** Member of the formats. */
    private static final String MEMBER_FORMATS = "formats";
    /** Member of the documents. */
    private static final String MEMBER_DOCUMENTS = "documents";
    /** Member of the pause. */
    private static final String MEMBER_PAUSED = "paused";
    /** Member of the slowdown. */
    private static final String MEMBER_SLOWDOWN = "slowdown";
    /** Member of a key. */
    private static final String MEMBER_KEY = "key";
    /** Member of a base. */
    private static final String MEMBER_BASE = "base";
    /** Member of a hash. */
    private static final String MEMBER_HASH = "hash";
    /** Member of a revision. */
    private static final String MEMBER_REVISION = "revision";

    /**
     * Reads a hello from its text.
     *
     * @param bytes The UTF-8 bytes of the text.
     * @return The hello.
     * @throws DefinitionException If the text is not a hello, or a member is missing or of another type, located in
     *             the text.
     * @throws IllegalArgumentException If a document has a negative revision.
     */
    static SessionHello read(byte[] bytes)
    {
        final Configuration root = new Configuration(new JsonReader().read(bytes, SOURCE).asObject());
        if (!FORMAT.equals(root.getString(Configuration.FORMAT)))
        {
            throw root.createError(Configuration.FORMAT, "Not a session hello");
        }
        final JsonArray formats = root.getArray(MEMBER_FORMATS);
        final List<String> names = new ArrayList<>(formats.size());
        for (int i = 0; i < formats.size(); i++)
        {
            names.add(formats.get(i).asString());
        }
        final JsonArray documents = root.getArray(MEMBER_DOCUMENTS);
        final List<SessionDocument> opened = new ArrayList<>(documents.size());
        for (int i = 0; i < documents.size(); i++)
        {
            final Configuration document = new Configuration(documents.get(i).asObject());
            opened.add(new SessionDocument(document.getString(MEMBER_KEY),
                                           document.getString(Configuration.FORMAT),
                                           document.getString(MEMBER_BASE),
                                           document.getString(MEMBER_HASH),
                                           document.getInt(MEMBER_REVISION)));
        }
        return new SessionHello(root.getString(MEMBER_GAME),
                                root.getInt(MEMBER_VERSION),
                                names,
                                opened,
                                root.getBoolean(MEMBER_PAUSED),
                                root.getInt(MEMBER_SLOWDOWN));
    }

    /**
     * Describes what a game runs.
     *
     * @param editor The in-game editor of the game.
     * @param config What the game tells of itself.
     * @param journal The groups of the journal of its run.
     * @return The hello.
     */
    static SessionHello describe(LiveEditor editor, SessionConfig config, List<JournalGroup> journal)
    {
        final List<EditDocument> documents = editor.getDocuments();
        final List<SessionDocument> opened = new ArrayList<>(documents.size());
        for (int i = 0; i < documents.size(); i++)
        {
            final EditDocument document = documents.get(i);
            opened.add(new SessionDocument(document.getKey().path(),
                                           document.getFormat(),
                                           base(document, journal),
                                           document.getHash(),
                                           document.getRevision()));
        }
        return new SessionHello(config.gameId(),
                                config.gameVersion(),
                                editor.getReloadedFormats(),
                                opened,
                                editor.isPaused(),
                                editor.getSlowdown());
    }

    /**
     * Returns the hash of the bytes the game opened for a document: the base of its first group in the journal of the
     * run, or its hash if the run did not change it.
     *
     * @param document The document.
     * @param journal The groups of the journal of the run.
     * @return The hash.
     */
    private static String base(EditDocument document, List<JournalGroup> journal)
    {
        final String key = document.getKey().path();
        String base = document.getHash();
        for (int i = journal.size() - 1; i >= 0; i--)
        {
            if (journal.get(i).getDocument().equals(key))
            {
                base = journal.get(i).getBase();
            }
        }
        return base;
    }

    /**
     * Checks and copies the values.
     *
     * @throws IllegalArgumentException If a value is {@code null}.
     */
    public SessionHello
    {
        Checks.notNull(gameId, "Game id");
        Checks.notNull(formats, "Formats");
        Checks.notNull(documents, "Documents");
        formats = List.copyOf(formats);
        documents = List.copyOf(documents);
    }

    /**
     * Writes the text of the hello.
     *
     * @return Its UTF-8 bytes.
     */
    byte[] toBytes()
    {
        final JsonWriter writer = new JsonWriter();
        writer.beginObject().name(Configuration.FORMAT).value(FORMAT);
        writer.name(MEMBER_GAME).value(gameId).name(MEMBER_VERSION).value(gameVersion);
        writer.name(MEMBER_FORMATS).beginArray();
        for (final String format : formats)
        {
            writer.value(format);
        }
        writer.endArray().name(MEMBER_DOCUMENTS).beginArray();
        for (final SessionDocument document : documents)
        {
            writer.beginObject().name(MEMBER_KEY).value(document.key());
            writer.name(Configuration.FORMAT).value(document.format());
            writer.name(MEMBER_BASE).value(document.base()).name(MEMBER_HASH).value(document.hash());
            writer.name(MEMBER_REVISION).value(document.revision()).endObject();
        }
        writer.endArray().name(MEMBER_PAUSED).value(paused).name(MEMBER_SLOWDOWN).value(slowdown).endObject();
        return writer.toBytes();
    }
}
