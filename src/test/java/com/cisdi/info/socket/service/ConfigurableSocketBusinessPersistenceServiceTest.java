package com.cisdi.info.socket.service;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ConfigurableSocketBusinessPersistenceServiceTest {

    @Test
    void shouldConvertPayloadToBeanAndDispatchToConfiguredHandler() {
        SocketProtocolProperties properties = new SocketProtocolProperties();
        SocketProtocolProperties.PayloadBinding binding = new SocketProtocolProperties.PayloadBinding();
        binding.setEnabled(true);
        binding.setPayloadClass(TestPayload.class.getName());
        binding.setPersistenceBean("testPersistenceHandler");
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = new SocketProtocolProperties.ProtocolDefinition();
        java.util.List<SocketProtocolProperties.PayloadBinding> bindings = new java.util.ArrayList<SocketProtocolProperties.PayloadBinding>();
        bindings.add(binding);
        protocolDefinition.getPayloadBindings().put("echo", bindings);
        properties.getProtocols().put("default", protocolDefinition);

        AtomicReference<TestPayload> payloadRef = new AtomicReference<TestPayload>();
        AtomicReference<SocketEnvelope> envelopeRef = new AtomicReference<SocketEnvelope>();
        BusinessPayloadPersistenceHandler<TestPayload> handler = new BusinessPayloadPersistenceHandler<TestPayload>() {
            @Override
            public void persist(SocketSessionContext sessionContext, SocketEnvelope envelope, TestPayload payloadBean) {
                payloadRef.set(payloadBean);
                envelopeRef.set(envelope);
            }
        };
        Map<String, BusinessPayloadPersistenceHandler> handlers = new HashMap<String, BusinessPayloadPersistenceHandler>();
        handlers.put("testPersistenceHandler", handler);

        ConfigurableSocketBusinessPersistenceService service =
                new ConfigurableSocketBusinessPersistenceService(properties, new ObjectMapper(), handlers);

        SocketSessionContext sessionContext = SocketSessionContext.builder()
                .sessionId("s-1")
                .protocolId("default")
                .connectedAt(LocalDateTime.now())
                .lastSeenAt(LocalDateTime.now())
                .build();
        SocketEnvelope envelope = SocketEnvelope.builder()
                .type("echo")
                .requestId("r-1")
                .payload(JsonNodeFactory.instance.objectNode().put("message", "bean-save"))
                .build();

        service.persistBusinessPayload(sessionContext, envelope);

        assertNotNull(payloadRef.get());
        assertEquals("bean-save", payloadRef.get().getMessage());
        assertEquals("r-1", envelopeRef.get().getRequestId());
    }

    public static class TestPayload {

        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}
