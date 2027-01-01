/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.plugins.clean;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Properties;

import org.apache.maven.execution.DefaultMavenExecutionRequest;
import org.apache.maven.execution.MavenExecutionRequest;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.logging.Log;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import static java.nio.file.Files.createDirectories;
import static java.nio.file.Files.createFile;
import static java.nio.file.Files.createSymbolicLink;
import static java.nio.file.Files.exists;
import static org.apache.maven.api.plugin.testing.MojoExtension.setVariableValueToObject;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests the parameters of the clean mojo on a root module with a build directory and a sibling which must survive.
 */
class CleanMojoParametersTest {

    private static final String WAITING = "Waiting for background file deletion";

    private final Log log = mock();

    private final CleanMojo mojo = new CleanMojo();

    private final MavenExecutionRequest request = new DefaultMavenExecutionRequest();

    @TempDir
    private Path root;

    private Path target;

    private Path targetFile;

    private Path sibling;

    @BeforeEach
    void setUp() throws Exception {
        target = createDirectories(root.resolve("target"));
        targetFile = createFile(createDirectories(target.resolve("classes")).resolve("file.txt"));
        sibling = createFile(createDirectories(root.resolve("src")).resolve("file.txt"));
        when(log.isInfoEnabled()).thenReturn(true);
        mojo.setLog(log);
        set("directory", target.toFile());
        set("failOnError", true);
    }

    @Test
    void skipKeepsBuildDirectory() throws Exception {
        set("skip", true);

        mojo.execute();

        assertTrue(exists(targetFile));
        verify(log).info("Clean is skipped.");
    }

    @Test
    void reportDirectoryIsDeleted() throws Exception {
        final Path reports = createDirectories(root.resolve("reports"));
        createFile(reports.resolve("index.html"));
        set("reportDirectory", reports.toFile());

        mojo.execute();

        assertFalse(exists(reports));
        assertCleaned();
    }

    @Test
    void verboseLogsDeletedFilesAsInfo() throws Exception {
        final String message = "Deleting file " + targetFile.toRealPath();
        set("verbose", true);

        mojo.execute();

        verify(log).info(message);
    }

    @Test
    void verboseIsEnabledByDebugLogging() throws Exception {
        final String message = "Deleting file " + targetFile.toRealPath();
        when(log.isDebugEnabled()).thenReturn(true);

        mojo.execute();

        verify(log).info(message);
    }

    @Test
    void notVerboseLogsDeletedFilesAsDebug() throws Exception {
        final String message = "Deleting file " + targetFile.toRealPath();
        when(log.isDebugEnabled()).thenReturn(true);
        set("verbose", false);

        mojo.execute();

        verify(log).debug(message);
        verify(log, never()).info(message);
    }

    @Test
    void linksInBuildDirectoryAreNotFollowed() throws Exception {
        final Path linkedFile = createLinkedFile();

        mojo.execute();

        assertTrue(exists(linkedFile));
        assertCleaned();
    }

    @Test
    void linksInBuildDirectoryAreFollowed() throws Exception {
        final Path linkedFile = createLinkedFile();
        set("followSymLinks", true);

        mojo.execute();

        assertFalse(exists(linkedFile));
        assertCleaned();
    }

    @Test
    void linksInFilesetAreNotFollowed() throws Exception {
        final Path linkedFile = createLinkedFile();
        useFileset(false);

        mojo.execute();

        assertTrue(exists(linkedFile));
        assertCleaned();
    }

    @Test
    void linksInFilesetAreFollowed() throws Exception {
        final Path linkedFile = createLinkedFile();
        setVariableValueToObject(useFileset(false), "followSymlinks", true);

        mojo.execute();

        assertFalse(exists(linkedFile));
        assertCleaned();
    }

    @Test
    void filesetWithDefaultExcludesKeepsExcludedFiles() throws Exception {
        final Path excluded = createFile(target.resolve(".DS_Store"));
        useFileset(true);

        mojo.execute();

        assertTrue(exists(excluded));
        assertFalse(exists(targetFile));
        assertTrue(exists(sibling));
    }

    @Test
    void filesetWithoutDefaultExcludesDeletesEverything() throws Exception {
        createFile(target.resolve(".DS_Store"));
        useFileset(false);

        mojo.execute();

        assertCleaned();
    }

    @Test
    void filesetWithoutDirectoryFails() throws Exception {
        final Fileset fileset = new Fileset();
        set("excludeDefaultDirectories", true);
        set("filesets", new Fileset[] {fileset});

        final MojoExecutionException exception = assertThrows(MojoExecutionException.class, mojo::execute);

        assertEquals("Missing base directory for " + fileset, exception.getMessage());
        assertTrue(exists(targetFile));
    }

    @Test
    void invalidFastModeFails() throws Exception {
        useFast("invalid");

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, mojo::execute);

