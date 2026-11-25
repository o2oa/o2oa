package com.x.attendance.assemble.control.factory.v2;

import com.x.attendance.assemble.control.AbstractFactory;
import com.x.attendance.assemble.control.Business;
import com.x.attendance.assemble.control.ThisApplication;
import com.x.attendance.assemble.control.jaxrs.v2.WoGroupShift;
import com.x.attendance.assemble.control.jaxrs.v2.appeal.AppealInfoWi;
import com.x.attendance.assemble.control.jaxrs.v2.leavemanager.model.AttendanceV2LeaveRequestEnums.LeaveRequestStatusEnum;
import com.x.attendance.entity.v2.*;
import com.x.base.core.entity.JpaObject;
import com.x.base.core.project.x_attendance_assemble_control;
import com.x.base.core.project.cache.Cache;
import com.x.base.core.project.cache.CacheManager;
import com.x.base.core.project.tools.DefaultCharset;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;

import javax.persistence.EntityManager;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

import java.net.URLEncoder;
import java.util.Date;
import java.util.List;
import java.util.Optional;

/**
 * Created by fancyLou on 2023/1/31.
 * Copyright © 2023 O2. All rights reserved.
 */
public class AttendanceV2ManagerFactory extends AbstractFactory {

    protected Cache.CacheCategory cacheCategory;

    public AttendanceV2ManagerFactory(Business business) throws Exception {
        super(business);
    }


    /**
     * 查询组织下级单位列表
     * @param belongs
     * @param business
     * @return
     * @throws Exception
     */
    public List<String> belongOrgs(List<String> belongs, Business business) throws Exception {
        List<String> unitDNList = new ArrayList<>();
        if (belongs != null && !belongs.isEmpty()) {
            for (String belongOrg : belongs) {
                List<String> list = business.organization().unit()
                        .listWithUnitSubNested(belongOrg);
                if (list != null &&  !list.isEmpty()) {
                    unitDNList.addAll(list);
                }
                unitDNList.add(belongOrg);
            }
        }
        // 去重复
        HashSet<String> peopleSet = new HashSet<>(unitDNList);
        return new ArrayList<>(peopleSet);
    }

    /**
     * 内部请求 获取用户某一天的考勤组班次情况
     * 
     * @param person 人员 dn
     * @param date   yyyy-MM-dd
     * @return
     * @throws Exception
     */
    public WoGroupShift getGroupShiftByPersonDate(String person, String date) throws Exception {
        String encodePerson = URLEncoder.encode(person, DefaultCharset.name);
        return ThisApplication.context().applications()
                .getQuery(x_attendance_assemble_control.class, "v2/group/person/" + encodePerson + "/date/" + date)
                .getData(WoGroupShift.class);
    }

    /**
     * 缓存对象
     * 
     * @param <T>
     * @param flag
     * @param clz
     * @return
     * @throws Exception
     */
    public <T extends JpaObject> T pick(String flag, Class<T> clz) throws Exception {
        Cache.CacheCategory cacheCategory = new Cache.CacheCategory(clz);
        T t = null;
        Cache.CacheKey cacheKey = new Cache.CacheKey(this.getClass(), flag);
        Optional<?> optional = CacheManager.get(cacheCategory, cacheKey);
        if (optional.isPresent()) {
            if (null != optional.get()) {
                t = (T) optional.get();
            }
        } else {
            t = this.entityManagerContainer().flag(flag, clz);
            if (t != null) {
                this.entityManagerContainer().get(clz).detach(t);
                CacheManager.put(cacheCategory, cacheKey, t);
            }
        }
        return t;
    }

