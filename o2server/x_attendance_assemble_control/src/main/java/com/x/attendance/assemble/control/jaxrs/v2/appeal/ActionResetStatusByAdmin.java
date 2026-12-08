package com.x.attendance.assemble.control.jaxrs.v2.appeal;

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
import com.x.base.core.project.exception.ExceptionAccessDenied;
import com.x.base.core.project.gson.XGsonBuilder;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WrapBoolean;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;
import org.apache.commons.lang3.StringUtils;

/**
 * 因为管理员 通过 ActionUpdateStatusByAdmin 修改后 后悔了 要还原数据。。。。。。
 * 
 */
public class ActionResetStatusByAdmin extends BaseAction {

  private static final Logger LOGGER = LoggerFactory.getLogger(ActionResetStatusByAdmin.class);

  ActionResult<Wo> execute(EffectivePerson person, String id) throws Exception {
    if (StringUtils.isEmpty(id)) {
      throw new ExceptionEmptyParameter("id");
    }
    try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
      Business business = new Business(emc);
      if (!business.isManager(person)) {
        throw new ExceptionAccessDenied(person);
      }
      AttendanceV2AppealInfo info = emc.find(id, AttendanceV2AppealInfo.class);
      if (info == null) {
        throw new ExceptionNotExistObject("数据不存在，" + id);
      }
      AttendanceV2CheckInRecord history = null;
      if (StringUtils.isNoneBlank( info.getLastChangeRecord() )) {
        history = XGsonBuilder.instance().fromJson(info.getLastChangeRecord(), AttendanceV2CheckInRecord.class);
      }
      emc.beginTransaction(AttendanceV2AppealInfo.class);
      info.setStatus(info.getLastChangeStatus() == null ? AttendanceV2AppealInfo.status_TYPE_INIT : info.getLastChangeStatus()); // 还原
      info.setUpdateStatusAdminPerson(person.getDistinguishedName()); // 处理人
      if (history != null) {
        info.setRecordDate(history.getRecordDate());
      }
      emc.check(info, CheckPersistType.all);
      emc.commit();

      AttendanceV2CheckInRecord record = emc.find(info.getRecordId(), AttendanceV2CheckInRecord.class);
      if (record != null && history != null) {
        // 还原
        emc.beginTransaction(AttendanceV2CheckInRecord.class);
        record.setCheckInResult(history.getCheckInResult());
        record.setRecordDate(history.getRecordDate());
        record.setAppealId(info.getId()); // 回填 id
        record.setDescription(history.getDescription()); // 描述
        emc.check(record, CheckPersistType.all);
        emc.commit();
        // 还原成功后，重新生成对应的数据
        LOGGER.info("管理员还原处理成功，重新发起考勤数据生成，Date：{} person: {}", record.getRecordDateString(), record.getUserId());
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
}
