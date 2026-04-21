package com.cisdi.info.socket.service;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;

/**
 * 业务 payload 落库服务。
 * 负责根据协议配置，把 payload 反序列化成强类型 Bean 并转发给对应业务持久化处理器。
 */
public interface SocketBusinessPersistenceService {

    /**
     * 处理并持久化业务 payload。
     */
    void persistBusinessPayload(SocketSessionContext sessionContext, SocketEnvelope envelope);
}
