package com.cisdi.info.socket.protocol;

import com.cisdi.info.socket.config.SocketProtocolProperties;
import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LengthFieldProtocolFrameCodecFactoryTest {

    @Test
    void shouldEncodeAndDecodeFrame() {
        SocketProtocolProperties properties = new SocketProtocolProperties();
        properties.getProtocols().put("default", new SocketProtocolProperties.ProtocolDefinition());
        LengthFieldProtocolFrameCodecFactory factory = new LengthFieldProtocolFrameCodecFactory(properties);
        EmbeddedChannel encoderChannel = new EmbeddedChannel(factory.createFrameEncoder("default"));
        EmbeddedChannel decoderChannel = new EmbeddedChannel(factory.createFrameDecoder("default"));

        byte[] message = "hello".getBytes(StandardCharsets.UTF_8);
        encoderChannel.writeOutbound(message);
        ByteBuf encoded = encoderChannel.readOutbound();
        decoderChannel.writeInbound(encoded.copy());
        ByteBuf decoded = decoderChannel.readInbound();

        byte[] actual = new byte[decoded.readableBytes()];
        decoded.readBytes(actual);

        assertEquals("hello", new String(actual, StandardCharsets.UTF_8));
        encoded.release();
        decoded.release();
        encoderChannel.finishAndReleaseAll();
        decoderChannel.finishAndReleaseAll();
    }
}
