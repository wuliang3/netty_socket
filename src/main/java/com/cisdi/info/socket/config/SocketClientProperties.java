package com.cisdi.info.socket.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import javax.validation.Valid;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;

@Data
@Validated
@ConfigurationProperties(prefix = "socket.clients")
/**
 * Socket 客户端配置。
 * 支持同时配置多个主动外连目标，每个目标可以独立启停和设置连接参数。
 */
public class SocketClientProperties {

    private boolean enabled = false;

    @Min(1)
    private int reconnectDelaySeconds = 5;

    @Valid
    @NotNull
    private List<ClientConnectionProperties> connections = new ArrayList<ClientConnectionProperties>();

    @Data
    /**
     * 单个客户端连接配置。
     * clientId 是连接在系统内的稳定标识，后续发送消息、追踪连接状态都会依赖它。
     */
    public static class ClientConnectionProperties {

        @NotBlank
        private String clientId;

        private boolean enabled = true;

        @NotBlank
        private String host;

        /**
        * 当前客户端连接使用的协议标识。
        */
        @NotBlank
        private String protocolId = "default";

        @Min(1)
        private int port;

        @Min(100)
        private int connectTimeoutMillis = 5000;
    }
}
