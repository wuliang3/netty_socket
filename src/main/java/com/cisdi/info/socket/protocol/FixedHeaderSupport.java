package com.cisdi.info.socket.protocol;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 固定头协议辅助工具。
 */
public final class FixedHeaderSupport {

    private FixedHeaderSupport() {
    }

    public static Map<String, String> mergeHeaders(SocketProtocolProperties.ProtocolDefinition protocolDefinition,
                                                   SocketEnvelope envelope,
                                                   int bodyLength) {
        SocketProtocolProperties.FixedHeader fixedHeader = protocolDefinition.getFixedHeader();
        Map<String, String> merged = new LinkedHashMap<String, String>();
        if (envelope.getHeaders() != null) {
            merged.putAll(envelope.getHeaders());
        }
        if (fixedHeader.getRequestIdField() != null && envelope.getRequestId() != null) {
            merged.put(fixedHeader.getRequestIdField(), envelope.getRequestId());
        }
        if (fixedHeader.getTypeField() != null && envelope.getType() != null) {
            merged.put(fixedHeader.getTypeField(), envelope.getType());
        }
        if (envelope.getTimestamp() != null) {
            if (fixedHeader.getDateField() != null) {
                merged.put(fixedHeader.getDateField(), envelope.getTimestamp().format(DateTimeFormatter.ofPattern(fixedHeader.getDatePattern())));
            }
            if (fixedHeader.getTimeField() != null) {
                merged.put(fixedHeader.getTimeField(), envelope.getTimestamp().format(DateTimeFormatter.ofPattern(fixedHeader.getTimePattern())));
            }
        }
        int headerLength = fixedHeader.getFields().stream().mapToInt(SocketProtocolProperties.FieldDefinition::getLength).sum();
        int lengthValue = fixedHeader.isLengthIncludesHeader() ? headerLength + bodyLength : bodyLength;
        merged.put(fixedHeader.getLengthFieldName(), String.valueOf(lengthValue));
        return merged;
    }

    public static SocketEnvelope applyHeaderMappings(SocketProtocolProperties.ProtocolDefinition protocolDefinition,
                                                     SocketEnvelope envelope,
                                                     Map<String, String> headers) {
        SocketProtocolProperties.FixedHeader fixedHeader = protocolDefinition.getFixedHeader();
        envelope.setHeaders(headers);
        if ((envelope.getType() == null || envelope.getType().trim().isEmpty()) && fixedHeader.getTypeField() != null) {
            envelope.setType(headers.get(fixedHeader.getTypeField()));
        }
        if ((envelope.getRequestId() == null || envelope.getRequestId().trim().isEmpty()) && fixedHeader.getRequestIdField() != null) {
            envelope.setRequestId(headers.get(fixedHeader.getRequestIdField()));
        }
        if (envelope.getTimestamp() == null && fixedHeader.getDateField() != null && fixedHeader.getTimeField() != null) {
            String dateValue = headers.get(fixedHeader.getDateField());
            String timeValue = headers.get(fixedHeader.getTimeField());
            if (dateValue != null && timeValue != null && !dateValue.isEmpty() && !timeValue.isEmpty()) {
                envelope.setTimestamp(LocalDateTime.parse(
                        dateValue + timeValue,
                        DateTimeFormatter.ofPattern(fixedHeader.getDatePattern() + fixedHeader.getTimePattern())));
            }
        }
        return envelope;
    }
}
