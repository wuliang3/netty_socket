package com.cisdi.info.socket.handler;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;

public interface SocketMessageHandler {

    void handle(SocketSessionContext sessionContext, SocketEnvelope envelope);
}
