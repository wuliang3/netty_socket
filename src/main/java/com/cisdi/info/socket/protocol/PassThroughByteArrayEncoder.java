package com.cisdi.info.socket.protocol;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;

/**
 * 字节透传编码器。
 * 固定头协议的头部会在消息编码阶段直接拼好，因此这里只负责把 byte[] 写入 ByteBuf。
 */
public class PassThroughByteArrayEncoder extends MessageToByteEncoder<byte[]> {

    @Override
    protected void encode(ChannelHandlerContext ctx, byte[] msg, ByteBuf out) {
        out.writeBytes(msg);
    }
}
