<template>
  <div :class="classes" class="hz-file-upload">
    <hz-upload
      v-bind="transAttrs"
      ref="upFile"
      :drag="drag"
      class="upload-demo"
      :disabled="disabled || loading"
      :limit="limit"
      :multiple="multiple"
      :file-list="showFileList ? aliasFileList : []"
      :show-file-list="showFileList"
      :before-remove="handleBeforeRemove"
      :on-remove="handleRemove"
      :on-error="handleError"
      :on-preview="handlePreview"
      :on-exceed="onExceed"
      :before-upload="beforeUpload"
      :list-type="listType"
      :http-request="onUploadFiles"
    >
      <hz-button v-if="!drag" :loading="loading" size="small" :type="bType">
        <slot name="icon">
          <i class="el-icon-upload" />
        </slot>
        {{ title || "点击上传" }}
      </hz-button>
      <template v-else>
        <i class="el-icon-upload" />
        <div class="el-upload__text">
          拖入文件,或
          <em>点击上传</em>
        </div>
        <div v-if="format.length" class="el-upload__tip">
          只能上传{{ `${format.join(",")}` }}格式文件
        </div>
      </template>
    </hz-upload>
  </div>
</template>

<script setup>
import { download } from "@/utils/utils";
import { uploadFile, deleteById, downloadFile } from "@/apis/common";
import { computed, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
defineOptions({
  name: "HwzUpload",
});
const props = defineProps({
  value: String,
  drag: {
    type: Boolean,
    default: false,
  },
  disabled: Boolean,
  multiple: Boolean,
  title: String,
  maxSize: Number,
  format: {
    type: Array,
    default: () => [],
  },
  query: {
    type: Object,
    default: () => {},
  },
  limit: {
    type: Number,
    default: 10,
  },
  name: {
    type: String,
    default: "multipartFiles",
  },
  uploadFunction: Function,
  listType: {
    type: String,
    default: "text",
  },
  showFileList: {
    type: Boolean,
    default: false,
  },
  bType: {
    type: String,
    default: "primary",
  },
  stopUpload: {
    type: Boolean,
    default: false,
  },
});

const emit = defineEmits([
  "input",
  "on-start",
  "on-success",
  "on-error",
  "before-upload",
]);

const fileList = ref([]);
const loading = ref(false);
const visible = ref(props.value);

const classes = computed(() => {
  return props.drag ? "flex-c" : "f-dpib";
});

const transAttrs = computed(() => {
  return {
    action: "hw_z",
    withCredentials: true,
    name: props.name,
    data: props.query,
  };
});

const aliasFileList = computed(() => {
  return fileList.value.map((item) => {
    const { originalFileName, filePath } = item;
    return {
      name: originalFileName,
      url: filePath,
      response: [item],
    };
  });
});

// 文件上传成功处理
const handleSuccess = (files) => {
  fileList.value = [...fileList.value, ...files];
  visible.value = fileList.value.map((e) => e.fileSerialNo).join(",");
  emit("input", visible.value);
};

const onUploadFiles = async ({ file, data, filename, onError, onSuccess }) => {
  const format = props.format;
  const reg = new RegExp(".(" + format.join("|") + ")$");
  if (format.length && !reg.test(file.name)) {
    onError("请上传格式为" + format.join(",") + "的文件!");
    return;
  }

  const getMSize = props.maxSize || 10;
  const maxSize = 1048576 * getMSize; //10M
  const fileSize = file.size;
  if (fileSize > maxSize) {
    onError("请上传小于" + getMSize + "M大小的文件!");
    return;
  }

  const formData = new FormData();
  formData.append(filename, file);
  // formData.append('handlerNo',"localFileHandler");
  Object.keys(data || {}).forEach((k) => {
    formData.append(k, props.query[k]);
  });

  loading.value = true;
  const onUpload = props.uploadFunction || uploadFile;
  emit("on-start");

  try {
    const res = await onUpload(formData);
    if (res) {
      onSuccess(res);
      handleSuccess(res);
    } else {
      onSuccess();
    }
    emit("on-success", res);
  } catch (err) {
    console.log(err);
    onError("文件上传失败!");
    emit("on-error");
  } finally {
    loading.value = false;
  }
};

// 文件删除提示
const handleBeforeRemove = (file) => {
  return new Promise((resolve, reject) => {
    if (file.status === "success") {
      ElMessageBox.confirm("确定删除文件!", {
        type: "warning",
        customClass: "hwz-del-confirm",
      })
        .then(() => {
          deleteById({
            fileSerialNo: file.response[0].fileSerialNo,
          })
            .then(() => {
              resolve();
            })
            .catch(() => {
              ElMessage.info("文件删除失败!");
              reject();
            });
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

// 删除文件
const handleRemove = (file) => {
  if (!file || !file.response) {
    return;
  }
  const fileSerialNo = file.response[0].fileSerialNo;
  fileList.value = fileList.value.filter(
    (item) => item.fileSerialNo !== fileSerialNo,
  );
  visible.value = fileList.value.map((e) => e.fileSerialNo).join(",");
  emit("input", visible.value);
};

const handleError = (err) => {
  ElMessage.warning(err);
  emit("on-error");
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
  ElMessage.warning(`文件上传数量超出${props.limit}限制!`);
};

const beforeUpload = () => {
  emit("before-upload");
  return props.stopUpload ? Promise.reject() : true;
};
</script>

<style scoped lang="scss">
@use "@/styles/base/variables" as *;

.hz-file-upload {
  /*display: flex;*/
  /*align-items: center;*/
  /*justify-content: center;*/
  ::v-deep .el-upload-dragger {
    height: 164px;
    width: 352px;
    background: #f6f9fd;
    border: 1px dashed #cddbee;

    .el-icon-upload {
      margin-top: 30px;
      @include color($font-theme-color, "color");
    }

    .el-upload__text {
      font-size: 13px;
      color: #445c86;
    }

    .el-upload__text__small {
      font-size: 13px;
      color: #8799aa;
      margin-top: 12px;
    }
  }

  .hz-file-list {
    li {
      display: flex;
      flex-direction: row;
      justify-content: space-between;
      line-height: 20px;

      .file-info {
        flex: 1;
        font-size: 13px;
        display: flex;
        align-items: center;

        i {
          color: #86b9f3;
        }

        .file-name {
          margin: 0 0 0 8px;
          color: #445c86;
          max-width: 150px;
        }

        .file-type {
          margin: 0 8px 0 0;
        }

        .fail {
          color: #f5222d;
        }

        .success {
          color: #8799aa;
        }

        .uploading {
          color: #bac9dd;
        }
      }

      a {
        @include color($font-theme-color, "color");
        margin-left: 8px;
        cursor: pointer;
        list-style: none;
      }
    }
  }
}
</style>