        assertTrue(exception.getMessage().startsWith("Illegal value 'invalid' for fastMode."));
        assertTrue(exists(targetFile));
    }

    /**
     * By default, the fast directory is inside the build directory of the root module.
     */
    @Test
    void fastAtEndUsesDefaultDirectoryAndDeletesWhenSessionEnds() throws Exception {
        useFast(CleanMojo.FAST_MODE_AT_END);

        mojo.execute();

        assertFalse(exists(targetFile));
        assertTrue(exists(target.resolve(".clean")), "build directory should have been moved, not deleted");
        endSession();
        assertCleaned();
        verify(log).info(WAITING);
    }

    @Test
    void fastBackgroundDeletesUntilSessionEnds() throws Exception {
        useFast(CleanMojo.FAST_MODE_BACKGROUND);

        mojo.execute();

        assertFalse(exists(targetFile));
        endSession();
        assertCleaned();
    }

    @Test
    void fastDeferDeletesAfterSessionEndWithoutWaiting() throws Exception {
        useFast(CleanMojo.FAST_MODE_DEFER);

        mojo.execute();

        assertFalse(exists(targetFile));
        assertTrue(exists(target.resolve(".clean")), "deletion should not start before the session ends");
        endSession();
        joinBackgroundCleaner();
        assertCleaned();
        verify(log, never()).info(WAITING);
    }

    @Test
    void fastFallsBackWhenFastDirIsNotADirectory() throws Exception {
        useFast(CleanMojo.FAST_MODE_AT_END);
        set("fastDir", sibling.toFile());

        mojo.execute();

        assertCleanedWithoutBackgroundCleaner();
    }

    @Test
    void fastFallsBackWhenMoveFails() throws Exception {
        useFast(CleanMojo.FAST_MODE_AT_END);
        // The path is not normalized, so the plugin tries to move the build directory into itself, which fails.
        set("fastDir", root.resolve("src/../target/.clean").toFile());

        mojo.execute();

        assertCleanedWithoutBackgroundCleaner();
    }

    @Test
    void fastFallsBackWithWarningWhenNoFastDirIsKnown() throws Exception {
        set("fast", true);
        set("fastMode", CleanMojo.FAST_MODE_AT_END);

        mojo.execute();

        assertCleanedWithoutBackgroundCleaner();
        verify(log).warn(contains("Fast clean requires maven 3.3.1 or newer"));
    }

    private void set(String parameter, Object value) throws Exception {
        setVariableValueToObject(mojo, parameter, value);
    }

    /**
     * Creates a file outside the build directory, in a directory which is linked from the build directory.
     */
    private Path createLinkedFile() throws Exception {
        final Path linked = createDirectories(root.resolve("linked"));
        final Path link = target.resolve("link");
        if (OS.WINDOWS.isCurrentOs()) {
            // Unlike symbolic links, junctions do not need a special privilege.
            final Process process = new ProcessBuilder("cmd", "/c", "mklink", "/j", link.toString(), linked.toString())
                    .redirectErrorStream(true)
                    .redirectOutput(root.resolve("mklink.log").toFile())
                    .start();
            if (process.waitFor() != 0) {
                throw new IOException("Unable to create junction " + link);
            }
        } else {
            createSymbolicLink(link, linked);
        }
        final Path linkedFile = createFile(linked.resolve("file.txt"));
        assertTrue(exists(link.resolve("file.txt")));
        return linkedFile;
    }

    private Fileset useFileset(boolean useDefaultExcludes) throws Exception {
        final Fileset fileset = new Fileset();
        setVariableValueToObject(fileset, "directory", target.toFile());
        setVariableValueToObject(fileset, "useDefaultExcludes", useDefaultExcludes);
        set("excludeDefaultDirectories", true);
        set("filesets", new Fileset[] {fileset});
        return fileset;
    }

    private void useFast(String fastMode) throws Exception {
        final Properties systemProperties = new Properties();
        systemProperties.setProperty("maven.multiModuleProjectDirectory", root.toString());
        final MavenSession session = mock();
        when(session.getRequest()).thenReturn(request);
        when(session.getSystemProperties()).thenReturn(systemProperties);
        when(session.getRepositorySession()).thenReturn(new DefaultRepositorySystemSession());
        set("session", session);
        set("fast", true);
        set("fastMode", fastMode);
    }

    private void endSession() {
        request.getExecutionListener().sessionEnded(null);
    }

    private static void joinBackgroundCleaner() throws InterruptedException {
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if ("mvn-background-cleaner".equals(thread.getName())) {
                thread.join(10_000);
                assertFalse(thread.isAlive(), "background cleaner should have finished");
            }
        }
    }

    private void assertCleaned() {
        assertFalse(exists(target));
        assertTrue(exists(sibling));
    }

    private void assertCleanedWithoutBackgroundCleaner() {
        assertCleaned();
        assertNull(request.getExecutionListener(), "background cleaner should not be in use");
    }
}
