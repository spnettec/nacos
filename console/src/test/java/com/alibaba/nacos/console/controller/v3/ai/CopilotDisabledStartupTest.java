/*
 * Copyright 1999-2026 Alibaba Group Holding Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.alibaba.nacos.console.controller.v3.ai;

import com.alibaba.nacos.api.model.v2.ErrorCode;
import com.alibaba.nacos.console.config.ConsoleCopilotConfigReader;
import com.alibaba.nacos.console.proxy.config.ConfigProxy;
import com.alibaba.nacos.copilot.config.CopilotAgentManager;
import com.alibaba.nacos.copilot.config.CopilotConfiguration;
import com.alibaba.nacos.copilot.connection.CopilotConnectionStatus;
import com.alibaba.nacos.core.exception.NacosApiExceptionHandler;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies that the console starts with the Copilot components disabled by default.
 *
 * @author nacos
 */
class CopilotDisabledStartupTest {
    
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withUserConfiguration(CopilotConfiguration.class, ConsoleCopilotConfigController.class,
            ConsoleCopilotConfigReader.class)
        .withBean(ConfigProxy.class, () -> Mockito.mock(ConfigProxy.class))
        .withPropertyValues("nacos.deployment.type=merged");
    
    @ParameterizedTest
    @ValueSource(strings = {"false", ""})
    void consoleStartsWhenCopilotDisabled(String enabled) {
        contextRunner.withPropertyValues("nacos.copilot.enabled=" + enabled).run(context -> {
            assertNull(context.getStartupFailure(), String.valueOf(context.getStartupFailure()));
            assertFalse(context.getBeanProvider(CopilotAgentManager.class).iterator().hasNext());
            assertFalse(
                context.getBeanProvider(ConsoleCopilotConfigController.class).iterator().hasNext());
            assertFalse(
                context.getBeanProvider(ConsoleCopilotConfigReader.class).iterator().hasNext());
        });
    }
    
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"false", "true"})
    void configReadReportsWritePolicy(String configured) {
        withWritePolicy(configured).run(context -> {
            mockMvc(context.getBean(ConsoleCopilotConfigController.class))
                .perform(get("/v3/console/copilot/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.writeEnabled").value(Boolean.parseBoolean(configured)));
        });
    }
    
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "false")
    void closedWritePolicyRejectsWholeEndpointWithoutReadingStorage(String configured) {
        withWritePolicy(configured).run(context -> {
            MockMvc mvc = mockMvc(context.getBean(ConsoleCopilotConfigController.class));
            for (String body : new String[] {"{\"model\":\"qwen-max\"}",
                "{\"selectedConnection\":\"legacy\"}"}) {
                mvc.perform(post("/v3/console/copilot/config")
                    .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.API_FUNCTION_DISABLED.getCode()))
                    .andExpect(jsonPath("$.data", containsString("nacos.copilot.connections")));
            }
            verifyNoInteractions(context.getBean(ConfigProxy.class));
        });
    }
    
    private ApplicationContextRunner withWritePolicy(String configured) {
        // The fork disables all Copilot beans unless explicitly enabled. Test the
        // controller policy with a mock agent, not the optional AgentScope runtime.
        ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(ConsoleCopilotConfigController.class)
            .withBean(ConfigProxy.class, () -> Mockito.mock(ConfigProxy.class))
            .withBean(CopilotAgentManager.class, () -> {
                CopilotAgentManager manager = Mockito.mock(CopilotAgentManager.class);
                Mockito.when(manager.getConnectionStatus())
                    .thenReturn(new CopilotConnectionStatus(List.of(), null));
                return manager;
            })
            .withPropertyValues("nacos.deployment.type=merged", "nacos.copilot.enabled=true");
        return configured == null ? runner : runner.withPropertyValues(
            "nacos.copilot.console-config-write-enabled=" + configured);
    }
    
    private MockMvc mockMvc(ConsoleCopilotConfigController controller) {
        return MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new NacosApiExceptionHandler()).build();
    }
}
