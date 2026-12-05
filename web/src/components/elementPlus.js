import "element-plus/dist/index.css";
import {
  ElButton,
  ElPagination,
  ElMenu,
  ElMenuItem,
  ElSubMenu,
  ElMenuItemGroup,
  ElContainer,
  ElHeader,
  ElAside,
  ElMain,
  ElFooter,
  ElDropdown,
  ElDropdownMenu,
  ElDropdownItem,
  ElIcon,
  ElForm,
  ElFormItem,
  ElInput,
  ElCheckbox,
  ElCheckboxGroup,
  ElDrawer,
  ElPopover,
  ElCard,
  ElDialog,
  ElRadioGroup,
  ElRadio,
  ElMessage,
  ElTable,
  ElTableColumn,
  ElNotification,
  ElSelect,
  ElDatePicker,
  ElOption,
  ElTooltip,
  ElRow,
  ElCol,
  ElTree,
  ElCascader,
  ElInputNumber,
} from "element-plus";

export function useElement(app) {
  app.component("HzButton", ElButton);
  app.component("HzPagination", ElPagination);
  app.component("HzMenu", ElMenu);
  app.component("HzMenuItem", ElMenuItem);
  app.component("HzSubMenu", ElSubMenu);
  app.component("HzMenuItemGroup", ElMenuItemGroup);
  app.component("HzContainer", ElContainer);
  app.component("HzHeader", ElHeader);
  app.component("HzAside", ElAside);
  app.component("HzMain", ElMain);
  app.component("HzFooter", ElFooter);
  app.component("HzDropdown", ElDropdown);
  app.component("HzDropdownMenu", ElDropdownMenu);
  app.component("HzDropdownItem", ElDropdownItem);
  app.component("HzIcon", ElIcon);
  app.component("HzForm", ElForm);
  app.component("HzFormItem", ElFormItem);
  app.component("HzInput", ElInput);
  app.component("HzCheckbox", ElCheckbox);
  app.component("HzCheckboxGroup", ElCheckboxGroup);
  app.component("HzDrawer", ElDrawer);
  app.component("HzPopover", ElPopover);
  app.component("HzCard", ElCard);
  app.component("HzDialog", ElDialog);
  app.component("HzRadioGroup", ElRadioGroup);
  app.component("HzRadio", ElRadio);
  app.component("HzMessage", ElMessage);
  app.component("HzTable", ElTable);
  app.component("HzTableColumn", ElTableColumn);
  app.component("HzSelect", ElSelect);
  app.component("HzDatePicker", ElDatePicker);
  app.component("HzOption", ElOption);
  app.component("HzTooltip", ElTooltip);
  app.component("HzRow", ElRow);
  app.component("HzCol", ElCol);
  app.component("HzTree", ElTree);
  app.component("HzCascader", ElCascader);
  app.component("HzInputNumber", ElInputNumber);
  app.config.globalProperties.$message = ElMessage;
  app.config.globalProperties.$notify = ElNotification;
}
