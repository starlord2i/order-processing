package com.example.concurrencylab.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LabControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void indexListsDemos() throws Exception {
        mockMvc.perform(get("/lab"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(containsString("ExecutorService")));
    }

    @Test
    void parallelEndpointUsesCfThreads() throws Exception {
        mockMvc.perform(get("/lab/cf/parallel").param("orderId", "ORD-HTTP"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demo").value("cf-parallel"))
                .andExpect(jsonPath("$.httpThread").isString())
                .andExpect(jsonPath("$.result").value(containsString("payment[ORD-HTTP]")))
                .andExpect(jsonPath("$.steps[0].thread").value(startsWith("cf-")));
    }

    @Test
    void poolsEndpointContrastsCommonPoolAndCustomExecutor() throws Exception {
        mockMvc.perform(get("/lab/cf/pools"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result['supplyAsync-no-executor']")
                        .value(containsString("ForkJoinPool.commonPool")))
                .andExpect(jsonPath("$.result['supplyAsync-completableExecutor']")
                        .value(startsWith("cf-")));
    }
}
