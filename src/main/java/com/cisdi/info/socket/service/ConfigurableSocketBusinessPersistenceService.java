package com.cisdi.info.socket.service;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Map;

/**
 * 基于协议配置的业务 payload 持久化服务。
 * 它会先把 payload 转换成强类型 Java Bean，再交给业务处理器写入业务库。
 */
@Slf4j
@Service
public class ConfigurableSocketBusinessPersistenceService implements SocketBusinessPersistenceService {

    private final SocketProtocolProperties protocolProperties;
    private final ObjectMapper objectMapper;
    private final Map<String, BusinessPayloadPersistenceHandler> persistenceHandlers;

    public ConfigurableSocketBusinessPersistenceService(SocketProtocolProperties protocolProperties,
                                                        ObjectMapper objectMapper,
                                                        Map<String, BusinessPayloadPersistenceHandler> persistenceHandlers) {
        this.protocolProperties = protocolProperties;
        this.objectMapper = objectMapper;
        this.persistenceHandlers = persistenceHandlers;
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void persistBusinessPayload(SocketSessionContext sessionContext, SocketEnvelope envelope) {
        java.util.List<SocketProtocolProperties.PayloadBinding> bindings = protocolProperties
                .getRequiredProtocol(sessionContext.getProtocolId())
                .getPayloadBindings().get(envelope.getType());
        if (bindings == null || bindings.isEmpty()) {
            return;
        }
        if (envelope.getPayload() == null || envelope.getPayload().isNull()) {
            log.warn("Skip business payload persistence because payload is empty, type={}, sessionId={}",
                    envelope.getType(), sessionContext.getSessionId());
            return;
        }
        for (SocketProtocolProperties.PayloadBinding binding : bindings) {
            if (binding == null || !binding.isEnabled()) {
                continue;
            }
            BusinessPayloadPersistenceHandler handler = persistenceHandlers.get(binding.getPersistenceBean());
            if (handler == null) {
                throw new IllegalStateException("No business persistence handler found: " + binding.getPersistenceBean());
            }
            Object payloadBean = convertPayload(envelope, binding.getPayloadClass());
            handler.persist(sessionContext, envelope, payloadBean);
        }
    }

    private Object convertPayload(SocketEnvelope envelope, String payloadClassName) {
        try {
            Class<?> payloadClass = Class.forName(payloadClassName);
            return objectMapper.treeToValue(envelope.getPayload(), payloadClass);
        } catch (ClassNotFoundException ex) {
            throw new IllegalStateException("Payload class not found: " + payloadClassName, ex);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to deserialize payload to bean: " + payloadClassName, ex);
        }
    }
}
