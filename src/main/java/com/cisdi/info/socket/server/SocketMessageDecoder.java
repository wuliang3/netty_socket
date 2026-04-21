package com.cisdi.info.socket.server;

import com.cisdi.info.socket.codec.SocketMessageDeserializer;
import com.cisdi.info.socket.model.SocketEnvelope;
import com.cisdi.info.socket.protocol.FixedHeaderFrame;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageDecoder;

import java.util.List;

public class SocketMessageDecoder extends MessageToMessageDecoder<Object> {

    private final SocketMessageDeserializer deserializer;
    private final String protocolId;

    public SocketMessageDecoder(SocketMessageDeserializer deserializer, String protocolId) {
        this.deserializer = deserializer;
        this.protocolId = protocolId;
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, Object msg, List<Object> out) {
        if (msg instanceof ByteBuf) {
            byte[] data = new byte[((ByteBuf) msg).readableBytes()];
            ((ByteBuf) msg).readBytes(data);
            out.add(deserializer.deserialize(protocolId, data));
            return;
        }
        if (msg instanceof FixedHeaderFrame) {
            out.add(deserializer.deserialize(protocolId, msg));
            return;
        }
        throw new IllegalArgumentException("Unsupported message frame type: " + msg.getClass().getName());
    }
}
