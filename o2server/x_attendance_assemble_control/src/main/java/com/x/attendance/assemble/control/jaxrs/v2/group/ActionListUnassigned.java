package com.x.attendance.assemble.control.jaxrs.v2.group;

import com.google.gson.JsonElement;
import com.x.attendance.assemble.control.Business;
import com.x.attendance.assemble.control.jaxrs.v2.AttendanceV2Helper;
import com.x.attendance.entity.v2.AttendanceV2Group;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.exception.ExceptionAccessDenied;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.organization.OrganizationDefinition;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public class ActionListUnassigned extends BaseAction {

    ActionResult<List<Wo>> execute(EffectivePerson effectivePerson, JsonElement jsonElement) throws Exception {
        try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
            Business business = new Business(emc);
            Wi wi = convertToWrapIn(jsonElement, Wi.class);
            boolean isManager = business.isManager(effectivePerson);
            if(!isManager && (wi == null || wi.getBelongs() == null || wi.getBelongs().isEmpty())){
                throw new ExceptionAccessDenied(effectivePerson.getName(), "您不是管理员.");
            }
            List<String> candidates = new ArrayList<>();
            if (wi == null || wi.getBelongs() == null || wi.getBelongs().isEmpty()) {
                candidates.addAll(business.organization().person().listAll());
            } else {
                List<String> belongs = wi.getBelongs();
                for (int i = 0; i < belongs.size(); i++) {
                    AttendanceV2Helper.analysisFilterToPersonList(candidates, belongs.get(i), business, wi.getRecursive());
                }
            }
            Set<String> assigned = new HashSet<>();
            for (AttendanceV2Group group : emc.listAll(AttendanceV2Group.class)) {
                if (!Integer.valueOf(AttendanceV2Group.status_auto).equals(group.getStatus())) {
                    assigned.addAll(AttendanceV2Helper.groupMembers(group.getTrueParticipantList(), group.getUnParticipateList()));
                }
            }
            List<Wo> rows = new ArrayList<>();
            for (String person : new TreeSet<>(candidates)) {
                if (!assigned.contains(person)) {
                    Wo wo = new Wo();
                    wo.setPerson(person);
                    wo.setName(OrganizationDefinition.name(person));
                    rows.add(wo);
                }
            }
            ActionResult<List<Wo>> result = new ActionResult<>();
            result.setData(rows);
            result.setCount((long) rows.size());
            return result;
        }
    }

    public static class Wi extends GsonPropertyObject {

        @FieldDescribe("所属组织DN, 留空查询全部人员")
        private List<String> belongs;
        @FieldDescribe("查询组织时是否包含下级，默认包含")
        private Boolean recursive;

        public List<String> getBelongs() {
            return belongs;
        }

        public void setBelongs(List<String> belongs) {
            this.belongs = belongs;
        }

        public Boolean getRecursive() { return recursive; }
        public void setRecursive(Boolean recursive) { this.recursive = recursive; }
    }

    public static class Wo extends GsonPropertyObject {
        @FieldDescribe("人员DN")
        private String person;
        @FieldDescribe("姓名")
        private String name;

        public String getPerson() { return person; }
        public void setPerson(String person) { this.person = person; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
}
