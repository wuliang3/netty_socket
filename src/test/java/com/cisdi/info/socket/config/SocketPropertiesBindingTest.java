package com.cisdi.info.socket.config;

import com.cisdi.info.socket.Application;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(classes = Application.class)
class SocketPropertiesBindingTest {

    @Autowired
    private SocketProtocolProperties protocolProperties;

    @Test
    void shouldBindDefaultProtocolProperties() {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition =
                protocolProperties.getRequiredProtocol(protocolProperties.getDefaultProtocolId());
        assertEquals("protocol-a", protocolProperties.getDefaultProtocolId());
        assertEquals("length-field", protocolDefinition.getFrameType());
        assertEquals("json", protocolDefinition.getSerializationType());
        assertEquals(4, protocolDefinition.getLengthFieldLength());
        assertEquals("heartbeatMessageHandler", protocolDefinition.getMessageTypes().get("heartbeat"));
        assertEquals(1, protocolDefinition.getPayloadBindings().get("echo").size());
    }

    @Test
    void shouldFailWhenLengthFieldLengthIsInvalid() {
        SpringApplication application = new SpringApplication(Application.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        assertThrows(Exception.class, () -> {
            ConfigurableApplicationContext ignored = application.run(
                    "--socket.protocols.protocol-a.length-field-length=5",
                    "--socket.server.enabled=false",
                    "--socket.clients.enabled=false");
        });
    }

    @Test
    void shouldFailWhenSerializationTypeIsInvalid() {
        SpringApplication application = new SpringApplication(Application.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        assertThrows(Exception.class, () -> {
            ConfigurableApplicationContext ignored = application.run(
                    "--socket.protocols.protocol-a.serialization-type=xml",
                    "--socket.server.enabled=false",
                    "--socket.clients.enabled=false");
        });
    }
}
