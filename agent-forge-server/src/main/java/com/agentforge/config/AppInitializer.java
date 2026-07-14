package com.agentforge.config;

import com.agentforge.engine.tool.ToolRegistrar;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 应用启动初始化
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppInitializer {

    private final ToolRegistrar toolRegistrar;

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        log.info("=" .repeat(60));
        log.info("  AgentForge 启动完成");
        log.info("  已注册工具: {} 个", toolRegistrar.count());
        log.info("  API 地址: http://localhost:8084/api/agent/health");
        log.info("=" .repeat(60));
    }
}
