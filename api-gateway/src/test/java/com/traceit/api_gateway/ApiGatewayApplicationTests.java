package com.traceit.api_gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
    "eureka.client.enabled=false",
    "jwt.secret=somesupersecretkeyforhs256signaturevalidationthatismorethan256bitslong"
})
class ApiGatewayApplicationTests {

    @Test
    void contextLoads() {
    }

}
