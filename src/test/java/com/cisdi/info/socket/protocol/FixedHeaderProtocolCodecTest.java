package com.cisdi.info.socket.protocol;

import com.cisdi.info.socket.codec.SocketMessageDeserializer;
import com.cisdi.info.socket.codec.SocketMessageSerializer;
import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.server.SocketMessageDecoder;
import com.cisdi.info.socket.server.SocketMessageEncoder;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FixedHeaderProtocolCodecTest {

    @Test
    void shouldEncodeAndDecodeFixedHeaderProtocol() {
        SocketProtocolProperties properties = new SocketProtocolProperties();
        properties.setDefaultProtocolId("protocol-c");
        SocketProtocolProperties.ProtocolDefinition definition = new SocketProtocolProperties.ProtocolDefinition();
        definition.setFrameType("fixed-header");
        SocketProtocolProperties.FixedHeader fixedHeader = new SocketProtocolProperties.FixedHeader();
        fixedHeader.setLengthFieldName("LEN");
        fixedHeader.setLengthIncludesHeader(true);
        fixedHeader.setTypeField("funCode");
        fixedHeader.setRequestIdField("ID");
        fixedHeader.setDateField("date");
        fixedHeader.setTimeField("time");
        fixedHeader.getFields().add(field("LEN", 4, "29", "0", "RIGHT"));
        fixedHeader.getFields().add(field("ID", 6, "999999", "0", "RIGHT"));
        fixedHeader.getFields().add(field("date", 8, null, " ", "LEFT"));
        fixedHeader.getFields().add(field("time", 6, null, " ", "LEFT"));
        fixedHeader.getFields().add(field("fromDesc", 2, "A5", " ", "LEFT"));
        fixedHeader.getFields().add(field("toDesc", 2, "TC", " ", "LEFT"));
        fixedHeader.getFields().add(field("funCode", 1, "0", " ", "LEFT"));
        definition.setFixedHeader(fixedHeader);
        properties.getProtocols().put("protocol-c", definition);

        ObjectMapper objectMapper = new ObjectMapper();
        SocketMessageSerializer serializer = new SocketMessageSerializer(objectMapper, properties);
        SocketMessageDeserializer deserializer = new SocketMessageDeserializer(objectMapper, properties);
        LengthFieldProtocolFrameCodecFactory factory = new LengthFieldProtocolFrameCodecFactory(properties);

        io.netty.channel.embedded.EmbeddedChannel channel = new io.netty.channel.embedded.EmbeddedChannel(
                new SocketMessageEncoder(serializer, "protocol-c"),
                factory.createFrameEncoder("protocol-c"),
                factory.createFrameDecoder("protocol-c"),
                new SocketMessageDecoder(deserializer, "protocol-c"));

        Map<String, String> headers = new LinkedHashMap<String, String>();
        headers.put("fromDesc", "A5");
        headers.put("toDesc", "TC");
        SocketEnvelope source = SocketEnvelope.builder()
                .headers(headers)
                .type("0")
                .requestId("123456")
                .timestamp(LocalDateTime.of(2026, 4, 20, 17, 18, 19))
                .payload(JsonNodeFactory.instance.objectNode().put("message", "fixed-header"))
                .build();

        channel.writeOutbound(source);
        Object outbound = channel.readOutbound();
        assertNotNull(outbound);
        channel.writeInbound(Unpooled.wrappedBuffer((byte[]) outbound));
        SocketEnvelope decoded = channel.readInbound();

        assertNotNull(decoded);
        assertEquals("0", decoded.getType());
        assertEquals("123456", decoded.getRequestId());
        assertEquals("A5", decoded.getHeaders().get("fromDesc"));
        assertEquals("TC", decoded.getHeaders().get("toDesc"));
        assertTrue(decoded.getHeaders().get("LEN").trim().length() > 0);
        assertEquals("fixed-header", decoded.getPayload().get("message").asText());
        channel.finishAndReleaseAll();
    }

    private SocketProtocolProperties.FieldDefinition field(String name, int length, String defaultValue, String paddingChar, String align) {
        SocketProtocolProperties.FieldDefinition field = new SocketProtocolProperties.FieldDefinition();
        field.setName(name);
        field.setLength(length);
        field.setDefaultValue(defaultValue);
        field.setPaddingChar(paddingChar);
        field.setAlign(align);
        return field;
    }
}
