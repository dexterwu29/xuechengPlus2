package com.atguigu.xcplus2.media.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.atguigu.xcplus2.model.entity.media.MqMessage;
import com.atguigu.xcplus2.media.service.MqMessageService;
import com.atguigu.xcplus2.media.mapper.MqMessageMapper;
import org.springframework.stereotype.Service;

/**
* @author 15858
* @description 针对表【mq_message】的数据库操作Service实现
* @createDate 2026-01-11 16:12:22
*/
@Service
public class MqMessageServiceImpl extends ServiceImpl<MqMessageMapper, MqMessage>
    implements MqMessageService{

}




