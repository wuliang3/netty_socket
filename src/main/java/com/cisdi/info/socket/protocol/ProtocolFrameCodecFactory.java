package com.cisdi.info.socket.protocol;

import io.netty.channel.ChannelHandler;

public interface ProtocolFrameCodecFactory {

    ChannelHandler createFrameDecoder(String protocolId);

    ChannelHandler createFrameEncoder(String protocolId);
}
