package ltd.newbee.mall.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import ltd.newbee.mall.api.mall.dto.MallUserDTO;
import ltd.newbee.mall.api.mall.param.MallUserUpdateParam;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.common.NewBeeMallException;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.common.TokenDTO;
import ltd.newbee.mall.dao.MallUserMapper;
import ltd.newbee.mall.entity.MallUser;
import ltd.newbee.mall.service.NewBeeMallUserService;
import ltd.newbee.mall.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static ltd.newbee.mall.common.RedisConstants.MALL_TOKEN_KEY;
import static ltd.newbee.mall.common.RedisConstants.ACCESS_TOKEN_EXPIRE_MINUTES;
import static ltd.newbee.mall.common.RedisConstants.REFRESH_TOKEN_KEY;
import static ltd.newbee.mall.common.RedisConstants.REFRESH_TOKEN_EXPIRE_HOURS;

@Service
public class NewBeeMallUserServiceImpl implements NewBeeMallUserService {

    @Autowired
    private MallUserMapper mallUserMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public String register(String loginName, String password) {
        if (mallUserMapper.selectByLoginName(loginName) != null) {
            return ServiceResultEnum.SAME_LOGIN_NAME_EXIST.getResult();
        }
        MallUser registerUser = new MallUser();
        registerUser.setLoginName(loginName);
        registerUser.setNickName(loginName);
        registerUser.setIntroduceSign(Constants.USER_INTRO);
        String passwordMD5 = MD5Util.MD5Encode(password, "UTF-8");
        registerUser.setPasswordMd5(passwordMD5);
        if (mallUserMapper.insertSelective(registerUser) > 0) {
            return ServiceResultEnum.SUCCESS.getResult();
        }
        return ServiceResultEnum.DB_ERROR.getResult();
    }

    @Override
    public TokenDTO login(String loginName, String passwordMD5) {
        MallUser user = mallUserMapper.selectByLoginNameAndPasswd(loginName, passwordMD5);
        if (user != null) {
            if (user.getLockedFlag() == 1) {
                return null;
            }
            Long userId = user.getUserId();

            // 生成 accessToken（30 分钟）
            String accessToken = getNewToken(System.currentTimeMillis() + "", userId);
            MallUserDTO userDTO = BeanUtil.copyProperties(user, MallUserDTO.class);
            Map<String, Object> userMap = BeanUtil.beanToMap(userDTO, new HashMap<>(),
                    CopyOptions.create()
                            .setIgnoreNullValue(true)
                            .setFieldValueEditor((fieldName, v) -> v.toString()));
            stringRedisTemplate.opsForHash().putAll(MALL_TOKEN_KEY + accessToken, userMap);
            stringRedisTemplate.expire(MALL_TOKEN_KEY + accessToken, ACCESS_TOKEN_EXPIRE_MINUTES, TimeUnit.MINUTES);

            // 生成 refreshToken（7 天），存储用户信息用于拦截器自动续期
            String refreshToken = getNewToken(System.currentTimeMillis() + "", userId);
            String refreshValue = "mall|" + userId + "|" + cn.hutool.json.JSONUtil.toJsonStr(userDTO);
            stringRedisTemplate.opsForValue().set(REFRESH_TOKEN_KEY + refreshToken,
                    refreshValue, REFRESH_TOKEN_EXPIRE_HOURS, TimeUnit.HOURS);

            return new TokenDTO(accessToken, refreshToken);
        }
        return null;
    }

    @Override
    public TokenDTO refreshAccessToken(String refreshToken) {
        String refreshKey = REFRESH_TOKEN_KEY + refreshToken;
        String value = stringRedisTemplate.opsForValue().get(refreshKey);
        if (value == null) return null;

        String[] parts = value.split("\\|", 3);
        if (parts.length < 2) return null;
        Long userId = Long.parseLong(parts[1]);

        stringRedisTemplate.delete(refreshKey);

        MallUser user = mallUserMapper.selectByPrimaryKey(userId);
        if (user == null) return null;

        String newAccessToken = getNewToken(System.currentTimeMillis() + "", userId);
        MallUserDTO userDTO = BeanUtil.copyProperties(user, MallUserDTO.class);
        Map<String, Object> userMap = BeanUtil.beanToMap(userDTO, new HashMap<>(),
                CopyOptions.create().setIgnoreNullValue(true)
                        .setFieldValueEditor((fieldName, v) -> v.toString()));
        stringRedisTemplate.opsForHash().putAll(MALL_TOKEN_KEY + newAccessToken, userMap);
        stringRedisTemplate.expire(MALL_TOKEN_KEY + newAccessToken, ACCESS_TOKEN_EXPIRE_MINUTES, TimeUnit.MINUTES);

        String newRefreshToken = getNewToken(System.currentTimeMillis() + "", userId);
        String newValue = "mall|" + userId + "|" + cn.hutool.json.JSONUtil.toJsonStr(userDTO);
        stringRedisTemplate.opsForValue().set(REFRESH_TOKEN_KEY + newRefreshToken,
                newValue, REFRESH_TOKEN_EXPIRE_HOURS, TimeUnit.HOURS);

        return new TokenDTO(newAccessToken, newRefreshToken);
    }

    @Override
    public Boolean updateUserInfo(MallUserUpdateParam mallUser, Long userId) {
        MallUser user = mallUserMapper.selectByPrimaryKey(userId);
        if (user == null) {
            NewBeeMallException.fail(ServiceResultEnum.DATA_NOT_EXIST.getResult());
        }
        user.setNickName(mallUser.getNickName());
        //若密码为空字符，则表明用户不打算修改密码，使用原密码保存
        if (!MD5Util.MD5Encode("", "UTF-8").equals(mallUser.getPasswordMd5())){
            user.setPasswordMd5(mallUser.getPasswordMd5());
        }
        user.setIntroduceSign(mallUser.getIntroduceSign());
        return mallUserMapper.updateByPrimaryKeySelective(user) > 0;
    }

    @Override
    public Boolean logout(Long userId, String token) {
        stringRedisTemplate.delete(MALL_TOKEN_KEY + token);
        return true;
    }

    @Override
    public PageResult getNewBeeMallUsersPage(PageQueryUtil pageUtil) {
        List<MallUser> mallUsers = mallUserMapper.findMallUserList(pageUtil);
        int total = mallUserMapper.getTotalMallUsers(pageUtil);
        return new PageResult(mallUsers, total, pageUtil.getLimit(), pageUtil.getPage());
    }

    @Override
    public Boolean lockUsers(Long[] ids, int lockStatus) {
        if (ids.length < 1) {
            return false;
        }
        return mallUserMapper.lockUserBatch(ids, lockStatus) > 0;
    }

    /**
     * 获取token值
     */
    private String getNewToken(String timeStr, Long userId) {
        String src = timeStr + userId + NumberUtil.genRandomNum(4);
        return SystemUtil.genToken(src);
    }
}
