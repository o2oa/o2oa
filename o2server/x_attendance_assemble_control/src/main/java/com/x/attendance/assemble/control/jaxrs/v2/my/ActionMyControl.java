package com.x.attendance.assemble.control.jaxrs.v2.my;

import com.x.attendance.entity.v2.AttendanceV2Config;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;


import com.x.attendance.assemble.control.Business;
import com.x.attendance.assemble.control.ThisApplication;
import com.x.base.core.container.EntityManagerContainer;
import com.x.base.core.container.factory.EntityManagerContainerFactory;
import com.x.base.core.project.x_organization_assemble_control;
import com.x.base.core.project.annotation.FieldDescribe;
import com.x.base.core.project.gson.GsonPropertyObject;
import com.x.base.core.project.http.ActionResult;
import com.x.base.core.project.http.EffectivePerson;
import com.x.base.core.project.organization.Identity;
import com.x.base.core.project.organization.Person;
import com.x.base.core.project.organization.Unit;
import com.x.base.core.project.tools.DefaultCharset;
import org.apache.commons.lang3.StringUtils;

public class ActionMyControl extends BaseAction {

    public ActionResult<Wo> execute(EffectivePerson person) throws Exception {
        ActionResult<Wo> result = new ActionResult<>();
        Wo wo = new Wo();
        try (EntityManagerContainer emc = EntityManagerContainerFactory.instance().create()) {
            Business business = new Business(emc);
            if (business.isManager(person)) { // 管理员直接返回 不需要查询个人信息
                wo.setAdmin(true);
                result.setData(wo);
                return result;
            }
            AttendanceV2Config config = this.getConfig(emc);
            // 查询个人信息 判断是否有[对应配置的]职务
            String encodePerson = URLEncoder.encode(person.getDistinguishedName(),
                    DefaultCharset.name);
            WoPerson p = ThisApplication.context().applications()
                    .getQuery(x_organization_assemble_control.class, "person/" + encodePerson)
                    .getData(WoPerson.class);
            // 已配置的职务
            List<String> dutyNameList = config.getProperties().getStatisticUnitDutyNameList();
            if (dutyNameList != null && !dutyNameList.isEmpty()) {
                if (p != null && p.getWoIdentityList() != null && !p.getWoIdentityList()
                        .isEmpty()) {
                    List<WoUnitDuty> woUnitDutyList = new ArrayList<>();
                    for (WoIdentity identity : p.getWoIdentityList()) {
                        if (identity.getWoUnitDutyList() != null && !identity.getWoUnitDutyList()
                                .isEmpty()) {
                            woUnitDutyList.addAll(identity.getWoUnitDutyList().stream()
                                    .filter((d) -> dutyNameList.contains(d.getName())
                                                   || dutyNameList.contains(
                                            d.getDistinguishedName()))
                                    .collect(Collectors.toList()));
                        }
                    }
                    if (!woUnitDutyList.isEmpty()) {
                        wo.setReadAdmin(true);
                        wo.setUnitDutyList(woUnitDutyList);
                    }
                }
            }
            // 已配置 考勤组管理员职务
            if (StringUtils.isNotEmpty(config.getProperties().getAttendanceGroupDutyManager())) {
                if (p != null && p.getWoIdentityList() != null && !p.getWoIdentityList()
                        .isEmpty()) {
                    List<WoUnitDuty> groupUnitDutyList = new ArrayList<>();
                    for (WoIdentity identity : p.getWoIdentityList()) {
                        if (identity.getWoUnitDutyList() != null && !identity.getWoUnitDutyList()
                                .isEmpty()) {
                            groupUnitDutyList.addAll(identity.getWoUnitDutyList().stream()
                                    .filter((d) ->
                                            config.getProperties().getAttendanceGroupDutyManager()
                                                    .equals(d.getName()) || config.getProperties()
                                                    .getAttendanceGroupDutyManager()
                                                    .equals(d.getDistinguishedName()))
                                    .collect(Collectors.toList()));
                        }
                    }
                    if (!groupUnitDutyList.isEmpty()) {
                        wo.setGroupUnitDutyList(groupUnitDutyList);
                    }
                }
            }
            result.setData(wo);
            return result;
        }
    }

