package com.traceit.tracking_service.contract;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import com.traceit.tracking_service.client.NotificationClient;
import com.traceit.tracking_service.client.ShipmentClient;
import com.traceit.tracking_service.repository.TrackingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Provider("tracking-service")
@PactFolder("src/test/resources/pacts")
public class TrackingProviderPactTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TrackingRepository trackingRepository;

    @MockitoBean
    private NotificationClient notificationClient;

    @MockitoBean
    private ShipmentClient shipmentClient;

    @BeforeEach
    void setUp(PactVerificationContext context) {
        trackingRepository.deleteAll();
        context.setTarget(new HttpTestTarget("localhost", port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void pactVerificationTestTemplate(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("tracking-service is ready to initialize tracking")
    public void readyToInit() {
        // Real controller + H2 repository are ready
    }

    @State("tracking-service validates init tracking requests")
    public void validateInit() {
        // Real @Valid + GlobalExceptionHandler are active
    }
}

