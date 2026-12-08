import { component as content } from "@o2oa/oovm";
import { lp, o2 } from "@o2oa/component";
import { getDutyUnitNames, convertMinutesToHoursAndMinutes } from "../../utils/common";
import { detailActionListByPaging } from "../../utils/actions";
import oPager from "../../components/o-pager";
import oOrgPersonSelector from "../../components/o-org-person-selector";
import oDatePicker from "../../components/o-date-picker";
import { exportAttendanceList } from "../../utils/listExport";
import template from "./template.html";

export default content({
  template,
  components: { oPager, oDatePicker, oOrgPersonSelector },
  autoUpdate: true,
  bind() {
    return {
      lp,
      exporting: false,
      // 搜索表单
      form: {
        userId: '',
        startDate: '',
        endDate: '',
        recursive: true
      },
      filterList: [],
      units: [], // 控制组织选择的范围
      detailList: [],
      pagerData: {
        page: 1,
        totalCount: 0,
        totalPage: 1,
        size: 15, // 每页条目数
      },
    };
  },
  beforeRender() {
    // 前一天 当天没有数据
    const today = new Date();
    let year = today.getFullYear();
    let m =  today.getMonth(); 
    let before = today.getDate() - 1;
    if (before < 1) {
      before = 1;
      m = m - 1;
      if (m < 0) {
        m = 0;
        year -= 1;
      }
    }
    const month = (m + 1) > 9 ? `${m + 1}`:`0${(m + 1)}`;
    const day = (before) > 9 ? `${before}`:`0${before}`;
    const chooseDate = `${year}-${month}-${day}`;
    this.bind.form.startDate = chooseDate;
    this.bind.form.endDate = chooseDate;
    // 当前用户的选择范围
    if (content.myDutyList && content.myDutyList.length > 0) {
      this.bind.units = getDutyUnitNames(content.myDutyList);
    }
  },
  afterRender() {
  },
  search() {
    this.bind.pagerData.page = 1;
    this.loadDetailList();
  },
  toggleRecursive() {
    this.bind.form.recursive = !this.bind.form.recursive;
  },
  loadData(e) {
    if (
      e &&
      e.detail &&
      e.detail.module &&
      e.detail.module.bind
    ) {
      this.bind.pagerData.page = e.detail.module.bind.page || 1;
      this.loadDetailList();
    }
  },
  getQueryFilters() {
    const form = { ...this.bind.form, filterList: [...this.bind.filterList] };
    if (form.filterList.length < 1) {
      o2.api.page.notice(lp.detailStatisticList.filterEmptyPlaceholder, 'error');
      return;
    }
    if (!form.startDate || !form.endDate) {
      const message = !form.startDate ? lp.detailStatisticList.startDateEmptyPlaceholder : lp.detailStatisticList.endDateEmptyPlaceholder;
      o2.api.page.notice(message, "error");
      return;
    }
    return form;
  },
  exportExcel() {
    const filters = this.getQueryFilters();
    const labels = lp.detailTable;
    return exportAttendanceList(this, "DetailAction", lp.menu.detailFilter, filters, [
      [labels.person, (row) => this.formatName(row.userId)],
      [labels.groupName, (row) => row.groupName],
      [labels.shiftName, (row) => row.shiftName],
      [labels.date, (row) => this.formatDate(row), 23],
      [labels.attendance, (row) => row.attendance],
      [labels.rest, (row) => row.rest],
      [labels.workTimeDuration, (row) => this.formatWorkTimeDuration(row.workTimeDuration)],
      [labels.lateTimes, (row) => row.lateTimes],
      [labels.lateTimeDuration, (row) => row.lateTimeDuration],
      [labels.leaveEarlierTimes, (row) => row.leaveEarlierTimes],
      [labels.leaveEarlierTimeDuration, (row) => row.leaveEarlierTimeDuration],
      [labels.onDutyAbsenceTimes, (row) => row.onDutyAbsenceTimes],
      [labels.offDutyAbsenceTimes, (row) => row.offDutyAbsenceTimes],
      [labels.fieldWorkTimes, (row) => row.fieldWorkTimes],
    ]);
  },
  async loadDetailList() {
    const form = this.getQueryFilters();
    if (!form) {
      return;
    }
    const json = await detailActionListByPaging(
      this.bind.pagerData.page,
      this.bind.pagerData.size,
      form
    );
    if (json) {
      this.bind.detailList = json.data || [];
      const count = json.count || 0;
      this.bind.pagerData.totalCount = count;
    }
  },
  dateClassName(detail) {
    if (detail && detail.workDay === false) {
      return "color-holiday";
    }
    return "";
  },
  formatDate(detail) {
    if (detail && detail.recordDateString) {
      if (detail.recordDay) {
        if (detail.recordDay === '0') {
          return detail.recordDateString + "("+lp.day.Sunday+")";
        } else if (detail.recordDay === '1') {
          return detail.recordDateString + "("+lp.day.Monday+")";
        } else if (detail.recordDay === '2') {
          return detail.recordDateString + "("+lp.day.Tuesday+")";
        } else if (detail.recordDay === '3') {
          return detail.recordDateString + "("+lp.day.Wednesday+")";
        } else if (detail.recordDay === '4') {
          return detail.recordDateString + "("+lp.day.Thursday+")";
        } else if (detail.recordDay === '5') {
          return detail.recordDateString + "("+lp.day.Friday+")";
        } else if (detail.recordDay === '6') {
          return detail.recordDateString + "("+lp.day.Saturday+")";
        }
      }
      return detail.recordDateString;
    }
    return "";
  },
  formatName(person) {
    if (person && person.indexOf("@") > -1) {
      return person.split("@")[0];
    }
    return person;
  },
  // 格式化工作时长
  formatWorkTimeDuration(workTime) {
    return convertMinutesToHoursAndMinutes(workTime);
  },
  async openRecordList(detail) {
    // const content = (await import(`./recordList/index.js`)).default;
    // this.recordListVm = await content.generate(".form", {bind: { recordList: detail.recordList||[] }}, this);
    this.$topParent.openRecordListVm({bind: { recordList: detail.recordList||[] }})
  }
});
