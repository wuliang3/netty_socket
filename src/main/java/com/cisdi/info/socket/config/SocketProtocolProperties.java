package com.cisdi.info.socket.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import javax.validation.Valid;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
@Validated
@ConfigurationProperties(prefix = "socket")
/**
 * Socket 总配置。
 * 当前版本支持在同一个应用中定义多套协议，每套协议都有各自的序列化方式、
 * 字段映射、消息路由和 payload 绑定规则。
 */
public class SocketProtocolProperties {

    /**
     * 默认协议标识。
     * 当服务端或客户端连接未显式指定 protocolId 时，回退到这里。
     */
    @NotBlank
    private String defaultProtocolId = "default";

    /**
     * 协议定义集合。
     * key 为协议标识，value 为该协议的完整定义。
     */
    @Valid
    @NotNull
    private Map<String, ProtocolDefinition> protocols = new LinkedHashMap<String, ProtocolDefinition>();

    public ProtocolDefinition getRequiredProtocol(String protocolId) {
        String actualProtocolId = protocolId == null || protocolId.trim().isEmpty() ? defaultProtocolId : protocolId;
        ProtocolDefinition protocolDefinition = protocols.get(actualProtocolId);
        if (protocolDefinition == null) {
            throw new IllegalStateException("No protocol configuration found for protocolId=" + actualProtocolId);
        }
        return protocolDefinition;
    }

    @Data
    public static class ProtocolDefinition {

        @NotBlank
        private String frameType = "length-field";

        /**
         * 消息序列化方式。
         * json: 使用 Jackson 按 JSON 文本编解码
         * java: 使用 Java 原生对象流编解码
         */
        @NotBlank
        private String serializationType = "json";

        @NotBlank
        private String charset = StandardCharsets.UTF_8.name();

        @Min(0)
        private int lengthFieldOffset = 0;

        private int lengthFieldLength = 4;

        private int lengthAdjustment = 0;

        @Min(0)
        private int initialBytesToStrip = 4;

        @Min(1)
        private int maxFrameLength = 1024 * 1024;

        @Valid
        @NotNull
        private Heartbeat heartbeat = new Heartbeat();

        @Valid
        @NotNull
        private Envelope envelope = new Envelope();

        /**
         * 固定头协议配置。
         * 当 frameType=fixed-header 时生效。
         */
        @Valid
        @NotNull
        private FixedHeader fixedHeader = new FixedHeader();

        @NotNull
        private Map<String, String> messageTypes = new LinkedHashMap<String, String>();

        /**
         * payload 绑定配置。
         * 同一个消息类型可以配置多个 payload class 和多个业务持久化处理器，按顺序依次执行。
         */
        @NotNull
        private Map<String, List<PayloadBinding>> payloadBindings = new LinkedHashMap<String, List<PayloadBinding>>();

        public Charset resolvedCharset() {
            return Charset.forName(charset);
        }

        public boolean isLengthFieldFrame() {
            return "length-field".equalsIgnoreCase(frameType);
        }

        public boolean isFixedHeaderFrame() {
            return "fixed-header".equalsIgnoreCase(frameType);
        }

        public boolean isJsonSerialization() {
            return "json".equalsIgnoreCase(serializationType);
        }

        public boolean isJavaSerialization() {
            return "java".equalsIgnoreCase(serializationType);
        }
    }

    @Data
    public static class Heartbeat {

        private boolean enabled = true;

        @NotBlank
        private String requestType = "heartbeat";

        @NotBlank
        private String responseType = "heartbeat-ack";

        @Min(1)
        private int intervalSeconds = 30;

        @Min(1)
        private int timeoutSeconds = 90;
    }

    @Data
    public static class Envelope {

        @NotBlank
        private String typeField = "type";

        @NotBlank
        private String requestIdField = "requestId";

        @NotBlank
        private String timestampField = "timestamp";

        @NotBlank
        private String payloadField = "payload";
    }

    @Data
    public static class PayloadBinding {

        private boolean enabled = true;

        @NotBlank
        private String payloadClass;

        @NotBlank
        private String persistenceBean;
    }

    @Data
    public static class FixedHeader {

        /**
         * 长度字段名称。
         * 解码时会通过该字段计算 body 长度，编码时会自动回填。
         */
        @NotBlank
        private String lengthFieldName = "LEN";

        /**
         * 长度字段是否包含整个报文长度。
         * true: LEN=headerLength+bodyLength
         * false: LEN=bodyLength
         */
        private boolean lengthIncludesHeader = true;

        /**
         * 头字段映射到统一信封 type 的字段名。
         */
        private String typeField = "funCode";

        /**
         * 头字段映射到统一信封 requestId 的字段名。
         */
        private String requestIdField = "ID";

        /**
         * 头字段映射到统一信封日期的字段名。
         */
        private String dateField = "date";

        /**
         * 日期字段格式。
         */
        @NotBlank
        private String datePattern = "yyyyMMdd";

        /**
         * 头字段映射到统一信封时间的字段名。
         */
        private String timeField = "time";

        /**
         * 时间字段格式。
         */
        @NotBlank
        private String timePattern = "HHmmss";

        /**
         * 固定头字段定义。
         */
        @Valid
        @NotNull
        private List<FieldDefinition> fields = new ArrayList<FieldDefinition>();
    }

    @Data
    public static class FieldDefinition {

        @NotBlank
        private String name;

        @Min(1)
        private int length;

        private String defaultValue;

        /**
         * 填充字符，默认空格。
         */
        private String paddingChar = " ";

        /**
         * 对齐方式：
         * LEFT: 左对齐，右侧补位
         * RIGHT: 右对齐，左侧补位
         */
        @NotBlank
        private String align = "LEFT";
    }
}
