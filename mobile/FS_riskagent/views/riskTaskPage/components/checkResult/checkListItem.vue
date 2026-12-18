<template>
    <div class="check-list-item" :style="`background: ${colorMap.boxColor};border: 1px solid ${colorMap.boxBorder};`">
        <!-- 列表项内容 -->
        <div class="item-header" :style="`background: ${colorMap.headerColor};`" @click="toggleCollapse">
            <div class="item-header-left">
                <div class="company-name">
                    <img :src="companySvg" style="margin-right: 12px;" />
                    <span class="company-name-text">{{ text(infoObj, ['customerName', 'entityName', 'name','custName','customerName']) }}</span>
                </div>
                <div class="risk-stage" :style="`background: ${colorMap.stageBgColor};color: ${colorMap.stageTextColor}`"> {{ risk(infoObj)[1] === '传导' ? '普通传导' : `${risk(infoObj)[1]}传导` }}</div>
            </div>
            <!-- 收起/展开箭头：展开用 expand.svg，收起用 collpase.svg -->
            <img
                class="toggle-arrow"
                :src="collapsed ? collpaseSvg : expandSvg"
                @click.stop="toggleCollapse"
            />
        </div>
        <div class="item-body" v-show="!collapsed">
            <div class="base-info">
                <div v-for="(item, index) in baseInfoConf" :key="item.name" class="base-info-item" style="width: 100%; box-sizing: border-box;">
                    <div class="base-info-item-name">{{ item.name }} :</div>
                    <!-- 预警日期那项不确定是否添加评估日期、业务日期逻辑 -->
                    <div 
                        class="base-info-item-value" 
                        :class="item.name == '用信余额'? 'curreny-num': ''"
                        :title="item.name === '用信余额' 
                        ? `${text(infoObj, item.key) || '--'} ${text(infoObj, ['currency']) || '元'}` 
                        : text(infoObj, item.key)"
                    >
                        {{ item.name === '用信余额' ? `${text(infoObj, item.key) || '--'} ${text(infoObj, ['currency']) || '元'}` : text(infoObj, item.key) || '' }}
                    </div>
                </div>
            </div>
        </div>
        <!-- 收起态：仅保留展示用信余额 -->
        <div class="item-body item-body--collapsed" v-show="collapsed">
            <div class="base-info">
                <div class="base-info-item">
                    <div class="base-info-item-name">用信余额 :</div>
                    <div class="base-info-item-value curreny-num">
                        {{ text(infoObj, ['usedAmt','used_amt']) || '--' }} {{ text(infoObj, ['currency']) || '元' }}
                    </div>
                </div>
            </div>
        </div>
    </div>
</template>
<script setup>
import { ref, onMounted, reactive, nextTick, computed, onBeforeMount } from "vue";
import { resultText as text } from '@/pages/FS_riskagent/utils/task-results';
import companySvg from '@/pages/FS_riskagent/assets/company_icon.svg';
import expandSvg from '@/pages/FS_riskagent/assets/expand.svg';
import collpaseSvg from '@/pages/FS_riskagent/assets/collpase.svg';

const props = defineProps({
    infoObj: {
        type: Object,
        required: true
    }
});

// 卡片展开/收起状态，默认展开
const collapsed = ref(true);
const toggleCollapse = () => {
    collapsed.value = !collapsed.value;
};

const baseInfoConf = [
    { key: ['customerName', 'entityName', 'name','custName','customerName'], name: '客户名称' },
    { key: ['customerCode', 'entityCode', 'code','custNo','customerCode'], name: '客户号' },
    { key: ['industry', 'industryName','industryAgg'], name: '行业' },
    { key: ['nodeName','nodeName'], name: '所属机构' },
    { key: ['teamName','teamName'], name: '所属团队' },
    { key: ['busiType'], name: '业务品种' },
    { key: ['usedAmt','used_amt'], name: '用信余额' },
    { key: ['bizLine','biz_line'], name: '所属条线' },
    { key: ['stageResultId','guarMode'], name: '担保方式' }
];
const customerData = ref();

const colorMap = ref({});

const colorMapFunc = (riskStage) => {
    let obj = {
        boxColor: '#F4FBFF',
        boxBorder: 'rgba(64, 169, 255, 0.3)',
        headerColor: 'rgba(64, 169, 255, 0.10)',
        stageBgColor: 'rgba(42, 122, 255, 0.15)',
        stageTextColor: '#2A7AFF'
    };
    if (riskStage === 'medium') {
        obj = {
            boxColor: '#FFFEFC',
            boxBorder: 'rgba(255, 169, 64, 0.3)',
            headerColor: 'rgba(255,169, 64, 0.10)',
            stageBgColor: 'rgba(255, 151, 0, 0.15)',
            stageTextColor: '#FF9700'
        };
    } else if (riskStage === 'high') {
        obj = {
            boxColor: '#FDFCFF',
            boxBorder: 'rgba(146, 84, 222, 0.3)',
            headerColor: 'rgba(146,84,222,0.10)',
            stageBgColor: 'rgba(255, 104, 104, 0.15)',
            stageTextColor: '#FF6868'
        };
    }else if(riskStage === 'unknown'){
        obj = {
            boxColor: '#F9FAFB',
            boxBorder: 'rgba(107, 114, 128, 0.3)',
            headerColor: 'rgba(107, 114, 128, 0.10)',
            stageBgColor: 'rgba(55, 65, 81, 0.15)',
            stageTextColor: '#374151'
        }
    }
    return obj;
};

const risk = row => {
  const value = text(row, ['riskLevel', 'riskGrade', 'level', 'rating','conductionType'])
  return ({
    low: ['low', '低风险'],
    medium: ['medium', '中风险'],
    high: ['high', '高风险'],
    '传导': ['low', value],
    '间接': ['medium', value],
    '直接': ['high', value]
  })[value.toLowerCase()] || ['unknown', value || '暂无']
}

