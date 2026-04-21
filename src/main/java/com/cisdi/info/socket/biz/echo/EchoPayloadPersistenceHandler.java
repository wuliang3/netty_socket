package com.cisdi.info.socket.biz.echo;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;
import com.cisdi.info.socket.service.BusinessPayloadPersistenceHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * echo 业务 payload 持久化处理器。
 * 该类演示如何把已经转好的 payload Bean 保存到业务库中的业务表。
 */
@Component("echoPayloadPersistenceHandler")
public class EchoPayloadPersistenceHandler implements BusinessPayloadPersistenceHandler<EchoPayload> {

    private final EchoPayloadRecordRepository recordRepository;

    public EchoPayloadPersistenceHandler(EchoPayloadRecordRepository recordRepository) {
        this.recordRepository = recordRepository;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void persist(SocketSessionContext sessionContext, SocketEnvelope envelope, EchoPayload payloadBean) {
        EchoPayloadRecord record = new EchoPayloadRecord();
        record.setSessionId(sessionContext.getSessionId());
        record.setRequestId(envelope.getRequestId());
        record.setMessageContent(payloadBean.getMessage());
        record.setReceivedAt(LocalDateTime.now());
        recordRepository.save(record);
    }
}
