package com.cisdi.info.socket.server;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
/**
 * 心跳与空闲检测处理器。
 * 写空闲时主动发心跳；读空闲超时则认为对端可能失联，关闭连接释放资源。
 */
public class SocketHeartbeatHandler extends ChannelInboundHandlerAdapter {

    private final SocketProtocolProperties protocolProperties;
    private final String protocolId;

    public SocketHeartbeatHandler(SocketProtocolProperties protocolProperties, String protocolId) {
        this.protocolProperties = protocolProperties;
        this.protocolId = protocolId;
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (!(evt instanceof IdleStateEvent)) {
            super.userEventTriggered(ctx, evt);
            return;
        }
        IdleStateEvent event = (IdleStateEvent) evt;
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = protocolProperties.getRequiredProtocol(protocolId);
        if (event.state() == IdleState.WRITER_IDLE) {
            // 主动发送心跳，避免连接长时间无写操作时双方都误判对方离线。
            SocketEnvelope heartbeat = SocketEnvelope.builder()
                    .type(protocolDefinition.getHeartbeat().getRequestType())
                    .requestId(UUID.randomUUID().toString())
                    .timestamp(LocalDateTime.now())
                    .payload(JsonNodeFactory.instance.objectNode().put("kind", "heartbeat"))
                    .build();
            ctx.writeAndFlush(heartbeat);
            return;
        }
        if (event.state() == IdleState.READER_IDLE) {
            // 长时间未读到任何数据，说明对端大概率不可用，关闭连接触发上层重连或清理流程。
            log.warn("Socket heartbeat timeout, close channel sessionId={}", ctx.channel().id().asShortText());
            ctx.close();
        }
    }
}
