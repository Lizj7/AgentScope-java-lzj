<template>
  <div :class="itemClass">
    <input v-model="visible" type="text" hidden />
    <hz-upload
      v-bind="transAttrs"
      ref="upFile"
      :disabled="details"
      :file-list="aliasFileList"
      :before-remove="handleBeforeRemove"
      :on-remove="handleRemove"
      :on-error="handleError"
      :on-preview="handlePreview"
      :on-exceed="onExceed"
      :http-request="onUploadFiles"
    >
      <template #trigger>
        <hz-button
          v-if="!disabled"
          :disabled="disabled"
          size="small"
          :type="bType"
        >
          <i class="el-icon-upload" />
          {{ title || "点击上传" }}
        </hz-button>
      </template>
      <template #tip>
        <div
          v-if="!disabled && showTip"
          style="margin-left: 5px"
          class="el-upload__tip"
        >
          <span v-if="format && format.length"
            >请上传{{ format.join("/") }}文件</span
          >
          <span v-if="format && format.length && maxSize">，且</span>
          <span v-if="maxSize">文件大小不超过{{ maxSize }}M</span>
        </div>
      </template>
    </hz-upload>
  </div>
</template>

<script setup>
import { ref, computed, watch, useAttrs } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { download } from "@/utils/utils";
import {
  uploadFile,
  deleteById,
  selectBatchIds,
  downloadFile,
} from "@/apis/common";
defineOptions({
  name: "HwzFormUpload",
});
const props = defineProps({
  multiple: Boolean,
  title: String,
  maxSize: Number,
  format: {
    type: Array,
    default: () => [],
  },
  bType: {
    type: String,
    default: "primary",
  },
  sortCheck: Boolean,
  query: {
    type: Object,
    default: () => {},
  },
  showTip: {
    type: Boolean,
    default: true,
  },
  // 是否删除源文件
  deleteOriginFile: {
    type: Boolean,
    default: true,
  },
  disabled: Boolean,
  details: Boolean,
  attrs: {
    type: Object,
    default: () => ({}),
  },
  value: [String, Number, Array, Object],
});

const emit = defineEmits(["input", "handleChange"]);
const attrs = useAttrs();
const visible = ref("");
const fileList = ref([]);
const aliasFileList = ref([]);
const once = ref(true);
const upFile = ref(null);

const itemClass = computed(() => {
  return [`hwz-upload-${props.details ? "show" : "control"}`];
});

const transAttrs = computed(() => {
  const listeners = {
    ...attrs,
  };
  return {
    disabled: Boolean(props.disabled),
    action: "hw_z",
    withCredentials: true,
    showFileList: true,
    limit: 10,
    multiple: Boolean(props.multiple),
    name: "multipartFiles",
    ...props.attrs,
    ...listeners,
  };
});

const initValue = (v = "") => {
  visible.value = v;
  emit("input", visible.value);
};

const handleSuccess = (newFiles) => {
  once.value = false;
  fileList.value = fileList.value.concat(newFiles);
  if (props.sortCheck) {
    const list = upFile.value.uploadFiles;
    const values = [];
    list.forEach((item) => {
      if (item.status === "success" && item.response[0]) {
        values.push(item.response[0].fileSerialNo);
      }
    });
    visible.value = values.join(",");
  } else {
    visible.value = fileList.value.map((e) => e.fileSerialNo).join(",");
  }
  emit("input", visible.value);
  emit("handleChange", fileList.value);
};

const setAliasFiles = () => {
  aliasFileList.value = fileList.value.map((item) => {
    const { originalFileName, filePath } = item;
    return {
      name: originalFileName,
      url: filePath,
      response: [item],
    };
  });
};

const onUploadFiles = ({ file, filename, onError, onSuccess, onProgress }) => {
  let reg = new RegExp(".(" + props.format.join("|") + ")$");
  if (props.format.length && !reg.test(file.name)) {
    onError("请上传格式为" + props.format.join(",") + "的文件!");
    return;
  }
  let getMSize = props.maxSize || 100;
  let maxSize = 1048576 * getMSize;
  let fileSize = file.size;
  if (fileSize > maxSize) {
    onError("请上传小于" + getMSize + "M大小的文件!");
    return;
  }
  let formData = new FormData();
  formData.append(filename, file);
  formData.append("handlerNo", "localFileHandler");
  if (Object.keys(props.query || {}).length) {
    for (let k in props.query) {
      formData.append(k, props.query[k]);
    }
  }
  uploadFile(formData, onProgress)
    .then((res) => {
      onSuccess(res);
      handleSuccess(res);
    })
    .catch(() => {
      if (
        !(
          Object.keys(props.attrs).length && props.attrs.hasOwnProperty("error")
        )
      ) {
        onError("文件上传失败!");
      }
    });
};

const handleBeforeRemove = (file) => {
  return new Promise((resolve, reject) => {
    if (props.details) {
      return reject();
    }
    if (file.status === "success") {
      ElMessageBox.confirm("确定删除文件!", {
        type: "warning",
      })
        .then(() => {
          if (props.deleteOriginFile) {
            // deleteById({
            //     fileSerialNo: file.response[0].fileSerialNo,
            // })
            //     .then(() => {
            //         resolve();
            //     })
            //     .catch(() => {
            //         ElMessage.info("文件删除失败!");
            //         reject();
            //     });
          } else {
            resolve();
          }
        })
        .catch(() => {
          ElMessage.info("文件取消删除!");
          reject();
        });
    } else {
      resolve();
    }
  });
};

const handleRemove = (file) => {
  let fileSerialNo = file.response[0].fileSerialNo;
  fileList.value = fileList.value.filter(
    (item) => item.fileSerialNo !== fileSerialNo,
  );
  if (props.sortCheck) {
    let list = upFile.value.uploadFiles;
    let values = [];
    list.forEach((item) => {
      if (item.status === "success" && item.response[0]) {
        values.push(item.response[0].fileSerialNo);
      }
    });
    visible.value = values.join(",");
  } else {
    visible.value = fileList.value.map((e) => e.fileSerialNo).join(",");
  }
  emit("input", visible.value);
  emit("handleChange", fileList.value);
};

const handleError = (err) => {
  ElMessage.warning(err);
};

const initFiles = (v) => {
  if (v && once.value) {
    once.value = false;
    selectBatchIds({
      fileSerialNos: v,
    })
      .then((res) => {
        fileList.value = res;
        setAliasFiles();
      })
      .catch(() => {});
  } else if (!v) {
    initValue();
    fileList.value = [];
    aliasFileList.value = [];
  }
};

const handlePreview = (file) => {
  downloadFile({
    fileSerialNo: file.response[0].fileSerialNo,
  })
    .then((res) => {
      download(res.data, res.headers, true);
    })
    .catch(() => {});
};

const onExceed = () => {
  ElMessage.warning(`文件上传数量超出${transAttrs.value.limit}个限制!`);
};

watch(
  () => props.value,
  (v) => {
    initFiles(v);
  },
  { immediate: true },
);
</script>

<style scoped lang="scss">
.hwz-upload-show {
  :deep(.el-upload) {
    display: none;
  }
  :deep(.el-upload-list__item:first-child) {
    margin-top: 0;
  }
}
</style>
