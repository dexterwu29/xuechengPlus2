package com.dexter.oj.project.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dexter.oj.project.annotation.AdminRequired;
import com.dexter.oj.project.common.enums.UserRoleEnum;
import com.dexter.oj.project.common.request.DeleteRequest;
import com.dexter.oj.project.exception.BusinessException;
import com.dexter.oj.project.exception.ErrorCode;
import com.dexter.oj.project.mapper.UserMapper;
import com.dexter.oj.project.model.dto.user.UserEditRequest;
import com.dexter.oj.project.model.dto.user.UserLoginRequest;
import com.dexter.oj.project.model.dto.user.UserPageQueryRequest;
import com.dexter.oj.project.model.dto.user.UserRegisterRequest;
import com.dexter.oj.project.model.entity.User;
import com.dexter.oj.project.model.vo.LoginUserVO;
import com.dexter.oj.project.model.vo.UserVO;
import com.dexter.oj.project.service.UserService;
import com.dexter.oj.project.utils.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.Objects;

import static com.dexter.oj.project.common.constant.UserConstant.Security.PASSWORD_SALT;
import static com.dexter.oj.project.common.constant.UserConstant.User.*;

/**
 * @author 15858
 * @description 针对表【user】的数据库操作Service实现
 * @createDate 2025-10-31 18:08:51
 */
