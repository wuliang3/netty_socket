package com.cisdi.info.socket.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Socket 报文持久化仓储。
 */
@Repository
public interface SocketMessageRecordRepository extends JpaRepository<SocketMessageRecord, Long> {
}
