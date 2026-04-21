package com.cisdi.info.socket.persistence;

import lombok.Data;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Lob;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * Socket 通信报文落库实体。
 * 每接收到一条已经完成反序列化的消息，都会生成一条记录，
 * 便于后续做审计、追踪、补偿分析和问题排查。
 */
@Data
@Entity
@Table(name = "socket_message_record")
public class SocketMessageRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 会话标识，对应当前 Netty channel 的短 ID。
     */
    @Column(name = "session_id", length = 64, nullable = false)
    private String sessionId;

    /**
     * 连接标识。
     * 对于客户端主动外连场景，这里通常是 clientId；
     * 对于服务端被动接入场景，可能为空。
     */
    @Column(name = "connection_id", length = 128)
    private String connectionId;

    /**
     * 当前消息所属协议标识。
     */
    @Column(name = "protocol_id", length = 128, nullable = false)
    private String protocolId;

    /**
     * 是否为客户端侧连接。
     * true 代表本系统是主动外连方，false 代表本系统是服务端接收方。
     */
    @Column(name = "client_side", nullable = false)
    private Boolean clientSide;

    /**
     * 本次消息类型。
     */
    @Column(name = "message_type", length = 128)
    private String messageType;

    /**
     * 请求号或消息请求标识。
     */
    @Column(name = "request_id", length = 128)
    private String requestId;

    /**
     * 当前协议的序列化方式，例如 json / java。
     */
    @Column(name = "serialization_type", length = 32, nullable = false)
    private String serializationType;

    /**
     * 对端地址字符串，便于直接在数据库中检索来源。
     */
    @Column(name = "remote_address", length = 256)
    private String remoteAddress;

    /**
     * 本地地址字符串，便于排查多实例或多网卡场景。
     */
    @Column(name = "local_address", length = 256)
    private String localAddress;

    /**
     * 业务 payload 的 JSON 文本表示。
     * 即使当前通信使用 Java 原生序列化，这里也统一转成 JSON 文本保存，方便查询。
     */
    @Lob
    @Column(name = "payload_json")
    private String payloadJson;

    /**
     * 完整信封的 JSON 文本表示。
     * 用于恢复消息全貌，避免只存 payload 导致上下文缺失。
     */
    @Lob
    @Column(name = "envelope_json", nullable = false)
    private String envelopeJson;

    /**
     * 消息内自带的业务时间戳。
     */
    @Column(name = "message_timestamp")
    private LocalDateTime messageTimestamp;

    /**
     * 本系统接收并成功完成反序列化的时间。
     */
    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;
}
