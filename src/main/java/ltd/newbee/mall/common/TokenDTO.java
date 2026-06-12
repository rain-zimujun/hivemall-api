package ltd.newbee.mall.common;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 双 Token 返回体
 */
@Data
@AllArgsConstructor
public class TokenDTO {
    /** 短时效令牌（30 分钟，请求鉴权用） */
    private String accessToken;

    /** 长时效令牌（7 天，仅用于续期 accessToken） */
    private String refreshToken;
}
