package com.cisdi.info.socket.biz.echo;

import lombok.Data;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * echo 示例业务表。
 * 真实业务接入时，可以参照这个模式为不同 payload Bean 建立各自的业务实体和表结构。
 */
@Data
@Entity
@Table(name = "biz_echo_payload_record")
public class EchoPayloadRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", length = 64, nullable = false)
    private String sessionId;

    @Column(name = "request_id", length = 128)
    private String requestId;

    @Column(name = "message_content", length = 1000)
    private String messageContent;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;
}
