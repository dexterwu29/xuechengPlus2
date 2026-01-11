package com.atguigu.yupicture2.web.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.atguigu.yupicture2.common.constant.ReviewConstant;
import com.atguigu.yupicture2.common.exception.BusinessException;
import com.atguigu.yupicture2.common.result.ResultCodeEnum;
import com.atguigu.yupicture2.login.LoginUser;
import com.atguigu.yupicture2.model.entity.Picture;
import com.atguigu.yupicture2.model.enums.ReviewStatusType;
import com.atguigu.yupicture2.model.enums.UserStatusType;
import com.atguigu.yupicture2.web.mapper.PictureMapper;
import com.atguigu.yupicture2.web.service.PictureService;
import com.atguigu.yupicture2.web.service.filestrategy.AbstractFileUploadTemplate;
import com.atguigu.yupicture2.web.service.filestrategy.MultipartFileUploadService;
import com.atguigu.yupicture2.web.service.filestrategy.UrlFileUploadService;
import com.atguigu.yupicture2.web.vo.picture.*;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @author 15858
 * @description 针对表【picture(图片表)】的数据库操作Service实现
 * @createDate 2025-12-04 23:08:10
 */
@Slf4j
@Service
public class PictureServiceImpl extends ServiceImpl<PictureMapper, Picture>
        implements PictureService {

    // 文件服务（通用）
//    @Resource
//    private FileService fileService;

    @Resource
    private MultipartFileUploadService fileService1;

    @Resource
    private UrlFileUploadService fileService2;

    @Override
    public PictureVo uploadPicture(Object inputSource, PictureUploadRequest pictureUploadRequest, LoginUser loginUser) throws Exception {
        // 0 关于输入源`inputSource`在两种不同的输入源子类中，都做了校验，所以这里不需要再做校验
        // 以下流程使用到时，只需要根据类型选择不同的上传方式即可！👇

        // 1 判断是新增还是更新图片
        Long pictureId = pictureUploadRequest.getId();
        if (pictureId != null) {
            // 若为更新图片，则需要校验图片是否存在
            boolean exists = this.lambdaQuery().eq(Picture::getId, pictureId).exists();
            if (!exists) {
                // 图片不存在
                throw new BusinessException(ResultCodeEnum.NOT_FOUND_ERROR);
            }
        }

        // 当前登录用户信息：
        Long userId = loginUser.getUserId();
        // UserStatusType userStatus = loginUser.getUserStatus();

        // 2 上传图片，得到解析信息
        // 定义业务前缀，按`创建人`划分目录
        String pathPrefix = String.format("public/%s", userId);
        // 调用文件服务👇
        // 默认是通过文件上传
        AbstractFileUploadTemplate uploadTemplate = fileService1;
        if (inputSource instanceof String) {
            // 通过 URL 上传
            uploadTemplate = fileService2;
        }
        // PictureParserResult r = fileService.uploadAndParsePicture(file, pathPrefix);

        // 使用模板方法后：
        PictureParserResult r = uploadTemplate.uploadAndParsePicture(inputSource, pathPrefix);
        // 构造需要写入数据库的图片信息
        Picture picture = new Picture();
        BeanUtil.copyProperties(r, picture);
        picture.setUserId(userId);
        // 批量上传是由图片名称前缀的！[统一设置]
        String picName = pictureUploadRequest.getPicName();
        if (StrUtil.isNotBlank(picName)) {
            picture.setName(picName);
        }

        // 如果是更新
        if (pictureId != null) {
            picture.setId(pictureId);
            picture.setEditTime(new Date());
        }

        // 3 <EP05>补充：设置审核状态【公共方法】
        setReviewInfo(picture, loginUser);

        // 4 保存图片信息到数据库
        boolean save = this.saveOrUpdate(picture);
        if (!save) {
            throw new BusinessException(ResultCodeEnum.SERVICE_ERROR);
        }
        return PictureVo.toPictureVo(picture);
    }

    @Override
    public IPage<Picture> pageQueryPictureInfo(PictureQueryRequest pictureQueryRequest) {
        // 从查询请求中获取分页参数
        long current = pictureQueryRequest.getCurrent();
        long size = pictureQueryRequest.getSize();

        Page<Picture> page = new Page<>(current, size);
        QueryWrapper<Picture> wrapper = buildWrapper(pictureQueryRequest);
        return this.page(page, wrapper);
    }

    @Override
    public IPage<PictureVo> pageQueryPictureVo(PictureQueryRequest pictureQueryRequest) {
        // 使用优化的方式：先查询非脱敏数据，再转换为VO
        long current = pictureQueryRequest.getCurrent();
        long size = pictureQueryRequest.getSize();
        size = Math.min(size, 20);

        // 复用现有的非脱敏分页查询方法
        IPage<Picture> pictureIPage = this.pageQueryPictureInfo(pictureQueryRequest);

        // 转换为VO对象并脱敏
        List<Picture> records = pictureIPage.getRecords();
        Page<PictureVo> voPage = new Page<>(pictureIPage.getCurrent(), pictureIPage.getSize(), pictureIPage.getTotal());

        if (CollUtil.isEmpty(records)) {
            voPage.setRecords(List.of());
            return voPage;
        }

        List<PictureVo> list = records.stream()
                .map(PictureVo::objToVo)
                .collect(Collectors.toList());
        voPage.setRecords(list);
        return voPage;
    }

    @Override
    public PictureVo getVoById(Long id) {
        Picture picture = this.getById(id);
        return PictureVo.objToVo(picture);
    }

    @Override
    public void updatePictureByAdmin(PictureUpdateRequest pictureUpdateRequest, LoginUser loginUser) {
        // 1 管理员更新の请求参数校验
        validatePictureRequest(pictureUpdateRequest);

        // 2 检查图片是否存在
        Long pictureId = pictureUpdateRequest.getId();
        Picture picture = this.getById(pictureId);
        if (picture == null) {
            throw new BusinessException(ResultCodeEnum.NOT_FOUND_ERROR);
        }

        // 3 存在则更新图片信息
        updatePictureFields(picture, pictureUpdateRequest);

        // 4.1 设置编辑时间
        picture.setEditTime(new Date());

        // 4.2 <EP05>补充：设置审核状态【公共方法】
        setReviewInfo(picture, loginUser);

        // 5 保存更新
        boolean updated = this.updateById(picture);
        if (!updated) {
            throw new BusinessException(ResultCodeEnum.SERVICE_ERROR);
        }
    }

    @Override
    public void editPictureByUser(PictureEditRequest pictureEditRequest, LoginUser loginUser) {
        // 1 编辑の请求参数校验
        validatePictureRequest(pictureEditRequest);

        // 2 获取图片信息（校验权限）
        Long pictureId = pictureEditRequest.getId();
        Picture picture = getPicturePermission(loginUser, pictureId);

        // 3 更新图片信息
        updatePictureFields(picture, pictureEditRequest);

        // 4.1 设置编辑时间
        picture.setEditTime(new Date());

        // 4.2 <EP05>补充：设置审核状态【公共方法】
        setReviewInfo(picture, loginUser);

        // 5 保存更新
        boolean updated = this.updateById(picture);
        if (!updated) {
            throw new BusinessException(ResultCodeEnum.SERVICE_ERROR);
        }
    }

    /**
     * 设置审核信息
     *
     * @param picture   图片信息
     * @param loginUser 当前登录用户信息
     */
    private void setReviewInfo(Picture picture, LoginUser loginUser) {
        // 当前登录用户信息：
        Long userId = loginUser.getUserId();
        UserStatusType userStatus = loginUser.getUserStatus();
        if (userStatus == UserStatusType.ADMIN) {
            // 管理员审核，自动过审
            picture.setReviewStatus(ReviewStatusType.APPROVED);
            picture.setReviewerId(userId);
            picture.setReviewMessage(ReviewConstant.ADMIN_AUTO_REVIEW_INFO);
        } else {
            // 用户提交，待审核
            picture.setReviewStatus(ReviewStatusType.REVIEWING);
            picture.setReviewerId(null);
            picture.setReviewMessage(ReviewConstant.USER_SUBMIT_REVIEW_INFO);
        }
        picture.setReviewTime(new Date());
    }

    /**
     * 获取（校验）图片权限
     *
     * @param loginUser 当前登录用户信息
     * @param pictureId 图片ID
     * @return 图片信息
     */
    @NotNull
    private Picture getPicturePermission(LoginUser loginUser, Long pictureId) {
        // 编辑和删除图片权限：只有图片创建人本人或管理员可以编辑和删除
        Picture picture = this.getById(pictureId);
        if (picture == null) {
            throw new BusinessException(ResultCodeEnum.NOT_FOUND_ERROR);
        }

        // 当前登录用户信息：
        Long userId = loginUser.getUserId();
        UserStatusType userStatus = loginUser.getUserStatus();
        if (!picture.getUserId().equals(userId) && userStatus != UserStatusType.ADMIN) {
            throw new BusinessException(ResultCodeEnum.ADMIN_ACCESS_FORBIDDEN);
        }
        return picture;
    }

    @Override
    public void deletePicture(Long pictureId, LoginUser loginUser) {
        // 1 获取图片信息（校验权限）
        Picture picture = getPicturePermission(loginUser, pictureId);
        // 2 执行删除操作
        boolean removed = this.removeById(picture.getId());
        if (!removed) {
            throw new BusinessException(ResultCodeEnum.SERVICE_ERROR);
        }
    }

    @Override
    public boolean reviewPicture(PictureReviewRequest pictureReviewRequest, Long reviewUserId) {
        // 1 非空校验
        if (pictureReviewRequest == null) {
            throw new BusinessException("请求参数为空！", ResultCodeEnum.PARAM_ERROR.getCode());
        }
        // 2 待审核的图片是否存在
        Long id = pictureReviewRequest.getId();
        Picture picture = this.getById(id);
        if (picture == null) {
            throw new BusinessException("图片不存在！", ResultCodeEnum.NOT_FOUND_ERROR.getCode());
        }
        // 3 审核状态：不能为空/待审核，且不能重复审核
        ReviewStatusType reviewStatus = pictureReviewRequest.getReviewStatus();
        if (reviewStatus == null || reviewStatus == ReviewStatusType.REVIEWING) {
            // 管理员只会选择1通过、2拒绝
            throw new BusinessException("请选择审核状态！", ResultCodeEnum.PARAM_ERROR.getCode());
        }
        if (reviewStatus.equals(picture.getReviewStatus())) {
            throw new BusinessException("请勿重复审核！", ResultCodeEnum.PARAM_ERROR.getCode());
        }
        // 4 更新图片审核信息
        picture.setReviewStatus(reviewStatus);
        picture.setReviewMessage(pictureReviewRequest.getReviewMessage());
        picture.setReviewerId(reviewUserId);
        picture.setReviewTime(new Date());
        return this.updateById(picture);
    }

    @Override
    public Integer uploadPictureByBatch(PictureUploadByBatchRequest pictureUploadByBatchRequest, LoginUser loginUser) {
        // 1 非空校验
        if (pictureUploadByBatchRequest == null) {
            // 自定义异常1：参数为空
            throw new BusinessException("请求参数为空！", ResultCodeEnum.PARAM_ERROR.getCode());
        }
        // 2 限制抓取数量
        String searchText = pictureUploadByBatchRequest.getSearchText();
        Integer count = pictureUploadByBatchRequest.getCount();
        if (count > 30) {
            // 自定义异常2：参数错误
            throw new BusinessException("请勿抓取过多图片（最多30）！", ResultCodeEnum.PARAM_ERROR.getCode());
        }
        // 补充：上传图片名称的前缀 👇
        String namePrefix = pictureUploadByBatchRequest.getNamePrefix();
        if (StrUtil.isBlank(namePrefix)) {
            namePrefix = searchText;
        }

        // 3 要抓取的地址
        String fetchUrl = String.format("https://cn.bing.com/images/async?q=%s&mmasync=1", searchText);
        Document document;
        try {
            document = Jsoup.connect(fetchUrl).get();
        } catch (IOException e) {
            log.error("获取页面失败", e);
            // 自定义异常3：获取页面失败
            throw new BusinessException("获取页面失败！", ResultCodeEnum.DATA_ERROR.getCode());
        }
        // 4 解析元素
        Element div = document.getElementsByClass("dgControl").first();
        if (ObjUtil.isNull(div)) {
            // 自定义异常4：获取元素失败
            throw new BusinessException("获取元素失败！", ResultCodeEnum.DATA_ERROR.getCode());
        }
        // 5 获取图片元素
        Elements imgElementList = div.select("img.mimg");
        int uploadCount = 0;
        // 6 遍历集合
        for (Element imgElement : imgElementList) {
            String fileUrl = imgElement.attr("src");
            if (StrUtil.isBlank(fileUrl)) {
                log.info("当前链接对应的图片地址为空，已跳过：{}", fileUrl);
                continue;
            }
            // 处理图片上传地址，防止出现转义问题：截去`?`之后的参数，保留`?`之前的参数
            int questionMarkIndex = fileUrl.indexOf("?");
            if (questionMarkIndex > -1) {
                fileUrl = fileUrl.substring(0, questionMarkIndex);
            }
            // 7 上传图片
            PictureUploadRequest pictureUploadRequest = new PictureUploadRequest();
            // 统一前缀
            if (StrUtil.isNotBlank(namePrefix)) {
                // 设置图片名称，序号连续递增
                pictureUploadRequest.setPicName(namePrefix + "_" + (uploadCount + 1));
            }
            try {
                PictureVo pictureVo = this.uploadPicture(fileUrl, pictureUploadRequest, loginUser);
                log.info("图片上传成功，id为：{}", pictureVo.getId());
                uploadCount++;
            } catch (Exception e) {
                log.error("图片上传失败", e);
                continue;
            }
            // 8 跳出循环
            if (uploadCount >= count) {
                break;
            }
        }
        // 9 返回图片数量
        return uploadCount;
    }

    private QueryWrapper<Picture> buildWrapper(PictureQueryRequest req) {
        QueryWrapper<Picture> wrapper = new QueryWrapper<>();
        if (req == null) {
            // 根据创建时间倒序排序
            wrapper.orderByDesc("create_time");
            return wrapper;
        }
        Long id = req.getId();
        String name = req.getName();
        String introduction = req.getIntroduction();
        String category = req.getCategory();
        List<String> tags = req.getTags();
        Long picSize = req.getPicSize();
        Integer picWidth = req.getPicWidth();
        Integer picHeight = req.getPicHeight();
        Double picScale = req.getPicScale();
        String picFormat = req.getPicFormat();
        String searchText = req.getSearchText();
        Long userId = req.getUserId();
        String sortField = req.getSortField();
        String sortOrder = req.getSortOrder();

        //<EP05>补充：审核信息
        ReviewStatusType reviewStatus = req.getReviewStatus();
        String reviewMessage = req.getReviewMessage();
        Long reviewerId = req.getReviewerId();


        // 从多字段中搜索
        if (StrUtil.isNotBlank(searchText)) {
            wrapper.and(wq -> wq.like("name", searchText).or().like("introduction", searchText));
        }
        wrapper.eq(ObjUtil.isNotEmpty(id), "id", id);
        wrapper.eq(ObjUtil.isNotEmpty(userId), "user_id", userId);
        wrapper.like(StrUtil.isNotBlank(name), "name", name);
        wrapper.like(StrUtil.isNotBlank(introduction), "introduction", introduction);
        wrapper.like(StrUtil.isNotBlank(picFormat), "pic_format", picFormat);
        // TODO 待确认：与图片解析信息相关的查询方式
        // 分类是单一分类：海报，素材，表情包，电商（作用场景分类）
        wrapper.eq(StrUtil.isNotBlank(category), "category", category);
        // 待确认：：：
        wrapper.eq(ObjUtil.isNotEmpty(picWidth), "pic_width", picWidth);
        wrapper.eq(ObjUtil.isNotEmpty(picHeight), "pic_height", picHeight);
        wrapper.eq(ObjUtil.isNotEmpty(picSize), "pic_size", picSize);
        wrapper.eq(ObjUtil.isNotEmpty(picScale), "pic_scale", picScale);

        // 审核信息
        wrapper.eq(ObjUtil.isNotEmpty(reviewStatus), "review_status", reviewStatus);
        wrapper.eq(ObjUtil.isNotEmpty(reviewerId), "reviewer_id", reviewerId);
        wrapper.like(StrUtil.isNotBlank(reviewMessage), "review_message", reviewMessage);

        // JSON 数组查询 TODO contains mysql8.0+
        if (CollUtil.isNotEmpty(tags)) {
            for (String tag : tags) {
                if (StrUtil.isNotBlank(tag)) {
                    wrapper.like("tags", "\"" + tag + "\"");
                }
            }
        }

        // 排序
        if (StrUtil.isNotBlank(sortField)) {
            boolean isAsc = "ascend".equalsIgnoreCase(sortOrder) || "asc".equalsIgnoreCase(sortOrder);
            wrapper.orderBy(true, isAsc, StrUtil.toUnderlineCase(sortField));
        } else {
            wrapper.orderByDesc("create_time");
        }
        return wrapper;
    }

    /**
     * 校验图片更新/编辑请求参数【示例】
     *
     * @param request 请求参数
     */
    private void validatePictureRequest(Object request) {
        if (request == null) {
            throw new BusinessException("请求参数不能为空", ResultCodeEnum.PARAM_ERROR.getCode());
        }

        Long id = null;
        List<String> tags = null;
        String name = null;
        String introduction = null;

        if (request instanceof PictureUpdateRequest updateRequest) {
            id = updateRequest.getId();
            tags = updateRequest.getTags();
            name = updateRequest.getName();
            introduction = updateRequest.getIntroduction();
        } else if (request instanceof PictureEditRequest editRequest) {
            id = editRequest.getId();
            tags = editRequest.getTags();
            name = editRequest.getName();
            introduction = editRequest.getIntroduction();
        }

        if (id == null) {
            throw new BusinessException("图片ID不能为空", ResultCodeEnum.PARAM_ERROR.getCode());
        }

        // 校验标签长度
        if (tags != null && tags.size() > 10) {
            throw new BusinessException("标签数量不能超过10个", ResultCodeEnum.PARAM_ERROR.getCode());
        }

        // 校验名称长度
        if (name != null && name.length() > 20) {
            throw new BusinessException("名称长度不能超过20个字符", ResultCodeEnum.PARAM_ERROR.getCode());
        }

        // 校验简介长度
        if (introduction != null && introduction.length() > 500) {
            throw new BusinessException("简介长度不能超过500个字符", ResultCodeEnum.PARAM_ERROR.getCode());
        }
    }

    /**
     * 更新图片字段信息
     *
     * @param picture 图片实体
     * @param request 包含更新信息的请求对象
     */
    private void updatePictureFields(Picture picture, Object request) {
        // 复制通用属性
        BeanUtil.copyProperties(request, picture);

        // 单独处理tags字段
        List<String> tags = null;
        if (request instanceof PictureUpdateRequest) {
            tags = ((PictureUpdateRequest) request).getTags();
        } else if (request instanceof PictureEditRequest) {
            tags = ((PictureEditRequest) request).getTags();
        }

        if (tags != null) {
            // 将标签列表转换为JSON字符串存储
            picture.setTags(JSONUtil.toJsonStr(tags));
        }
    }
}