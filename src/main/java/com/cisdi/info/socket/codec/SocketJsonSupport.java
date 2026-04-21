package com.cisdi.info.socket.codec;

import java.time.format.DateTimeFormatter;

public final class SocketJsonSupport {

    public static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private SocketJsonSupport() {
    }
}
