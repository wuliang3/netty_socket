package com.cisdi.info.socket.server;

import com.cisdi.info.socket.codec.SocketMessageDeserializer;
import com.cisdi.info.socket.codec.SocketMessageSerializer;
import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.handler.EchoMessageHandler;
import com.cisdi.info.socket.handler.HeartbeatMessageHandler;
import com.cisdi.info.socket.handler.UnknownMessageHandler;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.persistence.SocketMessageRecord;
import com.cisdi.info.socket.persistence.SocketMessageRecordRepository;
import com.cisdi.info.socket.protocol.LengthFieldProtocolFrameCodecFactory;
import com.cisdi.info.socket.service.BusinessPayloadPersistenceHandler;
import com.cisdi.info.socket.service.ConfigurableSocketBusinessPersistenceService;
import com.cisdi.info.socket.service.ConnectionRegistry;
import com.cisdi.info.socket.service.JpaSocketMessagePersistenceService;
import com.cisdi.info.socket.service.NettySocketOutboundService;
import com.cisdi.info.socket.service.SocketBusinessPersistenceService;
import com.cisdi.info.socket.service.SocketMessagePersistenceService;
import com.cisdi.info.socket.service.SocketMessageRouter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.InetSocketAddress;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SocketServerClientIntegrationTest {

    private final EventLoopGroup bossGroup = new NioEventLoopGroup(1);
    private final EventLoopGroup workerGroup = new NioEventLoopGroup(1);
    private final EventLoopGroup clientGroup = new NioEventLoopGroup(1);
    private Channel serverChannel;
    private Channel clientChannel;

    @AfterEach
    void tearDown() {
        if (clientChannel != null) {
            clientChannel.close().awaitUninterruptibly();
        }
        if (serverChannel != null) {
            serverChannel.close().awaitUninterruptibly();
        }
        bossGroup.shutdownGracefully();
        workerGroup.shutdownGracefully();
        clientGroup.shutdownGracefully();
    }

    @Test
    void shouldCompleteEchoRequestResponse() throws Exception {
        SocketProtocolProperties protocolProperties = new SocketProtocolProperties();
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = new SocketProtocolProperties.ProtocolDefinition();
        protocolDefinition.getMessageTypes().put("heartbeat", "heartbeatMessageHandler");
        protocolDefinition.getMessageTypes().put("echo", "echoMessageHandler");
        protocolProperties.getProtocols().put("default", protocolDefinition);
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        SocketMessageSerializer serializer = new SocketMessageSerializer(objectMapper, protocolProperties);
        SocketMessageDeserializer deserializer = new SocketMessageDeserializer(objectMapper, protocolProperties);
        LengthFieldProtocolFrameCodecFactory frameCodecFactory = new LengthFieldProtocolFrameCodecFactory(protocolProperties);
        ConnectionRegistry connectionRegistry = new ConnectionRegistry();
        NettySocketOutboundService outboundService = new NettySocketOutboundService(connectionRegistry);
        SocketMessageRecordRepository recordRepository = mock(SocketMessageRecordRepository.class);
        AtomicReference<SocketMessageRecord> savedRecord = new AtomicReference<SocketMessageRecord>();
        when(recordRepository.save(any(SocketMessageRecord.class))).thenAnswer(invocation -> {
            SocketMessageRecord record = invocation.getArgument(0);
            savedRecord.set(record);
            return record;
        });
        @SuppressWarnings("unchecked")
        BusinessPayloadPersistenceHandler<IntegrationTestPayload> businessHandler =
                mock(BusinessPayloadPersistenceHandler.class);
        Map<String, BusinessPayloadPersistenceHandler> businessHandlers = new HashMap<String, BusinessPayloadPersistenceHandler>();
        businessHandlers.put("testPersistenceHandler", businessHandler);
        SocketProtocolProperties.PayloadBinding payloadBinding = new SocketProtocolProperties.PayloadBinding();
        payloadBinding.setEnabled(true);
        payloadBinding.setPayloadClass(IntegrationTestPayload.class.getName());
        payloadBinding.setPersistenceBean("testPersistenceHandler");
        java.util.List<SocketProtocolProperties.PayloadBinding> payloadBindings = new java.util.ArrayList<SocketProtocolProperties.PayloadBinding>();
        payloadBindings.add(payloadBinding);
        protocolDefinition.getPayloadBindings().put("echo", payloadBindings);
        SocketMessagePersistenceService persistenceService =
                new JpaSocketMessagePersistenceService(recordRepository, objectMapper, protocolProperties);
        SocketBusinessPersistenceService businessPersistenceService =
                new ConfigurableSocketBusinessPersistenceService(protocolProperties, objectMapper, businessHandlers);
        Map<String, com.cisdi.info.socket.handler.SocketMessageHandler> handlers =
                new HashMap<String, com.cisdi.info.socket.handler.SocketMessageHandler>();
        handlers.put("heartbeatMessageHandler", new HeartbeatMessageHandler(protocolProperties, outboundService));
        handlers.put("echoMessageHandler", new EchoMessageHandler(outboundService));
        handlers.put("unknownMessageHandler", new UnknownMessageHandler());
        SocketMessageRouter router = new SocketMessageRouter(handlers, protocolProperties);
        BlockingQueue<SocketEnvelope> responses = new LinkedBlockingQueue<SocketEnvelope>();

        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        ch.pipeline().addLast(frameCodecFactory.createFrameDecoder("default"));
                        ch.pipeline().addLast(frameCodecFactory.createFrameEncoder("default"));
                        ch.pipeline().addLast(new SocketMessageDecoder(deserializer, "default"));
                        ch.pipeline().addLast(new SocketMessageEncoder(serializer, "default"));
                        ch.pipeline().addLast(new SocketChannelInboundHandler(
                                connectionRegistry, persistenceService, businessPersistenceService, router, null, "default", false));
                    }
                });
        serverChannel = bootstrap.bind(0).sync().channel();
        int port = ((InetSocketAddress) serverChannel.localAddress()).getPort();

        io.netty.bootstrap.Bootstrap clientBootstrap = new io.netty.bootstrap.Bootstrap();
        clientBootstrap.group(clientGroup)
                .channel(NioSocketChannel.class)
                .handler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                        ch.pipeline().addLast(frameCodecFactory.createFrameDecoder("default"));
                        ch.pipeline().addLast(frameCodecFactory.createFrameEncoder("default"));
                        ch.pipeline().addLast(new SocketMessageDecoder(deserializer, "default"));
                        ch.pipeline().addLast(new SocketMessageEncoder(serializer, "default"));
                        ch.pipeline().addLast(new io.netty.channel.SimpleChannelInboundHandler<SocketEnvelope>() {
                            @Override
                            protected void channelRead0(io.netty.channel.ChannelHandlerContext ctx, SocketEnvelope msg) {
                                responses.offer(msg);
                            }
                        });
                    }
                });
        clientChannel = clientBootstrap.connect("127.0.0.1", port).sync().channel();

        SocketEnvelope request = SocketEnvelope.builder()
                .type("echo")
                .requestId("it-1")
                .timestamp(LocalDateTime.now())
                .payload(JsonNodeFactory.instance.objectNode().put("message", "integration"))
                .build();
        clientChannel.writeAndFlush(request).sync();

        SocketEnvelope response = responses.poll(5, TimeUnit.SECONDS);
        assertNotNull(response);
        assertEquals("echo-response", response.getType());
        assertEquals("integration", response.getPayload().get("message").asText());
        ArgumentCaptor<SocketMessageRecord> captor = ArgumentCaptor.forClass(SocketMessageRecord.class);
        verify(recordRepository, timeout(2000)).save(captor.capture());
        SocketMessageRecord persisted = savedRecord.get() == null ? captor.getValue() : savedRecord.get();
        assertNotNull(persisted);
        assertEquals("echo", persisted.getMessageType());
        assertEquals("it-1", persisted.getRequestId());
        assertTrue(persisted.getPayloadJson().contains("integration"));
        assertTrue(persisted.getEnvelopeJson().contains("integration"));
        verify(businessHandler, timeout(2000)).persist(any(), any(), any());
    }

    public static class IntegrationTestPayload {

        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}