const lines = value => Array.isArray(value)
  ? value.filter(item => typeof item === 'string')
  : typeof value === 'string' ? [value] : [];

const suggestionsLine = (value) => {
    if (!value) {
        return [];
    }
    let text = '';
    if (Array.isArray(value)) {
        return value
        .filter(item => item) 
        .map(item => String(item).replace(/[;；\s]+$/, '').trim());
    } 
     
    if (typeof input === 'string') {
        text = value;
    } else {
        text = String(value);
    }
    const regex = /[①-⑳][^①-⑳]*/g;
    const matches = text.match(regex);
    if (!matches) {
        return text.trim() ? [text.trim()] : [];
    }
    return matches.map(item => item.replace(/[;；\s]+$/, '').trim());
};
onBeforeMount(() => {
    colorMap.value = colorMapFunc(risk(props.infoObj)[0]);
});

</script>
<style scoped lang="scss">
.page-layout{
		background: url('@/pages/FS_riskagent/assets/zntbg.png') top center no-repeat;
		background-size: cover;
}
.check-list-item {
    width: 100%;
    max-width: 100%;
    border-radius: 16px;
    overflow: hidden;
    box-sizing: border-box;
    .item-header {
        border-radius: 8px 8px 0px 0px;
        width: 100%;
        min-height: 88px;
        padding: 0 16px;
        display: flex;
        align-items: center;
        justify-content: space-between;
        cursor: pointer;
        box-sizing: border-box;
        .item-header-left {
            display: flex;
            align-items: center;
            flex: 1;
            min-width: 0;
            overflow: hidden;
        }
        .toggle-arrow {
            width: 32px;
            height: 32px;
            flex-shrink: 0;
            margin-right: 24px;
        }
            .company-name {
                font-family: PingFangSC-Semibold;
                font-size: 28px;
                color: #1F2B44;
                font-weight: 600;
                display: flex;
                align-items: center;
                min-width: 0;
                overflow: hidden;
            img {
                flex-shrink: 0;
            }
            .company-name-text {
                min-width: 0;
                overflow: hidden;
                text-overflow: ellipsis;
                white-space: nowrap;
            }
        }
        .risk-stage {
            margin: 0 16px;
            width: 120px;
            height: 40px;
            background: rgba(42, 122, 255, 0.15);
            border-radius: 6px;
            font-family: PingFangSC-Regular;
            font-size: 20px;
            color: #2A7AFF;
            line-height: 40px;
            font-weight: 400;
            text-align: center;
            white-space: nowrap;
            overflow: hidden;
        }
    }
    .item-body {
        padding: 12px 24px;
        // height: 360px;
        width: 100%;
        overflow: hidden;
        box-sizing: border-box;
        .base-info {
            // margin: 16px 0 55px;
            // height: 90px;
            display: flex;
            flex-wrap: wrap;
            align-items: flex-start;
            align-content: flex-start;
            .base-info-item {
                display: flex;
                margin: 10px 0;
                min-width: 0;
                .base-info-item-name {
                    width: 120px;
                    flex-shrink: 0;
                    font-family: PingFangSC-Regular;
                    font-size: 24px;
                    color: #445C86;
                    text-align: left;
                    line-height: 32px;
                    font-weight: 400;
                    margin-right: 10px;
                }
                .base-info-item-value {
                    font-family: PingFangSC-Regular;
                    font-size: 24px;
                    color: #333333;
                    text-align: left;
                    line-height: 32px;
                    font-weight: 400;
                    min-width: 0;
                    flex: 1;
                    word-break: break-all;
                    white-space: normal;
                    overflow: hidden;
                }
                .curreny-num {
                    font-family: PingFangSC-Semibold;
                    color: #FF6868;
                    font-weight: 600;
                }
            }
        }
        .target-reason {
            height: 150px;
            display: flex;
            flex-direction: column;
            .target-reason-header {
                display: flex;
                align-items: center;
                flex-shrink: 0;
                margin-bottom: 4px;
                .target-reason-title {
                    margin-left: 9px;
                    font-family: PingFangSC-Regular;
                    font-size: 14px;
                    color: #445C86;
                    text-align: left;
                    line-height: 20px;
                    font-weight: 400;
                }
            }
            .target-reason-body {
                display: flex;
                flex-wrap: wrap;
                flex: 1;
                overflow-y: auto;
                align-content: flex-start;
                .target-reason-item {
                    background: #F4FBFF;
                    border: 1px solid rgba(205,219,238,1);
                    border-radius: 4px;
                    margin: 4px 8px 4px 0;
                    padding: 4px 8px;
                }
            }
        }
        .advice-rule {
            height: 200px;
            margin-top: 6px;
            display: flex;
            flex-direction: column;
            .advice-rule-header {
                display: flex;
                align-items: center;
                flex-shrink: 0;
                margin-bottom: 8px;
                .advice-rule-title {
                    margin-left: 9px;
                    font-family: PingFangSC-Regular;
                    font-size: 14px;
                    color: #445C86;
                    text-align: left;
                    line-height: 20px;
                    font-weight: 400;
                }
            }
            .advice-rule-body {
                flex: 1;
                overflow-y: auto;
                align-content: flex-start;
                .advice-rule-item {
                    font-family: PingFangSC-Regular;
                    word-break: break-all;
                    font-size: 14px;
                    line-height: 20px;
                    padding: 4px 2px 4px 0;
                    color: #1F2B44;
                    text-align: left;
                    font-weight: 400;
                }
            }
        }
    }
}
</style>
