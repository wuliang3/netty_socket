package com.cisdi.info.socket.model;

import io.netty.channel.Channel;
import lombok.Builder;
import lombok.Data;

import java.net.SocketAddress;
import java.time.LocalDateTime;

@Data
@Builder
/**
 * 连接会话上下文。
 * 该对象保存当前 channel 对应的逻辑身份、连接方向和时间信息，
 * 供消息路由、日志打印和主动下发时复用。
 */
public class SocketSessionContext {

    private String sessionId;

    private String connectionId;

    /**
     * 当前连接绑定的协议标识。
     * 用于在多协议场景下确定当前消息应该按哪套字段映射、序列化方式和业务绑定规则处理。
     */
    private String protocolId;

    private boolean clientSide;

    private SocketAddress remoteAddress;

    private SocketAddress localAddress;

    private LocalDateTime connectedAt;

    private LocalDateTime lastSeenAt;

    private transient Channel channel;
}
