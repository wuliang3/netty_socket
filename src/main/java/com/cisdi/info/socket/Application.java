package com.cisdi.info.socket;

import com.cisdi.info.socket.config.SocketClientProperties;
import com.cisdi.info.socket.config.SocketProtocolProperties;
import com.cisdi.info.socket.config.SocketServerProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({
        SocketProtocolProperties.class,
        SocketServerProperties.class,
        SocketClientProperties.class
})
/**
 * Spring Boot 启动入口。
 * 这里显式启用 socket 相关的配置绑定类，方便后续通过 YAML 驱动服务端、客户端和协议行为。
 */
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