@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    @Override
    public Long userRegister(UserRegisterRequest userRegisterRequest) {
        // 1. 校验参数
        String userAccount = userRegisterRequest.getUserAccount();
        String userPassword = userRegisterRequest.getUserPassword();
        String checkPassword = userRegisterRequest.getCheckPassword();
        // 校验字段非空
        if (StrUtil.hasBlank(userAccount, userPassword, checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        // 校验用户账号长度
        if (userAccount.length() < ACCOUNT_MIN_LENGTH) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户账号长度不能少于4位");
        }

        // 要求用户账号只能包含大小写字母和数字
        if (!userAccount.matches("^[a-zA-Z0-9]+$")) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户账号只能包含大小写字母和数字");
        }

        // 校验密码长度
        if (userPassword.length() < PASSWORD_MIN_LENGTH) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "密码长度不能少于8位");
        }

        // 校验密码一致性
        if (!userPassword.equals(checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "两次输入的密码不一致");
        }

        // 2. 查询用户账号是否已存在
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        if (this.exists(queryWrapper.eq(User::getUserAccount, userAccount))) {
            // 账号已存在
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "该账号已被注册");
        }
        // 3. 插入数据库
        User user = new User();
        user.setUserAccount(userAccount);
        // 密码进行 md5 加密
        user.setUserPassword(encryptPassword(userPassword));
        // 随机生成一个初始用户名：前缀_时间戳后6位+4位随机数（最多10位数字）
        long timestamp = System.currentTimeMillis();
        int timestampSuffix = (int) (timestamp % 1000000); // 取时间戳后6位
        int randomSuffix = (int) (Math.random() * 10000); // 4位随机数（0-9999）
        String userName = DEFAULT_USER_NAME_PREFIX + "_" + String.format("%06d%04d", timestampSuffix, randomSuffix);
        user.setUserName(userName);

        boolean save = this.save(user);
        if (!save) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "注册失败，请稍后重试");
        }
        return user.getId();
    }

    @Override
    public LoginUserVO userLogin(UserLoginRequest userLoginRequest, HttpServletRequest request) {
        // 1. 校验参数
        String userAccount = userLoginRequest.getUserAccount();
        String userPassword = userLoginRequest.getUserPassword();
        // 校验字段非空
        if (StrUtil.hasBlank(userAccount, userPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }
        // 2. 验证用户账号和密码
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUserAccount, userAccount);
        // 查询数据库
        User user = this.getOne(queryWrapper);
        String encryptPassword = encryptPassword(userPassword);
        if (user == null || !user.getUserPassword().equals(encryptPassword)) {
            // 统一错误信息，避免泄露账号是否存在
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名或密码错误");
        }
        // 3. 脱敏用户信息
        LoginUserVO loginUserVO = new LoginUserVO();
        BeanUtil.copyProperties(user, loginUserVO);
        // 4. 登录成功，使用 UserContext 记录登录态并返回用户信息
        UserContext.setLoginUserVO(request, loginUserVO);
        return loginUserVO;

    }

    @Override
    public void userLogout(HttpServletRequest request) {
        // 使用 UserContext 移除登录态
        UserContext.removeLoginUserVO(request);
    }

    @Override
    public LoginUserVO getCurrentUser(HttpServletRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 使用 UserContext 获取登录用户
        LoginUserVO loginUserVO = UserContext.getLoginUserVO(request);
        if (loginUserVO == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR, "未登录");
        }
        // 检查用户是否有效
        User user = getById(loginUserVO.getId());
        if (user == null || user.getIsDeleted() != null && user.getIsDeleted() == 1) {
            // 会话可能过期或用户被删除
            UserContext.removeLoginUserVO(request);
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR, "登录已失效");
        }
        // 脱敏用户信息并返回
        LoginUserVO vo = new LoginUserVO();
        BeanUtil.copyProperties(user, vo);
        return vo;
    }

    @Override
    @AdminRequired("【删除用户】需要管理员权限")
    public void deleteUser(DeleteRequest deleteRequest) {
        if (deleteRequest == null || deleteRequest.getId() < 1) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 删除用户
        boolean delete = this.removeById(deleteRequest.getId());
        if (!delete) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "删除用户失败，请稍后重试");
        }
    }

    @Override
    public UserVO editUser(UserEditRequest userEditRequest) {
        // 1. 校验DTO参数
        if (userEditRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数不能为空");
        }

        // 2. 查询数据库->获取【待修改】用户信息是否存在
        Long id = userEditRequest.getId();
        User oldUser = this.getById(id);
        if (oldUser == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "用户不存在");
        }

        boolean isAdmin = UserContext.isAdmin();
        // 3.1 非管理员：只能修改自己的普通用户信息
        if (!isAdmin && !oldUser.getId().equals(Objects.requireNonNull(UserContext.getCurrentUser()).getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限修改他人用户信息");
        }
        // 3.2 非管理员：不能修改用户角色
        if (!isAdmin && userEditRequest.getUserRole() != null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限修改用户角色");
        }

        // 4. 获取参数并预处理
        User updateUser = new User();
        updateUser.setId(id);

        boolean hasUpdate = false;

        // 4.1 用户名
        String userName = userEditRequest.getUserName();
        if (StrUtil.isNotBlank(userName)) {
            userName = userName.trim();
            if (userName.length() > 12) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户名长度不能超过12个字符");
            }
            updateUser.setUserName(userName);
            hasUpdate = true;
        }

        // 4.2 用户简介
        String userProfile = userEditRequest.getUserProfile();
        if (StrUtil.isNotBlank(userProfile)) {
            userProfile = userProfile.trim();
            if (userProfile.length() > 150) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户简介长度不能超过150个字符");
            }
            updateUser.setUserProfile(userProfile);
            hasUpdate = true;
        }

        // 4.3 用户角色：仅管理员可以修改
        String userRole = userEditRequest.getUserRole();
        if (StrUtil.isNotBlank(userRole)) {
            if (!UserRoleEnum.isValidRole(userRole)) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "无效的用户角色，只能是user或admin");
            }
            updateUser.setUserRole(userRole);
            hasUpdate = true;
        }

        // 5. 如果没有要更新的字段，则直接返回当前用户信息
        if (!hasUpdate) {
            UserVO userVO = new UserVO();
            BeanUtil.copyProperties(oldUser, userVO);
            return userVO;
        }

        // 6. 设置更新时间
        Date date = new Date();
        updateUser.setEditTime(date);
        updateUser.setUpdateTime(date);

        // 7. 执行更新
        boolean updateResult = this.updateById(updateUser);
        if (!updateResult) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "更新用户资料失败，请稍后重试");
        }

        // 8. 转换为UserVO并返回
        UserVO updatedVO = new UserVO();
        BeanUtil.copyProperties(this.getById(id), updatedVO);
        return updatedVO;
    }

    // 新增一个重载的方法用于普通用户
    @Override
    public LoginUserVO editUserForNormalUser(UserEditRequest userEditRequest) {
        // 调用原有的 editUser 方法
        UserVO updatedUserVO = editUser(userEditRequest);

        // 将 UserVO 转换为 LoginUserVO
        LoginUserVO loginUserVO = new LoginUserVO();
        BeanUtil.copyProperties(updatedUserVO, loginUserVO);
        return loginUserVO;
    }


    /**
     * 获取查询包装器
     *
     * @param userQueryRequest 用户查询请求
     * @return 查询包装器
     */
    public QueryWrapper<User> getQueryWrapper(UserPageQueryRequest userQueryRequest) {
        if (userQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请求参数为空");
        }

        // 使用传统QueryWrapper，对于动态字段排序更简洁
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();

        Long id = userQueryRequest.getId();
        String userAccount = userQueryRequest.getUserAccount();
        String userName = userQueryRequest.getUserName();
        String userRole = userQueryRequest.getUserRole();
        String sortField = userQueryRequest.getSortField();
        String sortOrder = userQueryRequest.getSortOrder();

        // 精确查询
        queryWrapper.eq(ObjUtil.isNotNull(id), "id", id);
        queryWrapper.eq(StrUtil.isNotBlank(userRole), "userRole", userRole);

        // 模糊查询
        queryWrapper.like(StrUtil.isNotBlank(userAccount), "userAccount", userAccount);
        queryWrapper.like(StrUtil.isNotBlank(userName), "userName", userName);

        // 排序 - 使用字符串字段名，更简洁直接
        if (StrUtil.isNotBlank(sortField)) {
            boolean isAsc = "ascend".equals(sortOrder);
            queryWrapper.orderBy(true, isAsc, sortField);
        }

        return queryWrapper;
    }

    @Override
    @AdminRequired("【查看用户列表】需要管理员权限")
    public Page<UserVO> pageListUserVO(UserPageQueryRequest userPageQueryRequest) {
        // 1. 校验参数
        if (userPageQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        int current = userPageQueryRequest.getCurrent();
        int pageSize = userPageQueryRequest.getPageSize();

        // 使用getQueryWrapper方法构建查询条件
        QueryWrapper<User> wrapper = getQueryWrapper(userPageQueryRequest);

        // 2. 执行分页查询
        Page<User> userPage = this.page(new Page<>(current, pageSize), wrapper);

        // 3. 转换为UserVO并封装到Page对象中返回
        return (Page<UserVO>) userPage.convert(user -> {
            UserVO userVO = new UserVO();
            BeanUtil.copyProperties(user, userVO);
            return userVO;
        });
    }

    /**
     * 密码进行 md5 加密
     *
     * @param userPassword 密码
     * @return 加密后的密码
     */
    private String encryptPassword(String userPassword) {
        // 使用 Hutool 的 SecureUtil 进行 MD5 加密
        return SecureUtil.md5(userPassword + PASSWORD_SALT);
    }
}





