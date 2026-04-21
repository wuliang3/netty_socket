package com.cisdi.info.socket.service;

import com.cisdi.info.socket.model.SocketSessionContext;
import io.netty.channel.Channel;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
/**
 * 连接注册中心。
 * 统一保存当前所有活动连接，既包括服务端接入的会话，也包括客户端主动建立的外连。
 */
public class ConnectionRegistry {

    private final Map<String, SocketSessionContext> sessions = new ConcurrentHashMap<String, SocketSessionContext>();
    private final Map<String, String> connectionToSession = new ConcurrentHashMap<String, String>();

    public void register(SocketSessionContext context) {
        context.setLastSeenAt(LocalDateTime.now());
        sessions.put(context.getSessionId(), context);
        // connectionId 主要用于客户端主动连接场景，方便业务按逻辑连接标识发消息。
        if (context.getConnectionId() != null) {
            connectionToSession.put(context.getConnectionId(), context.getSessionId());
        }
    }

    public void refresh(Channel channel) {
        SocketSessionContext context = sessions.get(channel.id().asShortText());
        if (context != null) {
            context.setLastSeenAt(LocalDateTime.now());
        }
    }

    public void remove(Channel channel) {
        String sessionId = channel.id().asShortText();
        SocketSessionContext removed = sessions.remove(sessionId);
        if (removed != null && removed.getConnectionId() != null) {
            connectionToSession.remove(removed.getConnectionId());
        }
    }

    public SocketSessionContext getBySessionId(String sessionId) {
        return sessions.get(sessionId);
    }

    public SocketSessionContext getByConnectionId(String connectionId) {
        String sessionId = connectionToSession.get(connectionId);
        return sessionId == null ? null : sessions.get(sessionId);
    }

    public Collection<SocketSessionContext> allSessions() {
        return new ArrayList<SocketSessionContext>(sessions.values());
    }

    public List<SocketSessionContext> serverSessions() {
        return filterBySide(false);
    }

    public List<SocketSessionContext> clientSessions() {
        return filterBySide(true);
    }

    private List<SocketSessionContext> filterBySide(boolean clientSide) {
        List<SocketSessionContext> result = new ArrayList<SocketSessionContext>();
        for (SocketSessionContext session : sessions.values()) {
            if (session.isClientSide() == clientSide) {
                result.add(session);
            }
        }
        return result;
    }
}
