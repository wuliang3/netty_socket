package com.cisdi.info.socket.client;

import com.cisdi.info.socket.config.SocketClientProperties;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;

public class SocketReconnectHandler extends ChannelInboundHandlerAdapter {

    private final SocketClientProperties.ClientConnectionProperties connectionProperties;
    private final SocketClientBootstrap socketClientBootstrap;

    public SocketReconnectHandler(SocketClientProperties.ClientConnectionProperties connectionProperties,
                                  SocketClientBootstrap socketClientBootstrap) {
        this.connectionProperties = connectionProperties;
        this.socketClientBootstrap = socketClientBootstrap;
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        // 连接断开后统一交给启动器调度重连，避免在 handler 内部直接阻塞或重复创建 Bootstrap。
        socketClientBootstrap.scheduleReconnect(connectionProperties);
        super.channelInactive(ctx);
    }
}
