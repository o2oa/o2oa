package com.x.attendance.assemble.control.jaxrs.v2;

import com.x.attendance.assemble.control.Business;
import com.x.attendance.assemble.control.jaxrs.v2.my.ActionMyControl;
import com.x.base.core.project.http.EffectivePerson;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AttendanceExportScope {

    private AttendanceExportScope() {
    }

    public static void restrict(EffectivePerson person, Business business, List<String> users) throws Exception {
        ActionMyControl.Wo controls = new ActionMyControl().execute(person).getData();
        if (Boolean.TRUE.equals(controls.getAdmin())) {
            return;
        }
        if (!Boolean.TRUE.equals(controls.getReadAdmin()) || controls.getUnitDutyList() == null) {
            throw new ExceptionWithMessage("没有考勤数据导出权限！");
        }

        List<String> scopedUsers = new ArrayList<>();
        Set<String> units = new HashSet<>();
        for (ActionMyControl.WoUnitDuty duty : controls.getUnitDutyList()) {
            if (duty.getWoUnit() != null && units.add(duty.getWoUnit().getDistinguishedName())) {
                AttendanceV2Helper.analysisFilterToPersonList(scopedUsers, duty.getWoUnit().getDistinguishedName(),
                        business, true);
            }
        }
        users.retainAll(new HashSet<>(scopedUsers));
        if (users.isEmpty()) {
            throw new ExceptionWithMessage("当前查询条件没有找到可导出的人员！");
        }
    }
}