    /**
     * 查询考勤组列表
     * 分页查询需要
     * 
     * @param adjustPage
     * @param adjustPageSize
     * @param belongOrgs    所属组织
     * @param name           可以为空
     * @return
     * @throws Exception
     */
    public List<AttendanceV2Group> listGroupWithNameByPage(Integer adjustPage,
            Integer adjustPageSize, List<String> belongOrgs, String name) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Group.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2Group> cq = cb.createQuery(AttendanceV2Group.class);
        Root<AttendanceV2Group> root = cq.from(AttendanceV2Group.class);
        Predicate p = cb.conjunction();
        if (StringUtils.isNotEmpty(name)) {
            p = cb.and(p, cb.like(root.get(AttendanceV2Group_.groupName), "%" + name + "%"));
        }
        if (belongOrgs !=null && !belongOrgs.isEmpty()) {
            p = cb.and(p,  root.get(AttendanceV2Group_.belongOrgDn).in(belongOrgs));
        }
        cq.select(root).where(p).orderBy(cb.desc(root.get(AttendanceV2Group_.createTime)));
        return em.createQuery(cq).setFirstResult((adjustPage - 1) * adjustPageSize).setMaxResults(adjustPageSize)
                .getResultList();
    }

    /**
     * 查询考勤组总数
     * 分页查询需要
     * 
     * @param name        可以为空
     * @param belongOrgs    所属组织
     * @return
     * @throws Exception
     */
    public Long groupCountWithName(List<String> belongOrgs, String name) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Group.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<AttendanceV2Group> root = cq.from(AttendanceV2Group.class);
        Predicate p = cb.conjunction();
        if (StringUtils.isNotEmpty(name)) {
            p = cb.and(p, cb.like(root.get(AttendanceV2Group_.groupName), "%" + name + "%"));
        }
        if (belongOrgs !=null && !belongOrgs.isEmpty()) {
            p = cb.and(p,  root.get(AttendanceV2Group_.belongOrgDn).in(belongOrgs));
        }
        return em.createQuery(cq.select(cb.count(root)).where(p)).getSingleResult();
    }

    /**
     * 查询班次列表
     * 分页查询需要
     * 
     * @param adjustPage
     * @param adjustPageSize
     * @param name           可以为空
     * @return
     * @throws Exception
     */
    public List<AttendanceV2Shift> listShiftWithNameByPage(Integer adjustPage,
            Integer adjustPageSize, String name, List<String> belongOrgs) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Shift.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2Shift> cq = cb.createQuery(AttendanceV2Shift.class);
        Root<AttendanceV2Shift> root = cq.from(AttendanceV2Shift.class);
        Predicate p = cb.conjunction();
        if (StringUtils.isNotEmpty(name)) {
             p = cb.and(p, cb.like(root.get(AttendanceV2Shift_.shiftName), "%" + name + "%"));
        }
        if (belongOrgs != null && !belongOrgs.isEmpty()) {
            p = cb.and(p, root.get(AttendanceV2Shift_.belongOrgDn).in(belongOrgs));
        }
        cq.select(root).where(p).orderBy(cb.desc(root.get(AttendanceV2Shift_.createTime)));
        return em.createQuery(cq).setFirstResult((adjustPage - 1) * adjustPageSize).setMaxResults(adjustPageSize)
                .getResultList();
    }

    /**
     * 查询班次总数
     * 分页查询需要
     * 
     * @param name 可以为空
     * @return
     * @throws Exception
     */
    public Long shiftCountWithName(String name, List<String> belongOrgs) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Shift.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<AttendanceV2Shift> root = cq.from(AttendanceV2Shift.class);
        Predicate p = cb.conjunction();
        if (StringUtils.isNotEmpty(name)) {
            p = cb.and(p, cb.like(root.get(AttendanceV2Shift_.shiftName), "%" + name + "%"));
        }
        if (belongOrgs != null && !belongOrgs.isEmpty()) {
            p = cb.and(p, root.get(AttendanceV2Shift_.belongOrgDn).in(belongOrgs));
        }
        return em.createQuery(cq.select(cb.count(root)).where(p)).getSingleResult();
    }

    /**
     * 根据班次id，查询使用到这个班次的所有考勤组
     * 
     * @param shiftId
     * @return
     * @throws Exception
     */
    public List<AttendanceV2Group> listGroupWithShiftId(String shiftId) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Group.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2Group> cq = cb.createQuery(AttendanceV2Group.class);
        Root<AttendanceV2Group> root = cq.from(AttendanceV2Group.class);
        Predicate p = cb.equal(root.get(AttendanceV2Group_.shiftId), shiftId);
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 根据工作场所id，查询使用到这个工作场所的所有考勤组
     * 
     * @param workPlaceId
     * @return
     * @throws Exception
     */
    public List<AttendanceV2Group> listGroupWithWorkPlaceId(String workPlaceId) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Group.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2Group> cq = cb.createQuery(AttendanceV2Group.class);
        Root<AttendanceV2Group> root = cq.from(AttendanceV2Group.class);
        Predicate p = cb.isMember(workPlaceId, root.get(AttendanceV2Group_.workPlaceIdList));
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 查询用户所属的考勤组
     * 
     * @param person distinguishName
     * @return
     * @throws Exception
     */
    public List<AttendanceV2Group> listGroupWithPerson(String person) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Group.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2Group> cq = cb.createQuery(AttendanceV2Group.class);
        Root<AttendanceV2Group> root = cq.from(AttendanceV2Group.class);
        Predicate p = cb.isMember(person, root.get(AttendanceV2Group_.trueParticipantList));
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 查询用户是否是某个考勤组的协助管理员
     * @param person
     * @return
     * @throws Exception
     */
    public boolean isAssistAdmin(String person) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Group.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2Group> cq = cb.createQuery(AttendanceV2Group.class);
        Root<AttendanceV2Group> root = cq.from(AttendanceV2Group.class);
        Predicate p = cb.isMember(person, root.get(AttendanceV2Group_.assistAdminList));
        List<AttendanceV2Group> list = em.createQuery(cq.select(root).where(p)).getResultList();
        return (list != null && list.size() > 0) ;
    }

    /**
     * 查询打卡记录
     * 
     * @param person distinguishName
     * @param date   yyyy-MM-dd
     * @return
     * @throws Exception
     */
    public List<AttendanceV2CheckInRecord> listRecordWithPersonAndDate(String person, String date) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2CheckInRecord.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2CheckInRecord> cq = cb.createQuery(AttendanceV2CheckInRecord.class);
        Root<AttendanceV2CheckInRecord> root = cq.from(AttendanceV2CheckInRecord.class);
        Predicate p = cb.equal(root.get(AttendanceV2CheckInRecord_.userId), person);
        p = cb.and(p, cb.equal(root.get(AttendanceV2CheckInRecord_.recordDateString), date));
        return em
                .createQuery(cq.select(root).where(p).orderBy(cb.asc(root.get(AttendanceV2CheckInRecord_.recordDate))))
                .getResultList();
    }

    /**
     * 查询打卡记录
     * 分页查询需要
     * 
     * @param adjustPage
     * @param adjustPageSize
     * @param userId
     * @param startDate      Date
     * @param endDate        Date
     * @return
     * @throws Exception
     */
    public List<AttendanceV2CheckInRecord> listRecordByPage(Integer adjustPage,
            Integer adjustPageSize, String userId, Date startDate, Date endDate, String sourceType, String checkInResult,
                                                            String checkInType, Boolean fieldWork) throws Exception {
        return this.listRecordByPage(adjustPage, adjustPageSize, userId, null, startDate, endDate, sourceType,
                checkInResult, checkInType, fieldWork);
    }

    /**
     * 查询打卡记录
     * 分页查询需要
     *
     * @param adjustPage
     * @param adjustPageSize
     * @param userId
     * @param userList       过滤人员列表，可以为空
     * @param startDate      Date
     * @param endDate        Date
     * @return
     * @throws Exception
     */
    public List<AttendanceV2CheckInRecord> listRecordByPage(Integer adjustPage,
            Integer adjustPageSize, String userId, List<String> userList, Date startDate, Date endDate,
            String sourceType, String checkInResult, String checkInType, Boolean fieldWork) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2CheckInRecord.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2CheckInRecord> cq = cb.createQuery(AttendanceV2CheckInRecord.class);
        Root<AttendanceV2CheckInRecord> root = cq.from(AttendanceV2CheckInRecord.class);
        Predicate p = buildPredicate(cb, root, userId, userList, startDate, endDate, sourceType, checkInResult, checkInType,
                fieldWork);
        if (p == null) {
            cq.select(root).orderBy(cb.desc(root.get(AttendanceV2CheckInRecord_.recordDate)));
        } else {
            cq.select(root).where(p).orderBy(cb.desc(root.get(AttendanceV2CheckInRecord_.recordDate)));
        }
        return em.createQuery(cq).setFirstResult((adjustPage - 1) * adjustPageSize).setMaxResults(adjustPageSize)
                .getResultList();
    }

    /**
     * 查询打卡记录
     * 分页查询需要
     * 
     * @param userId    可以为空
     * @param startDate Date
     * @param endDate   Date
     * @return
     * @throws Exception
     */
    public Long recordCount(String userId, Date startDate, Date endDate, String sourceType, String checkInResult,
                            String checkInType, Boolean fieldWork) throws Exception {
        return this.recordCount(userId, null, startDate, endDate, sourceType, checkInResult, checkInType, fieldWork);
    }

    /**
     * 查询打卡记录
     * 分页查询需要
     *
     * @param userId    可以为空
     * @param userList  过滤人员列表，可以为空
     * @param startDate Date
     * @param endDate   Date
     * @return
     * @throws Exception
     */
    public Long recordCount(String userId, List<String> userList, Date startDate, Date endDate, String sourceType,
            String checkInResult, String checkInType, Boolean fieldWork) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2CheckInRecord.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<AttendanceV2CheckInRecord> root = cq.from(AttendanceV2CheckInRecord.class);
        Predicate p = buildPredicate(cb, root, userId, userList, startDate, endDate, sourceType, checkInResult, checkInType,
                fieldWork);
        if (p == null) {
            cq.select(cb.count(root));
        } else {
            cq.select(cb.count(root)).where(p);
        }
        return em.createQuery(cq).getSingleResult();
    }

    private Predicate buildPredicate(CriteriaBuilder cb, Root<AttendanceV2CheckInRecord> root, String userId, Date startDate, Date endDate,
                                     String sourceType, String checkInResult,
                                     String checkInType, Boolean fieldWork) {
        return this.buildPredicate(cb, root, userId, null, startDate, endDate, sourceType, checkInResult, checkInType,
                fieldWork);
    }

    private Predicate buildPredicate(CriteriaBuilder cb, Root<AttendanceV2CheckInRecord> root, String userId,
                                     List<String> userList, Date startDate, Date endDate,
                                     String sourceType, String checkInResult,
                                     String checkInType, Boolean fieldWork) {
        Predicate p = null;
        if (StringUtils.isNotEmpty(userId)) {
            p = cb.equal(root.get(AttendanceV2CheckInRecord_.userId), userId);
        }
        if (userList != null && !userList.isEmpty()) {
            if (p == null) {
                p = root.get(AttendanceV2CheckInRecord_.userId).in(userList);
            } else {
                p = cb.and(p, root.get(AttendanceV2CheckInRecord_.userId).in(userList));
            }
        }
        if (startDate != null && endDate != null) {
            if (p == null) {
                p = cb.between(root.get(AttendanceV2CheckInRecord_.recordDate), startDate, endDate);
            } else {
                p = cb.and(p, cb.between(root.get(AttendanceV2CheckInRecord_.recordDate), startDate, endDate));
            }
        }
        if (StringUtils.isNotEmpty(sourceType)) {
            if (p == null) {
                p = cb.equal(root.get(AttendanceV2CheckInRecord_.sourceType), sourceType);
            } else {
                p = cb.and(p, cb.equal(root.get(AttendanceV2CheckInRecord_.sourceType), sourceType));
            }
        }
        if (StringUtils.isNotEmpty(checkInResult)) {
            if (p == null) {
                p = cb.equal(root.get(AttendanceV2CheckInRecord_.checkInResult), checkInResult);
            } else {
                p = cb.and(p, cb.equal(root.get(AttendanceV2CheckInRecord_.checkInResult), checkInResult));
            }
        }
        if (StringUtils.isNotEmpty(checkInType)) {
            if (p == null) {
                p = cb.equal(root.get(AttendanceV2CheckInRecord_.checkInType), checkInType);
            } else {
                p = cb.and(p, cb.equal(root.get(AttendanceV2CheckInRecord_.checkInType), checkInType));
            }
        }
        if (fieldWork != null) {
            if (p == null) {
                p = cb.equal(root.get(AttendanceV2CheckInRecord_.fieldWork), fieldWork);
            } else {
                p = cb.and(p, cb.equal(root.get(AttendanceV2CheckInRecord_.fieldWork), fieldWork));
            }
        }
        return p;
    }

    /**
     * 根据人员和日期 查询考勤详细
     * 
     * @param person
     * @param date
     * @return
     * @throws Exception
     */
    public List<AttendanceV2Detail> listDetailWithPersonAndDate(String person, String date) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Detail.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2Detail> cq = cb.createQuery(AttendanceV2Detail.class);
        Root<AttendanceV2Detail> root = cq.from(AttendanceV2Detail.class);
        Predicate p = cb.equal(root.get(AttendanceV2Detail_.userId), person);
        p = cb.and(p, cb.equal(root.get(AttendanceV2Detail_.recordDateString), date));
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 根据人员和开始结束日期 查询考勤详细
     * 
     * @param person
     * @param startDate
     * @param endDate
     * @return
     * @throws Exception
     */
    public List<AttendanceV2Detail> listDetailWithPersonAndStartEndDate(String person, String startDate, String endDate)
            throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Detail.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2Detail> cq = cb.createQuery(AttendanceV2Detail.class);
        Root<AttendanceV2Detail> root = cq.from(AttendanceV2Detail.class);
        Predicate p = cb.equal(root.get(AttendanceV2Detail_.userId), person);
        p = cb.and(p, cb.lessThanOrEqualTo(root.get(AttendanceV2Detail_.recordDateString), endDate));
        p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2Detail_.recordDateString), startDate));
        cq.select(root).where(p).orderBy(cb.asc(root.get(AttendanceV2Detail_.recordDateString)));
        return em.createQuery(cq).getResultList();
    }

    /**
     * 查询考勤详细列表
     * 分页查询需要
     * 
     * @param adjustPage
     * @param adjustPageSize
     * @param userId         可以为空
     * @param startDate
     * @param endDate
     * @return
     * @throws Exception
     */
    public List<AttendanceV2Detail> listDetailByPage(Integer adjustPage,
            Integer adjustPageSize, String userId, String startDate, String endDate) throws Exception {
        return this.listDetailByPage(adjustPage, adjustPageSize, userId, null, startDate, endDate);
    }

    /**
     * 查询考勤详细列表
     * 分页查询需要
     *
     * @param adjustPage
     * @param adjustPageSize
     * @param userId         可以为空
     * @param userList       过滤人员列表，可以为空
     * @param startDate
     * @param endDate
     * @return
     * @throws Exception
     */
    public List<AttendanceV2Detail> listDetailByPage(Integer adjustPage,
            Integer adjustPageSize, String userId, List<String> userList, String startDate, String endDate)
            throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Detail.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2Detail> cq = cb.createQuery(AttendanceV2Detail.class);
        Root<AttendanceV2Detail> root = cq.from(AttendanceV2Detail.class);
        Predicate p = cb.lessThanOrEqualTo(root.get(AttendanceV2Detail_.recordDateString), endDate);
        p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2Detail_.recordDateString), startDate));
        if (StringUtils.isNotEmpty(userId)) {
            p = cb.and(p, cb.equal(root.get(AttendanceV2Detail_.userId), userId));
        }
        if (userList != null && !userList.isEmpty()) {
            p = cb.and(p, root.get(AttendanceV2Detail_.userId).in(userList));
        }
        cq.select(root).where(p).orderBy(cb.asc(root.get(AttendanceV2Detail_.createTime)));
        return em.createQuery(cq).setFirstResult((adjustPage - 1) * adjustPageSize).setMaxResults(adjustPageSize)
                .getResultList();
    }

    /**
     * 查询考勤组总数
     * 分页查询需要
     * 
     * @param userId    可以为空
     * @param startDate
     * @param endDate
     * @return
     * @throws Exception
     */
    public Long detailCount(String userId, String startDate, String endDate) throws Exception {
        return this.detailCount(userId, null, startDate, endDate);
    }

    /**
     * 查询考勤组总数
     * 分页查询需要
     *
     * @param userId    可以为空
     * @param userList  过滤人员列表，可以为空
     * @param startDate
     * @param endDate
     * @return
     * @throws Exception
     */
    public Long detailCount(String userId, List<String> userList, String startDate, String endDate) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2Detail.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<AttendanceV2Detail> root = cq.from(AttendanceV2Detail.class);
        Predicate p = cb.lessThanOrEqualTo(root.get(AttendanceV2Detail_.recordDateString), endDate);
        p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2Detail_.recordDateString), startDate));
        if (StringUtils.isNotEmpty(userId)) {
            p = cb.and(p, cb.equal(root.get(AttendanceV2Detail_.userId), userId));
        }
        if (userList != null && !userList.isEmpty()) {
            p = cb.and(p, root.get(AttendanceV2Detail_.userId).in(userList));
        }
        return em.createQuery(cq.select(cb.count(root)).where(p)).getSingleResult();
    }

    /**
     * 查询申诉记录 根据打卡记录的id
     * 
     * @param recordId 打卡记录的id
     * @return
     * @throws Exception
     */
    public List<AttendanceV2AppealInfo> listAppealInfoWithRecordId(String recordId) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2AppealInfo.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2AppealInfo> cq = cb.createQuery(AttendanceV2AppealInfo.class);
        Root<AttendanceV2AppealInfo> root = cq.from(AttendanceV2AppealInfo.class);
        Predicate p = cb.equal(root.get(AttendanceV2AppealInfo_.recordId), recordId);
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 查询申诉记录 根据日期查询出所有的申诉记录
     * 
     * @param recordDateString 日期
     * @return
     * @throws Exception
     */
    public List<AttendanceV2AppealInfo> listAppealInfoWithRecordDateString(String recordDateString) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2AppealInfo.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2AppealInfo> cq = cb.createQuery(AttendanceV2AppealInfo.class);
        Root<AttendanceV2AppealInfo> root = cq.from(AttendanceV2AppealInfo.class);
        Predicate p = cb.equal(root.get(AttendanceV2AppealInfo_.recordDateString), recordDateString);
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 查询申诉记录 根据日期和人员查询出所有的申诉记录
     *
     * @param recordDateString 日期
     * @return
     * @throws Exception
     */
    public List<AttendanceV2AppealInfo> listAppealInfoWithRecordDateStringAndPerson(String recordDateString, String person) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2AppealInfo.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2AppealInfo> cq = cb.createQuery(AttendanceV2AppealInfo.class);
        Root<AttendanceV2AppealInfo> root = cq.from(AttendanceV2AppealInfo.class);
        Predicate p = cb.equal(root.get(AttendanceV2AppealInfo_.recordDateString), recordDateString);
        p = cb.and(p, cb.equal(root.get(AttendanceV2AppealInfo_.userId), person));
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 查询指定人员指定日期范围和状态的申诉记录.
     *
     * @param person    人员 dn
     * @param startDate 开始日期 yyyy-MM-dd
     * @param endDate   结束日期 yyyy-MM-dd
     * @param statuses  申诉状态
     * @return
     * @throws Exception
     */
    public List<AttendanceV2AppealInfo> listAppealInfoByPersonDateAndStatus(String person, String startDate,
            String endDate, Integer... statuses) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2AppealInfo.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2AppealInfo> cq = cb.createQuery(AttendanceV2AppealInfo.class);
        Root<AttendanceV2AppealInfo> root = cq.from(AttendanceV2AppealInfo.class);
        Predicate p = cb.equal(root.get(AttendanceV2AppealInfo_.userId), person);
        p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), startDate));
        p = cb.and(p, cb.lessThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), endDate));
        if (statuses != null && statuses.length > 0) {
            p = cb.and(p, root.get(AttendanceV2AppealInfo_.status).in((Object[]) statuses));
        }
        cq.select(root).where(p).orderBy(cb.desc(root.get(AttendanceV2AppealInfo_.recordDate)));
        return em.createQuery(cq).getResultList();
    }

    /**
     * 查询申诉记录
     * 分页查询需要
     * startDate 和 endDate 必须同时有值
     * 
     * @param adjustPage
     * @param adjustPageSize
     * @return
     * @throws Exception
     */
    public List<AttendanceV2AppealInfo> listAppealInfoByPage(Integer adjustPage,
            Integer adjustPageSize, AppealInfoWi wi) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2AppealInfo.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2AppealInfo> cq = cb.createQuery(AttendanceV2AppealInfo.class);
        Root<AttendanceV2AppealInfo> root = cq.from(AttendanceV2AppealInfo.class);
        Predicate p = null;
        if (wi.getUsers() != null && !wi.getUsers().isEmpty()) {
            p = root.get(AttendanceV2AppealInfo_.userId).in(wi.getUsers());
            // p = cb.equal(root.get(AttendanceV2AppealInfo_.userId), userId);
        }
        if (StringUtils.isNotEmpty(wi.getStartDate()) && StringUtils.isNotEmpty(wi.getEndDate())) {
            if (p == null) {
                p = cb.lessThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), wi.getEndDate());
                p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), wi.getStartDate()));
            } else {
                p = cb.and(p, cb.lessThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), wi.getEndDate()));
                p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), wi.getStartDate()));
            }
        }
        if (StringUtils.isNotEmpty(wi.getRecordId())) {
            if (p == null) {
                p = cb.equal(root.get(AttendanceV2AppealInfo_.recordId), wi.getRecordId());
            } else {
                p = cb.and(p, cb.equal(root.get(AttendanceV2AppealInfo_.recordId), wi.getRecordId()));
            }
        }
        if (StringUtils.isNotEmpty(wi.getStatus()) && wi.isStatusValid()) {
            if (p == null) {
                p = cb.equal(root.get(AttendanceV2AppealInfo_.status), wi.getStatus());
            } else {
                p = cb.and(p, cb.equal(root.get(AttendanceV2AppealInfo_.status), wi.getStatus()));
            }
        }

        if (p == null) {
            cq.select(root).orderBy(cb.desc(root.get(AttendanceV2AppealInfo_.recordDate)));
        } else {
            cq.select(root).where(p).orderBy(cb.desc(root.get(AttendanceV2AppealInfo_.recordDate)));
        }
        return em.createQuery(cq).setFirstResult((adjustPage - 1) * adjustPageSize).setMaxResults(adjustPageSize)
                .getResultList();
    }

    /**
     * 查询申诉记录总数
     * 分页查询需要
     * 
     * @param users
     * @return
     * @throws Exception
     */
    public Long appealCount(List<String> users, String startDate, String endDate) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2AppealInfo.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<AttendanceV2AppealInfo> root = cq.from(AttendanceV2AppealInfo.class);
        Predicate p = null;
        if (users != null && !users.isEmpty()) {
            p = root.get(AttendanceV2AppealInfo_.userId).in(users);
            // p = cb.equal(root.get(AttendanceV2AppealInfo_.userId), userId);
        }
        if (StringUtils.isNotEmpty(startDate) && StringUtils.isNotEmpty(endDate)) {
            if (p == null) {
                p = cb.lessThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), endDate);
                p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), startDate));
            } else {
                p = cb.and(p, cb.lessThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), endDate));
                p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2AppealInfo_.recordDateString), startDate));
            }
        }
        if (p == null) {
            return em.createQuery(cq.select(cb.count(root))).getSingleResult();
        } else {
            return em.createQuery(cq.select(cb.count(root)).where(p)).getSingleResult();
        }
    }

    /**
     * 根据日期查询申诉记录
     * 计算申诉次数用的，不包含 init 和 admin 处理的
     * 
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @param userId    可选
     * @return
     * @throws Exception
     */
    public List<AttendanceV2AppealInfo> listAppealInfoByDateNotInit(Date startDate, Date endDate, String userId)
            throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2AppealInfo.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2AppealInfo> cq = cb.createQuery(AttendanceV2AppealInfo.class);
        Root<AttendanceV2AppealInfo> root = cq.from(AttendanceV2AppealInfo.class);
        Predicate p = cb.between(root.get(AttendanceV2AppealInfo_.recordDate), startDate, endDate);
        p = cb.and(p, cb.equal(root.get(AttendanceV2AppealInfo_.userId), userId));
        p = cb.and(p, cb.notEqual(root.get(AttendanceV2AppealInfo_.status), AttendanceV2AppealInfo.status_TYPE_INIT));
        p = cb.and(p,
                cb.notEqual(root.get(AttendanceV2AppealInfo_.status), AttendanceV2AppealInfo.status_TYPE_END_BY_ADMIN));

        cq.select(root).where(p).orderBy(cb.desc(root.get(AttendanceV2AppealInfo_.recordDate)));
        return em.createQuery(cq).getResultList();
    }

    /**
     * 比传入的时间更小 未发送的消息数据
     * 
     * @param date
     * @return
     * @throws Exception
     */
    public List<AttendanceV2AlertMessage> listAlertMessageBeforeDate(Date date) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2AlertMessage.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2AlertMessage> cq = cb.createQuery(AttendanceV2AlertMessage.class);
        Root<AttendanceV2AlertMessage> root = cq.from(AttendanceV2AlertMessage.class);
        Predicate p = cb.lessThan(root.get(AttendanceV2AlertMessage_.sendDateTime), date);
        p = cb.and(p, cb.equal(root.get(AttendanceV2AlertMessage_.sendStatus), false));
        cq.select(root).where(p);
        return em.createQuery(cq).getResultList();
    }

    /**
     * 个人配置
     * 
     * @param person
     * @return
     * @throws Exception
     */
    public List<AttendanceV2PersonConfig> personConfigWithPerson(String person) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2PersonConfig.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2PersonConfig> cq = cb.createQuery(AttendanceV2PersonConfig.class);
        Root<AttendanceV2PersonConfig> root = cq.from(AttendanceV2PersonConfig.class);
        Predicate p = cb.equal(root.get(AttendanceV2PersonConfig_.person), person);
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 查询人员打卡时间是否在外出数据中
     * 
     * @param person     人员
     * @param recordTime 打卡时间
     * @return
     * @throws Exception
     */
    public List<AttendanceV2LeaveData> listLeaveDataWithRecordTime(String person, Date recordTime) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2LeaveData.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2LeaveData> cq = cb.createQuery(AttendanceV2LeaveData.class);
        Root<AttendanceV2LeaveData> root = cq.from(AttendanceV2LeaveData.class);
        Predicate p = cb.equal(root.get(AttendanceV2LeaveData_.person), person);
        p = cb.and(p, cb.lessThanOrEqualTo(root.get(AttendanceV2LeaveData_.startTime), recordTime));
        p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2LeaveData_.endTime), recordTime));
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 查询人员打卡时间是否在请假数据中
     * @param person
     * @param recordTime
     * @return
     * @throws Exception
     */
    public List<AttendanceV2LeaveRequest> listLeaveRequestWithRecordTime(String person, Date recordTime) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2LeaveRequest.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2LeaveRequest> cq = cb.createQuery(AttendanceV2LeaveRequest.class);
        Root<AttendanceV2LeaveRequest> root = cq.from(AttendanceV2LeaveRequest.class);
        Predicate p = cb.equal(root.get(AttendanceV2LeaveRequest_.person), person);
        p = cb.and(p, cb.equal(root.get(AttendanceV2LeaveRequest_.status), LeaveRequestStatusEnum.APPLYING.getValue()));
        p = cb.and(p, cb.lessThanOrEqualTo(root.get(AttendanceV2LeaveRequest_.startTime), recordTime));
        p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2LeaveRequest_.endTime), recordTime));
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    /**
     * 查询请假数据
     * 分页查询需要
     * 
     * @param adjustPage
     * @param adjustPageSize
     * @param person
     * @return
     * @throws Exception
     */
    public List<AttendanceV2LeaveData> listLeaveDataByPage(Integer adjustPage,
            Integer adjustPageSize, String person) throws Exception {
        return listLeaveDataByPage(adjustPage, adjustPageSize, person, null, null, null);
    }

    public List<AttendanceV2LeaveData> listLeaveDataByPage(Integer adjustPage, Integer adjustPageSize, String person,
            List<String> personList, Date startDate, Date endDate) throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2LeaveData.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2LeaveData> cq = cb.createQuery(AttendanceV2LeaveData.class);
        Root<AttendanceV2LeaveData> root = cq.from(AttendanceV2LeaveData.class);
        Predicate p = leaveDataPredicate(cb, root, person, personList, startDate, endDate);
        cq.select(root).where(p).orderBy(cb.desc(root.get(AttendanceV2LeaveData_.startTime)));
        return em.createQuery(cq).setFirstResult((adjustPage - 1) * adjustPageSize).setMaxResults(adjustPageSize)
                .getResultList();
    }

    /**
     * 查询请假数据
     * 分页查询需要
     * 
     * @param person
     * @return
     * @throws Exception
     */
    public Long listLeaveDataCount(String person) throws Exception {
        return listLeaveDataCount(person, null, null, null);
    }

    public Long listLeaveDataCount(String person, List<String> personList, Date startDate, Date endDate)
            throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2LeaveData.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<AttendanceV2LeaveData> root = cq.from(AttendanceV2LeaveData.class);
        Predicate p = leaveDataPredicate(cb, root, person, personList, startDate, endDate);
        return em.createQuery(cq.select(cb.count(root)).where(p)).getSingleResult();
    }

    private Predicate leaveDataPredicate(CriteriaBuilder cb, Root<AttendanceV2LeaveData> root, String person,
            List<String> personList, Date startDate, Date endDate) {
        Predicate p = cb.conjunction();
        if (StringUtils.isNotEmpty(person)) {
            p = cb.and(p, cb.equal(root.get(AttendanceV2LeaveData_.person), person));
        }
        if (personList != null && !personList.isEmpty()) {
            p = cb.and(p, root.get(AttendanceV2LeaveData_.person).in(personList));
        }
        if (endDate != null) {
            p = cb.and(p, cb.lessThanOrEqualTo(root.get(AttendanceV2LeaveData_.startTime), endDate));
        }
        if (startDate != null) {
            p = cb.and(p, cb.greaterThanOrEqualTo(root.get(AttendanceV2LeaveData_.endTime), startDate));
        }
        return p;
    }

    /**
     * 查询 排班数据
     * 
     * @param groupId 必填 考勤组 id
     * @param month   月份字段 yyyy-MM
     * @param day     时间字段 yyyy-MM-dd
     * @param person  人员 dn
     * @return
     * @throws Exception
     */
    public List<AttendanceV2GroupSchedule> listGroupSchedule(String groupId, String month, String day, String person)
            throws Exception {
        if (StringUtils.isEmpty(groupId)) {
            return null;
        }
        EntityManager em = this.entityManagerContainer().get(AttendanceV2GroupSchedule.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2GroupSchedule> cq = cb.createQuery(AttendanceV2GroupSchedule.class);
        Root<AttendanceV2GroupSchedule> root = cq.from(AttendanceV2GroupSchedule.class);
        Predicate p = cb.equal(root.get(AttendanceV2GroupSchedule_.groupId), groupId);
        if (StringUtils.isNotEmpty(month)) {
            p = cb.and(p, cb.equal(root.get(AttendanceV2GroupSchedule_.scheduleMonthString), month));
        }
        if (StringUtils.isNotEmpty(day)) {
            p = cb.and(p, cb.equal(root.get(AttendanceV2GroupSchedule_.scheduleDateString), day));
        }
        if (StringUtils.isNotEmpty(person)) {
            p = cb.and(p, cb.equal(root.get(AttendanceV2GroupSchedule_.userId), person));
        }
        cq.select(root).where(p).orderBy(cb.asc(root.get(AttendanceV2GroupSchedule_.scheduleDateString)));

        return em.createQuery(cq).getResultList();
    }

    /**
     * 查询排班配置数据
     * @param groupId
     * @return
     * @throws Exception
     */
    public List<AttendanceV2GroupScheduleConfig> listGroupScheduleConfig(String groupId) throws Exception {
        if (StringUtils.isEmpty(groupId)) {
            return null;
        }
        EntityManager em = this.entityManagerContainer().get(AttendanceV2GroupScheduleConfig.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<AttendanceV2GroupScheduleConfig> cq = cb.createQuery(AttendanceV2GroupScheduleConfig.class);
        Root<AttendanceV2GroupScheduleConfig> root = cq.from(AttendanceV2GroupScheduleConfig.class);
        Predicate p = cb.equal(root.get(AttendanceV2GroupScheduleConfig_.groupId), groupId);
        return em.createQuery(cq.select(root).where(p)).getResultList();
    }

    public Integer findAttendanceV2LeaveTypeBiggestOrderNumber() throws Exception {
        EntityManager em = this.entityManagerContainer().get(AttendanceV2LeaveType.class);
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Integer> cq = cb.createQuery(Integer.class);
        Root<AttendanceV2LeaveType> root = cq.from(AttendanceV2LeaveType.class);
        cq.select(cb.max(root.get(AttendanceV2LeaveType_.orderNumber)));
        Integer maxOrderNumber = em.createQuery(cq).getSingleResult();
        return maxOrderNumber == null ? 100 : maxOrderNumber;
    }
}
