package com.cisdi.info.socket.server;

import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.model.SocketSessionContext;
import com.cisdi.info.socket.service.ConnectionRegistry;
import com.cisdi.info.socket.service.SocketBusinessPersistenceService;
import com.cisdi.info.socket.service.SocketMessagePersistenceService;
import com.cisdi.info.socket.service.SocketMessageRouter;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;

@Slf4j
/**
 * 核心入站处理器。
 * 负责连接建立/断开登记、刷新最近活跃时间，并把收到的消息交给统一路由器。
 */
public class SocketChannelInboundHandler extends SimpleChannelInboundHandler<SocketEnvelope> {

    private final ConnectionRegistry connectionRegistry;
    private final SocketMessagePersistenceService socketMessagePersistenceService;
    private final SocketBusinessPersistenceService socketBusinessPersistenceService;
    private final SocketMessageRouter socketMessageRouter;
    private final String connectionId;
    private final String protocolId;
    private final boolean clientSide;

    public SocketChannelInboundHandler(ConnectionRegistry connectionRegistry,
                                       SocketMessagePersistenceService socketMessagePersistenceService,
                                       SocketBusinessPersistenceService socketBusinessPersistenceService,
                                       SocketMessageRouter socketMessageRouter,
                                       String connectionId,
                                       String protocolId,
                                       boolean clientSide) {
        this.connectionRegistry = connectionRegistry;
        this.socketMessagePersistenceService = socketMessagePersistenceService;
        this.socketBusinessPersistenceService = socketBusinessPersistenceService;
        this.socketMessageRouter = socketMessageRouter;
        this.connectionId = connectionId;
        this.protocolId = protocolId;
        this.clientSide = clientSide;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        Channel channel = ctx.channel();
        // channel 建立后立即注册成逻辑会话，后续无论服务端推送还是客户端回包都能通过注册中心找到它。
        SocketSessionContext context = SocketSessionContext.builder()
                .sessionId(channel.id().asShortText())
                .connectionId(connectionId)
                .protocolId(protocolId)
                .clientSide(clientSide)
                .connectedAt(LocalDateTime.now())
                .lastSeenAt(LocalDateTime.now())
                .localAddress(channel.localAddress())
                .remoteAddress(channel.remoteAddress())
                .channel(channel)
                .build();
        connectionRegistry.register(context);
        log.info("Socket channel active, sessionId={}, connectionId={}, remote={}",
                context.getSessionId(), connectionId, context.getRemoteAddress());
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, SocketEnvelope msg) {
        connectionRegistry.refresh(ctx.channel());
        SocketSessionContext sessionContext = connectionRegistry.getBySessionId(ctx.channel().id().asShortText());
        // 消息一旦完成反序列化，就先做统一留痕，保证即使后续业务处理异常也能在数据库中找到原始通信内容。
        socketMessagePersistenceService.persistInboundMessage(sessionContext, msg);
        // 如当前消息配置了 payload Bean 绑定，则继续把 payload 转成强类型对象并写入业务库。
        socketBusinessPersistenceService.persistBusinessPayload(sessionContext, msg);
        // 网络层只做消息分发，不在这里写业务逻辑，避免 handler 膨胀难维护。
        socketMessageRouter.route(sessionContext, msg);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        connectionRegistry.remove(ctx.channel());
        log.info("Socket channel inactive, sessionId={}, connectionId={}",
                ctx.channel().id().asShortText(), connectionId);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Socket channel error, sessionId={}", ctx.channel().id().asShortText(), cause);
        ctx.close();
    }

}
