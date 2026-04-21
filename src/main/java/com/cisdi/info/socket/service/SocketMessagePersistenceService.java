package com.cisdi.info.socket.service;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;

/**
 * Socket 消息落库服务。
 */
public interface SocketMessagePersistenceService {

    /**
     * 保存一条已完成反序列化的通信报文。
     */
    void persistInboundMessage(SocketSessionContext sessionContext, SocketEnvelope envelope);
}
