package com.cisdi.info.socket.protocol;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 固定头协议解码后的中间帧对象。
 * 它把已经解析出的头字段和值，与剩余消息体字节一起传递给后续的消息解码器。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FixedHeaderFrame {

    private Map<String, String> headers;

    private byte[] body;
}
