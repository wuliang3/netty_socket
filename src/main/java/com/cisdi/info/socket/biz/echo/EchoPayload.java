package com.cisdi.info.socket.biz.echo;

import lombok.Data;

/**
 * echo 消息对应的 payload Bean。
 * 这是一个示例业务对象，演示如何把 payload 转成强类型 Java Bean。
 */
@Data
public class EchoPayload {

    /**
     * 示例消息内容。
     */
    private String message;
}
