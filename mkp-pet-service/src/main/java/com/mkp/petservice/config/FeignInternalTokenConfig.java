package com.mkp.petservice.config;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 给本服务发出的所有 Feign 请求统一加上内部令牌。
 *
 * 放在这里而不是逐个方法加参数，是因为「内部令牌」属于传输层约定，
 * 泄漏到业务方法签名里会让每个调用点都要记得传，迟早漏一个。
 */
@Configuration
public class FeignInternalTokenConfig {

    @Value("${mkp.internal.token:}")
    private String internalToken;

    @Bean
    public RequestInterceptor internalTokenInterceptor() {
        return template -> {
            if (internalToken != null && !internalToken.isBlank()) {
                template.header("X-Internal-Token", internalToken);
            }
        };
    }
}
