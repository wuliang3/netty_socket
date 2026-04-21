package com.cisdi.info.socket.service;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.handler.SocketMessageHandler;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
/**
 * 消息路由器。
 * 根据协议配置里的“消息类型 -> Spring Bean 名称”映射，把消息分发给对应处理器。
 */
public class SocketMessageRouter {

    private final Map<String, SocketMessageHandler> handlerBeans;
    private final SocketProtocolProperties protocolProperties;

    public SocketMessageRouter(Map<String, SocketMessageHandler> handlerBeans, SocketProtocolProperties protocolProperties) {
        this.handlerBeans = handlerBeans;
        this.protocolProperties = protocolProperties;
    }

    public void route(SocketSessionContext sessionContext, SocketEnvelope envelope) {
        String mapping = protocolProperties.getRequiredProtocol(sessionContext.getProtocolId())
                .getMessageTypes().get(envelope.getType());
        SocketMessageHandler handler = mapping == null ? null : handlerBeans.get(mapping);
        // 未知消息统一交给兜底处理器，避免消息直接丢失且没有任何可观测性。
        if (handler == null) {
            handler = handlerBeans.get("unknownMessageHandler");
        }
        if (handler == null) {
            throw new IllegalStateException("No handler found for type=" + envelope.getType());
        }
        handler.handle(sessionContext, envelope);
    }
}
