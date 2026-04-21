package com.cisdi.info.socket.protocol;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;

public class SocketLengthFieldPrepender extends MessageToByteEncoder<byte[]> {

    private final SocketProtocolProperties protocolProperties;
    private final String protocolId;

    public SocketLengthFieldPrepender(SocketProtocolProperties protocolProperties, String protocolId) {
        this.protocolProperties = protocolProperties;
        this.protocolId = protocolId;
    }

    @Override
    protected void encode(ChannelHandlerContext ctx, byte[] msg, ByteBuf out) {
        SocketProtocolProperties.ProtocolDefinition protocolDefinition = protocolProperties.getRequiredProtocol(protocolId);
        // 这里手工拼帧，而不是直接依赖固定实现，是为了完全服从配置里的长度头参数。
        ByteBuf frame = ByteBufAllocator.DEFAULT.buffer(protocolDefinition.getLengthFieldOffset()
                + protocolDefinition.getLengthFieldLength() + msg.length);
        if (protocolDefinition.getLengthFieldOffset() > 0) {
            frame.writeZero(protocolDefinition.getLengthFieldOffset());
        }
        // 写入长度头时允许 lengthAdjustment 参与计算，兼容部分外部协议的历史定义。
        long payloadLength = msg.length + protocolDefinition.getLengthAdjustment();
        if (payloadLength < 0) {
            throw new IllegalArgumentException("Negative frame length is not allowed");
        }
        writeLength(frame, payloadLength, protocolDefinition.getLengthFieldLength());
        frame.writeBytes(msg);
        out.writeBytes(frame);
        frame.release();
    }

    private void writeLength(ByteBuf frame, long payloadLength, int lengthFieldLength) {
        // 根据配置的长度字段宽度，选择对应的写入方式。
        switch (lengthFieldLength) {
            case 1:
                frame.writeByte((int) payloadLength);
                return;
            case 2:
                frame.writeShort((int) payloadLength);
                return;
            case 3:
                frame.writeMedium((int) payloadLength);
                return;
            case 4:
                frame.writeInt((int) payloadLength);
                return;
            case 8:
                frame.writeLong(payloadLength);
                return;
            default:
                throw new IllegalStateException("Unsupported lengthFieldLength");
        }
    }
}