    private AttendanceV2Config getConfig(EntityManagerContainer emc) throws Exception {
        List<AttendanceV2Config> list = emc.listAll(AttendanceV2Config.class);
        AttendanceV2Config config;
        if (list != null && !list.isEmpty()) {
            config = list.get(0);
        } else {
            config = new AttendanceV2Config();
        }
        return config;
    }

    public static class Wo extends GsonPropertyObject {

        private static final long serialVersionUID = 6260606941234950656L;
        @FieldDescribe("是否管理员或考勤管理员")
        private Boolean admin;
        @FieldDescribe("是否有[考勤管理员]职务")
        private Boolean readAdmin;
        @FieldDescribe("考勤管理员职务列表")
        private List<WoUnitDuty> unitDutyList;
        @FieldDescribe("考勤组管理员职务对象")
        private List<WoUnitDuty> groupUnitDutyList;


        public List<WoUnitDuty> getGroupUnitDutyList() {
            return groupUnitDutyList;
        }

        public void setGroupUnitDutyList(
                List<WoUnitDuty> groupUnitDutyList) {
            this.groupUnitDutyList = groupUnitDutyList;
        }

        public Boolean getAdmin() {
            return admin;
        }

        public void setAdmin(Boolean admin) {
            this.admin = admin;
        }

        public Boolean getReadAdmin() {
            return readAdmin;
        }

        public void setReadAdmin(Boolean readAdmin) {
            this.readAdmin = readAdmin;
        }

        public List<WoUnitDuty> getUnitDutyList() {
            return unitDutyList;
        }

        public void setUnitDutyList(List<WoUnitDuty> unitDutyList) {
            this.unitDutyList = unitDutyList;
        }


    }

    public static class WoUnit extends Unit {

        private static final long serialVersionUID = 5521625368318946265L;


    }

    public static class WoUnitDuty extends GsonPropertyObject {

        private static final long serialVersionUID = 8887183560643765452L;


        @FieldDescribe("职务名称")
        private String name;
        @FieldDescribe("唯一标识")
        private String unique;
        @FieldDescribe("识别名")
        private String distinguishedName;

        @FieldDescribe("组织对象")
        private WoUnit woUnit;


        public WoUnit getWoUnit() {
            return woUnit;
        }

        public void setWoUnit(WoUnit woUnit) {
            this.woUnit = woUnit;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getUnique() {
            return unique;
        }

        public void setUnique(String unique) {
            this.unique = unique;
        }

        public String getDistinguishedName() {
            return distinguishedName;
        }

        public void setDistinguishedName(String distinguishedName) {
            this.distinguishedName = distinguishedName;
        }


    }

    public static class WoIdentity extends Identity {

        private static final long serialVersionUID = -6779245805216952773L;


        @FieldDescribe("组织对象")
        private WoUnit woUnit;

        @FieldDescribe("组织职务对象")
        private List<WoUnitDuty> woUnitDutyList;

        public WoUnit getWoUnit() {
            return woUnit;
        }

        public void setWoUnit(WoUnit woUnit) {
            this.woUnit = woUnit;
        }

        public List<WoUnitDuty> getWoUnitDutyList() {
            return woUnitDutyList;
        }

        public void setWoUnitDutyList(List<WoUnitDuty> woUnitDutyList) {
            this.woUnitDutyList = woUnitDutyList;
        }

    }

    public static class WoPerson extends Person {

        private static final long serialVersionUID = -6787590791993664117L;

        @FieldDescribe("身份对象")
        private List<WoIdentity> woIdentityList;

        public List<WoIdentity> getWoIdentityList() {
            return woIdentityList;
        }

        public void setWoIdentityList(List<WoIdentity> woIdentityList) {
            this.woIdentityList = woIdentityList;
        }

    }
}
