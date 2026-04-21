package com.cisdi.info.socket.model;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
/**
 * 发送命令对象。
 * 对外发送时既可以按 sessionId 发，也可以按 clientId/connectionId 发，
 * 用这个对象统一承载发送目标和消息体。
 */
public class SocketSendCommand {

    private String connectionId;

    private String sessionId;

    private SocketEnvelope envelope;
}
