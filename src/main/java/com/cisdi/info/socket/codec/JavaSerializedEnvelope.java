package com.cisdi.info.socket.codec;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Java 原生序列化中间对象。
 * 由于业务层统一仍然使用 SocketEnvelope + JsonNode，
 * 这里用一个纯可序列化对象承载基础字段和 payload 的 JSON 字符串表示。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JavaSerializedEnvelope implements Serializable {

    private static final long serialVersionUID = 1L;

    private String type;

    private String requestId;

    private String timestamp;

    private String payloadJson;
}
