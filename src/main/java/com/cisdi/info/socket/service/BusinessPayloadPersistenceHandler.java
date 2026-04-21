package com.cisdi.info.socket.service;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;

/**
 * 业务 payload 持久化处理器。
 * 每种业务消息都可以实现自己的处理器，把已经转换好的 payload Bean 落到业务库。
 *
 * @param <T> payload Bean 类型
 */
public interface BusinessPayloadPersistenceHandler<T> {

    /**
     * 持久化业务 payload。
     */
    void persist(SocketSessionContext sessionContext, SocketEnvelope envelope, T payloadBean);
}
