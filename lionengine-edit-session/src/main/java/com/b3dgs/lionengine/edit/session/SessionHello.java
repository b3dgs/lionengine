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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.live.LiveEditor;

/**
 * What the game tells the editor once it is attached (ADR-0402): the game, the profile of its in-game editor, the
 * formats it follows (those with a reloader), the documents it has opened and the state of its simulation. It travels
 * as a JSON object of the format {@value #FORMAT}.
 *
 * @param gameId The id of the game (never {@code null}).
 * @param gameVersion The version of the game.
 * @param profile The name of the profile of the in-game editor (never {@code null}).
 * @param formats The formats the game follows, sorted (never {@code null}, copied).
 * @param documents The documents the game has opened (never {@code null}, copied).
 * @param paused {@code true} if the world of the game is paused.
 * @param slowdown The slowdown of the world: 1, 2 or 4.
 * @since 11.0.0
 */
public record SessionHello(String gameId,
                           int gameVersion,
                           String profile,
                           List<String> formats,
                           List<SessionDocument> documents,
                           boolean paused,
                           int slowdown)
{
    /** The format of the text of a hello. */
    public static final String FORMAT = "lionengine.session-hello";

    /** Source of the text, in the messages of its refusal. */
    private static final String SOURCE = "session hello";
    /** Member of the format. */
    private static final String MEMBER_FORMAT = "format";
    /** Member of the game. */
    private static final String MEMBER_GAME = "game";
    /** Member of the version of the game. */
    private static final String MEMBER_VERSION = "gameVersion";
    /** Member of the profile. */
    private static final String MEMBER_PROFILE = "profile";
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
     * @throws DefinitionException If the text is not a hello.
     */
    static SessionHello read(byte[] bytes)
    {
        final JsonObject root = new JsonReader().read(bytes, SOURCE).asObject();
        if (!FORMAT.equals(member(root, MEMBER_FORMAT).asString()))
        {
            throw new DefinitionException("Not a session hello", SOURCE, DefinitionException.UNKNOWN,
                                          DefinitionException.UNKNOWN, "/" + MEMBER_FORMAT);
        }
        final JsonArray formats = member(root, MEMBER_FORMATS).asArray();
        final List<String> names = new ArrayList<>(formats.size());
        for (int i = 0; i < formats.size(); i++)
        {
            names.add(formats.get(i).asString());
        }
        final JsonArray documents = member(root, MEMBER_DOCUMENTS).asArray();
        final List<SessionDocument> opened = new ArrayList<>(documents.size());
        for (int i = 0; i < documents.size(); i++)
        {
            final JsonObject document = documents.get(i).asObject();
            opened.add(new SessionDocument(member(document, MEMBER_KEY).asString(),
                                           member(document, MEMBER_FORMAT).asString(),
                                           member(document, MEMBER_BASE).asString(),
                                           member(document, MEMBER_HASH).asString(),
                                           member(document, MEMBER_REVISION).asInt()));
        }
        return new SessionHello(member(root, MEMBER_GAME).asString(),
                                member(root, MEMBER_VERSION).asInt(),
                                member(root, MEMBER_PROFILE).asString(),
                                names,
                                opened,
                                member(root, MEMBER_PAUSED).asBoolean(),
                                member(root, MEMBER_SLOWDOWN).asInt());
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
                                editor.getProfile().name(),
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
     * Returns a member that must be present.
     *
     * @param object The object.
     * @param name The name of the member.
     * @return The value.
     * @throws DefinitionException If absent.
     */
    private static JsonValue member(JsonObject object, String name)
    {
        final JsonValue value = object.get(name);
        if (value == null)
        {
            throw new DefinitionException("Missing member " + name, SOURCE, DefinitionException.UNKNOWN,
                                          DefinitionException.UNKNOWN, object.getPath());
        }
        return value;
    }

    /**
     * Checks and copies the values.
     *
     * @throws IllegalArgumentException If a value is {@code null}.
     */
    public SessionHello
    {
        if (gameId == null || profile == null || formats == null || documents == null)
        {
            throw new IllegalArgumentException("Invalid hello of " + gameId);
        }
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
        writer.beginObject().name(MEMBER_FORMAT).value(FORMAT);
        writer.name(MEMBER_GAME).value(gameId).name(MEMBER_VERSION).value(gameVersion);
        writer.name(MEMBER_PROFILE).value(profile).name(MEMBER_FORMATS).beginArray();
        for (final String format : formats)
        {
            writer.value(format);
        }
        writer.endArray().name(MEMBER_DOCUMENTS).beginArray();
        for (final SessionDocument document : documents)
        {
            writer.beginObject().name(MEMBER_KEY).value(document.key()).name(MEMBER_FORMAT).value(document.format());
            writer.name(MEMBER_BASE).value(document.base()).name(MEMBER_HASH).value(document.hash());
            writer.name(MEMBER_REVISION).value(document.revision()).endObject();
        }
        writer.endArray().name(MEMBER_PAUSED).value(paused).name(MEMBER_SLOWDOWN).value(slowdown).endObject();
        return writer.toBytes();
    }
}
