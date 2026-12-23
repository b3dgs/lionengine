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
package com.b3dgs.lionengine.editor;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;

/**
 * The messages of the agent server (editor-agents.md, "The protocol of serve", ADR-0415): JSON-RPC 2.0 answers written
 * by the compact {@link JsonWriter} of {@code core} on one line, since the stdio transport of the Model Context
 * Protocol carries one message per line.
 */
final class AgentMessage
{
    /** Version of JSON-RPC. */
    static final String JSONRPC = "jsonrpc";
    /** The version. */
    static final String VERSION = "2.0";
    /** Member of the id. */
    static final String ID = "id";
    /** Member of the result. */
    static final String MEMBER_RESULT = "result";
    /** Member of the error. */
    static final String MEMBER_ERROR = "error";
    /** Member of the code of an error. */
    static final String CODE = "code";
    /** Member of the message of an error. */
    static final String MESSAGE = "message";
    /** Error of a message that is not JSON. */
    static final int PARSE_ERROR = -32_700;
    /** Error of a message that is not a request. */
    static final int INVALID_REQUEST = -32_600;
    /** Error of an unknown method. */
    static final int METHOD_NOT_FOUND = -32_601;
    /** Error of wrong parameters. */
    static final int INVALID_PARAMS = -32_602;
    /** Error of the server. */
    static final int INTERNAL_ERROR = -32_603;

    /**
     * Writes the answer of a request.
     *
     * @param id The id of the request.
     * @param result The writer of the result value.
     * @return The message, on one line.
     */
    static String result(JsonValue id, Consumer<JsonWriter> result)
    {
        final JsonWriter writer = start(id);
        writer.name(MEMBER_RESULT);
        result.accept(writer);
        return finish(writer);
    }

    /**
     * Writes the error of a request.
     *
     * @param id The id of the request, {@code null} if it could not be read.
     * @param code The code.
     * @param message The message.
     * @return The message, on one line.
     */
    static String error(JsonValue id, int code, String message)
    {
        final JsonWriter writer = start(id);
        writer.name(MEMBER_ERROR).beginObject().name(CODE).value(code).name(MESSAGE).value(message).endObject();
        return finish(writer);
    }

    /**
     * Gives a document as text.
     *
     * @param writer The writer of the document, finished.
     * @return The document, on one line for a writer of {@link JsonWriter#compact()}.
     */
    static String text(JsonWriter writer)
    {
        return new String(writer.toBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Starts an answer.
     *
     * @param id The id, {@code null} if none.
     * @return The writer, in the object of the answer.
     */
    private static JsonWriter start(JsonValue id)
    {
        final JsonWriter writer = JsonWriter.compact();
        writer.beginObject().name(JSONRPC).value(VERSION).name(ID);
        if (id == null)
        {
            writer.nullValue();
        }
        else
        {
            writer.value(id);
        }
        return writer;
    }

    /**
     * Ends an answer.
     *
     * @param writer The writer.
     * @return The message, on one line.
     */
    private static String finish(JsonWriter writer)
    {
        writer.endObject();
        return text(writer);
    }

    /**
     * Private constructor.
     */
    private AgentMessage()
    {
        throw new UnsupportedOperationException();
    }
}
