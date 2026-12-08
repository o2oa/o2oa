import { lp, o2 } from "@o2oa/component";
import { attendanceExportList } from "./actions";
import { hideLoading, showLoading } from "./common";

export async function exportAttendanceList(view, action, title, filters, columns) {
  if (!filters || view.bind.exporting) {
    return;
  }
  view.bind.exporting = true;
  try {
    await showLoading(view, lp.detailExportConfirmMsg);
    const rows = await attendanceExportList(action, filters);
    if (!rows?.length) {
      o2.api.page.notice(lp.detailStatisticList.exportDataEmptyPlaceholder, "error");
      return;
    }

    const { default: ExcelJS } = await import("exceljs");
    const workbook = new ExcelJS.Workbook();
    const maxDataRows = 1048575;
    for (let offset = 0; offset < rows.length; offset += maxDataRows) {
      const worksheet = workbook.addWorksheet(String(workbook.worksheets.length + 1), {
        views: [{ state: "frozen", ySplit: 1 }],
      });
      worksheet.columns = columns.map(([header, , width]) => ({ header, width: width || 18 }));
      worksheet.getRow(1).font = { bold: true };
      const end = Math.min(offset + maxDataRows, rows.length);
      for (let index = offset; index < end; index++) {
        worksheet.addRow(columns.map(([, value]) => value(rows[index])));
      }
    }

    const buffer = await workbook.xlsx.writeBuffer();
    const url = URL.createObjectURL(new Blob([buffer], {
      type: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    }));
    const link = document.createElement("a");
    link.href = url;
    link.download = `${title}.xlsx`;
    link.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  } catch (error) {
    o2.api.page.notice(error?.message || lp.dataError, "error");
  } finally {
    view.bind.exporting = false;
    await hideLoading(view);
  }
}
