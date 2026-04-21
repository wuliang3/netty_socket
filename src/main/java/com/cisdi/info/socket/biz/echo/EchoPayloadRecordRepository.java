package com.cisdi.info.socket.biz.echo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * echo 业务表示例仓储。
 */
@Repository
public interface EchoPayloadRecordRepository extends JpaRepository<EchoPayloadRecord, Long> {
}
