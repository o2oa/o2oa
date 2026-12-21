import { component } from "@o2oa/oovm";
import { lp } from "@o2oa/component";
import { groupAction, groupActionListByPaging } from "../../../utils/actions";
import oPager from "../../../components/o-pager";
import template from "./template.html";

export default component({
  template,
  components: { oPager },
  autoUpdate: true,
  bind() {
    return { lp, units: [], scoped: false, groups: [], groupId: "", rows: [], selected: [],
      loading: true, busy: false, error: false, result: "",
      pager: { page: 1, size: 15, totalCount: 0, totalPage: 1 } };
  },
  afterRender() {
    this.load();
  },
  async load() {
    this.bind.loading = true;
    this.bind.error = false;
    try {
      const belongs = [...new Set(this.bind.units)];
      this.people = [];
      const groups = [];
      if (!this.bind.scoped || belongs.length) {
        this.people = await groupAction("listUnassigned", { belongs, recursive: true });
        let page = 1;
        let response;
        do {
          response = await groupActionListByPaging(page++, 50, { belongs, formalOnly: true });
          groups.push(...response.data);
        } while (response.data.length && groups.length < response.count);
      }
      this.bind.groups = groups;
      this.showPage(1);
    } catch (error) {
      this.bind.error = true;
    } finally {
      this.bind.loading = false;
    }
  },
  showPage(page) {
    const pager = this.bind.pager;
    pager.totalCount = this.people.length;
    pager.page = Math.min(page, Math.max(1, Math.ceil(pager.totalCount / pager.size)));
    const start = (pager.page - 1) * pager.size;
    this.bind.rows = this.people.slice(start, start + pager.size);
  },
  changePage(e) {
    this.showPage(e.detail.module.bind.page);
  },
  toggle(person) {
    if (this.bind.busy) return;
    const selected = this.bind.selected;
    this.bind.selected = selected.includes(person) ? selected.filter(p => p !== person) : [...selected, person];
  },
  chooseGroup(e) {
    console.log("选择了分组", e.target.value);
    this.bind.groupId = e.target.value;
  },
  async assign() {
    console.log("分配", this.bind);
    const { groupId, selected } = this.bind;
    if (this.bind.busy || !groupId || !selected.length) return;
    this.bind.busy = true;
    this.bind.result = "";
    const assigned = new Set();
    try {
      for (const person of selected.slice()) {
        try {
          await groupAction("assignPerson", groupId, { person });
          assigned.add(person);
        } catch (error) {
          // Keep unsuccessful selections available for retry.
        }
      }
      this.bind.selected = selected.filter(p => !assigned.has(p));
      this.people = this.people.filter(row => !assigned.has(row.person));
      this.showPage(this.bind.pager.page);
      this.bind.result = lp.unassigned.success + " " + assigned.size + " / " + lp.unassigned.failed + " " + this.bind.selected.length;
      if (assigned.size) this.$topParent.publishEvent("group", {});
    } finally {
      this.bind.busy = false;
    }
  },
  close() {
    if (!this.bind.busy) this.$parent.closeUnassigned();
  },
});
