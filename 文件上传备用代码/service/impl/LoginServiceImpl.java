package com.atguigu.yupicture2.web.service.impl;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.ShearCaptcha;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.crypto.SecureUtil;
import com.atguigu.yupicture2.common.constant.RedisConstant;
import com.atguigu.yupicture2.common.exception.BusinessException;
import com.atguigu.yupicture2.common.result.ResultCodeEnum;
import com.atguigu.yupicture2.common.utils.JwtUtil;
import com.atguigu.yupicture2.login.LoginUser;
import com.atguigu.yupicture2.model.entity.UserInfo;
import com.atguigu.yupicture2.model.enums.UserStatusType;
import com.atguigu.yupicture2.web.mapper.UserInfoMapper;
import com.atguigu.yupicture2.web.service.LoginService;
import com.atguigu.yupicture2.web.vo.login.CaptchaVo;
import com.atguigu.yupicture2.web.vo.login.LoginRequestByAccount;
import com.atguigu.yupicture2.web.vo.login.LoginUserVo;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static com.atguigu.yupicture2.common.constant.UserConstant.MD5_SALT;

@Service
public class LoginServiceImpl implements LoginService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private UserInfoMapper userInfoMapper;

    @Override
    public CaptchaVo getCaptcha() {
//        ShearCaptcha captcha = CaptchaUtil.createShearCaptcha(200, 100, 4, 4); // 源自：https://doc.hutool.cn/pages/captcha/#shearcaptcha

        // 1.创建验证码
        ShearCaptcha captcha = CaptchaUtil.createShearCaptcha(130, 48, 4, 2);
        captcha.setTextAlpha(0.8f);
        // 2.获取图片信息 base64编码
        String imageBase64Data = captcha.getImageBase64Data();

        // 3.准备写入redis
        // value：验证码文字内容
        String code = captcha.getCode().toLowerCase();
        System.out.println("验证码：" + code);
        // key：验证码的key
        String key = RedisConstant.WEB_LOGIN_PREFIX + UUID.randomUUID().toString().replace("-", "");
        // 写入redis并设置有效期
        stringRedisTemplate.opsForValue().set(key, code, RedisConstant.WEB_LOGIN_CAPTCHA_TTL_SEC, TimeUnit.SECONDS);
        return new CaptchaVo(imageBase64Data, key);
    }

    @Override
    public String login(LoginRequestByAccount loginRequestByAccount) {
        String userAccount = loginRequestByAccount.getUserAccount();
        String password = loginRequestByAccount.getPassword();
        String captchaKey = loginRequestByAccount.getCaptchaKey();
        String captchaCode = loginRequestByAccount.getCaptchaCode();

        // 1.校验验证码
        if (captchaCode == null) {
            // 验证码为空
            throw new BusinessException(ResultCodeEnum.ADMIN_CAPTCHA_CODE_NOT_FOUND);
        }
        String storedCode = stringRedisTemplate.opsForValue().get(captchaKey);
        if (storedCode == null || !storedCode.equals(captchaCode)) {
            // 验证码错误
            throw new BusinessException(ResultCodeEnum.ADMIN_CAPTCHA_CODE_ERROR);
        }
        // 验证后删除
        stringRedisTemplate.delete(captchaKey);

        // 2.校验账号密码
        UserInfo userInfo = userInfoMapper.selectOneByUserAccount(userAccount);
        if (userInfo == null) {
            // 账号不存在
            throw new BusinessException(ResultCodeEnum.ADMIN_USER_ACCOUNT_NOT_EXIST_ERROR);
        }

        // 3.校验账号状态
        UserStatusType userStatus = userInfo.getUserStatus();
        if (userStatus == UserStatusType.DISABLED) {
            // 账号被封禁
            throw new BusinessException(ResultCodeEnum.ADMIN_USER_ACCOUNT_DISABLED_ERROR);
        }

        String encryptedPassword = SecureUtil.md5(password + MD5_SALT);
        if (!Objects.equals(encryptedPassword, userInfo.getPassword())) {
            // 密码错误
            throw new BusinessException(ResultCodeEnum.ADMIN_USER_ACCOUNT_ERROR);
        }

        // 3.生成token！要考虑好这里到底存入什么！其实最重要的还是登录用户的id和状态
        return JwtUtil.generateTokenForUser(new LoginUser(userInfo.getId(), userStatus));
    }

    @Override
    public LoginUserVo getLoginUserInfoById(Long userId) {
        UserInfo userInfo = userInfoMapper.selectById(userId);
        LoginUserVo loginUserVo = new LoginUserVo();
        // 复制属性：昵称，头像，状态 TODO 后续是否需要调整
        BeanUtil.copyProperties(userInfo, loginUserVo);
        return loginUserVo;
    }
}