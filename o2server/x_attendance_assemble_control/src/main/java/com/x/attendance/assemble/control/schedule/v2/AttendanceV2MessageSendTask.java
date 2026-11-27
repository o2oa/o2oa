package com.x.attendance.assemble.control.schedule.v2;

import com.x.attendance.assemble.control.Business;
import com.x.attendance.assemble.control.jaxrs.v2.WoGroupShift;
import com.x.attendance.entity.v2.*;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.entity.annotation.CheckPersistType;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.message.MessageConnector;
import com.x.base.core.project.schedule.AbstractJob;
import com.x.base.core.project.tools.DateTools;
import java.util.Collections;
import java.util.Optional;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.quartz.JobExecutionContext;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 考勤相关提醒消息发送任务
 * <p>
 * Created by fancyLou on 2023/5/8.
 * Copyright © 2023 O2. All rights reserved.
 */
public class AttendanceV2MessageSendTask extends AbstractJob {

    private static final Logger logger = LoggerFactory.getLogger(AttendanceV2MessageSendTask.class);

    @Override
    public void schedule(JobExecutionContext jobExecutionContext) throws Exception {
        if (logger.isDebugEnabled()) {
            logger.debug("======================新版考勤消息发送定时器开始执行==============================");
        }
        try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
//            List<AttendanceV2Config> list = emc.listAll(AttendanceV2Config.class);
//            AttendanceV2Config config;
//            if (list != null && !list.isEmpty()) {
//                config = list.get(0);
//            } else {
//                config = new AttendanceV2Config();
//            }
            // 异常数据每天提醒
//            exceptionMsgAlert(emc, config);
            exceptionMsgAlertNew(emc);
            // 打卡消息提醒
            alertCheckinMessage(emc);
        }
        if (logger.isDebugEnabled()) {
            logger.debug("======================新版考勤消息发送定时器执行完成==============================");
        }
    }

    /**
     * 打卡提醒 消息发送
     *
     * @param emc
     */
    private void alertCheckinMessage(EntityManagerContainer emc) {
//        // 启用消息
//        if (!BooleanUtils.isTrue(config.getCheckInAlertEnable())) {
//            return;
//        }
        try {
            Business business = new Business(emc);
            Date now = new Date();
            List<AttendanceV2AlertMessage> messageList = business.getAttendanceV2ManagerFactory().listAlertMessageBeforeDate(now);
            if (messageList == null || messageList.isEmpty()) {
                return;
            }
            for (AttendanceV2AlertMessage message : messageList) {
                // 先更新消息状态，避免重复发送
                AttendanceV2AlertMessage old = emc.find(message.getId(), AttendanceV2AlertMessage.class);
                old.setSendStatus(true); // 已经发送
                emc.beginTransaction(AttendanceV2AlertMessage.class);
                emc.persist(old, CheckPersistType.all);
                emc.commit();
                // 不是今天的消息，不发送
                String today = DateTools.format(now, DateTools.format_yyyyMMdd);
                String sendDate = DateTools.format(message.getSendDateTime(), DateTools.format_yyyyMMdd);
                if (!today.equals(sendDate)) {
                    continue;
                }
                // 判断个人配置 是否需要真实的发送消息
                List<AttendanceV2PersonConfig> list = business.getAttendanceV2ManagerFactory()
                        .personConfigWithPerson(message.getUserId());
                boolean isOnDutySendPerson = true;
                boolean isOffDutySendPerson = true;
                if (list != null && !list.isEmpty()) {
                    AttendanceV2PersonConfig personConfig = list.get(0);
                    if (personConfig.getProperties() != null && BooleanUtils.isFalse(
                            personConfig.getProperties().getCheckInAlertOnDutyEnable())) {
                        isOnDutySendPerson = false;
                    }
                    if (personConfig.getProperties() != null && BooleanUtils.isFalse(
                            personConfig.getProperties().getCheckInAlertOffDutyEnable())) {
                        isOffDutySendPerson = false;
                    }
                }
                if (message.getCheckInType().equals(AttendanceV2CheckInRecord.OnDuty) && !isOnDutySendPerson) {
                    continue;
                }
                if (message.getCheckInType().equals(AttendanceV2CheckInRecord.OffDuty) && !isOffDutySendPerson) {
                    continue;
                }
                // 判断是否已经打过卡了
                List<AttendanceV2CheckInRecord> records = business.getAttendanceV2ManagerFactory().listRecordWithPersonAndDate(message.getUserId(), today);
                if (records != null && !records.isEmpty()) {
                    boolean isOnDutyCheckIn = records.stream().anyMatch(r -> AttendanceV2CheckInRecord.OnDuty.equals(r.getCheckInType()) && !AttendanceV2CheckInRecord.CHECKIN_RESULT_PreCheckIn.equals(r.getCheckInResult()));
                    boolean isOffDutyCheckIn = records.stream().anyMatch(r -> AttendanceV2CheckInRecord.OffDuty.equals(r.getCheckInType()) && !AttendanceV2CheckInRecord.CHECKIN_RESULT_PreCheckIn.equals(r.getCheckInResult()));
                    if (AttendanceV2CheckInRecord.OnDuty.equals(message.getCheckInType()) && isOnDutyCheckIn) {
                        continue;
                    }
                    if (AttendanceV2CheckInRecord.OffDuty.equals(message.getCheckInType()) && isOffDutyCheckIn) {
                        continue;
                    }
                }

                String title;
                if (AttendanceV2CheckInRecord.OnDuty.equals(message.getCheckInType())) {
                    title = "即将开始上班，请别忘记打卡哦！";
                } else {
                    title = "已经下班啦，请别忘记打卡哦！";
                }
                MessageConnector.send(MessageConnector.TYPE_ATTENDANCE_CHECK_IN_ALERT, title, message.getUserId(), message);
            }
        }catch (Exception e) {
            logger.error(e);
        }

    }

    /**
     * 异常数据提醒
     */
    private void exceptionMsgAlertNew(EntityManagerContainer emc) {
        try {
            Business business = new Business(emc);
            List<AttendanceV2Group> groups = emc.listAll(AttendanceV2Group.class);
            if (groups == null || groups.isEmpty()) {
                return;
            }
            for (AttendanceV2Group group: groups) {
                // 无效考勤组
                if (group.getStatus() == AttendanceV2Group.status_auto) {
                    continue;
                }
                if (!group.getCheckType().equals(AttendanceV2Group.CHECKTYPE_Fixed)
                    && !group.getCheckType().equals(AttendanceV2Group.CHECKTYPE_Arrangement)) {
                    continue;
                }
                // 新配置
                if (!BooleanUtils.isTrue(group.getExceptionAlertEnable())) {
                    continue;
                }

                String date = group.getExceptionAlertDate();
                String time = group.getExceptionAlertTime();
                if (StringUtils.isEmpty(time)) {
                    time = "09:30"; // 默认 9 点半 执行
                }
                Date now = new Date();
                String today = DateTools.format(now, DateTools.format_yyyyMMdd);
                Date alertTime = DateTools.parse(today + " " + time, DateTools.format_yyyyMMddHHmm);
                if (today.equals(date) || alertTime.after(now)) { // 今天已经提醒过了 或者 时间没到
                    continue;
                }
                logger.info("开始发送异常数据提醒，当前时间：{} , 异常数据提醒时间：{}", now.toString(), alertTime.toString());
                List<String> unAlertPersonList = Optional.ofNullable(group.getUnAlertPersonList())
                        .orElse(Collections.emptyList());
                for (String person : group.getTrueParticipantList()) {
                    if (!unAlertPersonList.isEmpty() && unAlertPersonList.contains(person)) {
                        if (logger.isDebugEnabled()) {
                            logger.debug("人员在无需提醒名单中 {}", person);
                        }
                        continue;
                    }
                    WoGroupShift woGroupShift = business.getAttendanceV2ManagerFactory()
                            .getGroupShiftByPersonDate(person, today);
                    AttendanceV2Shift shift = woGroupShift.getShift();
                    if (shift == null) { // 没有班次对象 不需要发送消息
                        continue;
                    }
                    // send exception message alert to person
                    sendExceptionMsgAlertNew(emc, group.getExceptionAlertDateNumber(), person);
                }
                // 更新配置 today 表示已经发送过提醒
                group.setExceptionAlertDate(today);
                emc.beginTransaction(AttendanceV2Group.class);
                emc.persist(group, CheckPersistType.all);
                emc.commit();
            }
        } catch (Exception e) {
            logger.error(e);
        }
    }
    /**
     * 发送异常数据提醒
     */
    private void sendExceptionMsgAlertNew(EntityManagerContainer emc, Integer dateNumber, String person) {
        try {
            Business business = new Business(emc);
            if (dateNumber == null || dateNumber < 0 ) {
                dateNumber = 1; // 默认提醒前一天的异常数据
            }
            Date yesterday;
            if (dateNumber == 0) {
                yesterday = new Date();
            } else {
                yesterday = DateTools.addDay(new Date(), -(dateNumber));
            }
            String yesterdayString = DateTools.format(yesterday, DateTools.format_yyyyMMdd);
            List<AttendanceV2AppealInfo> list = business.getAttendanceV2ManagerFactory().listAppealInfoWithRecordDateStringAndPerson(yesterdayString, person);
            if (list == null || list.isEmpty()) {
                return;
            }
            String title = "您有" + list.size() + "条异常打卡数据产生，请及时处理！";
            MessageConnector.send(MessageConnector.TYPE_ATTENDANCE_CHECK_IN_EXCEPTION, title, person, list.get(0));
            if (logger.isDebugEnabled()) {
                logger.debug("发送异常数据提醒消息，person: {}", person);
            }
        } catch (Exception e) {
            logger.error(e);
        }
    }

