/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.microsphere.apidocs.springfox.documentation.dubbo.compiler;

import io.microsphere.logging.Logger;

import java.io.IOException;
import java.io.Writer;

/**
 * {@link Writer} Adapter based on {@link Logger}
 *
 * @author <a href="mailto:mercyblitz@gmail.com">Mercy</a>
 * @since 1.0.0
 */
public class LoggingWriterAdapter extends Writer {

    private final Logger logger;

    public LoggingWriterAdapter(Logger logger) {
        this.logger = logger;
    }

    @Override
    public void write(String str, int off, int len) throws IOException {
        String value = str.substring(off, off + len);
        logger.info(value);
    }

    @Override
    public void write(char[] cbuf, int off, int len) throws IOException {
        write(new String(cbuf, off, len));
    }

    @Override
    public void flush() throws IOException {
        // DO NOTHING
    }

    @Override
    public void close() throws IOException {
        // DO NOTHING
    }
}
