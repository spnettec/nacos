/*
 * Copyright 1999-2026 Alibaba Group Holding Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.alibaba.nacos.airegistry.service.ard;

import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import tools.jackson.databind.json.JsonMapper;

/** Check the I-JSON constraints before publishing a discovery document, without reordering its bytes. */
final class ArdRfc8785Validator {
    
    private static final ObjectMapper JSON = JsonMapper.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    
    private ArdRfc8785Validator() {
    }
    
    static void validate(Object document) {
        check(JSON.valueToTree(document));
    }
    
    static void validateJson(String json) {
        try {
            check(JSON.readTree(json));
        } catch (JacksonException e) {
            throw new IllegalStateException("Invalid ARD discovery document", e);
        }
    }
    
    private static void check(JsonNode node) {
        if (node.isTextual()) {
            checkString(node.stringValue());
        } else if (node.isNumber() && !Double.isFinite(node.doubleValue())) {
            throw new IllegalStateException("Non-finite discovery number");
        } else if (node.isObject() || node.isArray()) {
            node.propertyNames().forEach(ArdRfc8785Validator::checkString);
            node.forEach(ArdRfc8785Validator::check);
        }
    }
    
    private static void checkString(String value) {
        if (value.codePoints().anyMatch(c -> c >= 0xd800 && c <= 0xdfff)) {
            throw new IllegalStateException("Invalid Unicode in ARD discovery document");
        }
    }
}
