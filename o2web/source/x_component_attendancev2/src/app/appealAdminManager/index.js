import { component as content } from "@o2oa/oovm";
import { lp } from "@o2oa/component";
import { appealInfoActionManagerListByPaging, appealInfoAction } from "../../utils/actions";
import { getDutyUnitNames, fieldWorkFormat,setJSONValue } from "../../utils/common";
import oOrgPersonSelector from "../../components/o-org-person-selector";
import oDatePicker from "../../components/o-date-picker";
import oPager from "../../components/o-pager";
import oTimePicker from '../../components/o-time-picker';
import { exportAttendanceList } from "../../utils/listExport";
import template from "./template.html";
import style from "./style.scope.css";

export default content({
  template,
  style,
  components: { oPager, oDatePicker, oOrgPersonSelector, oTimePicker },
  autoUpdate: true,
  bind() {
    return {
      lp,
      exporting: false,
      appealList: [],
      dealAppealVisible: false,
      dealAppealData: null,
      dealTime: "",
      dealSubmitting: false,
      pagerData: {
        page: 1,
        totalCount: 0,
        totalPage: 1,
        size: 15, // 每页条目数
      },
      // 搜索表单
      form: {
        users: [],
        startDate: '',
        endDate: '',
        recursive: true
      },
      filterList: [],
      units: [], // 控制组织选择的范围
    };
  },
  beforeRender() {
    // 当前用户的选择范围
    if (content.myDutyList && content.myDutyList.length > 0) {
      this.bind.units = getDutyUnitNames(content.myDutyList);
    }
  },
  afterRender() {
  },
  loadData(e) {
    if (
      e &&
      e.detail &&
      e.detail.module &&
      e.detail.module.bind
    ) {
      this.bind.pagerData.page = e.detail.module.bind.page || 1;
      this.loadAppealList();
    }
  },
  search() {
    this.bind.pagerData.page = 1;
    this.loadAppealList();
  },
  toggleRecursive() {
    this.bind.form.recursive = !this.bind.form.recursive;
  },
  getQueryFilters() {
    const form = { ...this.bind.form, filterList: [...this.bind.filterList] };
    if (form.filterList.length < 1) {
      o2.api.page.notice(lp.detailStatisticList.filterEmptyPlaceholder, 'error');
      return;
    }
    return form;
  },
  exportExcel() {
    const filters = this.getQueryFilters();
    const labels = lp.appeal;
    return exportAttendanceList(this, "AppealInfoAction", lp.appealManagerTitle, filters, [
      [lp.detailTable.person, (row) => this.formatPersonName(row.userId)],
      [labels.date, (row) => row.recordDateString],
      [labels.dutyType, ({ record }) => record ? (record.checkInType === "OnDuty" ? lp.onDuty : lp.offDuty) : ""],
      [labels.recordTime, (row) => row.recordDate, 23],
      [labels.recordResult, ({ record }) => record ? this.formatRecordResult(record) : ""],
      [labels.status, (row) => this.formatAppealStatus(row)],
    ]);
  },
  async loadAppealList() {
    const form = this.getQueryFilters();
    if (!form) {
      return;
    }
    const json = await appealInfoActionManagerListByPaging(
      this.bind.pagerData.page,
      this.bind.pagerData.size,
      form
    );
    if (json) {
      this.bind.appealList = json.data || [];
      const count = json.count || 0;
      this.bind.pagerData.totalCount = count;
    }
  },
  formatPersonName(person) {
    if (person && person.indexOf("@") > -1) {
      return person.split("@")[0];
    }
    return person;
  },
  formatRecordResultClass(record) {
    let span = "";
    if (record.fieldWork) {
      span = "color-fieldWork";
    } else {
      const result = record.checkInResult;
      if (result === 'PreCheckIn') {
        span = "";
      } else if (result === 'NotSigned') {
        span =   "color-nosign";
      }  else if (result === 'Normal') {
        span =   "color-normal";
      } else if (result === 'Early') {
        span =    "color-early";
      } else if (result === 'Late') {
        span =    "color-late";
      } else if (result === 'SeriousLate') {
        span =    "color-serilate";
      } else { 
        span = "" ;
      }
    }
    return span;
  },
  formatRecordResult(record) {
    let span = "";
    if (record.fieldWork) {
      span = fieldWorkFormat(record);
    } else {
      const result = record.checkInResult;
      if (result === 'PreCheckIn') {
        span = "";
      } else if (result === 'NotSigned') {
        span =  lp.appeal.notSigned;
      }  else if (result === 'Normal') {
        span =   lp.appeal.normal;
      } else if (result === 'Early') {
        span =   lp.appeal.early;
      } else if (result === 'Late') {
        span =   lp.appeal.late;
      } else if (result === 'SeriousLate') {
        span =   lp.appeal.seriousLate;
      } else { 
        span = "" ;
      }
    }
    return span;
  },
  formatAppealStatus(appeal) {
    if (appeal) {
      if (appeal.status === 0) {
        return  lp.appeal.status0;
      } else if (appeal.status=== 1) {
        return  lp.appeal.status1;
      } else if (appeal.status === 2) {
        return lp.appeal.status2;
      } else if (appeal.status === 3) {
        return lp.appeal.status3;
      } else if (appeal.status === 4) {
        // let name = appeal.updateStatusAdminPerson;
        // if (name && name.indexOf("@") > -1) {
        //   name =  name.split("@")[0];
        // }
        // return lp.appeal.status4 +" ["+ name + "]";
        return lp.appeal.status4 ;
      } else if (appeal.status === 5) {
        return lp.appeal.status5;
      }
    }
    return "";
  },
  clickDealAppeal(appeal) {
    if (!appeal.id || !appeal.record || this.bind.dealSubmitting) {
      return;
    }
    const record = appeal.record;
    const recordDate = record.recordDate || "";
    const originalTime = recordDate.substring(11, 16);
    this.bind.dealTime = originalTime;
    this.bind.dealAppealData = {
      appealId: appeal.id,
      recordDate,
      originalTime,
      dutyType: record.checkInType === "OnDuty" ? lp.onDuty : lp.offDuty,
      scheduledTime: [record.recordDateString, record.preDutyTime].filter(Boolean).join(" "),
    };
    this.bind.dealAppealVisible = true;
  },
  closeDealAppeal() {
    if (!this.bind.dealSubmitting) {
      this.bind.dealAppealVisible = false;
      this.bind.dealAppealData = null;
    }
  },
  async submitDealAppeal() {
    const { dealAppealData, dealTime, dealSubmitting } = this.bind;
    if (!dealAppealData || dealSubmitting) {
      return;
    }
    const { appealId, recordDate, originalTime } = dealAppealData;
    const payload = { appealId };
    if (dealTime !== originalTime) {
      if (!/^\d{4}-\d{2}-\d{2}/.test(recordDate) || !/^(?:[01]\d|2[0-3]):[0-5]\d$/.test(dealTime)) {
        o2.api.page.notice(lp.appeal.invalidDealTime, "error");
        return;
      }
      payload.checkInTime = `${recordDate.substring(0, 10)} ${dealTime}:00`;
    }
    this.bind.dealSubmitting = true;
    try {
      await appealInfoAction("managerSetNormalPost", payload);
      this.bind.dealAppealVisible = false;
      this.bind.dealAppealData = null;
    } catch (error) {
      o2.api.page.notice(error?.message || lp.appeal.dealFailed, "error");
      return;
    } finally {
      this.bind.dealSubmitting = false;
    }
    this.loadAppealList();
  },
  // o time picker 控件使用
  setTimeValue(key, value) {
    setJSONValue(key, value, this.bind);
  },
  // 还原
  clickDealResetAppeal(appeal) {
    var _self = this;
    o2.api.page.confirm(
      "warn",
      lp.alert,
      lp.appeal.confirmDealResetAppeal,
      300,
      100,
      function () {
        _self.dealResetAppeal(appeal.id);
        this.close();
      },
      function () {
        this.close();
      }
    );
  },
  async dealResetAppeal(id) {
    if (id) {
      await appealInfoAction("managerResetStatus", id);
      this.loadAppealList();
    }
  },
});
