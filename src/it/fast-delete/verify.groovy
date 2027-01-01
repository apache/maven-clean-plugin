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

File buildLog = new File(basedir, 'build.log')
assert buildLog.text.contains('mvn-background-cleaner')

File targetDir = new File(basedir, 'target')
System.out.println("Checking for absence of " + targetDir)
assert !targetDir.exists()

File fastDir = new File(basedir, '.fastdir')
System.out.println("Checking for empty directory " + fastDir)
assert fastDir.isDirectory()
assert fastDir.list().length == 0

assert new File(basedir, 'pom.xml').exists()
