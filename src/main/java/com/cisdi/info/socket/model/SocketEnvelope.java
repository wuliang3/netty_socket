package com.cisdi.info.socket.model;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
/**
 * 统一消息信封。
 * 所有业务消息都会被转换成该模型，便于把底层网络传输和上层业务处理解耦。
 */
public class SocketEnvelope {

    /**
     * 协议头字段集合。
     * 在固定头协议场景下保存完整头部内容，便于路由、日志和自定义发送。
     */
    private Map<String, String> headers;

    private String type;

    private String requestId;

    private LocalDateTime timestamp;

    private JsonNode payload;
}
