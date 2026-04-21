package com.cisdi.info.socket.service;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSendCommand;

public interface SocketOutboundService {

    void send(SocketSendCommand command);

    void sendToConnection(String connectionId, SocketEnvelope envelope);

    void sendToSession(String sessionId, SocketEnvelope envelope);

    void broadcastToServerSessions(SocketEnvelope envelope);
}
