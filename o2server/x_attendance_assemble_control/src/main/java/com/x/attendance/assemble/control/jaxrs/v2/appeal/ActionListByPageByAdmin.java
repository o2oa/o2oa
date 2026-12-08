package com.x.attendance.assemble.control.jaxrs.v2.appeal;

import com.google.gson.JsonElement;
import com.x.attendance.assemble.control.Business;
import com.x.attendance.assemble.control.jaxrs.v2.AttendanceExportScope;
import com.x.attendance.assemble.control.jaxrs.v2.AttendanceV2Helper;
import com.x.attendance.assemble.control.jaxrs.v2.ExceptionWithMessage;
import com.x.attendance.entity.v2.AttendanceV2AppealInfo;
import com.x.attendance.entity.v2.AttendanceV2CheckInRecord;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.entity.JpaObject;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.bean.WrapCopier;
import com.x.base.core.project.bean.WrapCopierFactory;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.logger.Logger;
import com.x.base.core.project.logger.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class ActionListByPageByAdmin extends BaseAction {


    private static final Logger LOGGER = LoggerFactory.getLogger(ActionListByPageByAdmin.class);

    ActionResult<List<Wo>> execute(EffectivePerson person, Integer page, Integer size, JsonElement jsonElement) throws Exception {
        return query(person, page, size, jsonElement, false);
    }

    ActionResult<List<Wo>> executeExport(EffectivePerson person, JsonElement jsonElement) throws Exception {
        return query(person, null, null, jsonElement, true);
    }

    private ActionResult<List<Wo>> query(EffectivePerson person, Integer page, Integer size,
            JsonElement jsonElement, boolean export) throws Exception {
        try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
            ActionResult<List<Wo>> result = new ActionResult<>();
            Business business = new Business(emc);
//            if (!business.isManager(person)) {
//                throw new ExceptionAccessDenied(person);
//            }
            Integer adjustPage = export ? null : this.adjustPage(page);
            Integer adjustPageSize = export ? null : this.adjustSize(size);
            if (LOGGER.isDebugEnabled()) {
                LOGGER.debug("person {}, page: {}, size: {}", person.getDistinguishedName(), adjustPage, adjustPageSize);
            }
            AppealInfoWi wi = this.convertToWrapIn(jsonElement, AppealInfoWi.class);
            if (wi == null) {
                wi = new AppealInfoWi();
            }
            if (wi.getFilterList() != null && !wi.getFilterList().isEmpty()) {
                List<String> userList = new ArrayList<>();
                for (String f : wi.getFilterList()) {
                    AttendanceV2Helper.analysisFilterToPersonList(userList, f, business, wi.getRecursive());
                }
                userList = new ArrayList<>(new LinkedHashSet<>(userList));
                if (userList.isEmpty()) {
                    throw new ExceptionWithMessage("当前查询条件没有找到人员信息！");
                }
                wi.setUsers(userList);
            }
            if (export) {
                if (wi.getFilterList() == null || wi.getFilterList().isEmpty()) {
                    throw new ExceptionWithMessage("请选择查询人员或组织！");
                }
                // not now
//                AttendanceExportScope.restrict(person, business, wi.getUsers());
            }
            List<AttendanceV2AppealInfo> list = business.getAttendanceV2ManagerFactory().listAppealInfoByPage(adjustPage, adjustPageSize, wi);
            List< Wo> wos =   Wo.copier.copy(list);
            if (wos != null && !wos.isEmpty()) {
                for ( Wo detail : wos) {
                    AttendanceV2CheckInRecord record = emc.find(detail.getRecordId(), AttendanceV2CheckInRecord.class);
                    if (record != null) {
                        detail.setRecord(record);
                    }
                }
            }
            result.setData(wos);
            if (!export) {
                result.setCount(business.getAttendanceV2ManagerFactory().appealCount(wi.getUsers(), wi.getStartDate(), wi.getEndDate()));
            }
            return result;
        }
    }

    public static class Wo extends AttendanceV2AppealInfo {
        private static final long serialVersionUID = 6142658857959870785L;
        
        static WrapCopier<AttendanceV2AppealInfo, Wo> copier = WrapCopierFactory.wo(AttendanceV2AppealInfo.class, Wo.class, null,
                JpaObject.FieldsInvisible);

        @FieldDescribe("打卡记录")
        private AttendanceV2CheckInRecord record;

        public AttendanceV2CheckInRecord getRecord() {
            return record;
        }

        public void setRecord(AttendanceV2CheckInRecord record) {
            this.record = record;
        }
    }

}
