package com.cisdi.info.socket.protocol;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;

import java.nio.charset.Charset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 固定头帧解码器。
 * 先按固定字段长度切出头部，再根据 LEN 字段计算 body 长度，最后输出头+体的中间帧对象。
 */
public class FixedHeaderFrameDecoder extends ByteToMessageDecoder {

    private final SocketProtocolProperties.ProtocolDefinition protocolDefinition;
    private final SocketProtocolProperties.FixedHeader fixedHeader;
    private final Charset charset;
    private final int headerLength;

    public FixedHeaderFrameDecoder(SocketProtocolProperties protocolProperties, String protocolId) {
        this.protocolDefinition = protocolProperties.getRequiredProtocol(protocolId);
        this.fixedHeader = protocolDefinition.getFixedHeader();
        this.charset = protocolDefinition.resolvedCharset();
        this.headerLength = fixedHeader.getFields().stream().mapToInt(SocketProtocolProperties.FieldDefinition::getLength).sum();
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) {
        if (in.readableBytes() < headerLength) {
            return;
        }
        in.markReaderIndex();
        byte[] headerBytes = new byte[headerLength];
        in.readBytes(headerBytes);
        Map<String, String> headers = parseHeaders(headerBytes);
        int bodyLength = resolveBodyLength(headers);
        if (bodyLength < 0) {
            throw new IllegalStateException("Negative body length is not allowed");
        }
        if (in.readableBytes() < bodyLength) {
            in.resetReaderIndex();
            return;
        }
        byte[] body = new byte[bodyLength];
        in.readBytes(body);
        out.add(new FixedHeaderFrame(headers, body));
    }

    private Map<String, String> parseHeaders(byte[] headerBytes) {
        String headerText = new String(headerBytes, charset);
        int offset = 0;
        Map<String, String> headers = new LinkedHashMap<String, String>();
        for (SocketProtocolProperties.FieldDefinition field : fixedHeader.getFields()) {
            String value = headerText.substring(offset, offset + field.getLength());
            headers.put(field.getName(), value.trim());
            offset += field.getLength();
        }
        return headers;
    }

    private int resolveBodyLength(Map<String, String> headers) {
        String lengthValue = headers.get(fixedHeader.getLengthFieldName());
        if (lengthValue == null || lengthValue.trim().isEmpty()) {
            return 0;
        }
        int declaredLength = Integer.parseInt(lengthValue.trim());
        return fixedHeader.isLengthIncludesHeader() ? declaredLength - headerLength : declaredLength;
    }
}
