package com.cisdi.info.socket.client;

import com.cisdi.info.socket.codec.SocketMessageDeserializer;
import com.cisdi.info.socket.codec.SocketMessageSerializer;
import com.cisdi.info.socket.config.SocketClientProperties;
import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.protocol.ProtocolFrameCodecFactory;
import com.cisdi.info.socket.server.SocketChannelInboundHandler;
import com.cisdi.info.socket.server.SocketHeartbeatHandler;
import com.cisdi.info.socket.server.SocketMessageDecoder;
import com.cisdi.info.socket.server.SocketMessageEncoder;
import com.cisdi.info.socket.service.ConnectionRegistry;
import com.cisdi.info.socket.service.SocketBusinessPersistenceService;
import com.cisdi.info.socket.service.SocketMessagePersistenceService;
import com.cisdi.info.socket.service.SocketMessageRouter;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
/**
 * Socket 客户端启动器。
 * 负责按配置创建一个或多个主动连接，并在连接断开后执行自动重连。
 */
public class SocketClientBootstrap implements SmartLifecycle {

    private final SocketClientProperties clientProperties;
    private final SocketProtocolProperties protocolProperties;
    private final ProtocolFrameCodecFactory protocolFrameCodecFactory;
    private final SocketMessageSerializer serializer;
    private final SocketMessageDeserializer deserializer;
    private final ConnectionRegistry connectionRegistry;
    private final SocketMessagePersistenceService socketMessagePersistenceService;
    private final SocketBusinessPersistenceService socketBusinessPersistenceService;
    private final SocketMessageRouter socketMessageRouter;

    private final Map<String, Bootstrap> clientBootstraps = new HashMap<String, Bootstrap>();
    private volatile boolean running;
    private EventLoopGroup workerGroup;

    public SocketClientBootstrap(SocketClientProperties clientProperties,
                                 SocketProtocolProperties protocolProperties,
                                 ProtocolFrameCodecFactory protocolFrameCodecFactory,
                                 SocketMessageSerializer serializer,
                                 SocketMessageDeserializer deserializer,
                                 ConnectionRegistry connectionRegistry,
                                 SocketMessagePersistenceService socketMessagePersistenceService,
                                 SocketBusinessPersistenceService socketBusinessPersistenceService,
                                 SocketMessageRouter socketMessageRouter) {
        this.clientProperties = clientProperties;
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
        if (running || !clientProperties.isEnabled()) {
            return;
        }
        workerGroup = new NioEventLoopGroup();
        for (SocketClientProperties.ClientConnectionProperties connection : clientProperties.getConnections()) {
            if (connection.isEnabled()) {
                // 每个 clientId 对应一个独立 Bootstrap，便于后续按连接维度重连和定位问题。
                Bootstrap bootstrap = buildBootstrap(connection);
                clientBootstraps.put(connection.getClientId(), bootstrap);
                doConnect(connection, bootstrap);
            }
        }
        running = true;
    }

    private Bootstrap buildBootstrap(final SocketClientProperties.ClientConnectionProperties connection) {
        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(workerGroup)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connection.getConnectTimeoutMillis())
                .option(ChannelOption.SO_KEEPALIVE, true)
                .handler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        String protocolId = connection.getProtocolId();
                        // 客户端和服务端使用同一套协议栈，保证双方消息格式和心跳行为一致。
                        ch.pipeline().addLast("frameDecoder", protocolFrameCodecFactory.createFrameDecoder(protocolId));
                        ch.pipeline().addLast("frameEncoder", protocolFrameCodecFactory.createFrameEncoder(protocolId));
                        ch.pipeline().addLast("messageDecoder", new SocketMessageDecoder(deserializer, protocolId));
                        ch.pipeline().addLast("messageEncoder", new SocketMessageEncoder(serializer, protocolId));
                        addHeartbeatHandlers(ch, protocolId);
                        ch.pipeline().addLast("inboundHandler", new SocketChannelInboundHandler(
                                connectionRegistry, socketMessagePersistenceService, socketBusinessPersistenceService,
                                socketMessageRouter, connection.getClientId(), protocolId, true));
                        ch.pipeline().addLast("reconnectHandler", new SocketReconnectHandler(connection, SocketClientBootstrap.this));
                    }
                });
        return bootstrap;
    }

    private void addHeartbeatHandlers(SocketChannel channel, String protocolId) {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = protocolProperties.getRequiredProtocol(protocolId);
        if (!protocolDefinition.getHeartbeat().isEnabled()) {
            return;
        }
        channel.pipeline().addLast("idleStateHandler", new IdleStateHandler(
                protocolDefinition.getHeartbeat().getTimeoutSeconds(),
                protocolDefinition.getHeartbeat().getIntervalSeconds(),
                0,
                TimeUnit.SECONDS));
        channel.pipeline().addLast("heartbeatHandler", new SocketHeartbeatHandler(protocolProperties, protocolId));
    }

    public void scheduleReconnect(SocketClientProperties.ClientConnectionProperties connection) {
        if (!running || workerGroup == null || workerGroup.isShuttingDown()) {
            return;
        }
        Bootstrap bootstrap = clientBootstraps.get(connection.getClientId());
        if (bootstrap == null) {
            return;
        }
        // 延迟重连可以避免对端短时不可用时出现高频重试，把资源和日志打爆。
        workerGroup.schedule(() -> doConnect(connection, bootstrap),
                clientProperties.getReconnectDelaySeconds(), TimeUnit.SECONDS);
    }

    private void doConnect(SocketClientProperties.ClientConnectionProperties connection, Bootstrap bootstrap) {
        ChannelFuture future = bootstrap.connect(connection.getHost(), connection.getPort());
        future.addListener(result -> {
            if (result.isSuccess()) {
                log.info("Socket client connected, clientId={}, remote={}:{}",
                        connection.getClientId(), connection.getHost(), connection.getPort());
            } else {
                log.warn("Socket client connection failed, clientId={}, remote={}:{}, will retry",
                        connection.getClientId(), connection.getHost(), connection.getPort(), result.cause());
                scheduleReconnect(connection);
            }
        });
    }

    @Override
    public synchronized void stop() {
        if (!running) {
            return;
        }
        clientBootstraps.clear();
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
        running = false;
        log.info("Socket clients stopped");
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE - 90;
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
