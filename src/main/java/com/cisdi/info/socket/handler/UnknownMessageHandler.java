package com.cisdi.info.socket.handler;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component("unknownMessageHandler")
/**
 * 未知消息兜底处理器。
 * 当前默认只记录日志，后续可以根据业务需要扩展为告警、错误响应或死信处理。
 */
public class UnknownMessageHandler implements SocketMessageHandler {

    @Override
    public void handle(SocketSessionContext sessionContext, SocketEnvelope envelope) {
        log.warn("Unhandled socket message type={}, sessionId={}, payload={}",
                envelope.getType(), sessionContext.getSessionId(), envelope.getPayload());
    }
}
