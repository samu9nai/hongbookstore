package com.hongik.books.moderation.toxic;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter @Setter
@ConfigurationProperties(prefix = "moderation.toxic-filter")
public class ToxicFilterProperties {
    public enum BlockLevel { NONE, CERTAIN, AMBIGUOUS }

    private String baseUrl;
    private String apiKey;
    private BlockLevel blockLevel = BlockLevel.CERTAIN;

    // 검사 서버 주소를 설정한 경우에만 검사한다(D-08)
    public boolean isEnabled() {
        return baseUrl != null && !baseUrl.isBlank();
    }
}

