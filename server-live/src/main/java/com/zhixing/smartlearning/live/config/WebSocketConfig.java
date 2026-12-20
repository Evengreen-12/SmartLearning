package com.zhixing.smartlearning.live.config;

import com.zhixing.smartlearning.live.ws.LiveHandshakeInterceptor;
import com.zhixing.smartlearning.live.ws.LiveWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/** 注册直播弹幕 WebSocket 端点：ws://host:port/ws/live/{roomId}。 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final LiveWebSocketHandler liveWebSocketHandler;
    private final LiveHandshakeInterceptor liveHandshakeInterceptor;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(liveWebSocketHandler, "/ws/live/{roomId}")
                .addInterceptors(liveHandshakeInterceptor)
                .setAllowedOriginPatterns("*");
    }
}
