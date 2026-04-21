package com.cisdi.info.socket.config;

import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.List;
import java.util.Map;

@Component
/**
 * 协议配置校验器。
 * 会对默认协议、各协议定义以及 payload 绑定规则做启动期校验，
 * 避免多协议场景下把错误留到运行时才暴露。
 */
public class SocketPropertiesValidator {

    private final SocketProtocolProperties protocolProperties;
    private final SocketServerProperties serverProperties;
    private final SocketClientProperties clientProperties;

    public SocketPropertiesValidator(SocketProtocolProperties protocolProperties,
                                     SocketServerProperties serverProperties,
                                     SocketClientProperties clientProperties) {
        this.protocolProperties = protocolProperties;
        this.serverProperties = serverProperties;
        this.clientProperties = clientProperties;
    }

    @PostConstruct
    public void validate() {
        if (protocolProperties.getProtocols().isEmpty()) {
            throw new IllegalStateException("socket.protocols must not be empty");
        }
        protocolProperties.getRequiredProtocol(protocolProperties.getDefaultProtocolId());

        for (Map.Entry<String, SocketProtocolProperties.ProtocolDefinition> entry : protocolProperties.getProtocols().entrySet()) {
            validateProtocol(entry.getKey(), entry.getValue());
        }

        protocolProperties.getRequiredProtocol(serverProperties.getProtocolId());
        for (SocketClientProperties.ClientConnectionProperties connection : clientProperties.getConnections()) {
            protocolProperties.getRequiredProtocol(connection.getProtocolId());
        }
    }

    private void validateProtocol(String protocolId, SocketProtocolProperties.ProtocolDefinition protocolDefinition) {
        if (!protocolDefinition.isLengthFieldFrame() && !protocolDefinition.isFixedHeaderFrame()) {
            throw new IllegalStateException("frameType must be length-field or fixed-header, protocolId=" + protocolId);
        }
        if (!protocolDefinition.isJsonSerialization() && !protocolDefinition.isJavaSerialization()) {
            throw new IllegalStateException("serializationType must be json or java, protocolId=" + protocolId);
        }
        if (protocolDefinition.isLengthFieldFrame()) {
            int length = protocolDefinition.getLengthFieldLength();
            if (!(length == 1 || length == 2 || length == 3 || length == 4 || length == 8)) {
                throw new IllegalStateException("lengthFieldLength must be one of 1,2,3,4,8, protocolId=" + protocolId);
            }
            if (protocolDefinition.getInitialBytesToStrip() < protocolDefinition.getLengthFieldOffset() + length) {
                throw new IllegalStateException("initialBytesToStrip must be greater than or equal to lengthFieldOffset + lengthFieldLength, protocolId=" + protocolId);
            }
            if (protocolDefinition.getMaxFrameLength() <= 0) {
                throw new IllegalStateException("maxFrameLength must be greater than zero, protocolId=" + protocolId);
            }
        }
        if (protocolDefinition.isFixedHeaderFrame()) {
            validateFixedHeader(protocolId, protocolDefinition.getFixedHeader());
        }
        for (Map.Entry<String, List<SocketProtocolProperties.PayloadBinding>> entry : protocolDefinition.getPayloadBindings().entrySet()) {
            List<SocketProtocolProperties.PayloadBinding> bindings = entry.getValue();
            if (bindings == null || bindings.isEmpty()) {
                continue;
            }
            for (int index = 0; index < bindings.size(); index++) {
                SocketProtocolProperties.PayloadBinding binding = bindings.get(index);
                if (binding == null || !binding.isEnabled()) {
                    continue;
                }
                if (binding.getPayloadClass() == null || binding.getPayloadClass().trim().isEmpty()) {
                    throw new IllegalStateException("payloadBindings." + entry.getKey() + "[" + index + "].payloadClass must not be blank, protocolId=" + protocolId);
                }
                if (binding.getPersistenceBean() == null || binding.getPersistenceBean().trim().isEmpty()) {
                    throw new IllegalStateException("payloadBindings." + entry.getKey() + "[" + index + "].persistenceBean must not be blank, protocolId=" + protocolId);
                }
                try {
                    Class.forName(binding.getPayloadClass());
                } catch (ClassNotFoundException ex) {
                    throw new IllegalStateException("payloadBindings." + entry.getKey() + "[" + index + "].payloadClass does not exist: " + binding.getPayloadClass(), ex);
                }
            }
        }
    }

    private void validateFixedHeader(String protocolId, SocketProtocolProperties.FixedHeader fixedHeader) {
        if (fixedHeader.getFields().isEmpty()) {
            throw new IllegalStateException("fixedHeader.fields must not be empty, protocolId=" + protocolId);
        }
        boolean hasLengthField = false;
        for (SocketProtocolProperties.FieldDefinition field : fixedHeader.getFields()) {
            if (field.getName().equals(fixedHeader.getLengthFieldName())) {
                hasLengthField = true;
            }
            if (!"LEFT".equalsIgnoreCase(field.getAlign()) && !"RIGHT".equalsIgnoreCase(field.getAlign())) {
                throw new IllegalStateException("fixedHeader.fields align must be LEFT or RIGHT, protocolId=" + protocolId + ", field=" + field.getName());
            }
            if (field.getPaddingChar() == null || field.getPaddingChar().isEmpty()) {
                throw new IllegalStateException("fixedHeader.fields paddingChar must not be blank, protocolId=" + protocolId + ", field=" + field.getName());
            }
        }
        if (!hasLengthField) {
            throw new IllegalStateException("fixedHeader.lengthFieldName must exist in fixedHeader.fields, protocolId=" + protocolId);
        }
    }
}
