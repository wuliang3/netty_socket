package com.cisdi.info.socket.handler;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;
import com.cisdi.info.socket.service.SocketOutboundService;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component("heartbeatMessageHandler")
/**
 * 心跳处理器。
 * 当收到心跳请求时回写一个心跳响应，用于维持连接存活并让对端判断本端在线。
 */
public class HeartbeatMessageHandler implements SocketMessageHandler {

    private final SocketProtocolProperties protocolProperties;
    private final SocketOutboundService socketOutboundService;

    public HeartbeatMessageHandler(SocketProtocolProperties protocolProperties, SocketOutboundService socketOutboundService) {
        this.protocolProperties = protocolProperties;
        this.socketOutboundService = socketOutboundService;
    }

    @Override
    public void handle(SocketSessionContext sessionContext, SocketEnvelope envelope) {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition =
                protocolProperties.getRequiredProtocol(sessionContext.getProtocolId());
        // 只对“心跳请求类型”回包，避免把心跳响应再次当成请求形成死循环。
        if (protocolDefinition.getHeartbeat().getRequestType().equals(envelope.getType())) {
            SocketEnvelope response = SocketEnvelope.builder()
                    .type(protocolDefinition.getHeartbeat().getResponseType())
                    .requestId(envelope.getRequestId())
                    .timestamp(LocalDateTime.now())
                    .payload(JsonNodeFactory.instance.objectNode().put("status", "ok"))
                    .build();
            socketOutboundService.sendToSession(sessionContext.getSessionId(), response);
        }
    }
}
