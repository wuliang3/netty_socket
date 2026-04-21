package com.cisdi.info.socket.handler;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;
import com.cisdi.info.socket.service.SocketOutboundService;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component("echoMessageHandler")
/**
 * 示例回显处理器。
 * 该处理器主要用于联调或冒烟测试，收到什么 payload 就原样回写什么 payload。
 */
public class EchoMessageHandler implements SocketMessageHandler {

    private final SocketOutboundService socketOutboundService;

    public EchoMessageHandler(SocketOutboundService socketOutboundService) {
        this.socketOutboundService = socketOutboundService;
    }

    @Override
    public void handle(SocketSessionContext sessionContext, SocketEnvelope envelope) {
        SocketEnvelope response = SocketEnvelope.builder()
                .type("echo-response")
                .requestId(envelope.getRequestId())
                .timestamp(LocalDateTime.now())
                .payload(envelope.getPayload())
                .build();
        socketOutboundService.sendToSession(sessionContext.getSessionId(), response);
    }
}
