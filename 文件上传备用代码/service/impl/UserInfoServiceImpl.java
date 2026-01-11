package com.atguigu.yupicture2.web.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import com.atguigu.yupicture2.common.exception.BusinessException;
import com.atguigu.yupicture2.common.result.ResultCodeEnum;
import com.atguigu.yupicture2.model.entity.UserInfo;
import com.atguigu.yupicture2.model.enums.UserStatusType;
import com.atguigu.yupicture2.web.mapper.UserInfoMapper;
import com.atguigu.yupicture2.web.service.UserInfoService;
import com.atguigu.yupicture2.web.vo.user.UserInfoQueryRequest;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import static com.atguigu.yupicture2.common.constant.UserConstant.DEFAULT_PASSWORD;
import static com.atguigu.yupicture2.common.constant.UserConstant.MD5_SALT;

/**
 * @author 15858
 * @description 针对表【user_info(用户信息表)】的数据库操作Service实现
 * @createDate 2025-12-02 19:11:27
 */
@Service
public class UserInfoServiceImpl extends ServiceImpl<UserInfoMapper, UserInfo>
        implements UserInfoService {

    @Override
    public IPage<UserInfo> pageQueryUserInfo(IPage<UserInfo> page, UserInfoQueryRequest queryVo) {
        LambdaQueryWrapper<UserInfo> wrapper = new LambdaQueryWrapper<>();
        String phone = queryVo.getPhone();
        UserStatusType userStatus = queryVo.getUserStatus();
        wrapper.like(phone != null, UserInfo::getPhone, phone)
                .eq(userStatus != null, UserInfo::getUserStatus, userStatus != null ? userStatus.getCode() : null);
        // 未处理字段排序逻辑
        return this.page(page, wrapper);
    }

    @Override
    public void saveOrUpdateUserInfo(UserInfo userInfo) {
        // 判断是否为更新操作
        Long userId = userInfo.getId();
        boolean isUpdate = userId != null;

        // 校验手机号是否唯一
        String phone = userInfo.getPhone();
        if (!StrUtil.isBlank(phone)) {
            validateFieldUnique(phone, UserInfo::getPhone, ResultCodeEnum.ADMIN_PHONE_EXIST_ERROR, isUpdate ? userId : null);
        }

        // 校验账号是否唯一
        String userAccount = userInfo.getUserAccount();
        if (!StrUtil.isBlank(userAccount)) {
            validateFieldUnique(userAccount, UserInfo::getUserAccount, ResultCodeEnum.ADMIN_USER_ACCOUNT_EXIST_ERROR, isUpdate ? userId : null);
        }

        // 设置密码
        String password = userInfo.getPassword();
        if (StrUtil.isBlank(password)) {
            if (isUpdate) {
                // 更新操作且密码为空，避免修改密码，传null给MyBatis-Plus，默认不会更新此字段
                userInfo.setPassword(null);
            } else {
                // 新增操作且密码为空，设置默认密码并加密
                userInfo.setPassword(SecureUtil.md5(DEFAULT_PASSWORD + MD5_SALT));
            }
        } else {
            // 密码非空，直接加密覆盖
            userInfo.setPassword(SecureUtil.md5(password + MD5_SALT));
        }

        // 插入数据
        this.saveOrUpdate(userInfo);
    }

    /**
     * 验证字段唯一性（重载方法）
     *
     * @param fieldValue    字段值
     * @param fieldFunction 字段函数
     * @param errorCode     错误码
     * @param excludeUserId 需要排除的用户ID（用于更新操作）
     */
    private void validateFieldUnique(String fieldValue, SFunction<UserInfo, ?> fieldFunction, ResultCodeEnum errorCode, Long excludeUserId) {
        LambdaQueryWrapper<UserInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(fieldFunction, fieldValue);
        // 如果是更新操作，排除当前用户ID
        if (excludeUserId != null) {
            wrapper.ne(UserInfo::getId, excludeUserId);
        }
        if (this.count(wrapper) > 0) {
            throw new BusinessException(errorCode);
        }
    }
}