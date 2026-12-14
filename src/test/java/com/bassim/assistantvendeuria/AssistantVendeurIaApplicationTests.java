package com.bassim.assistantvendeuria;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "telegram.webhook.auto-register=false")
class AssistantVendeurIaApplicationTests {

    @Test
    void contextLoads() {
    }

}
