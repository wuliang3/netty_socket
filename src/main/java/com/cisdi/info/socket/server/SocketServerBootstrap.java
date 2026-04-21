package com.cisdi.info.socket.server;

import com.cisdi.info.socket.codec.SocketMessageDeserializer;
import com.cisdi.info.socket.codec.SocketMessageSerializer;
import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.config.SocketServerProperties;
import com.cisdi.info.socket.protocol.ProtocolFrameCodecFactory;
import com.cisdi.info.socket.service.ConnectionRegistry;
import com.cisdi.info.socket.service.SocketBusinessPersistenceService;
import com.cisdi.info.socket.service.SocketMessagePersistenceService;
import com.cisdi.info.socket.service.SocketMessageRouter;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Slf4j
@Component
/**
 * Socket 服务端启动器。
 * 作为 Spring 生命周期组件，在容器启动时拉起 Netty 服务端并注册完整的处理链。
 */
public class SocketServerBootstrap implements SmartLifecycle {

    private final SocketServerProperties serverProperties;
    private final SocketProtocolProperties protocolProperties;
    private final ProtocolFrameCodecFactory protocolFrameCodecFactory;
    private final SocketMessageSerializer serializer;
    private final SocketMessageDeserializer deserializer;
    private final ConnectionRegistry connectionRegistry;
    private final SocketMessagePersistenceService socketMessagePersistenceService;
    private final SocketBusinessPersistenceService socketBusinessPersistenceService;
    private final SocketMessageRouter socketMessageRouter;

    private volatile boolean running;
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel channel;

    public SocketServerBootstrap(SocketServerProperties serverProperties,
                                 SocketProtocolProperties protocolProperties,
                                 ProtocolFrameCodecFactory protocolFrameCodecFactory,
                                 SocketMessageSerializer serializer,
                                 SocketMessageDeserializer deserializer,
                                 ConnectionRegistry connectionRegistry,
                                 SocketMessagePersistenceService socketMessagePersistenceService,
                                 SocketBusinessPersistenceService socketBusinessPersistenceService,
                                 SocketMessageRouter socketMessageRouter) {
        this.serverProperties = serverProperties;
        this.protocolProperties = protocolProperties;
        this.protocolFrameCodecFactory = protocolFrameCodecFactory;
        this.serializer = serializer;
        this.deserializer = deserializer;
        this.connectionRegistry = connectionRegistry;
        this.socketMessagePersistenceService = socketMessagePersistenceService;
        this.socketBusinessPersistenceService = socketBusinessPersistenceService;
        this.socketMessageRouter = socketMessageRouter;
    }

    @Override
    public synchronized void start() {
        if (running || !serverProperties.isEnabled()) {
            return;
        }
        bossGroup = new NioEventLoopGroup(serverProperties.getBossThreads());
        workerGroup = serverProperties.getWorkerThreads() > 0
                ? new NioEventLoopGroup(serverProperties.getWorkerThreads())
                : new NioEventLoopGroup();
        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        @Override
                        protected void initChannel(SocketChannel ch) {
                            String protocolId = serverProperties.getProtocolId();
                            // 处理链顺序很重要：先拆帧/组帧，再做消息编解码，最后进入心跳和业务处理。
                            ch.pipeline().addLast("frameDecoder", protocolFrameCodecFactory.createFrameDecoder(protocolId));
                            ch.pipeline().addLast("frameEncoder", protocolFrameCodecFactory.createFrameEncoder(protocolId));
                            ch.pipeline().addLast("messageDecoder", new SocketMessageDecoder(deserializer, protocolId));
                            ch.pipeline().addLast("messageEncoder", new SocketMessageEncoder(serializer, protocolId));
                            addHeartbeatHandlers(ch, protocolId);
                            ch.pipeline().addLast("inboundHandler", new SocketChannelInboundHandler(
                                    connectionRegistry, socketMessagePersistenceService, socketBusinessPersistenceService,
                                    socketMessageRouter, null, protocolId, false));
                        }
                    });
            channel = bootstrap.bind(serverProperties.getHost(), serverProperties.getPort()).sync().channel();
            running = true;
            log.info("Socket server started on {}:{}", serverProperties.getHost(), serverProperties.getPort());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Socket server startup interrupted", ex);
        } catch (Exception ex) {
            stop();
            throw new IllegalStateException("Failed to start socket server", ex);
        }
    }

    private void addHeartbeatHandlers(SocketChannel channel, String protocolId) {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = protocolProperties.getRequiredProtocol(protocolId);
        if (!protocolDefinition.getHeartbeat().isEnabled()) {
            return;
        }
        // readerIdle 和 writerIdle 分别用于“多久没收到数据”和“多久没发送数据”的检测。
        channel.pipeline().addLast("idleStateHandler", new IdleStateHandler(
                protocolDefinition.getHeartbeat().getTimeoutSeconds(),
                protocolDefinition.getHeartbeat().getIntervalSeconds(),
                0,
                TimeUnit.SECONDS));
        channel.pipeline().addLast("heartbeatHandler", new SocketHeartbeatHandler(protocolProperties, protocolId));
    }

    @Override
    public synchronized void stop() {
        if (!running) {
            return;
        }
        if (channel != null) {
            channel.close();
        }
        shutdownGroup(workerGroup);
        shutdownGroup(bossGroup);
        running = false;
        log.info("Socket server stopped");
    }

    private void shutdownGroup(EventLoopGroup group) {
        if (group != null) {
            group.shutdownGracefully();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE - 100;
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }

    @Override
    public void stop(Runnable callback) {
        stop();
        callback.run();
    }
}
