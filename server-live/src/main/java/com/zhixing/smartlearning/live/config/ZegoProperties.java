package com.zhixing.smartlearning.live.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** ZEGO 控制台项目配置：AppID 与 ServerSecret。ServerSecret 禁止提交到 Git。 */
@Data
@ConfigurationProperties(prefix = "zego")
public class ZegoProperties {
    private long appId;
    private String serverSecret;
    private int tokenEffectiveSeconds = 3600;
}
