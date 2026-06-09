package ltd.newbee.mall.api.mall.dto;

/**
 * 商城用户信息 DTO（脱敏，不含密码）
 */
public class MallUserDTO {

    private Long userId;

    private String nickName;

    private String loginName;

    private Byte lockedFlag;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getNickName() {
        return nickName;
    }

    public void setNickName(String nickName) {
        this.nickName = nickName;
    }

    public String getLoginName() {
        return loginName;
    }

    public void setLoginName(String loginName) {
        this.loginName = loginName;
    }

    public Byte getLockedFlag() {
        return lockedFlag;
    }

    public void setLockedFlag(Byte lockedFlag) {
        this.lockedFlag = lockedFlag;
    }
}
