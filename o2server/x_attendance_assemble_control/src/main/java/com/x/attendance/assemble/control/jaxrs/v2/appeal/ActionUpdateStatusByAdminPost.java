package com.x.attendance.assemble.control.jaxrs.v2.appeal;

import static org.apache.commons.lang3.time.DateUtils.isSameDay;

import com.google.gson.JsonElement;
import com.x.attendance.assemble.control.Business;
import com.x.attendance.assemble.control.ThisApplication;
import com.x.attendance.assemble.control.jaxrs.v2.ExceptionEmptyParameter;
import com.x.attendance.assemble.control.jaxrs.v2.ExceptionNotExistObject;
import com.x.attendance.assemble.control.schedule.v2.QueueAttendanceV2DetailModel;
import com.x.attendance.entity.v2.AttendanceV2AppealInfo;
import com.x.attendance.entity.v2.AttendanceV2CheckInRecord;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.entity.annotation.CheckPersistType;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.exception.ExceptionAccessDenied;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.gson.XGsonBuilder;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import com.x.base.core.project.tools.DateTools;
import java.util.Date;
import org.apache.commons.lang3.StringUtils;

/**
 * 管理员修改异常数据为正常
 * 
 */
public class ActionUpdateStatusByAdminPost extends BaseAction {

  private static final Logger LOGGER = LoggerFactory.getLogger(ActionUpdateStatusByAdminPost.class);

  ActionResult<Wo> execute(EffectivePerson person, JsonElement jsonElement) throws Exception {
    if (jsonElement == null) {
      throw new ExceptionEmptyParameter("id");
    }
    try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
      Wi wi = this.convertToWrapIn(jsonElement, Wi.class);
      if (StringUtils.isEmpty(wi.getAppealId())) {
        throw new ExceptionEmptyParameter("appealId");
      }
      Business business = new Business(emc);
      if (!business.isManager(person)) {
        throw new ExceptionAccessDenied(person);
      }
      AttendanceV2AppealInfo info = emc.find(wi.getAppealId(), AttendanceV2AppealInfo.class);
      if (info == null) {
        throw new ExceptionNotExistObject("数据不存在，" + wi.getAppealId());
      }
      AttendanceV2CheckInRecord record = emc.find(info.getRecordId(), AttendanceV2CheckInRecord.class);
      // 检查新旧两个时间是否在同一天，不是在同一天就是错误数据，不能更新
      if (wi.getCheckInTime() != null && !isSameDay(record.getRecordDate(), wi.getCheckInTime())) {
          throw new ExceptionEmptyParameter("checkInTime");
      }

      emc.beginTransaction(AttendanceV2AppealInfo.class);
      // 保存历史状态
      info.setLastChangeStatus(info.getStatus());
      if (record != null) {
        info.setLastChangeRecord(XGsonBuilder.instance().toJson(record)); // 保存历史数据，方便后续还原
      }
      // 正式修改
      if (wi.getCheckInTime() != null) {
        info.setRecordDate(wi.getCheckInTime());
      }
      info.setStatus(AttendanceV2AppealInfo.status_TYPE_END_BY_ADMIN); // 管理员处理
      info.setEndTime(DateTools.now());
      info.setUpdateStatusAdminPerson(person.getDistinguishedName()); // 处理人
      emc.check(info, CheckPersistType.all);
      emc.commit();
      if (record != null) {
        emc.beginTransaction(AttendanceV2CheckInRecord.class);
        if (wi.getCheckInTime() != null) {
          record.setRecordDate(wi.getCheckInTime());
        }
        record.setCheckInResult(AttendanceV2CheckInRecord.CHECKIN_RESULT_NORMAL); // 修改为正常
        record.setAppealId(info.getId()); // 回填 id
        record.setDescription("管理员处理！"); // 描述
        emc.check(record, CheckPersistType.all);
        emc.commit();
        // 申诉成功后，重新生成对应的数据
        LOGGER.info("管理员处理成功，重新发起考勤数据生成，Date：{} person: {}", record.getRecordDateString(), record.getUserId());
        ThisApplication.queueV2Detail
            .send(new QueueAttendanceV2DetailModel(record.getUserId(), record.getRecordDateString()));
      } else {
        LOGGER.warn("没有找到对应的打卡记录数据，" + info.getRecordId());
      }
    }
    ActionResult<Wo> result = new ActionResult<>();
    Wo wo = new Wo();
    wo.setValue(true);
    result.setData(wo);
    return result;
  }

  public static class Wo extends WrapBoolean {

  }

  public static class Wi extends GsonPropertyObject {

    @FieldDescribe("申诉ID")
    private String appealId;

    @FieldDescribe("打卡时间，为空就不更新")
    private Date checkInTime;


      public String getAppealId() {
          return appealId;
      }

      public void setAppealId(String appealId) {
          this.appealId = appealId;
      }

      public Date getCheckInTime() {
          return checkInTime;
      }

      public void setCheckInTime(Date checkInTime) {
          this.checkInTime = checkInTime;
      }
  }
}
