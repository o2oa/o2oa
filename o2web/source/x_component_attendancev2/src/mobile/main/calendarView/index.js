import {component as content} from '@o2oa/oovm';
import {lp, component as app} from '@o2oa/component';
import template from './template.html';
import style from './style.scope.css';
import {
    appealInfoAction,
    appealInfoActionListByPaging, configAction,
    jobAction,
    myAction,
    processAction
} from "../../../utils/actions";
import {fieldWorkFormat, formatDate, o2Exec} from "../../../utils/common";


export default content({
    template,
    style,
    autoUpdate: true,
    beforeRender() {
        this.loadConfig()
    },
    afterRender() {
        this.showMonth(new Date());
    },
    bind() {
        return {
            lp,
            today: formatDate(new Date()),
            selectedDate: '',
            calendarTitle: '',
            weekdays: ['一', '二', '三', '四', '五', '六', '日'],
            days: [],
            appealEnable: false, // 读取配置文件 是否启用了申诉功能
            recordList: []
        };
    },
    async loadConfig() {
        // 查询配置
        this.imConfig = await configAction("get");
        this.bind.appealEnable = (this.imConfig && this.imConfig.appealEnable)
    },
    showMonth(date) {
        const year = date.getFullYear();
        const month = date.getMonth();
        this.visibleMonth = new Date(year, month, 1);
        const leadingDays = (this.visibleMonth.getDay() + 6) % 7;
        const daysInMonth = new Date(year, month + 1, 0).getDate();
        const cellCount = Math.ceil((leadingDays + daysInMonth) / 7) * 7;
        const days = Array.from({length: cellCount}, (_, index) => {
            const day = new Date(year, month, index - leadingDays + 1);
            return {
                date: formatDate(day),
                number: day.getDate(),
                inMonth: day.getMonth() === month,
                records: []
            };
        });

        this.bind.calendarTitle = `${year}年${month + 1}月`;
        this.bind.days = days;
        return this.handleViewChange(days);
    },
    changeMonth(offset) {
        this.showMonth(new Date(this.visibleMonth.getFullYear(), this.visibleMonth.getMonth() + offset, 1));
    },
    goToToday() {
        const now = new Date();
        const today = formatDate(now);
        this.bind.today = today;
        this.handleDateChange(today);
    },
    handleDateChange(date) {
        const [year, month, day] = date.split('-').map(Number);
        if (year !== this.visibleMonth.getFullYear() || month - 1 !== this.visibleMonth.getMonth()) {
            this.showMonth(new Date(year, month - 1, day));
        }
        this.bind.selectedDate = date;
        return this.loadRecordListWithAppealData(date);
    },
    async loadRecordListWithAppealData(clickDate) {
        this.bind.recordList = [];
        const request = {};
        this.recordRequest = request;
        const reqBody = {
            startDate: clickDate,
            endDate: clickDate,
        };
        const detailList = (await myAction("listDetailWithDate", reqBody));
        if (this.recordRequest === request && detailList && detailList.length > 0) {
            const detail = detailList[0];
            if (detail && detail.recordList && detail.recordList.length > 0) {
                const recordList = detail.recordList;
                const newRecordList = []
                for (let i = 0, len = recordList.length; i < len; i++) {
                    const record = recordList[i];
                    const json = await appealInfoActionListByPaging(
                        1,
                        1,
                        {recordId: record.id}
                    );
                    if (this.recordRequest !== request) {
                        return;
                    }
                    if (json) {
                        const appealList = json.data || [];
                        if (appealList && appealList.length > 0) {
                            record.appealData = appealList[0];
                        }
                    }
                    const actualTime = (record.recordDate || '').substring(11, 16);
                    const pending = !record.checkInResult || record.checkInResult === 'PreCheckIn';
                    const normal = record.checkInResult === 'Normal' && !record.fieldWork;
                    newRecordList.push({
                        ...record,
                        planTime: record.preDutyTime || actualTime || '--:--',
                        actualTime,
                        checkInTypeText: record.checkInType === 'OffDuty' ? lp.offDutySimple : lp.onDutySimple,
                        resultText: this.formatCalendarStatus(record),
                        lineClass: pending ? 'record-line muted' : 'record-line',
                        statusClass: pending || normal ? 'record-status' : 'record-status abnormal'
                    });
                }
                this.bind.recordList = newRecordList;
            }
        }
    },

    async handleViewChange(days) {
        const request = {};
        this.calendarRequest = request;
        const detailList = await myAction("listDetailWithDate", {
            startDate: days[0].date,
            endDate: days[days.length - 1].date
        });
        if (this.calendarRequest !== request) {
            return;
        }

        const recordsByDate = {};
        for (const detail of detailList || []) {
            const date = detail.recordDateString;
            const records = recordsByDate[date] || (recordsByDate[date] = []);
            for (const record of detail.recordList || []) {
                const result = record.checkInResult;
                const normal = result === 'Normal' && !record.fieldWork;
                const missing = result === 'NotSigned';
                // 待打卡和缺卡记录的时间可能是班次计划时间。
                const time = missing || result === 'PreCheckIn'
                    ? ''
                    : (record.recordDate || '').substring(11, 16);
                records.push({
                    time: normal ? time || '--:--' : time,
                    status: normal ? '' : missing ? lp.appeal.notSigned : this.formatCalendarStatus(record)
                });
            }
        }
        this.bind.days = days.map(day => ({
            ...day,
            records: recordsByDate[day.date] || []
        }));
    },
    formatCalendarStatus(record) {
        const result = record.checkInResult;
        const statusText = {PreCheckIn: '待打卡', Absenteeism: '旷工'};
        return this.formatRecordResult(record) || statusText[result] || result || '待打卡';
    },
    formatRecordResult(record) {
        let span = "";
        if (record.fieldWork) {
            span = fieldWorkFormat(record);
        } else {
            const result = record.checkInResult;
            if (result === "PreCheckIn") {
                span = "";
            } else if (result === "NotSigned") {
                span = lp.appeal.notSigned;
            } else if (result === "Normal") {
                span = lp.appeal.normal;
            } else if (result === "Early") {
                span = lp.appeal.early;
            } else if (result === "Late") {
                span = lp.appeal.late;
            } else if (result === "SeriousLate") {
                span = lp.appeal.seriousLate;
            } else {
                span = "";
            }
        }
        return span;
    },
    formatAppealStatus(appeal) {
        if (appeal) {
            if (appeal.status === 1) {
                return  `(${lp.appeal.status1})`;
            } else if (appeal.status === 2) {
                return `(${lp.appeal.status2})`;
            } else if (appeal.status === 3) {
                return `(${lp.appeal.status3})`;
            } else if (appeal.status === 4) {
                let name = appeal.updateStatusAdminPerson;
                if (name && name.indexOf("@") > -1) {
                    name =  name.split("@")[0];
                }
                return "(" + lp.appeal.status4 + " ["+ name + "])";
            }
        }
        return ''
    },
    // 启动流程
    async startProcessExc(appeal) {
        if (this.bind.appealEnable ) {
            // 检查是否能够申诉 有可能超过限制次数
            const checkResult = await appealInfoAction("startCheck", appeal.id);
            if (checkResult ) {
                this.startProcessAppeal = appeal;
                o2Exec(this.bind, this.imConfig.properties.processIdCalcScript, this.startProcess.bind(this));
            }
        } else {
            o2.api.page.notice(lp.appeal.startProcessNoConfigError, 'error');
        }
    },
    async startProcess(processId) {
        console.debug('startProcess', processId);
        let pId = this.imConfig.processId;
        if (processId) {
        pId = processId;
        }
        if (!pId) {
        o2.api.page.notice(lp.appeal.startProcessNoConfigError, 'error');
        return;
        }
        const process = await processAction("get", pId);
        MWF.xDesktop.requireApp("process.TaskCenter", "ProcessStarter", function(){
        var starter = new MWF.xApplication.process.TaskCenter.ProcessStarter(process, app, {
            "latest" : false,
            "workData" : { "appealId": this.startProcessAppeal.id, "record": this.startProcessAppeal.record }, // 把id和打卡记录传给流程
            "onStarted": function(data, title, processName){
                this._afterStartProcess(data, this.startProcessAppeal.id);
            }.bind(this)
        });
        starter.load();
        }.bind(this));
    },
    // 流程启动后 打开工作文档并更新数据
    async _afterStartProcess(data, id){
        const currentTask = [];
        const jobIds = [];
        data.each(function(work){
            if (work.currentTaskIndex > -1) {
                jobIds.push( work.job || "" );
                currentTask.push(work.taskList[work.currentTaskIndex].work);
            }
        });
        // 更新数据
        const body = {
            job: (jobIds[0] || "")
        };
        const json = await appealInfoAction("startProcess", id, body);
        console.debug('更新成功', json);
        this.refreshClickDateRecordList();
        // 打开流程工作文档 移动端页面会跳转 最后再打开
        if (currentTask.length > 0){
            o2.api.page.openWork(currentTask[0]);
        }
    },
    // 打开流程工作
    async openJob(jobId, id) {
        if (jobId) {
            // 先查询 工作是否存在 有可能新建检查后待办工作已经删除
            const result = await jobAction("findWorkWorkCompleted", jobId);
            const workList = result.workList || [];
            const workCompletedList =  result.workCompletedList || [];
            if ((workList.length + workCompletedList.length) > 0 ) {
                o2.api.page.openJob(jobId);
            } else { // 没有 work  是否已经删除？
                var _self = this;
                o2.api.page.confirm(
                    "warn",
                    lp.alert,
                    lp.appeal.notfoundJobError,
                    300,
                    100,
                    function () {
                        _self.resetStatus(id);
                        this.close();
                    },
                    function () {
                        this.close();
                    }
                );
            }
        }
    },
    // 还原数据状态
    async resetStatus(id) {
        const json = await appealInfoAction("resetStatus", id);
        console.debug('还原状态成功', json);
        this.refreshClickDateRecordList();
    },
    refreshClickDateRecordList() {
        if (this.bind.selectedDate) {
            this.loadRecordListWithAppealData(this.bind.selectedDate);
        }
    }

});
