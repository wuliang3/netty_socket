package com.cisdi.info.socket.server;

import com.cisdi.info.socket.codec.SocketMessageSerializer;
import com.cisdi.info.socket.model.SocketEnvelope;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageEncoder;

import java.util.List;

public class SocketMessageEncoder extends MessageToMessageEncoder<SocketEnvelope> {

    private final SocketMessageSerializer serializer;
    private final String protocolId;

    public SocketMessageEncoder(SocketMessageSerializer serializer, String protocolId) {
        this.serializer = serializer;
        this.protocolId = protocolId;
    }

    @Override
    protected void encode(ChannelHandlerContext ctx, SocketEnvelope msg, List<Object> out) {
        // 先把业务对象转成 JSON 字节，真正的长度头拼装由后续帧编码器完成。
        out.add(serializer.serialize(protocolId, msg));
    }
}
