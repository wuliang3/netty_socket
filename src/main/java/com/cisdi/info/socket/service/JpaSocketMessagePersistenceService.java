package com.cisdi.info.socket.service;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;
import com.cisdi.info.socket.persistence.SocketMessageRecord;
import com.cisdi.info.socket.persistence.SocketMessageRecordRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 基于 JPA 的消息落库服务。
 * 该实现会把通信信封和 payload 都转成可读文本，方便后续直接查询数据库定位问题。
 */
@Slf4j
@Service
public class JpaSocketMessagePersistenceService implements SocketMessagePersistenceService {

    private final SocketMessageRecordRepository recordRepository;
    private final ObjectMapper objectMapper;
    private final SocketProtocolProperties protocolProperties;

    public JpaSocketMessagePersistenceService(SocketMessageRecordRepository recordRepository,
                                              ObjectMapper objectMapper,
                                              SocketProtocolProperties protocolProperties) {
        this.recordRepository = recordRepository;
        this.objectMapper = objectMapper;
        this.protocolProperties = protocolProperties;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void persistInboundMessage(SocketSessionContext sessionContext, SocketEnvelope envelope) {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition =
                protocolProperties.getRequiredProtocol(sessionContext.getProtocolId());
        SocketMessageRecord record = new SocketMessageRecord();
        record.setSessionId(sessionContext.getSessionId());
        record.setConnectionId(sessionContext.getConnectionId());
        record.setProtocolId(sessionContext.getProtocolId());
        record.setClientSide(sessionContext.isClientSide());
        record.setMessageType(envelope.getType());
        record.setRequestId(envelope.getRequestId());
        record.setSerializationType(protocolDefinition.getSerializationType());
        record.setRemoteAddress(sessionContext.getRemoteAddress() == null ? null : sessionContext.getRemoteAddress().toString());
        record.setLocalAddress(sessionContext.getLocalAddress() == null ? null : sessionContext.getLocalAddress().toString());
        record.setPayloadJson(writePayloadJson(envelope));
        record.setEnvelopeJson(writeEnvelopeJson(envelope));
        record.setMessageTimestamp(envelope.getTimestamp());
        record.setReceivedAt(LocalDateTime.now());
        recordRepository.save(record);
    }

    private String writePayloadJson(SocketEnvelope envelope) {
        if (envelope.getPayload() == null || envelope.getPayload().isNull()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(envelope.getPayload());
        } catch (JsonProcessingException ex) {
            log.error("Failed to write payload json for persistence", ex);
            throw new IllegalStateException("Failed to write payload json for persistence", ex);
        }
    }

    private String writeEnvelopeJson(SocketEnvelope envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException ex) {
            log.error("Failed to write envelope json for persistence", ex);
            throw new IllegalStateException("Failed to write envelope json for persistence", ex);
        }
    }
}
