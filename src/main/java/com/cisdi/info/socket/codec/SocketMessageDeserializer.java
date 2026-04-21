package com.cisdi.info.socket.codec;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.protocol.FixedHeaderFrame;
import com.cisdi.info.socket.protocol.FixedHeaderSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.LocalDateTime;

@Component
public class SocketMessageDeserializer {

    private final ObjectMapper objectMapper;
    private final SocketProtocolProperties protocolProperties;

    public SocketMessageDeserializer(ObjectMapper objectMapper, SocketProtocolProperties protocolProperties) {
        this.objectMapper = objectMapper;
        this.protocolProperties = protocolProperties;
    }

    public SocketEnvelope deserialize(String protocolId, Object source) {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = protocolProperties.getRequiredProtocol(protocolId);
        if (source instanceof FixedHeaderFrame) {
            FixedHeaderFrame frame = (FixedHeaderFrame) source;
            SocketEnvelope envelope = deserializeBody(protocolDefinition, frame.getBody());
            return FixedHeaderSupport.applyHeaderMappings(protocolDefinition, envelope, frame.getHeaders());
        }
        if (!(source instanceof byte[])) {
            throw new IllegalArgumentException("Unsupported source type for deserialization: " + source.getClass().getName());
        }
        return deserializeBody(protocolDefinition, (byte[]) source);
    }

    private SocketEnvelope deserializeBody(SocketProtocolProperties.ProtocolDefinition protocolDefinition, byte[] data) {
        if (data == null || data.length == 0) {
            return SocketEnvelope.builder().build();
        }
        if (protocolDefinition.isJavaSerialization()) {
            return deserializeByJava(data);
        }
        return deserializeByJson(protocolDefinition, data);
    }

    private SocketEnvelope deserializeByJson(SocketProtocolProperties.ProtocolDefinition protocolDefinition, byte[] data) {
        try {
            JsonNode root = objectMapper.readTree(data);
            return deserialize(protocolDefinition, root);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Failed to deserialize socket envelope", ex);
        }
    }

    private SocketEnvelope deserializeByJava(byte[] data) {
        try {
            ObjectInputStream objectInputStream = new ObjectInputStream(new ByteArrayInputStream(data));
            Object target = objectInputStream.readObject();
            if (!(target instanceof JavaSerializedEnvelope)) {
                throw new IllegalArgumentException("Unexpected java serialized object type: " + target.getClass().getName());
            }
            JavaSerializedEnvelope serializedEnvelope = (JavaSerializedEnvelope) target;
            return SocketEnvelope.builder()
                    .type(serializedEnvelope.getType())
                    .requestId(serializedEnvelope.getRequestId())
                    .timestamp(parseDateTime(serializedEnvelope.getTimestamp()))
                    .payload(parsePayloadJson(serializedEnvelope.getPayloadJson()))
                    .build();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Failed to deserialize socket envelope by java serialization", ex);
        } catch (ClassNotFoundException ex) {
            throw new IllegalArgumentException("Failed to load serialized envelope class", ex);
        }
    }

    public SocketEnvelope deserialize(SocketProtocolProperties.ProtocolDefinition protocolDefinition, JsonNode root) {
        SocketProtocolProperties.Envelope envelopeProperties = protocolDefinition.getEnvelope();
        String type = textValue(root.get(envelopeProperties.getTypeField()));
        String requestId = textValue(root.get(envelopeProperties.getRequestIdField()));
        LocalDateTime timestamp = parseDateTime(root.get(envelopeProperties.getTimestampField()));
        JsonNode payload = root.get(envelopeProperties.getPayloadField());
        return SocketEnvelope.builder()
                .type(type)
                .requestId(requestId)
                .timestamp(timestamp)
                .payload(payload)
                .build();
    }

    private String textValue(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }

    private LocalDateTime parseDateTime(JsonNode node) {
        return parseDateTime(node == null || node.isNull() ? null : node.asText());
    }

    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return LocalDateTime.parse(value, SocketJsonSupport.DATE_TIME_FORMATTER);
    }

    private JsonNode parsePayloadJson(String payloadJson) {
        if (payloadJson == null || payloadJson.trim().isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readTree(payloadJson);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Failed to parse payload json from java serialized envelope", ex);
        }
    }
}