//    /**
//     * 异常数据提醒
//     *
//     * @param emc
//     */
//    private void exceptionMsgAlert(EntityManagerContainer emc, AttendanceV2Config config) {
//        try {
//            // 异常消息提醒
//            if (!BooleanUtils.isTrue(config.getAppealEnable()) || !BooleanUtils.isTrue(config.getExceptionAlertEnable())) {
//                return;
//            }
//            String date = config.getExceptionAlertDate();
//            String time = config.getExceptionAlertTime();
//            if (StringUtils.isEmpty(time)) {
//                time = "09:30"; // 默认 9 点半 执行
//            }
//            Date now = new Date();
//            String today = DateTools.format(now, DateTools.format_yyyyMMdd);
//            Date alertTime = DateTools.parse(today + " " + time, DateTools.format_yyyyMMddHHmm);
//            if (today.equals(date) || alertTime.after(now)) { // 今天已经提醒过了 或者 时间没到
//                return;
//            }
//            logger.info("开始发送异常数据提醒，当前时间：{} , 异常数据提醒时间：{}", now.toString(), alertTime.toString());
//            sendExceptionMsgAlert(emc, config);
//            // 更新配置 today 表示已经发送过提醒
//            config.setExceptionAlertDate(today);
//            emc.beginTransaction(AttendanceV2Config.class);
//            emc.persist(config, CheckPersistType.all);
//            emc.commit();
//        } catch (Exception e) {
//            logger.error(e);
//        }
//    }
//
//
//    /**
//     * 发送异常数据提醒
//     */
//    private void sendExceptionMsgAlert(EntityManagerContainer emc, AttendanceV2Config config) {
//        try {
//            Business business = new Business(emc);
//            //
//            Integer dateNumber = config.getExceptionAlertDateNumber();
//            if (dateNumber == null || dateNumber < 0 ) {
//                dateNumber = 1; // 默认提醒前一天的异常数据
//            }
//            Date yesterday;
//            if (dateNumber == 0) {
//                yesterday = new Date();
//            } else {
//                yesterday = DateTools.addDay(new Date(), -(dateNumber));
//            }
//            String yesterdayString = DateTools.format(yesterday, DateTools.format_yyyyMMdd);
//            List<AttendanceV2AppealInfo> list = business.getAttendanceV2ManagerFactory().listAppealInfoWithRecordDateString(yesterdayString);
//            if (list == null || list.isEmpty()) {
//                return;
//            }
//            Map<String, List<AttendanceV2AppealInfo>> map = list.stream().collect(Collectors.groupingBy(AttendanceV2AppealInfo::getUserId));
//            for (Map.Entry<String, List<AttendanceV2AppealInfo>> entry : map.entrySet()) {
//                List<AttendanceV2AppealInfo> appealInfoList = entry.getValue();
//                if (appealInfoList != null && !appealInfoList.isEmpty()) {
//                    String title = "您有" + appealInfoList.size() + "条异常打卡数据产生，请及时处理！";
//                    MessageConnector.send(MessageConnector.TYPE_ATTENDANCE_CHECK_IN_EXCEPTION, title, entry.getKey(), appealInfoList.get(0));
//                    if (logger.isDebugEnabled()) {
//                        logger.debug("发送异常数据提醒消息，person: {}", entry.getKey());
//                    }
//                }
//            }
//
//        } catch (Exception e) {
//            logger.error(e);
//        }
//    }
}
