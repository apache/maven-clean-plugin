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

import java.io.File;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlobSelectorTest {

    @Test
    void includeWithTrailingSlashSelectsWholeDirectory() {
        final Selector selector = new GlobSelector(new String[] {"dir/"}, null);

        assertTrue(selector.isSelected(path("dir/file.txt")));
        assertTrue(selector.isSelected(path("dir/sub/file.txt")));
        assertFalse(selector.isSelected(path("other/file.txt")));
        assertTrue(selector.couldHoldSelected("dir"));
        assertFalse(selector.couldHoldSelected("other"));
    }

    @Test
    void excludeWithTrailingSlashKeepsWholeDirectory() {
        final Selector selector = new GlobSelector(null, new String[] {"dir/"});

        assertFalse(selector.isSelected(path("dir/file.txt")));
        assertFalse(selector.isSelected(path("dir/sub/file.txt")));
        assertTrue(selector.isSelected(path("other/file.txt")));
    }

    @Test
    void defaultExcludesAreAddedToConfiguredExcludes() {
        final Selector selector = new GlobSelector(null, new String[] {"*.log"}, true);

        assertFalse(selector.isSelected("build.log"));
        assertFalse(selector.isSelected(".DS_Store"));
        assertTrue(selector.isSelected("file.txt"));
    }

    private static String path(String path) {
        return path.replace('/', File.separatorChar);
    }
}
