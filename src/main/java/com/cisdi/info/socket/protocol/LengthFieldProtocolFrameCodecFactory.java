package com.cisdi.info.socket.protocol;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import io.netty.channel.ChannelHandler;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import org.springframework.stereotype.Component;

@Component
/**
 * 协议帧工厂。
 * 根据协议配置返回对应的拆帧/组帧处理器，当前支持 length-field 和 fixed-header 两种帧类型。
 */
public class LengthFieldProtocolFrameCodecFactory implements ProtocolFrameCodecFactory {

    private final SocketProtocolProperties protocolProperties;

    public LengthFieldProtocolFrameCodecFactory(SocketProtocolProperties protocolProperties) {
        this.protocolProperties = protocolProperties;
    }

    @Override
    public ChannelHandler createFrameDecoder(String protocolId) {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = protocolProperties.getRequiredProtocol(protocolId);
        if (protocolDefinition.isFixedHeaderFrame()) {
            return new FixedHeaderFrameDecoder(protocolProperties, protocolId);
        }
        return new LengthFieldBasedFrameDecoder(
                protocolDefinition.getMaxFrameLength(),
                protocolDefinition.getLengthFieldOffset(),
                protocolDefinition.getLengthFieldLength(),
                protocolDefinition.getLengthAdjustment(),
                protocolDefinition.getInitialBytesToStrip());
    }

    @Override
    public ChannelHandler createFrameEncoder(String protocolId) {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = protocolProperties.getRequiredProtocol(protocolId);
        if (protocolDefinition.isFixedHeaderFrame()) {
            return new PassThroughByteArrayEncoder();
        }
        return new SocketLengthFieldPrepender(protocolProperties, protocolId);
    }
}
