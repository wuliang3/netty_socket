package com.cisdi.info.socket.codec;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SocketMessageCodecTest {

    private SocketMessageSerializer serializer;
    private SocketMessageDeserializer deserializer;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        SocketProtocolProperties properties = new SocketProtocolProperties();
        properties.getProtocols().put("default", new SocketProtocolProperties.ProtocolDefinition());
        serializer = new SocketMessageSerializer(objectMapper, properties);
        deserializer = new SocketMessageDeserializer(objectMapper, properties);
    }

    @Test
    void shouldSerializeAndDeserializeEnvelope() {
        SocketEnvelope source = SocketEnvelope.builder()
                .type("echo")
                .requestId("req-1")
                .timestamp(LocalDateTime.of(2026, 4, 20, 10, 11, 12))
                .payload(JsonNodeFactory.instance.objectNode().put("message", "hello"))
                .build();

        SocketEnvelope target = deserializer.deserialize("default", serializer.serialize("default", source));

        assertEquals(source.getType(), target.getType());
        assertEquals(source.getRequestId(), target.getRequestId());
        assertEquals(source.getTimestamp(), target.getTimestamp());
        assertEquals("hello", target.getPayload().get("message").asText());
    }

    @Test
    void shouldSerializeAndDeserializeEnvelopeByJavaSerialization() {
        ObjectMapper objectMapper = new ObjectMapper();
        SocketProtocolProperties properties = new SocketProtocolProperties();
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = new SocketProtocolProperties.ProtocolDefinition();
        protocolDefinition.setSerializationType("java");
        properties.getProtocols().put("default", protocolDefinition);
        SocketMessageSerializer javaSerializer = new SocketMessageSerializer(objectMapper, properties);
        SocketMessageDeserializer javaDeserializer = new SocketMessageDeserializer(objectMapper, properties);

        SocketEnvelope source = SocketEnvelope.builder()
                .type("echo")
                .requestId("req-java-1")
                .timestamp(LocalDateTime.of(2026, 4, 20, 10, 11, 12))
                .payload(JsonNodeFactory.instance.objectNode().put("message", "hello-java"))
                .build();

        SocketEnvelope target = javaDeserializer.deserialize("default", javaSerializer.serialize("default", source));

        assertEquals(source.getType(), target.getType());
        assertEquals(source.getRequestId(), target.getRequestId());
        assertEquals(source.getTimestamp(), target.getTimestamp());
        assertEquals("hello-java", target.getPayload().get("message").asText());
    }
}
