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
package com.b3dgs.lionengine.verification.ios;

/**
 * Results of the checks, written on the standard output, which the simulator gives to the script that runs it.
 */
final class Checklist
{
    /** Line of the end, read by the script: every check passed. */
    private static final String PASSED = "VERIFICATION PASSED";
    /** Line of the end, read by the script: a check failed. */
    private static final String FAILED = "VERIFICATION FAILED";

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
        print((success ? "ok    " : "FAIL  ") + name + ": " + detail);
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
            exception.printStackTrace(System.out);
            check(name, false, exception);
        }
    }

    /**
     * Writes the end line.
     *
     * @return The exit status: {@code 0} if every check passed.
     */
    int end()
    {
        print((failed == 0 ? PASSED : FAILED) + " (" + passed + " passed, " + failed + " failed)");
        return failed == 0 ? 0 : 1;
    }

    /**
     * Writes a line.
     *
     * @param line The line.
     */
    private static void print(String line)
    {
        System.out.println(line);
        System.out.flush();
    }

    /**
     * A check that throws when it fails.
     */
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
