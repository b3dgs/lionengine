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
package com.b3dgs.lionengine.verification.web;

import java.io.PrintWriter;
import java.io.StringWriter;

import org.teavm.jso.JSBody;

/**
 * Results of the checks, sent at the end to the server of the page, which gives them to the script that runs the
 * browser.
 */
final class Checklist
{
    /** First word of the last line, read by the script: every check passed. */
    private static final String PASSED = "PASSED";
    /** First word of the last line, read by the script: a check failed. */
    private static final String FAILED = "FAILED";

    /**
     * Sends the results.
     *
     * @param text The lines.
     */
    @JSBody(params = "text", script = "console.log(text); fetch('result', {method: 'POST', body: text});")
    private static native void send(String text);

    /** Lines. */
    private final StringBuilder lines = new StringBuilder();
    /** Checks passed. */
    private int passed;
    /** Checks failed. */
    private int failed;

    /**
     * Creates an empty list.
     */
    Checklist()
    {
        super();
    }

    /**
     * Records a check.
     *
     * @param name The name of the check.
     * @param success Whether it passed.
     * @param detail The value seen.
     */
    void check(String name, boolean success, Object detail)
    {
        if (success)
        {
            passed++;
        }
        else
        {
            failed++;
        }
        lines.append(success ? "ok    " : "FAIL  ").append(name).append(": ").append(detail).append('\n');
    }

    /**
     * Runs a check that may throw.
     *
     * @param name The name of the check.
     * @param check The check, giving what it saw.
     */
    void run(String name, Check check)
    {
        try
        {
            check(name, true, check.run());
        }
        catch (final Exception exception)
        {
            final StringWriter trace = new StringWriter();
            exception.printStackTrace(new PrintWriter(trace, true));
            check(name, false, trace);
        }
    }

    /**
     * Sends the results, ended by their count.
     */
    void end()
    {
        lines.append(failed == 0 ? PASSED : FAILED)
             .append(' ')
             .append(passed)
             .append(" passed, ")
             .append(failed)
             .append(" failed\n");
        send(lines.toString());
    }

    /**
     * A check that throws when it fails.
     */
    @FunctionalInterface
    interface Check
    {
        /**
         * Runs the check.
         *
         * @return What it saw.
         * @throws Exception If it fails.
         */
        Object run() throws Exception;
    }
}
