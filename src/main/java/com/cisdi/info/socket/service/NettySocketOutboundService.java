package com.cisdi.info.socket.service;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSendCommand;
import com.cisdi.info.socket.model.SocketSessionContext;
import io.netty.channel.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
/**
 * 基于 Netty Channel 的发送服务实现。
 * 对业务侧隐藏了 channel 管理细节，只暴露按连接或会话发送消息的能力。
 */
public class NettySocketOutboundService implements SocketOutboundService {

    private final ConnectionRegistry connectionRegistry;

    public NettySocketOutboundService(ConnectionRegistry connectionRegistry) {
        this.connectionRegistry = connectionRegistry;
    }

    @Override
    public void send(SocketSendCommand command) {
        if (command.getSessionId() != null) {
            sendToSession(command.getSessionId(), command.getEnvelope());
            return;
        }
        if (command.getConnectionId() != null) {
            sendToConnection(command.getConnectionId(), command.getEnvelope());
            return;
        }
        throw new IllegalArgumentException("Either sessionId or connectionId must be provided");
    }

    @Override
    public void sendToConnection(String connectionId, SocketEnvelope envelope) {
        SocketSessionContext sessionContext = connectionRegistry.getByConnectionId(connectionId);
        if (sessionContext == null) {
            throw new IllegalStateException("No active connection found for connectionId=" + connectionId);
        }
        write(sessionContext.getChannel(), envelope);
    }

    @Override
    public void sendToSession(String sessionId, SocketEnvelope envelope) {
        SocketSessionContext sessionContext = connectionRegistry.getBySessionId(sessionId);
        if (sessionContext == null) {
            throw new IllegalStateException("No active session found for sessionId=" + sessionId);
        }
        write(sessionContext.getChannel(), envelope);
    }

    @Override
    public void broadcastToServerSessions(SocketEnvelope envelope) {
        for (SocketSessionContext sessionContext : connectionRegistry.serverSessions()) {
            write(sessionContext.getChannel(), envelope);
        }
    }

    private void write(Channel channel, SocketEnvelope envelope) {
        if (channel == null || !channel.isActive()) {
            throw new IllegalStateException("Target channel is not active");
        }
        // 发送失败时通过回调记录日志，便于排查连接断开或对端不可写等异常。
        channel.writeAndFlush(envelope).addListener(future -> {
            if (!future.isSuccess()) {
                log.error("Failed to send socket envelope", future.cause());
            }
        });
    }
}
