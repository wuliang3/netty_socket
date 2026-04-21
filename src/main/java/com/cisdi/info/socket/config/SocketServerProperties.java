package com.cisdi.info.socket.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;

@Data
@Validated
@ConfigurationProperties(prefix = "socket.server")
/**
 * Socket 服务端配置。
 * 用于控制本系统作为 TCP 服务端时的监听地址、端口以及线程模型。
 */
public class SocketServerProperties {

    private boolean enabled = true;

    @NotBlank
    private String host = "0.0.0.0";

    /**
     * 当前服务端监听口使用的协议标识。
     */
    @NotBlank
    private String protocolId = "default";

    @Min(1)
    private int port = 18080;

    @Min(1)
    private int bossThreads = 1;

    @Min(0)
    private int workerThreads = 0;
}
