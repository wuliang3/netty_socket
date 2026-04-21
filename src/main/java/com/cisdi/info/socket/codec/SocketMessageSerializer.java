package com.cisdi.info.socket.codec;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.protocol.FixedHeaderSupport;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.nio.charset.Charset;
import java.util.Map;

@Component
public class SocketMessageSerializer {

    private final ObjectMapper objectMapper;
    private final SocketProtocolProperties protocolProperties;

    public SocketMessageSerializer(ObjectMapper objectMapper, SocketProtocolProperties protocolProperties) {
        this.objectMapper = objectMapper;
        this.protocolProperties = protocolProperties;
    }

    public byte[] serialize(String protocolId, SocketEnvelope envelope) {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = protocolProperties.getRequiredProtocol(protocolId);
        byte[] bodyBytes = protocolDefinition.isJavaSerialization()
                ? serializeByJava(envelope)
                : serializeByJson(protocolDefinition, envelope);
        if (protocolDefinition.isFixedHeaderFrame()) {
            return prependFixedHeader(protocolDefinition, envelope, bodyBytes);
        }
        return bodyBytes;
    }

    private byte[] serializeByJson(SocketProtocolProperties.ProtocolDefinition protocolDefinition, SocketEnvelope envelope) {
        ObjectNode root = objectMapper.createObjectNode();
        SocketProtocolProperties.Envelope envelopeProperties = protocolDefinition.getEnvelope();
        if (envelope.getType() != null) {
            root.put(envelopeProperties.getTypeField(), envelope.getType());
        } else {
            root.putNull(envelopeProperties.getTypeField());
        }
        if (envelope.getRequestId() != null) {
            root.put(envelopeProperties.getRequestIdField(), envelope.getRequestId());
        } else {
            root.putNull(envelopeProperties.getRequestIdField());
        }
        if (envelope.getTimestamp() != null) {
            root.put(envelopeProperties.getTimestampField(), envelope.getTimestamp().format(SocketJsonSupport.DATE_TIME_FORMATTER));
        } else {
            root.putNull(envelopeProperties.getTimestampField());
        }
        if (envelope.getPayload() != null) {
            root.set(envelopeProperties.getPayloadField(), envelope.getPayload());
        } else {
            root.putNull(envelopeProperties.getPayloadField());
        }
        try {
            return objectMapper.writeValueAsBytes(root);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize socket envelope", ex);
        }
    }

    private byte[] serializeByJava(SocketEnvelope envelope) {
        JavaSerializedEnvelope serializedEnvelope = JavaSerializedEnvelope.builder()
                .type(envelope.getType())
                .requestId(envelope.getRequestId())
                .timestamp(envelope.getTimestamp() == null ? null
                        : envelope.getTimestamp().format(SocketJsonSupport.DATE_TIME_FORMATTER))
                .payloadJson(writePayloadAsJson(envelope))
                .build();
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            ObjectOutputStream objectOutputStream = new ObjectOutputStream(outputStream);
            objectOutputStream.writeObject(serializedEnvelope);
            objectOutputStream.flush();
            return outputStream.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to serialize socket envelope by java serialization", ex);
        }
    }

    private byte[] prependFixedHeader(SocketProtocolProperties.ProtocolDefinition protocolDefinition,
                                      SocketEnvelope envelope,
                                      byte[] bodyBytes) {
        Charset charset = protocolDefinition.resolvedCharset();
        Map<String, String> headers = FixedHeaderSupport.mergeHeaders(protocolDefinition, envelope, bodyBytes.length);
        StringBuilder headerBuilder = new StringBuilder();
        for (SocketProtocolProperties.FieldDefinition field : protocolDefinition.getFixedHeader().getFields()) {
            String value = headers.containsKey(field.getName()) ? headers.get(field.getName()) : field.getDefaultValue();
            headerBuilder.append(formatFieldValue(field, value));
        }
        byte[] headerBytes = headerBuilder.toString().getBytes(charset);
        byte[] packet = new byte[headerBytes.length + bodyBytes.length];
        System.arraycopy(headerBytes, 0, packet, 0, headerBytes.length);
        System.arraycopy(bodyBytes, 0, packet, headerBytes.length, bodyBytes.length);
        return packet;
    }

    private String formatFieldValue(SocketProtocolProperties.FieldDefinition field, String value) {
        String normalizedValue = value == null ? "" : value;
        if (normalizedValue.length() > field.getLength()) {
            return normalizedValue.substring(0, field.getLength());
        }
        char padding = field.getPaddingChar().charAt(0);
        StringBuilder builder = new StringBuilder(field.getLength());
        int paddingCount = field.getLength() - normalizedValue.length();
        if ("RIGHT".equalsIgnoreCase(field.getAlign())) {
            for (int i = 0; i < paddingCount; i++) {
                builder.append(padding);
            }
            builder.append(normalizedValue);
            return builder.toString();
        }
        builder.append(normalizedValue);
        for (int i = 0; i < paddingCount; i++) {
            builder.append(padding);
        }
        return builder.toString();
    }

    private String writePayloadAsJson(SocketEnvelope envelope) {
        if (envelope.getPayload() == null || envelope.getPayload().isNull()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(envelope.getPayload());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize payload to json text", ex);
        }
    }

    public String serializeAsString(String protocolId, SocketEnvelope envelope) {
        return new String(serialize(protocolId, envelope), resolvedCharset(protocolId));
    }

    private Charset resolvedCharset(String protocolId) {
        return protocolProperties.getRequiredProtocol(protocolId).resolvedCharset();
    }
}
