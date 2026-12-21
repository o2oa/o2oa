package com.x.attendance.assemble.control.jaxrs.v2.group;

import com.google.gson.JsonElement;
import com.x.attendance.assemble.control.Business;
import com.x.attendance.assemble.control.jaxrs.v2.AttendanceV2Helper;
import com.x.attendance.assemble.control.jaxrs.v2.ExceptionEmptyParameter;
import com.x.attendance.assemble.control.jaxrs.v2.ExceptionNotExistObject;
import com.x.attendance.assemble.control.jaxrs.v2.ExceptionParticipateConflict;
import com.x.attendance.assemble.control.jaxrs.v2.ExceptionWithMessage;
import com.x.attendance.entity.v2.AttendanceV2Group;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.entity.annotation.CheckPersistType;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.exception.ExceptionAccessDenied;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.jaxrs.WoId;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ActionAssignPerson extends BaseAction {

    ActionResult<Wo> execute(EffectivePerson effectivePerson, String groupId, JsonElement jsonElement) throws Exception {
        try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
            Business business = new Business(emc);
//            if (!business.isManager(effectivePerson)) {
//                throw new ExceptionAccessDenied(effectivePerson);
//            }
            Wi wi = convertToWrapIn(jsonElement, Wi.class);
            if (wi == null || StringUtils.isBlank(wi.getPerson())) {
                throw new ExceptionEmptyParameter("人员DN");
            }
            String person = business.organization().person().get(wi.getPerson());
            if (StringUtils.isBlank(person) || !person.equals(wi.getPerson())) {
                throw new ExceptionNotExistObject(wi.getPerson());
            }
            AttendanceV2Group target = emc.find(groupId, AttendanceV2Group.class);
            if (target == null) {
                throw new ExceptionNotExistObject(groupId + "考勤组");
            }
            if (Integer.valueOf(AttendanceV2Group.status_auto).equals(target.getStatus())) {
                throw new ExceptionWithMessage("不能分配人员到草稿考勤组。");
            }
            for (AttendanceV2Group group : emc.listAll(AttendanceV2Group.class)) {
                if (!groupId.equals(group.getId()) && !Integer.valueOf(AttendanceV2Group.status_auto).equals(group.getStatus())
                        && AttendanceV2Helper.groupMembers(group.getTrueParticipantList(), group.getUnParticipateList()).contains(person)) {
                    throw new ExceptionParticipateConflict(Collections.singletonList(person));
                }
            }
            if (target.getUnParticipateList() != null && target.getUnParticipateList().contains(person)) {
                throw new ExceptionWithMessage("该人员已在本组，当前为免打卡成员。");
            }
            if (target.getTrueParticipantList() == null || !target.getTrueParticipantList().contains(person)) {
                List<String> configured = new ArrayList<>();
                if (target.getParticipateList() != null) {
                    configured.addAll(target.getParticipateList());
                }
                if (!configured.contains(person)) {
                    configured.add(person);
                }
                List<String> required = AttendanceV2Helper.calTruePersonFromMixList(emc, business, groupId,
                        configured, target.getUnParticipateList());
                emc.beginTransaction(AttendanceV2Group.class);
                target.setTrueParticipantList(required);
                target.setParticipateList(configured);
                target.setOperator(effectivePerson.getDistinguishedName());
                emc.persist(target, CheckPersistType.all);
                emc.commit();
            }
            Wo wo = new Wo();
            wo.setId(groupId);
            ActionResult<Wo> result = new ActionResult<>();
            result.setData(wo);
            return result;
        }
    }

    public static class Wi extends GsonPropertyObject {
        @FieldDescribe("人员DN")
        private String person;

        public String getPerson() { return person; }
        public void setPerson(String person) { this.person = person; }
    }

    public static class Wo extends WoId {
    }
}
